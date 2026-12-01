package com.arudorin.kepengpro.feature.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arudorin.kepengpro.core.database.AppDatabase
import com.arudorin.kepengpro.core.datastore.PreferencesManager
import com.arudorin.kepengpro.core.sync.ConflictChoice
import com.arudorin.kepengpro.core.sync.SyncManager
import com.arudorin.kepengpro.core.sync.SyncStatus
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Sign-in and cloud-sync state for the auth screen, the conflict gate in
 * [com.arudorin.kepengpro.navigation.MainApp], and the Settings screen.
 *
 * [syncManager] is the process-wide singleton, so every screen observes the
 * same [SyncStatus].
 */
class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getInstance(application)
    private val preferencesManager = PreferencesManager(application)

    val syncManager: SyncManager = SyncManager.getInstance(database)
    val syncStatus: StateFlow<SyncStatus> = syncManager.status

    /** Whether the sign-in step has been shown and dealt with this install. */
    val isAuthResolved: StateFlow<Boolean> = preferencesManager.isAuthResolvedFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    private val _launchSignIn = MutableStateFlow<String?>(null)
    val launchSignIn: StateFlow<String?> = _launchSignIn.asStateFlow()

    /**
     * Completes Google sign-in, then reconciles local and cloud data.
     * If both sides hold data the manager stops and sets `pendingConflict`
     * instead of writing anything, so the user chooses first.
     */
    fun signInWithGoogle(idToken: String) {
        viewModelScope.launch {
            try {
                val uid = GoogleSignInHelper.signInWithFirebase(idToken)
                if (uid == null) {
                    syncManager.reportError("Masuk gagal: akun tidak ditemukan.")
                    return@launch
                }
                val user = FirebaseAuth.getInstance().currentUser
                preferencesManager.setFirebaseAuth(uid, user?.email)
                preferencesManager.setAuthResolved(true)
                syncManager.onSignedIn(user?.email)
            } catch (t: Throwable) {
                syncManager.reportError("Masuk gagal: ${t.message ?: "coba lagi"}")
            }
        }
    }

    fun resolveSyncConflict(choice: ConflictChoice) {
        viewModelScope.launch { syncManager.resolveConflict(choice) }
    }

    fun syncNow() {
        viewModelScope.launch { syncManager.syncNow() }
    }

    fun restoreFromCloud() {
        viewModelScope.launch { syncManager.restoreFromCloud() }
    }

    fun skipAuth() {
        viewModelScope.launch { preferencesManager.setAuthResolved(true) }
    }

    fun signOut() {
        viewModelScope.launch {
            GoogleSignInHelper.signOut(getApplication())
            preferencesManager.clearFirebaseAuth()
            syncManager.onSignedOut()
        }
    }

    fun retrySync() {
        viewModelScope.launch {
            val email = preferencesManager.firebaseEmailFlow.firstOrNull()
            syncManager.onSignedIn(email)
        }
    }

    /** Launch Google Sign-In directly (for re-auth from Settings). */
    fun launchGoogleSignIn() {
        // Signal the Activity to launch the Google Sign-In intent.
        _launchSignIn.value = UUID.randomUUID().toString()
    }

    /** Called by Activity after launching the sign-in intent. */
    fun onSignInLaunched() {
        _launchSignIn.value = null
    }

    /** Surfaces an Activity-level failure (e.g. missing Play Services) in the UI. */
    fun reportError(message: String) {
        syncManager.reportError(message)
    }
}