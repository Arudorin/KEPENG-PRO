package com.example.core.repository

import com.example.core.database.Account
import com.example.core.database.AccountDao
import com.example.core.database.AccountWithBalance
import com.example.core.database.AppDatabase
import com.example.core.database.Budget
import com.example.core.database.BudgetDao
import com.example.core.database.Category
import com.example.core.database.CategoryDao
import com.example.core.database.CategoryKind
import com.example.core.database.CategorySpend
import com.example.core.database.DebtDao
import com.example.core.database.DebtEntity
import com.example.core.database.DebtType
import com.example.core.database.DefaultCategories
import com.example.core.database.TransactionDao
import com.example.core.database.TransactionEntity
import com.example.core.database.TransactionType
import com.example.core.export.BackupData
import com.example.core.export.EntityImportReport
import com.example.core.export.ImportFailure
import com.example.core.export.ImportReport
import com.example.core.export.SampleData
import com.example.core.export.SampleDataDeletionReport
import com.example.core.time.DateUtils
import com.example.core.time.FinancialPeriod
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.UUID

data class PeriodSummary(
    val totalIncome: Long,
    val totalExpense: Long,
    val netBalance: Long
)

class FinanceRepository(private val database: AppDatabase) {
    private val accountDao: AccountDao = database.accountDao()
    private val categoryDao: CategoryDao = database.categoryDao()
    private val transactionDao: TransactionDao = database.transactionDao()
    private val budgetDao: BudgetDao = database.budgetDao()
    private val debtDao: DebtDao = database.debtDao()

    val activeAccounts: Flow<List<AccountWithBalance>> = accountDao.getActiveAccountsWithBalanceFlow()
    val allAccounts: Flow<List<AccountWithBalance>> = accountDao.getAllAccountsWithBalanceFlow()

    val totalBalance: Flow<Long> = activeAccounts.map { list ->
        list.filter { it.includeInTotal }.sumOf { it.currentBalance }
    }

    val allCategories: Flow<List<Category>> = categoryDao.getAllCategoriesFlow()
    val allDebts: Flow<List<DebtEntity>> = debtDao.getAllDebtsFlow()

    fun getActiveCategories(kind: CategoryKind): Flow<List<Category>> =
        categoryDao.getActiveCategoriesByKindFlow(kind.name)

    fun getTransactionsForPeriod(period: FinancialPeriod): Flow<List<TransactionEntity>> {
        val startEpoch = DateUtils.toEpochDay(period.startDate)
        val endEpoch = DateUtils.toEpochDay(period.endDate)
        return transactionDao.getTransactionsBetweenDatesFlow(startEpoch, endEpoch)
    }

    fun getRecentTransactions(limit: Int = 5): Flow<List<TransactionEntity>> =
        transactionDao.getRecentTransactionsFlow(limit)

    fun getAllTransactions(): Flow<List<TransactionEntity>> =
        transactionDao.getAllTransactionsFlow()

    suspend fun getAllTransactionsList(): List<TransactionEntity> = transactionDao.getAllTransactions()

    suspend fun getAllAccountsList(): List<Account> = accountDao.getAllAccounts()

    suspend fun getAllCategoriesList(): List<Category> = categoryDao.getAllCategories()

    suspend fun getAllBudgetsList(): List<Budget> = budgetDao.getAllBudgets()

    suspend fun getAllDebtsList(): List<DebtEntity> = debtDao.getAllDebts()

    fun getPeriodSummary(period: FinancialPeriod): Flow<PeriodSummary> {
        val startEpoch = DateUtils.toEpochDay(period.startDate)
        val endEpoch = DateUtils.toEpochDay(period.endDate)

        val incomeFlow = transactionDao.getTotalAmountByTypeFlow(TransactionType.INCOME.name, startEpoch, endEpoch)
        val expenseFlow = transactionDao.getTotalAmountByTypeFlow(TransactionType.EXPENSE.name, startEpoch, endEpoch)

        return combine(incomeFlow, expenseFlow) { inc, exp ->
            val income = inc ?: 0L
            val expense = exp ?: 0L
            PeriodSummary(
                totalIncome = income,
                totalExpense = expense,
                netBalance = income - expense
            )
        }
    }

