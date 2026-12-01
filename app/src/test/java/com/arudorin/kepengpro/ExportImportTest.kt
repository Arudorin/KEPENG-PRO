package com.arudorin.kepengpro

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.arudorin.kepengpro.core.database.Account
import com.arudorin.kepengpro.core.database.AppDatabase
import com.arudorin.kepengpro.core.database.Budget
import com.arudorin.kepengpro.core.database.Category
import com.arudorin.kepengpro.core.database.DebtEntity
import com.arudorin.kepengpro.core.database.TransactionEntity
import com.arudorin.kepengpro.core.datastore.AppSettingsSnapshot
import com.arudorin.kepengpro.core.export.BackupCodec
import com.arudorin.kepengpro.core.export.CsvExporter
import com.arudorin.kepengpro.core.export.CsvFormatter
import com.arudorin.kepengpro.core.export.SampleData
import com.arudorin.kepengpro.core.repository.FinanceRepository
import com.arudorin.kepengpro.core.security.PinHasher
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExportImportTest {

    private lateinit var database: AppDatabase
    private lateinit var repository: FinanceRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = FinanceRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `json export includes every entity and hashed pin, and round-trips`() = runBlocking {
        repository.insertAccount(Account(id = "acc-1", name = "Dompet", type = "CASH", initialBalance = 10_000L))
        repository.insertCategory(Category(id = "cat-1", name = "Makan", kind = "EXPENSE"))
        repository.insertTransaction(
            TransactionEntity(
                id = "tx-1", type = "EXPENSE", amount = 25_000L, accountId = "acc-1",
                categoryId = "cat-1", date = 20_000, note = "Makan, \"enak\"\nbaris dua"
            )
        )
        repository.upsertBudget(Budget(id = "budget-1", periodKey = "2026-11", categoryId = null, amount = 1_000_000L))
        repository.insertDebt(DebtEntity(id = "debt-1", title = "Pinjaman", type = "HUTANG", totalAmount = 500_000L))

        val json = BackupCodec.encode(
            accounts = repository.getAllAccountsList(),
            categories = repository.getAllCategoriesList(),
            transactions = repository.getAllTransactionsList(),
            budgets = repository.getAllBudgetsList(),
            debts = repository.getAllDebtsList(),
            settings = AppSettingsSnapshot(25, true, true, "1234", true)
        )

        val root = JSONObject(json)
        assertEquals(3, root.getInt("schemaVersion"))
        assertEquals(1, root.getJSONArray("accounts").length())
        assertEquals(1, root.getJSONArray("categories").length())
        assertEquals(1, root.getJSONArray("transactions").length())
        assertEquals(1, root.getJSONArray("budgets").length())
        assertEquals(1, root.getJSONArray("debts").length())
        val settings = root.getJSONObject("settings")
        assertTrue(settings.getString("appPinHash").startsWith("sha256:"))
        assertNotEquals("1234", settings.getString("appPinHash"))

        val decoded = BackupCodec.decode(json)
        assertEquals(1, decoded.accounts.size)
        assertEquals(1, decoded.transactions.size)
        assertEquals("Makan, \"enak\"\nbaris dua", decoded.transactions.single().note)
        assertEquals(25, decoded.settings?.startDay)
        assertTrue(PinHasher.matches("1234", decoded.settings?.appPinHash))
    }

    @Test
    fun `import is idempotent and reports per-entity counts`() = runBlocking {
        repository.insertAccount(Account(id = "acc-1", name = "Dompet", type = "CASH"))
        repository.insertCategory(Category(id = "cat-1", name = "Makan", kind = "EXPENSE"))
        repository.insertTransaction(
            TransactionEntity(
                id = "tx-1", type = "EXPENSE", amount = 25_000L, accountId = "acc-1",
                categoryId = "cat-1", date = 20_000
            )
        )
        repository.upsertBudget(Budget(id = "budget-1", periodKey = "2026-11", categoryId = null, amount = 100L))
        repository.insertDebt(DebtEntity(id = "debt-1", title = "Pinjaman", type = "HUTANG", totalAmount = 500_000L))

        val json = BackupCodec.encode(
            accounts = repository.getAllAccountsList(),
            categories = repository.getAllCategoriesList(),
            transactions = repository.getAllTransactionsList(),
            budgets = repository.getAllBudgetsList(),
            debts = repository.getAllDebtsList(),
            settings = null
        )

        val first = repository.importBackup(BackupCodec.decode(json))
        assertEquals(0, first.totalInserted)
        assertEquals(1, first.accounts.updated)
        assertEquals(1, first.transactions.updated)
        assertEquals(0, first.totalFailed)

        val second = repository.importBackup(BackupCodec.decode(json))
        assertEquals(0, second.totalInserted)
        assertEquals(1, second.budgets.updated)

        assertEquals(1, repository.getAllTransactionsList().size)
        assertEquals(1, repository.getAllAccountsList().size)
        assertEquals(1, repository.getAllBudgetsList().size)
        assertEquals(1, repository.getAllDebtsList().size)
    }

    @Test
    fun `import rejects unknown or newer schema`() {
        val bad = runCatching { BackupCodec.decode("{\"app\":\"KEPENG PRO\",\"schemaVersion\":99}") }
        assertTrue(bad.isFailure)

        val notBackup = runCatching { BackupCodec.decode("{\"hello\":1}") }
        assertTrue(notBackup.isFailure)

        val empty = runCatching { BackupCodec.decode("{\"app\":\"KEPENG PRO\",\"schemaVersion\":3}") }
        assertTrue(empty.isFailure)
    }

    @Test
    fun `import reports malformed rows but imports valid ones`() = runBlocking {
        val json = """
            {
              "app": "KEPENG PRO",
              "schemaVersion": 3,
              "accounts": [
                {"id": "acc-1", "name": "Dompet", "type": "CASH"},
                {"id": "acc-2", "name": "", "type": "CASH"}
              ],
              "transactions": [
                {"id": "tx-1", "type": "EXPENSE", "amount": 1000, "accountId": "acc-1", "date": 20000},
                {"id": "tx-2", "type": "NOPE", "amount": 1000, "accountId": "acc-1", "date": 20000}
              ]
            }
        """.trimIndent()
        val report = repository.importBackup(BackupCodec.decode(json))
        assertEquals(1, report.accounts.inserted)
        assertEquals(1, report.accounts.failed)
        assertEquals(1, report.transactions.inserted)
        assertEquals(1, report.transactions.failed)
        assertEquals(2, report.totalFailed)
    }

    @Test
    fun `deleteSampleData removes seeds but keeps user accounts and data`() = runBlocking {
        repository.insertAccount(Account(id = "acc-user", name = "Akun Saya", type = "BANK"))
        repository.insertAccount(Account(id = "acc-2", name = "Akun Kedua", type = "CASH"))
        repository.insertTransaction(
            TransactionEntity(
                id = "user-tx", type = "EXPENSE", amount = 5000, accountId = "acc-user", date = 20000
            )
        )
        repository.insertTransaction(
            TransactionEntity(
                id = SampleData.TX_LUNCH_ID, type = "EXPENSE", amount = 45000,
                accountId = "acc-user", categoryId = "CAT_EXP_1", date = 20000, note = SampleData.NOTE_LUNCH
            )
        )
        repository.insertDebt(
            DebtEntity(id = SampleData.DEBT_LAPTOP_ID, title = SampleData.TITLE_LAPTOP, type = "CICILAN", totalAmount = 1L)
        )
        repository.insertDebt(
            DebtEntity(id = "user-debt", title = "Hutang Asli", type = "HUTANG", totalAmount = 1L)
        )
        repository.upsertBudget(
            Budget(id = SampleData.BUDGET_ID_PREFIX + "2026-11", periodKey = "2026-11", categoryId = null, amount = 1L)
        )
        repository.upsertBudget(
            Budget(id = "user-budget", periodKey = "2026-12", categoryId = null, amount = 2L)
        )

        val report = repository.deleteSampleData()

        assertEquals(1, report.transactionsDeleted)
        assertEquals(1, report.debtsDeleted)
        assertEquals(1, report.budgetsDeleted)
        assertEquals(2, report.accountsKept)
        assertEquals(2, repository.getAllAccountsList().size)
        assertEquals(listOf("user-tx"), repository.getAllTransactionsList().map { it.id })
        assertEquals(listOf("user-debt"), repository.getAllDebtsList().map { it.id })
        assertEquals(listOf("user-budget"), repository.getAllBudgetsList().map { it.id })
    }

    @Test
    fun `csv escaping handles quotes commas and newlines`() {
        assertEquals("plain", CsvFormatter.escape("plain"))
        assertEquals("\"a,b\"", CsvFormatter.escape("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", CsvFormatter.escape("say \"hi\""))
        assertEquals("\"line1\nline2\"", CsvFormatter.escape("line1\nline2"))
        assertEquals("a,b,c\r\n", CsvFormatter.row("a", "b", "c"))
    }

    @Test
    fun `import keeps one total budget per period when ids differ`() = runBlocking {
        repository.upsertBudget(
            Budget(id = "local-total", periodKey = "2026-11", categoryId = null, amount = 100L)
        )
        val json = """
            {
              "app": "KEPENG PRO",
              "schemaVersion": 3,
              "budgets": [
                {"id": "imported-total", "periodKey": "2026-11", "categoryId": null, "amount": 250}
              ]
            }
        """.trimIndent()

        val report = repository.importBackup(BackupCodec.decode(json))
        assertEquals(1, report.budgets.updated)
        val budgets = repository.getAllBudgetsList()
        assertEquals(1, budgets.size)
        assertEquals(250L, budgets.single().amount)
    }

    @Test
    fun `csv exporter writes header and all transactions with period and debt columns`() {
        val csv = CsvExporter.build(
            transactions = listOf(
                TransactionEntity(
                    id = "tx-1", type = "EXPENSE", amount = 10_000L, accountId = "acc-1",
                    categoryId = "cat-1", date = 20_000, note = "Kopi, \"enak\"", debtId = "debt-1"
                ),
                TransactionEntity(
                    id = "tx-2", type = "TRANSFER", amount = 5_000L, accountId = "acc-1",
                    toAccountId = "acc-2", date = 20_001
                )
            ),
            accounts = listOf(
                Account(id = "acc-1", name = "Dompet", type = "CASH"),
                Account(id = "acc-2", name = "Bank", type = "BANK")
            ),
            categories = listOf(Category(id = "cat-1", name = "Makan", kind = "EXPENSE")),
            startDay = 1,
            includeBom = false
        )
        val lines = csv.trimEnd().split("\r\n")
        assertEquals(3, lines.size)
        assertEquals(CsvExporter.HEADER.joinToString(","), lines[0])
        assertTrue(lines[1].contains("tx-1"))
        assertTrue(lines[1].contains("2024-10")) // 20000 epoch day = 2024-10-04
        assertTrue(lines[1].contains("debt-1"))
        assertTrue(lines[1].contains("\"Kopi, \"\"enak\"\"\""))
        assertTrue(lines[2].contains("Transfer"))
    }

    @Test
    fun `pin hashing is one-way and legacy raw pin still matches`() {
        val hash = PinHasher.hash("1234")
        assertTrue(hash.startsWith("sha256:"))
        assertEquals(64, hash.removePrefix("sha256:").length)
        assertTrue(PinHasher.isValidHash(hash))
        assertTrue(PinHasher.matches("1234", hash))
        assertFalse(PinHasher.matches("4321", hash))
        assertTrue(PinHasher.matches("1234", "1234"))
        assertFalse(PinHasher.matches("4321", "1234"))
        assertNull(PinHasher.sanitizeImported("not-a-pin"))
    }
}
