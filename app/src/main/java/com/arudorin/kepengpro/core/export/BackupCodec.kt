package com.arudorin.kepengpro.core.export

import com.arudorin.kepengpro.core.database.Account
import com.arudorin.kepengpro.core.database.AccountType
import com.arudorin.kepengpro.core.database.Budget
import com.arudorin.kepengpro.core.database.Category
import com.arudorin.kepengpro.core.database.CategoryKind
import com.arudorin.kepengpro.core.database.DebtEntity
import com.arudorin.kepengpro.core.database.DebtType
import com.arudorin.kepengpro.core.database.TransactionEntity
import com.arudorin.kepengpro.core.database.TransactionType
import com.arudorin.kepengpro.core.datastore.AppSettingsSnapshot
import com.arudorin.kepengpro.core.security.PinHasher
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Serialisasi + validasi skema cadangan JSON KEPENG PRO.
 *
 * Format root:
 * {
 *   "app": "KEPENG PRO",
 *   "schemaVersion": 3,
 *   "exportedAt": 1700000000000,
 *   "accounts": [...], "categories": [...], "transactions": [...],
 *   "budgets": [...], "debts": [...],
 *   "settings": { "startDay": 1, "isBalanceHidden": false,
 *                 "isAppLockEnabled": true, "appPinHash": "sha256:...",
 *                 "isOnboardingDone": true }
 * }
 *
 * Cadangan lama memakai field "version" dan tidak memiliki budgets/settings;
 * keduanya tetap diterima.
 */
object BackupCodec {
    const val APP_NAME = "KEPENG PRO"
    const val SCHEMA_VERSION = 3
    private const val MIN_SCHEMA_VERSION = 1

    class SchemaException(message: String) : Exception(message)

    // ---------- Export ----------

    fun encode(
        accounts: List<Account>,
        categories: List<Category>,
        transactions: List<TransactionEntity>,
        budgets: List<Budget>,
        debts: List<DebtEntity>,
        settings: AppSettingsSnapshot?
    ): String {
        val root = JSONObject()
        root.put("app", APP_NAME)
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        root.put("accounts", JSONArray().apply {
            accounts.forEach { acc ->
                put(JSONObject().apply {
                    put("id", acc.id)
                    put("name", acc.name)
                    put("type", acc.type)
                    put("initialBalance", acc.initialBalance)
                    put("includeInTotal", acc.includeInTotal)
                    putNullable("colorHex", acc.colorHex)
                    putNullable("icon", acc.icon)
                    put("sortOrder", acc.sortOrder)
                    put("isArchived", acc.isArchived)
                    put("createdAt", acc.createdAt)
                })
            }
        })

        root.put("categories", JSONArray().apply {
            categories.forEach { cat ->
                put(JSONObject().apply {
                    put("id", cat.id)
                    put("name", cat.name)
                    put("kind", cat.kind)
                    putNullable("parentId", cat.parentId)
                    putNullable("colorHex", cat.colorHex)
                    putNullable("icon", cat.icon)
                    put("sortOrder", cat.sortOrder)
                    put("isArchived", cat.isArchived)
                    put("isSystem", cat.isSystem)
                })
            }
        })

        root.put("transactions", JSONArray().apply {
            transactions.forEach { tx ->
                put(JSONObject().apply {
                    put("id", tx.id)
                    put("type", tx.type)
                    put("amount", tx.amount)
                    put("accountId", tx.accountId)
                    putNullable("toAccountId", tx.toAccountId)
                    putNullable("categoryId", tx.categoryId)
                    put("date", tx.date)
                    putNullable("note", tx.note)
                    putNullable("debtId", tx.debtId)
                    put("createdAt", tx.createdAt)
                    put("updatedAt", tx.updatedAt)
                })
            }
        })

        root.put("budgets", JSONArray().apply {
            budgets.forEach { budget ->
                put(JSONObject().apply {
                    put("id", budget.id)
                    put("periodKey", budget.periodKey)
                    putNullable("categoryId", budget.categoryId)
                    put("amount", budget.amount)
                })
            }
        })

        root.put("debts", JSONArray().apply {
            debts.forEach { debt ->
                put(JSONObject().apply {
                    put("id", debt.id)
                    put("title", debt.title)
                    put("type", debt.type)
                    putNullable("contactPerson", debt.contactPerson)
                    put("totalAmount", debt.totalAmount)
                    put("paidAmount", debt.paidAmount)
                    putNullable("dueDateEpoch", debt.dueDateEpoch)
                    put("monthlyPayment", debt.monthlyPayment)
                    put("totalTenorMonths", debt.totalTenorMonths)
                    put("paidTenorMonths", debt.paidTenorMonths)
                    putNullable("accountId", debt.accountId)
                    put("isSettled", debt.isSettled)
                    putNullable("note", debt.note)
                    put("createdAt", debt.createdAt)
                })
            }
        })

        if (settings != null) {
            root.put("settings", JSONObject().apply {
                put("startDay", settings.startDay)
                put("isBalanceHidden", settings.isBalanceHidden)
                put("isAppLockEnabled", settings.isAppLockEnabled)
                putNullable("appPinHash", PinHasher.normalizeForExport(settings.appPinHash))
                put("isOnboardingDone", settings.isOnboardingDone)
            })
        }

        return root.toString(2)
    }