    fun getExpenseSumsByCategory(period: FinancialPeriod): Flow<List<CategorySpend>> {
        val startEpoch = DateUtils.toEpochDay(period.startDate)
        val endEpoch = DateUtils.toEpochDay(period.endDate)
        return transactionDao.getExpenseSumsByCategoryFlow(startEpoch, endEpoch)
    }

    fun getBudgetsForPeriod(periodKey: String): Flow<List<Budget>> =
        budgetDao.getBudgetsForPeriodFlow(periodKey)

    fun getTotalBudgetForPeriod(periodKey: String): Flow<Budget?> =
        budgetDao.getTotalBudgetForPeriodFlow(periodKey)

    // Mutation operations
    suspend fun insertTransaction(transaction: TransactionEntity) {
        transactionDao.insertTransaction(transaction)
        // Kalau transaksi ini pembayaran cicilan/hutang, kembalikan progresnya
        transaction.debtId?.let { applyDebtPayment(it, transaction.amount) }
    }

    suspend fun updateTransaction(transaction: TransactionEntity) {
        val previous = transactionDao.getTransactionById(transaction.id)
        transactionDao.updateTransaction(transaction.copy(updatedAt = System.currentTimeMillis()))
        // Nominal pembayaran diubah -> progres cicilan ikut disesuaikan
        val debtId = transaction.debtId
        if (debtId != null && previous != null && previous.amount != transaction.amount) {
            revertDebtPayment(debtId, previous.amount)
            applyDebtPayment(debtId, transaction.amount)
        }
    }

    suspend fun deleteTransaction(id: String): TransactionEntity? {
        val existing = transactionDao.getTransactionById(id)
        if (existing != null) {
            transactionDao.deleteById(id)
            // Menghapus pembayaran = membatalkan cicilan, jadi progresnya dikembalikan
            existing.debtId?.let { revertDebtPayment(it, existing.amount) }
        }
        return existing
    }

    /**
     * Tambah progres pembayaran pada entitas hutang/piutang/cicilan.
     * Dipakai saat pembayaran dicatat maupun saat transaksi pembayaran dipulihkan (undo).
     */
    private suspend fun applyDebtPayment(debtId: String, amount: Long) {
        val debt = debtDao.getDebtById(debtId) ?: return
        val newPaid = (debt.paidAmount + amount).coerceAtMost(debt.totalAmount)
        debtDao.updateDebt(
            debt.copy(
                paidAmount = newPaid,
                isSettled = newPaid >= debt.totalAmount,
                paidTenorMonths = paidTenorFor(debt, newPaid)
            )
        )
    }

    /**
     * Batalkan progres pembayaran ketika transaksi pembayaran dihapus.
     */
    private suspend fun revertDebtPayment(debtId: String, amount: Long) {
        val debt = debtDao.getDebtById(debtId) ?: return
        val newPaid = (debt.paidAmount - amount).coerceAtLeast(0L)
        debtDao.updateDebt(
            debt.copy(
                paidAmount = newPaid,
                isSettled = newPaid >= debt.totalAmount,
                paidTenorMonths = paidTenorFor(debt, newPaid)
            )
        )
    }

    private fun paidTenorFor(debt: DebtEntity, paid: Long): Int =
        if (debt.monthlyPayment > 0) {
            (paid / debt.monthlyPayment).toInt().coerceAtMost(debt.totalTenorMonths)
        } else {
            // Tanpa nominal angsuran tetap: tenor dihitung dari proporsi terbayar
            if (debt.totalAmount <= 0) 0
            else ((paid.toDouble() / debt.totalAmount) * debt.totalTenorMonths).toInt()
                .coerceIn(0, debt.totalTenorMonths)
        }

    suspend fun getTransactionById(id: String): TransactionEntity? =
        transactionDao.getTransactionById(id)

    suspend fun insertAccount(account: Account) {
        accountDao.insertAccount(account)
    }

    suspend fun updateAccount(account: Account) {
        accountDao.updateAccount(account)
    }

