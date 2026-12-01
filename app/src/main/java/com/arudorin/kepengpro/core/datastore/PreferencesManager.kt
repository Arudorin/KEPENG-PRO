package com.arudorin.kepengpro.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.arudorin.kepengpro.core.security.PinHasher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "kepeng_settings")

class PreferencesManager(private val context: Context) {
    companion object {
        val KEY_START_DAY = intPreferencesKey("start_day")
        val KEY_BALANCE_HIDDEN = booleanPreferencesKey("is_balance_hidden")
        val KEY_BG_ANIMATED = booleanPreferencesKey("background_animated")
        val KEY_ONBOARDING_DONE = booleanPreferencesKey("is_onboarding_done")
        val KEY_APP_PIN = stringPreferencesKey("app_pin")
        val KEY_APP_LOCK_ENABLED = booleanPreferencesKey("is_app_lock_enabled")
        val KEY_LAST_ACCOUNT_ID = stringPreferencesKey("last_used_account_id")
        val KEY_LAST_CATEGORY_ID = stringPreferencesKey("last_used_category_id")
        val KEY_AUTH_RESOLVED = booleanPreferencesKey("auth_resolved")
        val KEY_FIREBASE_UID = stringPreferencesKey("firebase_uid")
        val KEY_FIREBASE_EMAIL = stringPreferencesKey("firebase_email")
    }

    val startDayFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_START_DAY] ?: 1
    }

    /** Lava-lamp background animation. On by default; off is a battery choice. */
    val isBackgroundAnimatedFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_BG_ANIMATED] ?: true
    }

    suspend fun setBackgroundAnimated(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_BG_ANIMATED] = enabled }
    }

    val isBalanceHiddenFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_BALANCE_HIDDEN] ?: false
    }

    val isOnboardingDoneFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_ONBOARDING_DONE] ?: false
    }

    val appPinFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_APP_PIN]
    }

    val isAppLockEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_APP_LOCK_ENABLED] ?: false
    }

    val lastUsedAccountIdFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_LAST_ACCOUNT_ID]
    }

    val lastUsedCategoryIdFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_LAST_CATEGORY_ID]
    }

    suspend fun setStartDay(day: Int) {
        context.dataStore.edit { prefs ->
            prefs[KEY_START_DAY] = day.coerceIn(1, 28)
        }
    }

    suspend fun setBalanceHidden(hidden: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_BALANCE_HIDDEN] = hidden
        }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_ONBOARDING_DONE] = done
        }
    }

    suspend fun setAppPin(pin: String?) {
        context.dataStore.edit { prefs ->
            if (pin != null) {
                // Simpan hash SHA-256, bukan PIN mentah.
                prefs[KEY_APP_PIN] = PinHasher.hash(pin)
                prefs[KEY_APP_LOCK_ENABLED] = true
            } else {
                prefs.remove(KEY_APP_PIN)
                prefs[KEY_APP_LOCK_ENABLED] = false
            }
        }
    }

    suspend fun getSettingsSnapshot(): AppSettingsSnapshot {
        val prefs = context.dataStore.data.first()
        return AppSettingsSnapshot(
            startDay = prefs[KEY_START_DAY] ?: 1,
            isBalanceHidden = prefs[KEY_BALANCE_HIDDEN] ?: false,
            isAppLockEnabled = prefs[KEY_APP_LOCK_ENABLED] ?: false,
            appPinHash = prefs[KEY_APP_PIN],
            isOnboardingDone = prefs[KEY_ONBOARDING_DONE] ?: false
        )
    }

    suspend fun restoreSettings(snapshot: AppSettingsSnapshot) {
        context.dataStore.edit { prefs ->
            prefs[KEY_START_DAY] = snapshot.startDay.coerceIn(1, 28)
            prefs[KEY_BALANCE_HIDDEN] = snapshot.isBalanceHidden
            if (snapshot.appPinHash.isNullOrBlank()) {
                prefs.remove(KEY_APP_PIN)
                prefs[KEY_APP_LOCK_ENABLED] = false
            } else {
                prefs[KEY_APP_PIN] = snapshot.appPinHash
                prefs[KEY_APP_LOCK_ENABLED] = snapshot.isAppLockEnabled
            }
            prefs[KEY_ONBOARDING_DONE] = true
        }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_APP_LOCK_ENABLED] = enabled
        }
    }

    suspend fun setLastUsed(accountId: String?, categoryId: String?) {
        context.dataStore.edit { prefs ->
            if (accountId != null) prefs[KEY_LAST_ACCOUNT_ID] = accountId
            if (categoryId != null) prefs[KEY_LAST_CATEGORY_ID] = categoryId
        }
    }

    /** True once the user has either signed in or explicitly skipped. */
    val isAuthResolvedFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_AUTH_RESOLVED] ?: false
    }

    suspend fun setAuthResolved(resolved: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_AUTH_RESOLVED] = resolved }
    }

    val firebaseUidFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_FIREBASE_UID]
    }

    val firebaseEmailFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_FIREBASE_EMAIL]
    }

    suspend fun setFirebaseAuth(uid: String?, email: String?) {
        context.dataStore.edit { prefs ->
            if (uid != null) prefs[KEY_FIREBASE_UID] = uid else prefs.remove(KEY_FIREBASE_UID)
            if (email != null) prefs[KEY_FIREBASE_EMAIL] = email else prefs.remove(KEY_FIREBASE_EMAIL)
        }
    }

    suspend fun clearFirebaseAuth() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_FIREBASE_UID)
            prefs.remove(KEY_FIREBASE_EMAIL)
        }
    }

    // Suspend functions for one-shot reads (used by MainViewModel)
    suspend fun getFirebaseUid(): String? = context.dataStore.data.first()[KEY_FIREBASE_UID]

    suspend fun getFirebaseEmail(): String? = context.dataStore.data.first()[KEY_FIREBASE_EMAIL]
}

/** Potret pengaturan aplikasi untuk ekspor/impor JSON. */
data class AppSettingsSnapshot(
    val startDay: Int,
    val isBalanceHidden: Boolean,
    val isAppLockEnabled: Boolean,
    val appPinHash: String?,
    val isOnboardingDone: Boolean
)
