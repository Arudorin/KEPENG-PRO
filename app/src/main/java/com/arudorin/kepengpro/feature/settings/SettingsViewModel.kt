package com.arudorin.kepengpro.feature.settings

import android.app.Application
import android.net.Uri
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arudorin.kepengpro.core.database.AppDatabase
import com.arudorin.kepengpro.core.database.Budget
import com.arudorin.kepengpro.core.database.DebtEntity
import com.arudorin.kepengpro.core.database.DebtType
import com.arudorin.kepengpro.core.database.TransactionEntity
import com.arudorin.kepengpro.core.database.TransactionType
import com.arudorin.kepengpro.core.datastore.PreferencesManager
import com.arudorin.kepengpro.core.export.BackupCodec
import com.arudorin.kepengpro.core.export.CsvExportResult
import com.arudorin.kepengpro.core.export.CsvExporter
import com.arudorin.kepengpro.core.export.ImportReport
import com.arudorin.kepengpro.core.export.SampleData
import com.arudorin.kepengpro.core.export.SampleDataDeletionReport
import com.arudorin.kepengpro.core.repository.FinanceRepository
import com.arudorin.kepengpro.core.session.PeriodStore
import com.arudorin.kepengpro.core.sync.SyncManager
import com.arudorin.kepengpro.core.sync.SyncStatus
import com.arudorin.kepengpro.feature.auth.GoogleSignInHelper
import com.arudorin.kepengpro.core.time.DateUtils
import com.arudorin.kepengpro.core.time.FinancialPeriod
import com.arudorin.kepengpro.core.time.PeriodResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Settings state and mutations: preferences, backup/export/import, sample data,
 * and cloud-sync actions.
 *
 * Sign-in launching deliberately lives only in
 * [com.arudorin.kepengpro.feature.auth.AuthViewModel]; the Settings "Sign In"
 * button is wired to that flow by [com.arudorin.kepengpro.navigation.MainApp].
 */
