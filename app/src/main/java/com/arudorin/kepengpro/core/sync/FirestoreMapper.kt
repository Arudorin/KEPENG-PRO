package com.arudorin.kepengpro.core.sync

import com.arudorin.kepengpro.core.database.Account
import com.arudorin.kepengpro.core.database.Budget
import com.arudorin.kepengpro.core.database.Category
import com.arudorin.kepengpro.core.database.DebtEntity
import com.arudorin.kepengpro.core.database.TransactionEntity

/**
 * Firestore document shape for each entity.
 *
 * Documents are stored under `users/{uid}/{collection}/{id}` so a record's
 * Firestore id is the same UUID Room uses — no second identity to reconcile.
 *
 * `null` is written explicitly rather than dropped: Firestore's `toObject`
 * cannot tell a missing field from a null one, and these entities use nullable
 * columns heavily (toAccountId, categoryId, colorHex, …).
 */
object FirestoreMapper {

    const val ACCOUNTS = "accounts"
    const val CATEGORIES = "categories"
    const val TRANSACTIONS = "transactions"
    const val BUDGETS = "budgets"
    const val DEBTS = "debts"

    fun accountToMap(a: Account): Map<String, Any?> = mapOf(
        "id" to a.id,
        "name" to a.name,
        "type" to a.type,
        "initialBalance" to a.initialBalance,
        "includeInTotal" to a.includeInTotal,
        "colorHex" to a.colorHex,
        "icon" to a.icon,
        "sortOrder" to a.sortOrder,
        "isArchived" to a.isArchived,
        "createdAt" to a.createdAt,
        "updatedAt" to a.updatedAt,
        "deletedAt" to a.deletedAt,
        "syncVersion" to a.syncVersion,
        "firestoreDocId" to a.firestoreDocId
    )

    fun mapToAccount(m: Map<String, Any?>): Account? {
        val id = m.str("id") ?: return null
        return Account(
            id = id,
            name = m.str("name") ?: "Akun",
            type = m.str("type") ?: "CASH",
            initialBalance = m.long("initialBalance"),
            includeInTotal = m.bool("includeInTotal", true),
            colorHex = m.str("colorHex"),
            icon = m.str("icon"),
            sortOrder = m.long("sortOrder").toInt(),
            isArchived = m.bool("isArchived", false),
            createdAt = m.long("createdAt"),
            updatedAt = m.long("updatedAt"),
            deletedAt = m.nullableLong("deletedAt"),
            syncVersion = m.long("syncVersion").toInt(),
            firestoreDocId = m.str("firestoreDocId")
        )
    }

    fun categoryToMap(c: Category): Map<String, Any?> = mapOf(
        "id" to c.id,
        "name" to c.name,
        "kind" to c.kind,
        "parentId" to c.parentId,
        "colorHex" to c.colorHex,
        "icon" to c.icon,
        "sortOrder" to c.sortOrder,
        "isArchived" to c.isArchived,
        "isSystem" to c.isSystem,
        "createdAt" to c.createdAt,
        "updatedAt" to c.updatedAt,
        "deletedAt" to c.deletedAt,
        "syncVersion" to c.syncVersion,
        "firestoreDocId" to c.firestoreDocId
    )

    fun mapToCategory(m: Map<String, Any?>): Category? {
        val id = m.str("id") ?: return null
        return Category(
            id = id,
            name = m.str("name") ?: "Kategori",
            kind = m.str("kind") ?: "EXPENSE",
            parentId = m.str("parentId"),
            colorHex = m.str("colorHex"),
            icon = m.str("icon"),
            sortOrder = m.long("sortOrder").toInt(),
            isArchived = m.bool("isArchived", false),
            isSystem = m.bool("isSystem", false),
            createdAt = m.long("createdAt"),
            updatedAt = m.long("updatedAt"),
            deletedAt = m.nullableLong("deletedAt"),
            syncVersion = m.long("syncVersion").toInt(),
            firestoreDocId = m.str("firestoreDocId")
        )
    }

    fun transactionToMap(t: TransactionEntity): Map<String, Any?> = mapOf(
        "id" to t.id,
        "type" to t.type,
        "amount" to t.amount,
        "accountId" to t.accountId,
        "toAccountId" to t.toAccountId,
        "categoryId" to t.categoryId,
        "date" to t.date,
        "note" to t.note,
        "debtId" to t.debtId,
        "createdAt" to t.createdAt,
        "updatedAt" to t.updatedAt,
        "deletedAt" to t.deletedAt,
        "syncVersion" to t.syncVersion,
        "firestoreDocId" to t.firestoreDocId
    )