    suspend fun archiveAccount(accountId: String) {
        val account = accountDao.getAccountById(accountId) ?: return
        val currentBalance = accountDao.getAccountCurrentBalance(accountId) ?: 0L
        if (currentBalance == 0L) {
            accountDao.updateAccount(account.copy(isArchived = true))
        }
    }

    suspend fun unarchiveAccount(accountId: String) {
        val account = accountDao.getAccountById(accountId) ?: return
        accountDao.updateAccount(account.copy(isArchived = false))
    }

    /**
     * Delete account permanently along with all related transactions
     */
    suspend fun deleteAccountPermanently(accountId: String) {
        transactionDao.deleteTransactionsByAccountId(accountId)
        accountDao.deleteAccountById(accountId)
    }

    suspend fun getAccountById(id: String): Account? = accountDao.getAccountById(id)

    suspend fun countTransactionsForAccount(accountId: String): Int {
        return transactionDao.countTransactionsForAccount(accountId)
    }

    suspend fun canDeleteCategory(categoryId: String): Boolean {
        val count = transactionDao.countTransactionsForCategory(categoryId)
        return count == 0
    }

    suspend fun insertCategory(category: Category) = categoryDao.insertCategory(category)
    suspend fun updateCategory(category: Category) = categoryDao.updateCategory(category)
    suspend fun deleteCategory(category: Category) = categoryDao.deleteCategory(category)

    suspend fun upsertBudget(budget: Budget) = budgetDao.upsertBudget(budget)
    suspend fun deleteBudget(id: String) = budgetDao.deleteBudgetById(id)

    suspend fun copyBudgetsFromPreviousPeriod(fromKey: String, toKey: String) {
        val previousBudgets = budgetDao.getBudgetsListForPeriod(fromKey)
        val copied = previousBudgets.map {
            it.copy(
                id = UUID.randomUUID().toString(),
                periodKey = toKey
            )
        }
        budgetDao.insertAll(copied)
    }

    // Debt & Installment Operations
    suspend fun insertDebt(debt: DebtEntity) = debtDao.insertDebt(debt)
    suspend fun updateDebt(debt: DebtEntity) = debtDao.updateDebt(debt)
    suspend fun deleteDebt(id: String) = debtDao.deleteDebtById(id)

    /**
     * Records an installment / repayment for a debt or loan.
     * Automatically adjusts paid amount and creates a corresponding transaction.
     */
    suspend fun recordDebtPayment(
        debt: DebtEntity,
        paymentAmount: Long,
        accountId: String,
        note: String?
    ) {
        val newPaid = debt.paidAmount + paymentAmount
        val isNowSettled = newPaid >= debt.totalAmount
        val newPaidTenor = paidTenorFor(debt, newPaid)

        val updatedDebt = debt.copy(
            paidAmount = newPaid,
            isSettled = isNowSettled,
            paidTenorMonths = newPaidTenor
        )
        debtDao.updateDebt(updatedDebt)

        // Create transaction: if paying HUTANG or CICILAN -> Expense. If receiving PIUTANG -> Income.
        val isExpense = debt.type == DebtType.HUTANG.name || debt.type == DebtType.CICILAN.name
        val txType = if (isExpense) TransactionType.EXPENSE.name else TransactionType.INCOME.name
        val categoryId = if (isExpense) "CAT_EXP_4" else "CAT_INC_4" // Tagihan & Utilitas / Lain-lain

        val transaction = TransactionEntity(
            id = UUID.randomUUID().toString(),
            type = txType,
            amount = paymentAmount,
            accountId = accountId,
            categoryId = categoryId,
            date = DateUtils.toEpochDay(LocalDate.now()),
            note = note ?: "Pembayaran: ${debt.title}",
            debtId = debt.id
        )
        transactionDao.insertTransaction(transaction)
    }

