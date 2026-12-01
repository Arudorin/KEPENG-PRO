package com.arudorin.kepengpro.core.export

import com.arudorin.kepengpro.core.database.Account
import com.arudorin.kepengpro.core.database.Budget
import com.arudorin.kepengpro.core.database.Category
import com.arudorin.kepengpro.core.database.DebtEntity
import com.arudorin.kepengpro.core.database.TransactionEntity
import com.arudorin.kepengpro.core.datastore.AppSettingsSnapshot
import java.io.File

/** Satu baris data yang gagal diimpor, beserta alasan yang bisa ditampilkan ke pengguna. */
data class ImportFailure(
    val index: Int,
    val entityId: String?,
    val message: String
)

/** Ringkasan hasil impor untuk satu jenis entitas. */
data class EntityImportReport(
    val total: Int = 0,
    val inserted: Int = 0,
    val updated: Int = 0,
    val failed: Int = 0,
    val failures: List<ImportFailure> = emptyList()
) {
    val imported: Int get() = inserted + updated
}

data class ImportReport(
    val schemaVersion: Int,
    val exportedAt: Long?,
    val accounts: EntityImportReport,
    val categories: EntityImportReport,
    val transactions: EntityImportReport,
    val budgets: EntityImportReport,
    val debts: EntityImportReport,
    val settingsRestored: Boolean,
    val warnings: List<String> = emptyList(),
    val durationMs: Long = 0L
) {
    val totalInserted: Int get() = accounts.inserted + categories.inserted + transactions.inserted + budgets.inserted + debts.inserted
    val totalUpdated: Int get() = accounts.updated + categories.updated + transactions.updated + budgets.updated + debts.updated
    val totalFailed: Int get() = accounts.failed + categories.failed + transactions.failed + budgets.failed + debts.failed

    fun summaryText(): String {
        val rows = listOf(
            "Akun" to accounts,
            "Kategori" to categories,
            "Transaksi" to transactions,
            "Anggaran" to budgets,
            "Hutang/Piutang" to debts
        )
        val sb = StringBuilder()
        sb.append("Skema: v$schemaVersion\n")
        rows.forEach { (label, report) ->
            sb.append("$label: ${report.inserted} baru, ${report.updated} diperbarui, ${report.failed} gagal\n")
        }
        sb.append("Pengaturan: ${if (settingsRestored) "dipulihkan" else "tidak dipulihkan"}\n")
        if (warnings.isNotEmpty()) {
            sb.append("\nPeringatan:\n")
            warnings.take(10).forEach { sb.append("- $it\n") }
            if (warnings.size > 10) sb.append("- ... ${warnings.size - 10} peringatan lain\n")
        }
        val failures = rows.flatMap { (label, report) -> report.failures.map { label to it } }
        if (failures.isNotEmpty()) {
            sb.append("\nDetail gagal:\n")
            failures.take(20).forEach { (label, failure) ->
                val id = failure.entityId?.let { " ($it)" } ?: ""
                sb.append("- $label #${failure.index}$id: ${failure.message}\n")
            }
            if (failures.size > 20) sb.append("- ... ${failures.size - 20} kegagalan lain\n")
        }
        return sb.toString().trimEnd()
    }
}

data class CsvExportResult(
    val file: File,
    val rowCount: Int,
    val content: String
)

data class SampleDataDeletionReport(
    val transactionsDeleted: Int,
    val debtsDeleted: Int,
    val budgetsDeleted: Int,
    val accountsKept: Int
) {
    fun summaryText(): String =
        "$transactionsDeleted transaksi, $debtsDeleted hutang/piutang, dan $budgetsDeleted anggaran contoh dihapus. " +
            "$accountsKept akun pengguna tetap dipertahankan."
}

/** Isi lengkap satu berkas cadangan JSON yang sudah lolos validasi skema. */
data class BackupData(
    val schemaVersion: Int,
    val exportedAt: Long?,
    val accounts: List<Account>,
    val categories: List<Category>,
    val transactions: List<TransactionEntity>,
    val budgets: List<Budget>,
    val debts: List<DebtEntity>,
    val settings: AppSettingsSnapshot?,
    val parseFailures: Map<String, List<ImportFailure>> = emptyMap(),
    val warnings: List<String> = emptyList()
)
