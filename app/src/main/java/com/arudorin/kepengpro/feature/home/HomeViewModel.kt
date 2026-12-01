package com.arudorin.kepengpro.feature.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arudorin.kepengpro.core.database.AccountWithBalance
import com.arudorin.kepengpro.core.database.AppDatabase
import com.arudorin.kepengpro.core.database.Budget
import com.arudorin.kepengpro.core.database.Category
import com.arudorin.kepengpro.core.database.CategorySpend
import com.arudorin.kepengpro.core.database.DebtEntity
import com.arudorin.kepengpro.core.database.TransactionEntity
import com.arudorin.kepengpro.core.datastore.PreferencesManager
import com.arudorin.kepengpro.core.repository.FinanceRepository
import com.arudorin.kepengpro.core.repository.PeriodSummary
import com.arudorin.kepengpro.core.session.PeriodStore
import com.arudorin.kepengpro.core.time.FinancialPeriod
import com.arudorin.kepengpro.core.time.PeriodResolver
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Read-only dashboard state for the home screen. */
class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getInstance(application)
    private val repository = FinanceRepository(database)
    private val preferencesManager = PreferencesManager(application)

    private val startDay: StateFlow<Int> = preferencesManager.startDayFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, 1)

    val isBalanceHidden: StateFlow<Boolean> = preferencesManager.isBalanceHiddenFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val currentPeriod: StateFlow<FinancialPeriod> = combine(
        PeriodStore.currentPeriodMonth,
        startDay
    ) { ym, sDay ->
        val dateInMonth = ym.atDay(sDay.coerceIn(1, ym.lengthOfMonth()))
        PeriodResolver.resolve(dateInMonth, sDay)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, PeriodResolver.resolve(LocalDate.now(), 1))

    val totalBalance: StateFlow<Long> = repository.totalBalance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val activeAccounts: StateFlow<List<AccountWithBalance>> = repository.activeAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAccounts: StateFlow<List<AccountWithBalance>> = repository.allAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCategories: StateFlow<List<Category>> = repository.allCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentTransactions: StateFlow<List<TransactionEntity>> = repository.getRecentTransactions(5)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val periodSummary: StateFlow<PeriodSummary> = currentPeriod.flatMapLatest { period ->
        repository.getPeriodSummary(period)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PeriodSummary(0L, 0L, 0L))

    val periodBudgets: StateFlow<List<Budget>> = currentPeriod.flatMapLatest { period ->
        repository.getBudgetsForPeriod(period.key)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalBudget: StateFlow<Budget?> = currentPeriod.flatMapLatest { period ->
        repository.getTotalBudgetForPeriod(period.key)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val categorySpends: StateFlow<List<CategorySpend>> = currentPeriod.flatMapLatest { period ->
        repository.getExpenseSumsByCategory(period)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allDebts: StateFlow<List<DebtEntity>> = repository.allDebts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggleBalanceHidden() {
        viewModelScope.launch {
            preferencesManager.setBalanceHidden(!isBalanceHidden.value)
        }
    }
}