    /**
     * Account balance reconciliation: creates an adjustment transaction bertanggal hari ini
     * using the system category.
     */
    suspend fun reconcileAccount(accountId: String, actualBalance: Long) {
        val currentBalance = accountDao.getAccountCurrentBalance(accountId) ?: 0L
        val diff = actualBalance - currentBalance
        if (diff == 0L) return

        val todayEpoch = DateUtils.toEpochDay(LocalDate.now())
        if (diff > 0) {
            // Surplus adjustment -> Income
            val transaction = TransactionEntity(
                id = UUID.randomUUID().toString(),
                type = TransactionType.INCOME.name,
                amount = diff,
                accountId = accountId,
                categoryId = DefaultCategories.SYSTEM_ADJUST_INCOME,
                date = todayEpoch,
                note = "Penyesuaian saldo (Rekonsiliasi)"
            )
            transactionDao.insertTransaction(transaction)
        } else {
            // Deficit adjustment -> Expense
            val transaction = TransactionEntity(
                id = UUID.randomUUID().toString(),
                type = TransactionType.EXPENSE.name,
                amount = kotlin.math.abs(diff),
                accountId = accountId,
                categoryId = DefaultCategories.SYSTEM_ADJUST_EXPENSE,
                date = todayEpoch,
                note = "Penyesuaian saldo (Rekonsiliasi)"
            )
            transactionDao.insertTransaction(transaction)
        }
    }

    /**
     * Impor cadangan secara atomik: seluruh entitas valid ditulis dalam SATU transaksi Room.
     * Bila ada kegagalan database, seluruh penulisan dibatalkan dan exception dilempar
     * ke pemanggil. Entitas yang gagal validasi sudah disaring oleh [BackupCodec] dan
     * dilaporkan per entitas pada [ImportReport].
     */
    suspend fun importBackup(data: BackupData): ImportReport = database.withTransaction {
        val startedAt = System.currentTimeMillis()

        // Urutan: induk (akun/kategori/hutang) lebih dulu, lalu transaksi & anggaran.
        val accountReport = importAccounts(data.accounts, data.parseFailures["accounts"])
        val categoryReport = importCategories(data.categories, data.parseFailures["categories"])
        val debtReport = importDebts(data.debts, data.parseFailures["debts"])
        val transactionReport = importTransactions(data.transactions, data.parseFailures["transactions"])
        val budgetReport = importBudgets(data.budgets, data.parseFailures["budgets"])

        ImportReport(
            schemaVersion = data.schemaVersion,
            exportedAt = data.exportedAt,
            accounts = accountReport,
            categories = categoryReport,
            transactions = transactionReport,
            budgets = budgetReport,
            debts = debtReport,
            settingsRestored = false,
            warnings = data.warnings,
            durationMs = System.currentTimeMillis() - startedAt
        )
    }

    private suspend fun importAccounts(items: List<Account>, parseFailures: List<ImportFailure>?): EntityImportReport {
        var inserted = 0
        var updated = 0
        items.forEach { account ->
            if (accountDao.getAccountById(account.id) != null) updated++ else inserted++
            accountDao.insertAccount(account)
        }
        return EntityImportReport(
            total = items.size + (parseFailures?.size ?: 0),
            inserted = inserted,
            updated = updated,
            failed = parseFailures?.size ?: 0,
            failures = parseFailures.orEmpty()
        )
    }

    private suspend fun importCategories(items: List<Category>, parseFailures: List<ImportFailure>?): EntityImportReport {
        var inserted = 0
        var updated = 0
        items.forEach { category ->
            if (categoryDao.getCategoryById(category.id) != null) updated++ else inserted++
            categoryDao.insertCategory(category)
        }
        return EntityImportReport(
            total = items.size + (parseFailures?.size ?: 0),
            inserted = inserted,
            updated = updated,
            failed = parseFailures?.size ?: 0,
            failures = parseFailures.orEmpty()
        )
    }

    private suspend fun importTransactions(items: List<TransactionEntity>, parseFailures: List<ImportFailure>?): EntityImportReport {
        var inserted = 0
        var updated = 0
        items.forEach { transaction ->
            if (transactionDao.getTransactionById(transaction.id) != null) updated++ else inserted++
            // Insert langsung ke DAO: progres hutang TIDAK dihitung ulang karena
            // paidAmount sudah tersimpan di entitas hutang pada cadangan yang sama.
            transactionDao.insertTransaction(transaction)
        }
        return EntityImportReport(
            total = items.size + (parseFailures?.size ?: 0),
            inserted = inserted,
            updated = updated,
            failed = parseFailures?.size ?: 0,
            failures = parseFailures.orEmpty()
        )
    }

