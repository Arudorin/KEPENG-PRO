package com.arudorin.kepengpro.core.sync

import android.util.Log
import androidx.room.withTransaction
import com.arudorin.kepengpro.core.database.AppDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What the user picked when both sides already had data. */
enum class ConflictChoice {
    /** Union of both sides; newest `updatedAt` wins per record. */
    MERGE,
    /** Keep the cloud copy, discard local. */
    USE_CLOUD,
    /** Upload the local copy, overwriting cloud. */
    USE_LOCAL
}

data class SyncStatus(
    val isSignedIn: Boolean = false,
    val email: String? = null,
    val isBusy: Boolean = false,
    val lastSyncedAt: Long? = null,
    val message: String? = null,
    /** Set when both sides hold data and the user has not chosen yet. */
    val pendingConflict: SyncPresence? = null
) {
    val hasPendingConflict: Boolean get() = pendingConflict == SyncPresence.BOTH
}

/**
 * Owns every cloud interaction: sign-in reconciliation, manual sync, and
 * restore. The UI never talks to Firestore directly.
 */
class SyncManager(
    private val db: AppDatabase,
    private val remote: FirestoreRepository = FirestoreRepository()
) {
    private val local = LocalSnapshotStore(db)

    private val _status = MutableStateFlow(SyncStatus())
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    private fun presenceOf(local: SyncSnapshot, cloud: SyncSnapshot): SyncPresence = when {
        local.isEmpty && cloud.isEmpty -> SyncPresence.BOTH_EMPTY
        cloud.isEmpty -> SyncPresence.LOCAL_ONLY
        local.isEmpty -> SyncPresence.CLOUD_ONLY
        else -> SyncPresence.BOTH
    }

    /**
     * Called right after a successful Google sign-in.
     *
     * Reads both sides and decides:
     * - cloud empty, local has data -> upload local (nothing to ask)
     * - local empty, cloud has data -> download cloud (nothing to ask)
     * - both have data -> stop and let the user choose; [pendingConflict] is set
     * - neither has data -> nothing to do
     */
    suspend fun onSignedIn(email: String?) {
        val uid = remote.currentUid() ?: return
        _status.update { it.copy(isSignedIn = true, email = email, isBusy = true, message = null) }
        try {
            val localSnap = local.snapshot()
            val cloudSnap = remote.pull(uid)
            when (presenceOf(localSnap, cloudSnap)) {
                SyncPresence.BOTH_EMPTY -> {
                    _status.update { it.copy(isBusy = false, lastSyncedAt = System.currentTimeMillis(), message = "Masuk. Belum ada data untuk disinkronkan.") }
                }
                SyncPresence.LOCAL_ONLY -> {
                    remote.push(uid, localSnap)
                    _status.update { it.copy(isBusy = false, lastSyncedAt = System.currentTimeMillis(), message = "Data lokal diunggah ke cloud.") }
                }
                SyncPresence.CLOUD_ONLY -> {
                    local.replaceWith(cloudSnap)
                    _status.update { it.copy(isBusy = false, lastSyncedAt = System.currentTimeMillis(), message = "Data dari cloud dipulihkan.") }
                }
                SyncPresence.BOTH -> {
                    _status.update {
                        it.copy(
                            isBusy = false,
                            pendingConflict = SyncPresence.BOTH,
                            message = "Akun ini sudah punya data, dan perangkat ini juga punya data. Pilih cara menggabungkannya."
                        )
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "onSignedIn failed", t)
            _status.update { it.copy(isBusy = false, message = "Gagal menyiapkan sinkronisasi: ${t.friendly()}") }
        }
    }

    /** Resolves the "both sides have data" prompt. */
    suspend fun resolveConflict(choice: ConflictChoice) {
        val uid = remote.currentUid() ?: return
        _status.update { it.copy(isBusy = true, message = null) }
        try {
            val localSnap = local.snapshot()
            val cloudSnap = remote.pull(uid)
            when (choice) {
                ConflictChoice.MERGE -> {
                    val merged = SnapshotMerger.merge(localSnap, cloudSnap)
                    local.applyMerged(merged)
                    remote.push(uid, merged)
                    _status.update { it.copy(isBusy = false, pendingConflict = null, lastSyncedAt = System.currentTimeMillis(), message = "Data lokal dan cloud digabungkan (${merged.recordCount} catatan).") }
                }
                ConflictChoice.USE_CLOUD -> {
                    local.replaceWith(cloudSnap)
                    _status.update { it.copy(isBusy = false, pendingConflict = null, lastSyncedAt = System.currentTimeMillis(), message = "Data perangkat diganti dengan data cloud.") }
                }
                ConflictChoice.USE_LOCAL -> {
                    remote.push(uid, localSnap)
                    _status.update { it.copy(isBusy = false, pendingConflict = null, lastSyncedAt = System.currentTimeMillis(), message = "Data cloud diganti dengan data perangkat ini.") }
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "resolveConflict failed", t)
            _status.update { it.copy(isBusy = false, message = "Gagal menggabungkan data: ${t.friendly()}") }
        }
    }

    /** Manual "Sinkronkan sekarang": kirim data lokal ke cloud (overwrite + hapus yang tidak ada di HP). Tidak menarik data balik. */
    suspend fun syncNow() {
        val uid = remote.currentUid() ?: return
        _status.update { it.copy(isBusy = true, message = "Mengirim data ke cloud…") }
        try {
            val localSnap = local.snapshot()
            remote.push(uid, localSnap)
            _status.update { it.copy(isBusy = false, lastSyncedAt = System.currentTimeMillis(), message = "Data lokal berhasil disimpan ke cloud.") }
        } catch (t: Throwable) {
            Log.w(TAG, "syncNow failed", t)
            _status.update { it.copy(isBusy = false, message = "Sinkron gagal: ${t.friendly()}") }
        }
    }

    /**
     * Manual "Pulihkan dari cloud": pull and merge without pushing first.
     * This is the restore path in Settings — it never deletes local rows.
     */
    suspend fun restoreFromCloud() {
        val uid = remote.currentUid() ?: return
        _status.update { it.copy(isBusy = true, message = null) }
        try {
            val localSnap = local.snapshot()
            val cloudSnap = remote.pull(uid)
            if (cloudSnap.isEmpty) {
                _status.update { it.copy(isBusy = false, message = "Belum ada data di cloud untuk akun ini.") }
                return
            }
            val merged = SnapshotMerger.merge(localSnap, cloudSnap)
            local.applyMerged(merged)
            _status.update { it.copy(isBusy = false, lastSyncedAt = System.currentTimeMillis(), message = "Pulihkan selesai: ${merged.recordCount} catatan.") }
        } catch (t: Throwable) {
            Log.w(TAG, "restoreFromCloud failed", t)
            _status.update { it.copy(isBusy = false, message = "Pulihkan gagal: ${t.friendly()}") }
        }
    }

    fun restoreSignedIn(email: String?) {
        _status.update { it.copy(isSignedIn = true, email = email) }
    }

    fun onSignedOut() {
        _status.value = SyncStatus()
    }

    /** Surfaces a ViewModel-level failure (e.g. Firebase sign-in) in the UI. */
    fun reportError(message: String) {
        _status.update { it.copy(isBusy = false, message = message) }
    }

    fun clearMessage() {
        _status.update { it.copy(message = null) }
    }

    private fun Throwable.friendly(): String =
        when (val m = message) {
            null -> javaClass.simpleName
            else -> if (m.length > 120) m.take(120) + "…" else m
        }

    companion object {
        private const val TAG = "SyncManager"

        @Volatile
        private var instance: SyncManager? = null

        /** One manager per process so every ViewModel observes the same sync status. */
        fun getInstance(database: AppDatabase): SyncManager =
            instance ?: synchronized(this) {
                instance ?: SyncManager(database).also { instance = it }
            }

        /** Test-only: clear the singleton between unit tests. */
        fun resetForTest() {
            instance = null
        }
    }
}