class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getInstance(application)
    private val repository = FinanceRepository(database)
    private val preferencesManager = PreferencesManager(application)

    val syncManager: SyncManager = SyncManager.getInstance(database)
    val syncStatus: StateFlow<SyncStatus> = syncManager.status

    val isAuthResolved: StateFlow<Boolean> = preferencesManager.isAuthResolvedFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val startDay: StateFlow<Int> = preferencesManager.startDayFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, 1)

    val isBalanceHidden: StateFlow<Boolean> = preferencesManager.isBalanceHiddenFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val isBackgroundAnimated: StateFlow<Boolean> = preferencesManager.isBackgroundAnimatedFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val isAppLockEnabled: StateFlow<Boolean> = preferencesManager.isAppLockEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val appPin: StateFlow<String?> = preferencesManager.appPinFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val currentPeriod: StateFlow<FinancialPeriod> = combine(
        PeriodStore.currentPeriodMonth,
        startDay
    ) { ym, sDay ->
        val dateInMonth = ym.atDay(sDay.coerceIn(1, ym.lengthOfMonth()))
        PeriodResolver.resolve(dateInMonth, sDay)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, PeriodResolver.resolve(LocalDate.now(), 1))

    fun setStartDay(day: Int) {
        viewModelScope.launch { preferencesManager.setStartDay(day) }
    }

    fun toggleBalanceHidden() {
        viewModelScope.launch { preferencesManager.setBalanceHidden(!isBalanceHidden.value) }
    }

    fun setBackgroundAnimated(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setBackgroundAnimated(enabled) }
    }

    fun setAppPin(pin: String?) {
        viewModelScope.launch { preferencesManager.setAppPin(pin) }
    }

    fun syncNow() {
        viewModelScope.launch { syncManager.syncNow() }
    }

    fun restoreFromCloud() {
        viewModelScope.launch { syncManager.restoreFromCloud() }
    }

    fun signOut() {
        viewModelScope.launch {
            GoogleSignInHelper.signOut(getApplication())
            preferencesManager.clearFirebaseAuth()
            syncManager.onSignedOut()
        }
    }

    /**
     * Ekspor SEMUA data aplikasi (bukan hanya periode aktif) ke JSON ber-versi skema.
     * Termasuk akun, kategori, seluruh transaksi, seluruh anggaran, hutang/piutang,
     * dan pengaturan aplikasi (PIN dalam bentuk hash SHA-256).
     */
    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        val accounts = repository.getAllAccountsList()
        val categories = repository.getAllCategoriesList()
        val transactions = repository.getAllTransactionsList()
        val budgets = repository.getAllBudgetsList()
        val debts = repository.getAllDebtsList()
        val settings = preferencesManager.getSettingsSnapshot()

        BackupCodec.encode(
            accounts = accounts,
            categories = categories,
            transactions = transactions,
            budgets = budgets,
            debts = debts,
            settings = settings
        )
    }

    /**
     * Impor JSON cadangan dengan validasi skema dan penulisan atomik (satu transaksi Room).
     * Upsert berdasarkan ID sehingga impor berulang tidak membuat duplikat.
     */
    suspend fun importJson(json: String): Result<ImportReport> = withContext(Dispatchers.IO) {
        try {
            val data = BackupCodec.decode(json)
            var report = repository.importBackup(data)

            val settings = data.settings
            if (settings != null) {
                report = try {
                    preferencesManager.restoreSettings(settings)
                    report.copy(settingsRestored = true)
                } catch (e: Exception) {
                    report.copy(
                        warnings = report.warnings + "Pengaturan gagal dipulihkan: ${e.message ?: e.javaClass.simpleName}"
                    )
                }
            }

            Result.success(report)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Ekspor SEMUA transaksi ke berkas CSV di penyimpanan aplikasi
     * (`Android/data/<pkg>/files/Download/KEPENG_PRO/`).
     * Header selalu disertakan dan setiap field di-escape sesuai RFC 4180.
     */
    suspend fun exportCsv(): CsvExportResult = withContext(Dispatchers.IO) {
        val accounts = repository.getAllAccountsList()
        val categories = repository.getAllCategoriesList()
        val transactions = repository.getAllTransactionsList()

        // BOM UTF-8 agar Excel mendeteksi encoding dengan benar (terutama karakter non-ASCII).
        val content = CsvExporter.build(
            transactions = transactions,
            accounts = accounts,
            categories = categories,
            startDay = startDay.value,
            includeBom = true
        )
        val file = csvTargetFile()
        file.parentFile?.mkdirs()
        file.writeText(content, StandardCharsets.UTF_8)

        CsvExportResult(file = file, rowCount = transactions.size, content = content)
    }

    private fun csvTargetFile(): File {
        val app = getApplication<Application>()
        val baseDir = app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: app.getExternalFilesDir(null)
            ?: app.filesDir
        val exportDir = File(baseDir, "KEPENG_PRO")
        val stamp = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
        val time = java.time.LocalTime.now().format(DateTimeFormatter.ofPattern("HHmmss"))
        return File(exportDir, "kepeng_transaksi_${stamp}_$time.csv")
    }

    /** Tulis teks (JSON/CSV) ke URI hasil ACTION_CREATE_DOCUMENT. */
    suspend fun writeTextToUri(uri: Uri, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val resolver = getApplication<Application>().contentResolver
            val bytes = content.toByteArray(StandardCharsets.UTF_8)
            val stream = try {
                // Mode "wt" memotong isi berkas lama (truncate).
                resolver.openOutputStream(uri, "wt") ?: resolver.openOutputStream(uri, "w")
            } catch (e: Exception) {
                // Sebagian penyedia dokumen tidak mendukung mode "wt".
                resolver.openOutputStream(uri, "w")
            } ?: return@withContext Result.failure(IllegalStateException("Tidak bisa membuka berkas tujuan."))
            stream.use { it.write(bytes) }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Baca teks dari URI hasil ACTION_OPEN_DOCUMENT. */
    suspend fun readTextFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val resolver = getApplication<Application>().contentResolver
            val stream = resolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Tidak bisa membuka berkas sumber."))
            val text = stream.use { it.readBytes().toString(StandardCharsets.UTF_8) }
            // Buang BOM UTF-8 (mis. berkas yang disunting di Notepad) agar JSON valid.
            Result.success(text.removePrefix("\uFEFF"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Hapus data contoh/simulasi tanpa menyentuh akun pengguna. */
    suspend fun deleteSampleData(): Result<SampleDataDeletionReport> = withContext(Dispatchers.IO) {
        try {
            Result.success(repository.deleteSampleData())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun seedSampleData() {
        viewModelScope.launch(Dispatchers.IO) {
            val today = LocalDate.now()
            val todayEpoch = DateUtils.toEpochDay(today)
            val yesterdayEpoch = DateUtils.toEpochDay(today.minusDays(1))
            val twoDaysAgoEpoch = DateUtils.toEpochDay(today.minusDays(2))

            val accList = repository.getAllAccountsList().filter { !it.isArchived }
            if (accList.isEmpty()) return@launch

            val primaryAcc = accList.first().id
            val bankAcc = accList.getOrNull(1)?.id ?: primaryAcc

            val sampleTransactions = listOf(
                TransactionEntity(
                    id = SampleData.TX_SALARY_ID,
                    type = TransactionType.INCOME.name,
                    amount = 7500000L,
                    accountId = bankAcc,
                    categoryId = "CAT_INC_1", // Gaji
                    date = twoDaysAgoEpoch,
                    note = SampleData.NOTE_SALARY
                ),
                TransactionEntity(
                    id = SampleData.TX_LUNCH_ID,
                    type = TransactionType.EXPENSE.name,
                    amount = 45000L,
                    accountId = primaryAcc,
                    categoryId = "CAT_EXP_1",
                    date = todayEpoch,
                    note = SampleData.NOTE_LUNCH
                ),
                TransactionEntity(
                    id = SampleData.TX_COFFEE_ID,
                    type = TransactionType.EXPENSE.name,
                    amount = 28000L,
                    accountId = primaryAcc,
                    categoryId = "CAT_EXP_1",
                    date = todayEpoch,
                    note = SampleData.NOTE_COFFEE
                ),
                TransactionEntity(
                    id = SampleData.TX_FUEL_ID,
                    type = TransactionType.EXPENSE.name,
                    amount = 50000L,
                    accountId = primaryAcc,
                    categoryId = "CAT_EXP_3",
                    date = yesterdayEpoch,
                    note = SampleData.NOTE_FUEL
                ),
                TransactionEntity(
                    id = SampleData.TX_ELECTRICITY_ID,
                    type = TransactionType.EXPENSE.name,
                    amount = 175000L,
                    accountId = bankAcc,
                    categoryId = "CAT_EXP_4",
                    date = twoDaysAgoEpoch,
                    note = SampleData.NOTE_ELECTRICITY
                )
            )
            sampleTransactions.forEach { repository.insertTransaction(it) }

            val sampleDebts = listOf(
                DebtEntity(
                    id = SampleData.DEBT_LAPTOP_ID,
                    title = SampleData.TITLE_LAPTOP,
                    type = DebtType.CICILAN.name,
                    contactPerson = "BCA Finance",
                    totalAmount = 12000000L,
                    paidAmount = 5000000L,
                    monthlyPayment = 1000000L,
                    totalTenorMonths = 12,
                    paidTenorMonths = 5,
                    accountId = bankAcc,
                    note = "Cicilan 0% 12 bulan"
                ),
                DebtEntity(
                    id = SampleData.DEBT_FRIEND_ID,
                    title = SampleData.TITLE_FRIEND,
                    type = DebtType.PIUTANG.name,
                    contactPerson = "Budi Santoso",
                    totalAmount = 1500000L,
                    paidAmount = 500000L,
                    note = "Dipinjam untuk biaya darurat"
                ),
                DebtEntity(
                    id = SampleData.DEBT_VEHICLE_ID,
                    title = SampleData.TITLE_VEHICLE,
                    type = DebtType.HUTANG.name,
                    contactPerson = "Adira Finance",
                    totalAmount = 18000000L,
                    paidAmount = 12000000L,
                    monthlyPayment = 1500000L,
                    totalTenorMonths = 12,
                    paidTenorMonths = 8,
                    accountId = bankAcc,
                    note = "Jatuh tempo tgl 25 tiap bulan"
                )
            )
            sampleDebts.forEach { repository.insertDebt(it) }

            val periodKey = currentPeriod.value.key
            val hasTotalBudget = repository.getAllBudgetsList()
                .any { it.periodKey == periodKey && it.categoryId == null }
            if (!hasTotalBudget) {
                repository.upsertBudget(
                    Budget(
                        id = SampleData.BUDGET_ID_PREFIX + periodKey,
                        periodKey = periodKey,
                        categoryId = null,
                        amount = 5_000_000L
                    )
                )
            }
        }
    }
}