    fun mapToTransaction(m: Map<String, Any?>): TransactionEntity? {
        val id = m.str("id") ?: return null
        return TransactionEntity(
            id = id,
            type = m.str("type") ?: "EXPENSE",
            amount = m.long("amount"),
            accountId = m.str("accountId") ?: return null,
            toAccountId = m.str("toAccountId"),
            categoryId = m.str("categoryId"),
            date = m.long("date").toInt(),
            note = m.str("note"),
            debtId = m.str("debtId"),
            createdAt = m.long("createdAt"),
            updatedAt = m.long("updatedAt"),
            deletedAt = m.nullableLong("deletedAt"),
            syncVersion = m.long("syncVersion").toInt(),
            firestoreDocId = m.str("firestoreDocId")
        )
    }

    fun budgetToMap(b: Budget): Map<String, Any?> = mapOf(
        "id" to b.id,
        "periodKey" to b.periodKey,
        "categoryId" to b.categoryId,
        "amount" to b.amount,
        "createdAt" to b.createdAt,
        "updatedAt" to b.updatedAt,
        "deletedAt" to b.deletedAt,
        "syncVersion" to b.syncVersion,
        "firestoreDocId" to b.firestoreDocId
    )

    fun mapToBudget(m: Map<String, Any?>): Budget? {
        val id = m.str("id") ?: return null
        return Budget(
            id = id,
            periodKey = m.str("periodKey") ?: return null,
            categoryId = m.str("categoryId"),
            amount = m.long("amount"),
            createdAt = m.long("createdAt"),
            updatedAt = m.long("updatedAt"),
            deletedAt = m.nullableLong("deletedAt"),
            syncVersion = m.long("syncVersion").toInt(),
            firestoreDocId = m.str("firestoreDocId")
        )
    }

    fun debtToMap(d: DebtEntity): Map<String, Any?> = mapOf(
        "id" to d.id,
        "title" to d.title,
        "type" to d.type,
        "contactPerson" to d.contactPerson,
        "totalAmount" to d.totalAmount,
        "paidAmount" to d.paidAmount,
        "dueDateEpoch" to d.dueDateEpoch,
        "monthlyPayment" to d.monthlyPayment,
        "totalTenorMonths" to d.totalTenorMonths,
        "paidTenorMonths" to d.paidTenorMonths,
        "accountId" to d.accountId,
        "isSettled" to d.isSettled,
        "note" to d.note,
        "createdAt" to d.createdAt,
        "updatedAt" to d.updatedAt,
        "deletedAt" to d.deletedAt,
        "syncVersion" to d.syncVersion,
        "firestoreDocId" to d.firestoreDocId
    )

    fun mapToDebt(m: Map<String, Any?>): DebtEntity? {
        val id = m.str("id") ?: return null
        return DebtEntity(
            id = id,
            title = m.str("title") ?: "Kewajiban",
            type = m.str("type") ?: "HUTANG",
            contactPerson = m.str("contactPerson"),
            totalAmount = m.long("totalAmount"),
            paidAmount = m.long("paidAmount"),
            dueDateEpoch = m.nullableLong("dueDateEpoch")?.toInt(),
            monthlyPayment = m.long("monthlyPayment"),
            totalTenorMonths = m.long("totalTenorMonths").toInt().coerceAtLeast(1),
            paidTenorMonths = m.long("paidTenorMonths").toInt(),
            accountId = m.str("accountId"),
            isSettled = m.bool("isSettled", false),
            note = m.str("note"),
            createdAt = m.long("createdAt"),
            updatedAt = m.long("updatedAt"),
            deletedAt = m.nullableLong("deletedAt"),
            syncVersion = m.long("syncVersion").toInt(),
            firestoreDocId = m.str("firestoreDocId")
        )
    }

    // Firestore hands numbers back as Long or Double depending on how they were
    // written, so every numeric read goes through these coercions.
    private fun Map<String, Any?>.str(key: String): String? = this[key] as? String
    private fun Map<String, Any?>.long(key: String): Long = when (val v = this[key]) {
        is Long -> v
        is Int -> v.toLong()
        is Double -> v.toLong()
        is Number -> v.toLong()
        is String -> v.toLongOrNull() ?: 0L
        else -> 0L
    }
    private fun Map<String, Any?>.nullableLong(key: String): Long? = when (val v = this[key]) {
        null -> null
        is Long -> v
        is Int -> v.toLong()
        is Double -> v.toLong()
        is Number -> v.toLong()
        is String -> v.toLongOrNull()
        else -> null
    }
    private fun Map<String, Any?>.bool(key: String, default: Boolean): Boolean =
        this[key] as? Boolean ?: default
}