    // ---------- Import / validation ----------

    fun decode(json: String): BackupData {
        val root = try {
            JSONObject(json)
        } catch (e: JSONException) {
            throw SchemaException("Berkas bukan JSON objek yang valid: ${e.message}")
        }

        val app = root.optString("app", "")
        if (app.isNotBlank() && app != APP_NAME) {
            throw SchemaException("Berkas ini bukan cadangan $APP_NAME (app=\"$app\").")
        }

        val version = when {
            root.has("schemaVersion") -> root.optInt("schemaVersion", -1)
            root.has("version") -> root.optInt("version", -1)
            else -> -1
        }
        if (version < MIN_SCHEMA_VERSION) {
            throw SchemaException("Versi skema cadangan tidak dikenali. Berkas mungkin rusak atau bukan cadangan KEPENG PRO.")
        }
        if (version > SCHEMA_VERSION) {
            throw SchemaException("Versi skema cadangan ($version) lebih baru dari yang didukung aplikasi ($SCHEMA_VERSION). Perbarui aplikasi terlebih dahulu.")
        }

        val warnings = mutableListOf<String>()
        val failures = mutableMapOf<String, MutableList<ImportFailure>>()

        val accounts = parseList(root, "accounts", failures) { obj, index ->
            parseAccount(obj, index)
        }
        val categories = parseList(root, "categories", failures) { obj, index ->
            parseCategory(obj, index)
        }
        val transactions = parseList(root, "transactions", failures) { obj, index ->
            parseTransaction(obj, index)
        }
        val budgets = parseList(root, "budgets", failures) { obj, index ->
            parseBudget(obj, index)
        }
        val debts = parseList(root, "debts", failures) { obj, index ->
            parseDebt(obj, index)
        }

        val dedupedAccounts = dedupe(accounts, "akun", warnings)
        val dedupedCategories = dedupe(categories, "kategori", warnings)
        val dedupedTransactions = dedupe(transactions, "transaksi", warnings)
        val dedupedBudgets = dedupeBudgets(dedupe(budgets, "anggaran", warnings), warnings)
        val dedupedDebts = dedupe(debts, "hutang/piutang", warnings)

        val settings = root.optJSONObject("settings")?.let { obj ->
            parseSettings(obj, warnings)
        }

        if (dedupedAccounts.isEmpty() && dedupedCategories.isEmpty() &&
            dedupedTransactions.isEmpty() && dedupedBudgets.isEmpty() &&
            dedupedDebts.isEmpty() && settings == null
        ) {
            throw SchemaException("Cadangan tidak berisi data yang dapat diimpor.")
        }

        // Peringatan referensi yang menggantung (data tetap diimpor apa adanya).
        val accountIds = dedupedAccounts.map { it.id }.toSet()
        val categoryIds = dedupedCategories.map { it.id }.toSet()
        dedupedTransactions.forEach { tx ->
            if (tx.accountId !in accountIds) warnings.add("Transaksi ${tx.id}: akun ${tx.accountId} tidak ada di cadangan.")
            tx.toAccountId?.let { if (it !in accountIds) warnings.add("Transaksi ${tx.id}: akun tujuan $it tidak ada di cadangan.") }
            tx.categoryId?.let { if (it !in categoryIds) warnings.add("Transaksi ${tx.id}: kategori $it tidak ada di cadangan.") }
        }
        dedupedBudgets.forEach { budget ->
            budget.categoryId?.let { if (it !in categoryIds) warnings.add("Anggaran ${budget.id}: kategori $it tidak ada di cadangan.") }
        }
        val debtIds = dedupedDebts.map { it.id }.toSet()
        dedupedTransactions.forEach { tx ->
            tx.debtId?.let {
                if (it !in debtIds) warnings.add("Transaksi ${tx.id}: hutang $it tidak ada di cadangan.")
            }
        }
        dedupedDebts.forEach { debt ->
            debt.accountId?.let { if (it !in accountIds) warnings.add("Hutang ${debt.id}: akun $it tidak ada di cadangan.") }
        }

        return BackupData(
            schemaVersion = version,
            exportedAt = if (root.has("exportedAt") && !root.isNull("exportedAt")) root.optLong("exportedAt") else null,
            accounts = dedupedAccounts,
            categories = dedupedCategories,
            transactions = dedupedTransactions,
            budgets = dedupedBudgets,
            debts = dedupedDebts,
            settings = settings,
            parseFailures = failures.mapValues { it.value.toList() },
            warnings = warnings
        )
    }