    private suspend fun importBudgets(items: List<Budget>, parseFailures: List<ImportFailure>?): EntityImportReport {
        var inserted = 0
        var updated = 0
        items.forEach { budget ->
            val existingForPeriod = budgetDao.getBudgetsListForPeriod(budget.periodKey)
            val idMatch = existingForPeriod.any { it.id == budget.id }
            val slotMatch = existingForPeriod.any {
                if (budget.categoryId == null) it.categoryId == null else it.categoryId == budget.categoryId
            }
            if (idMatch || slotMatch) updated++ else inserted++

            // Anggaran total (categoryId null) tidak dilindungi unique index karena NULL
            // dianggap berbeda oleh SQLite; hapus duplikat periode yang sama lebih dulu.
            if (budget.categoryId == null) {
                existingForPeriod
                    .filter { it.categoryId == null && it.id != budget.id }
                    .forEach { budgetDao.deleteBudgetById(it.id) }
            }
            budgetDao.upsertBudget(budget)
        }
        return EntityImportReport(
            total = items.size + (parseFailures?.size ?: 0),
            inserted = inserted,
            updated = updated,
            failed = parseFailures?.size ?: 0,
            failures = parseFailures.orEmpty()
        )
    }

    private suspend fun importDebts(items: List<DebtEntity>, parseFailures: List<ImportFailure>?): EntityImportReport {
        var inserted = 0
        var updated = 0
        items.forEach { debt ->
            if (debtDao.getDebtById(debt.id) != null) updated++ else inserted++
            debtDao.insertDebt(debt)
        }
        return EntityImportReport(
            total = items.size + (parseFailures?.size ?: 0),
            inserted = inserted,
            updated = updated,
            failed = parseFailures?.size ?: 0,
            failures = parseFailures.orEmpty()
        )
    }

    /**
     * Hapus hanya data contoh/simulasi. Akun pengguna tidak pernah disentuh.
     * Data lama dikenali dari catatan transaksi & judul hutang yang persis sama
     * dengan data seed, sedangkan data baru memakai ID berprefiks [SampleData].
     */
    suspend fun deleteSampleData(): SampleDataDeletionReport = database.withTransaction {
        // Hutang contoh: cocokkan ID seed baru ATAU tanda tangan lengkap data seed lama.
        val sampleDebts = debtDao.getAllDebts().filter { debt ->
            debt.id.startsWith(SampleData.ID_PREFIX) ||
                Triple(debt.title, debt.type, debt.totalAmount) in SampleData.LEGACY_DEBT_SIGNATURES
        }
        val sampleDebtIds = sampleDebts.map { it.id }

        // Transaksi contoh: ID seed baru ATAU tanda tangan (catatan + nominal + kategori).
        val sampleTransactionIds = transactionDao.getAllTransactions().filter { tx ->
            tx.id in SampleData.TRANSACTION_IDS ||
                Triple(tx.note ?: "", tx.amount, tx.categoryId) in SampleData.LEGACY_TRANSACTION_SIGNATURES ||
                (tx.debtId != null && tx.debtId in sampleDebtIds)
        }.map { it.id }

        val deletedTx = if (sampleTransactionIds.isEmpty()) 0 else transactionDao.deleteByIds(sampleTransactionIds)
        val deletedDebts = if (sampleDebtIds.isEmpty()) 0 else debtDao.deleteByIds(sampleDebtIds)
        val deletedBudgets = budgetDao.deleteByPrefix(SampleData.BUDGET_ID_PREFIX)

        SampleDataDeletionReport(
            transactionsDeleted = deletedTx,
            debtsDeleted = deletedDebts,
            budgetsDeleted = deletedBudgets,
            accountsKept = accountDao.getAccountCount()
        )
    }
}
