package com.arudorin.kepengpro.feature.budget

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arudorin.kepengpro.core.database.AppDatabase
import com.arudorin.kepengpro.core.database.Budget
import com.arudorin.kepengpro.core.database.CategorySpend
import com.arudorin.kepengpro.core.database.DebtEntity
import com.arudorin.kepengpro.core.datastore.PreferencesManager
import com.arudorin.kepengpro.core.repository.FinanceRepository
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

/**
 * ViewModel untuk tab "Anggaran & Kewajiban".
 *
 * Tab ini menggabungkan dua domain: anggaran (terikat periode aktif) dan
 * kewajiban / hutang / piutang / cicilan.
 *
 * Periode aktif dibaca dari [PeriodStore] bersama, sehingga navigasi periode di
 * layar laporan juga menggeser anggaran di sini.
 */
class BudgetViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val repository = FinanceRepository(database)
    private val preferencesManager = PreferencesManager(application)

    private val startDay: StateFlow<Int> = preferencesManager.startDayFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, 1)

    /** Periode aktif, dibagi lewat [PeriodStore]. */
    val currentPeriod: StateFlow<FinancialPeriod> = combine(
        PeriodStore.currentPeriodMonth,
        startDay
    ) { ym, sDay ->
        val dateInMonth = ym.atDay(sDay.coerceIn(1, ym.lengthOfMonth()))
        PeriodResolver.resolve(dateInMonth, sDay)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, PeriodResolver.resolve(LocalDate.now(), 1))

    /** Semua anggaran (per kategori) untuk periode aktif. */
    val periodBudgets: StateFlow<List<Budget>> = currentPeriod.flatMapLatest { period ->
        repository.getBudgetsForPeriod(period.key)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Anggaran total periode aktif (categoryId == null), bila ada. */
    val totalBudget: StateFlow<Budget?> = currentPeriod.flatMapLatest { period ->
        repository.getTotalBudgetForPeriod(period.key)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Total pengeluaran per kategori pada periode aktif. */
    val categorySpends: StateFlow<List<CategorySpend>> = currentPeriod.flatMapLatest { period ->
        repository.getExpenseSumsByCategory(period)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Semua catatan hutang, piutang, dan cicilan (reaktif dari Room). */
    val allDebts: StateFlow<List<DebtEntity>> = repository.allDebts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Menyimpan atau memperbarui anggaran periode aktif. */
    fun upsertBudget(budget: Budget) {
        viewModelScope.launch {
            repository.upsertBudget(budget)
        }
    }

    /** Menghapus satu baris anggaran. */
    fun deleteBudget(id: String) {
        viewModelScope.launch {
            repository.deleteBudget(id)
        }
    }

    /** Menyalin anggaran dari periode sebelumnya ke periode aktif. */
    fun copyBudgetsFromPreviousPeriod() {
        viewModelScope.launch {
            val prevKey = PeriodStore.currentPeriodMonth.value.minusMonths(1).toString()
            val curKey = currentPeriod.value.key
            repository.copyBudgetsFromPreviousPeriod(prevKey, curKey)
        }
    }

    /** Menambah catatan kewajiban baru. */
    fun insertDebt(debt: DebtEntity) {
        viewModelScope.launch {
            repository.insertDebt(debt)
        }
    }

    /** Memperbarui catatan kewajiban yang sudah ada. */
    fun updateDebt(debt: DebtEntity) {
        viewModelScope.launch {
            repository.updateDebt(debt)
        }
    }

    /** Menghapus catatan kewajiban beserta riwayat progresnya. */
    fun deleteDebt(id: String) {
        viewModelScope.launch {
            repository.deleteDebt(id)
        }
    }

    /**
     * Mencatat pembayaran / cicilan dan otomatis membuat transaksi pengeluaran
     * (atau pemasukan untuk piutang) sekaligus memotong saldo akun.
     */
    fun recordDebtPayment(debt: DebtEntity, paymentAmount: Long, accountId: String, note: String?) {
        viewModelScope.launch {
            repository.recordDebtPayment(debt, paymentAmount, accountId, note)
        }
    }
}