    private fun <T> parseList(
        root: JSONObject,
        key: String,
        failures: MutableMap<String, MutableList<ImportFailure>>,
        parser: (JSONObject, Int) -> T
    ): List<T> {
        if (!root.has(key) || root.isNull(key)) return emptyList()
        val array = root.optJSONArray(key)
            ?: throw SchemaException("Field \"$key\" harus berupa array.")
        val result = mutableListOf<T>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i)
            if (obj == null) {
                failures.getOrPut(key) { mutableListOf() }
                    .add(ImportFailure(i, null, "Bukan objek JSON"))
                continue
            }
            try {
                result.add(parser(obj, i))
            } catch (e: Exception) {
                failures.getOrPut(key) { mutableListOf() }
                    .add(ImportFailure(i, obj.optString("id").ifBlank { null }, e.message ?: e.javaClass.simpleName))
            }
        }
        return result
    }

    private fun <T> dedupe(items: List<T>, label: String, warnings: MutableList<String>): List<T> {
        val seen = LinkedHashMap<String, T>()
        items.forEach { item ->
            val id = when (item) {
                is Account -> item.id
                is Category -> item.id
                is TransactionEntity -> item.id
                is Budget -> item.id
                is DebtEntity -> item.id
                else -> error("unsupported")
            }
            if (seen.containsKey(id)) warnings.add("ID $label duplikat di berkas: $id (data terakhir dipakai).")
            seen[id] = item
        }
        return seen.values.toList()
    }

    /** Anggaran unik per (periodKey, categoryId); duplikat di berkas dibuang agar tidak saling menimpa. */
    private fun dedupeBudgets(items: List<Budget>, warnings: MutableList<String>): List<Budget> {
        val seen = LinkedHashMap<Pair<String, String?>, Budget>()
        items.forEach { budget ->
            val key = budget.periodKey to budget.categoryId
            val existing = seen[key]
            if (existing != null) {
                warnings.add(
                    "Anggaran duplikat untuk periode ${budget.periodKey} / kategori ${budget.categoryId ?: "total"}: " +
                        "ID ${existing.id} dan ${budget.id}; data terakhir dipakai."
                )
            }
            seen[key] = budget
        }
        return seen.values.toList()
    }

    private fun parseAccount(obj: JSONObject, index: Int): Account {
        val id = requireId(obj, "akun", index)
        val name = obj.optString("name", "").trim()
        if (name.isEmpty()) throw IllegalArgumentException("name wajib diisi")
        val type = obj.optString("type", AccountType.CASH.name)
        if (AccountType.entries.none { it.name == type }) throw IllegalArgumentException("type akun tidak dikenal: $type")
        return Account(
            id = id,
            name = name,
            type = type,
            initialBalance = obj.optLong("initialBalance", 0L),
            includeInTotal = obj.optBoolean("includeInTotal", true),
            colorHex = obj.optNullableString("colorHex"),
            icon = obj.optNullableString("icon"),
            sortOrder = obj.optInt("sortOrder", 0),
            isArchived = obj.optBoolean("isArchived", false),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
        )
    }

    private fun parseCategory(obj: JSONObject, index: Int): Category {
        val id = requireId(obj, "kategori", index)
        val name = obj.optString("name", "").trim()
        if (name.isEmpty()) throw IllegalArgumentException("name wajib diisi")
        val kind = obj.optString("kind", CategoryKind.EXPENSE.name)
        if (CategoryKind.entries.none { it.name == kind }) throw IllegalArgumentException("kind kategori tidak dikenal: $kind")
        return Category(
            id = id,
            name = name,
            kind = kind,
            parentId = obj.optNullableString("parentId"),
            colorHex = obj.optNullableString("colorHex"),
            icon = obj.optNullableString("icon"),
            sortOrder = obj.optInt("sortOrder", 0),
            isArchived = obj.optBoolean("isArchived", false),
            isSystem = obj.optBoolean("isSystem", false)
        )
    }

    private fun parseTransaction(obj: JSONObject, index: Int): TransactionEntity {
        val id = requireId(obj, "transaksi", index)
        val type = obj.optString("type", "")
        if (TransactionType.entries.none { it.name == type }) throw IllegalArgumentException("type transaksi tidak dikenal: $type")
        val amount = obj.optLong("amount", -1L)
        if (amount <= 0L) throw IllegalArgumentException("amount harus > 0")
        val accountId = obj.optString("accountId", "").trim()
        if (accountId.isEmpty()) throw IllegalArgumentException("accountId wajib diisi")
        if (!obj.has("date") || obj.isNull("date")) throw IllegalArgumentException("date wajib diisi")
                return TransactionEntity(
                    id = id,
                    type = type,
                    amount = amount,
                    accountId = accountId,
                    toAccountId = obj.optNullableString("toAccountId"),
                    categoryId = obj.optNullableString("categoryId"),
                    date = obj.optInt("date"),
                    note = obj.optNullableString("note"),
                    debtId = obj.optNullableString("debtId"),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", obj.optLong("createdAt", System.currentTimeMillis()))
                )
    }

    private fun parseBudget(obj: JSONObject, index: Int): Budget {
        val id = requireId(obj, "anggaran", index)
        val periodKey = obj.optString("periodKey", "").trim()
        if (!Regex("^\\d{4}-\\d{2}$").matches(periodKey)) throw IllegalArgumentException("periodKey harus berformat YYYY-MM")
        val amount = obj.optLong("amount", -1L)
        if (amount < 0L) throw IllegalArgumentException("amount tidak boleh negatif")
        return Budget(
            id = id,
            periodKey = periodKey,
            categoryId = obj.optNullableString("categoryId"),
            amount = amount
        )
    }

    private fun parseDebt(obj: JSONObject, index: Int): DebtEntity {
        val id = requireId(obj, "hutang", index)
        val title = obj.optString("title", "").trim()
        if (title.isEmpty()) throw IllegalArgumentException("title wajib diisi")
        val type = obj.optString("type", "")
        if (DebtType.entries.none { it.name == type }) throw IllegalArgumentException("type hutang tidak dikenal: $type")
        val totalAmount = obj.optLong("totalAmount", -1L)
        if (totalAmount < 0L) throw IllegalArgumentException("totalAmount tidak boleh negatif")
        val totalTenor = obj.optInt("totalTenorMonths", 1).coerceAtLeast(1)
        return DebtEntity(
            id = id,
            title = title,
            type = type,
            contactPerson = obj.optNullableString("contactPerson"),
            totalAmount = totalAmount,
            paidAmount = obj.optLong("paidAmount", 0L).coerceAtLeast(0L),
            dueDateEpoch = if (obj.has("dueDateEpoch") && !obj.isNull("dueDateEpoch")) obj.optInt("dueDateEpoch") else null,
            monthlyPayment = obj.optLong("monthlyPayment", 0L).coerceAtLeast(0L),
            totalTenorMonths = totalTenor,
            paidTenorMonths = obj.optInt("paidTenorMonths", 0).coerceIn(0, totalTenor),
            accountId = obj.optNullableString("accountId"),
            isSettled = obj.optBoolean("isSettled", false),
            note = obj.optNullableString("note"),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
        )
    }

    private fun parseSettings(obj: JSONObject, warnings: MutableList<String>): AppSettingsSnapshot {
        val rawPin = obj.optNullableString("appPinHash") ?: obj.optNullableString("appPin")
        val sanitizedPin = PinHasher.sanitizeImported(rawPin)
        if (rawPin != null && sanitizedPin == null) {
            warnings.add("PIN pada cadangan tidak valid dan diabaikan; kunci aplikasi dimatikan.")
        }
        return AppSettingsSnapshot(
            startDay = obj.optInt("startDay", 1).coerceIn(1, 28),
            isBalanceHidden = obj.optBoolean("isBalanceHidden", false),
            isAppLockEnabled = sanitizedPin != null && obj.optBoolean("isAppLockEnabled", true),
            appPinHash = sanitizedPin,
            isOnboardingDone = obj.optBoolean("isOnboardingDone", true)
        )
    }

    private fun requireId(obj: JSONObject, label: String, index: Int): String {
        val id = obj.optString("id", "").trim()
        if (id.isEmpty()) throw IllegalArgumentException("id wajib diisi ($label #$index)")
        return id
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val value = optString(key, "")
        return value.ifBlank { null }
    }

    private fun JSONObject.putNullable(key: String, value: Any?) {
        put(key, value ?: JSONObject.NULL)
    }
}
