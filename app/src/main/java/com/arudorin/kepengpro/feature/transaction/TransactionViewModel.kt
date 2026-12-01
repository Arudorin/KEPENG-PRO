package com.arudorin.kepengpro.feature.transaction

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arudorin.kepengpro.core.database.AppDatabase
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

/** Transaction list/form state and mutations. */
class TransactionViewModel(application: Application) : AndroidViewModel(application) {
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

    val periodTransactions: StateFlow<List<TransactionEntity>> = currentPeriod.flatMapLatest { period ->
        repository.getTransactionsForPeriod(period)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val periodSummary: StateFlow<PeriodSummary> = currentPeriod.flatMapLatest { period ->
        repository.getPeriodSummary(period)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PeriodSummary(0L, 0L, 0L))

    val recentTransactions: StateFlow<List<TransactionEntity>> = repository.getRecentTransactions(5)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lastUsedAccountId: StateFlow<String?> = preferencesManager.lastUsedAccountIdFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val lastUsedCategoryId: StateFlow<String?> = preferencesManager.lastUsedCategoryIdFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun addTransaction(transaction: TransactionEntity, addAnother: Boolean) {
        viewModelScope.launch {
            repository.insertTransaction(transaction)
            preferencesManager.setLastUsed(transaction.accountId, transaction.categoryId)
        }
    }

    fun updateTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            repository.updateTransaction(transaction)
        }
    }

    fun deleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            repository.deleteTransaction(transaction.id)
        }
    }

    fun restoreTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            repository.insertTransaction(transaction)
        }
    }
}