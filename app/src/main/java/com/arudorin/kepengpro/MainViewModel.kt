package com.arudorin.kepengpro

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arudorin.kepengpro.core.database.Account
import com.arudorin.kepengpro.core.database.AccountType
import com.arudorin.kepengpro.core.database.AppDatabase
import com.arudorin.kepengpro.core.datastore.PreferencesManager
import com.arudorin.kepengpro.core.repository.FinanceRepository
import com.arudorin.kepengpro.core.sync.SyncManager
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * App-wide session state only: onboarding, PIN lock, and UI preferences that the
 * navigation shell needs before any feature screen is composed.
 *
 * Everything screen-specific now lives in per-feature ViewModels under
 * `feature/*`; shared period state lives in
 * [com.arudorin.kepengpro.core.session.PeriodStore] and shared cloud state in
 * [com.arudorin.kepengpro.core.sync.SyncManager].
 */
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getInstance(application)
    private val repository = FinanceRepository(database)
    private val preferencesManager = PreferencesManager(application)

    val startDay: StateFlow<Int> = preferencesManager.startDayFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, 1)

    val isBalanceHidden: StateFlow<Boolean> = preferencesManager.isBalanceHiddenFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val isBackgroundAnimated: StateFlow<Boolean> = preferencesManager.isBackgroundAnimatedFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val isOnboardingDone: StateFlow<Boolean> = preferencesManager.isOnboardingDoneFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val appPin: StateFlow<String?> = preferencesManager.appPinFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val isAppLockEnabled: StateFlow<Boolean> = preferencesManager.isAppLockEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    init {
        FirebaseAuth.getInstance().currentUser?.let { user ->
            SyncManager.getInstance(database).restoreSignedIn(user.email)
        }
        viewModelScope.launch(Dispatchers.IO) {
            val categoryCount = database.categoryDao().getCategoryCount()
            if (categoryCount == 0) {
                AppDatabase.populateDefaultData(database)
            }
        }
    }

    fun completeOnboarding(selectedStartDay: Int, accountName: String, initialBalance: Long) {
        viewModelScope.launch {
            preferencesManager.setStartDay(selectedStartDay)
            val newAcc = Account(
                id = UUID.randomUUID().toString(),
                name = accountName,
                type = AccountType.CASH.name,
                initialBalance = initialBalance,
                includeInTotal = true,
                icon = "wallet",
                sortOrder = 1
            )
            repository.insertAccount(newAcc)
            preferencesManager.setOnboardingDone(true)
        }
    }

    fun unlockApp() {
        _isUnlocked.value = true
    }
}