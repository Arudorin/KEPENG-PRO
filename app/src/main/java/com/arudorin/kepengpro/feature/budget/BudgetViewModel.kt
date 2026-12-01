package com.arudorin.kepengpro.feature.budget

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arudorin.kepengpro.core.database.AppDatabase
import com.arudorin.kepengpro.core.database.DebtEntity
import com.arudorin.kepengpro.core.repository.FinanceRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel untuk tab "Anggaran & Kewajiban".
 *
 * Tab ini menggabungkan dua domain yang sebelumnya terpisah:
 *  - anggaran (dikelola lewat [com.arudorin.kepengpro.MainViewModel] karena terikat periode), dan
 *  - kewajiban / hutang / piutang / cicilan.
 *
 * Data kewajiban tetap disimpan di Room ([DebtEntity]); ViewModel ini hanya menjadi
 * pintu masuk operasi debt untuk layar gabungan.
 */
class BudgetViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val repository = FinanceRepository(database)

    /** Semua catatan hutang, piutang, dan cicilan (reaktif dari Room). */
    val allDebts: StateFlow<List<DebtEntity>> = repository.allDebts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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
