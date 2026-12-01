package com.arudorin.kepengpro.core.sync

import com.arudorin.kepengpro.core.database.Account
import com.arudorin.kepengpro.core.database.Budget
import com.arudorin.kepengpro.core.database.Category
import com.arudorin.kepengpro.core.database.DebtEntity
import com.arudorin.kepengpro.core.database.TransactionEntity

/**
 * A complete snapshot of one user's data. Sync always moves whole sets:
 * pull brings down a [SyncSnapshot], push sends one up.
 */
data class SyncSnapshot(
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val debts: List<DebtEntity> = emptyList()
) {
    val isEmpty: Boolean
        get() = accounts.isEmpty() && categories.isEmpty() && transactions.isEmpty() &&
            budgets.isEmpty() && debts.isEmpty()

    val recordCount: Int
        get() = accounts.size + categories.size + transactions.size + budgets.size + debts.size
}

/**
 * How two snapshots are combined when the same record exists on both sides.
 *
 * Every entity carries a stable UUID and an `updatedAt` stamp, so merging is
 * deterministic: the newer edit wins. Records present on only one side are
 * kept, which is what makes "gabung" non-destructive.
 */
object SnapshotMerger {

    /** Union of both sides, newest `updatedAt` per id. */
    fun merge(local: SyncSnapshot, remote: SyncSnapshot): SyncSnapshot = SyncSnapshot(
        accounts = mergeByNewest(local.accounts, remote.accounts) { it.id to it.updatedAt },
        categories = mergeByNewest(local.categories, remote.categories) { it.id to it.updatedAt },
        transactions = mergeByNewest(local.transactions, remote.transactions) { it.id to it.updatedAt },
        budgets = mergeByNewest(local.budgets, remote.budgets) { it.id to it.updatedAt },
        debts = mergeByNewest(local.debts, remote.debts) { it.id to it.updatedAt }
    )

    private fun <T> mergeByNewest(
        local: List<T>,
        remote: List<T>,
        key: (T) -> Pair<String, Long>
    ): List<T> {
        val byId = LinkedHashMap<String, T>()
        local.forEach { byId[key(it).first] = it }
        remote.forEach { item ->
            val (id, updatedAt) = key(item)
            val existing = byId[id]
            // Newer wins; on a tie the remote copy is kept so a re-pull is stable.
            if (existing == null || updatedAt >= key(existing).second) {
                byId[id] = item
            }
        }
        return byId.values.toList()
    }
}

/**
 * Which side has data, so the UI can decide whether to ask the user anything.
 */
enum class SyncPresence { BOTH_EMPTY, LOCAL_ONLY, CLOUD_ONLY, BOTH }
