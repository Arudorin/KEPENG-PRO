package com.arudorin.kepengpro.feature.report

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arudorin.kepengpro.core.database.AccountWithBalance
import com.arudorin.kepengpro.core.database.AppDatabase
import com.arudorin.kepengpro.core.database.CategorySpend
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
import java.time.LocalDate

/** Read-only report state plus the period navigation controls. */
class ReportViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getInstance(application)
    private val repository = FinanceRepository(database)
    private val preferencesManager = PreferencesManager(application)

    private val startDay: StateFlow<Int> = preferencesManager.startDayFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, 1)

    val currentPeriod: StateFlow<FinancialPeriod> = combine(
        PeriodStore.currentPeriodMonth,
        startDay
    ) { ym, sDay ->
        val dateInMonth = ym.atDay(sDay.coerceIn(1, ym.lengthOfMonth()))
        PeriodResolver.resolve(dateInMonth, sDay)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, PeriodResolver.resolve(LocalDate.now(), 1))

    val periodSummary: StateFlow<PeriodSummary> = currentPeriod.flatMapLatest { period ->
        repository.getPeriodSummary(period)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PeriodSummary(0L, 0L, 0L))

    val categorySpends: StateFlow<List<CategorySpend>> = currentPeriod.flatMapLatest { period ->
        repository.getExpenseSumsByCategory(period)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val periodTransactions: StateFlow<List<TransactionEntity>> = currentPeriod.flatMapLatest { period ->
        repository.getTransactionsForPeriod(period)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAccounts: StateFlow<List<AccountWithBalance>> = repository.allAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalBalance: StateFlow<Long> = repository.totalBalance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    fun previousPeriod() = PeriodStore.previousPeriod()

    fun nextPeriod() = PeriodStore.nextPeriod()
}