package com.arudorin.kepengpro.core.sync

import androidx.room.withTransaction
import com.arudorin.kepengpro.core.database.AppDatabase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Reads and writes one user's whole dataset to Firestore.
 *
 * Layout: `users/{uid}/{collection}/{id}`, where `{id}` is the same UUID Room
 * uses. Nothing here decides *what* to do on a conflict — that is
 * [SnapshotMerger]'s job and the user's choice on first sign-in.
 */
class FirestoreRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private fun userRoot(uid: String) = firestore.collection("users").document(uid)

    fun currentUid(): String? = auth.currentUser?.uid

    /** Reads every collection for [uid]. Missing collections read as empty. */
    suspend fun pull(uid: String): SyncSnapshot = withContext(Dispatchers.IO) {
        val root = userRoot(uid)

        val accounts = root.collection(FirestoreMapper.ACCOUNTS).get().await()
            .documents.mapNotNull { it.data?.let(FirestoreMapper::mapToAccount) }
        val categories = root.collection(FirestoreMapper.CATEGORIES).get().await()
            .documents.mapNotNull { it.data?.let(FirestoreMapper::mapToCategory) }
        val transactions = root.collection(FirestoreMapper.TRANSACTIONS).get().await()
            .documents.mapNotNull { it.data?.let(FirestoreMapper::mapToTransaction) }
        val budgets = root.collection(FirestoreMapper.BUDGETS).get().await()
            .documents.mapNotNull { it.data?.let(FirestoreMapper::mapToBudget) }
        val debts = root.collection(FirestoreMapper.DEBTS).get().await()
            .documents.mapNotNull { it.data?.let(FirestoreMapper::mapToDebt) }

        SyncSnapshot(accounts, categories, transactions, budgets, debts)
    }

    /**
     * Writes [snapshot] up and removes any documents in Firestore that are no
     * longer in [snapshot] (for example, deleted transactions or sample data).
     * Batched in chunks because Firestore caps a batch at 500 operations.
     */
    suspend fun push(uid: String, snapshot: SyncSnapshot) = withContext(Dispatchers.IO) {
        val root = userRoot(uid)

        suspend fun syncCollection(collection: String, docs: List<Pair<String, Map<String, Any?>>>) {
            val colRef = root.collection(collection)
            val newIds = docs.map { it.first }.toHashSet()
            val existingIds = colRef.get().await().documents.map { it.id }
            val toDelete = existingIds.filter { it !in newIds }

            val operations = ArrayList<(com.google.firebase.firestore.WriteBatch) -> Unit>(docs.size + toDelete.size)
            docs.forEach { (id, map) ->
                operations.add { batch ->
                    batch.set(colRef.document(id), map)
                }
            }
            toDelete.forEach { id ->
                operations.add { batch ->
                    batch.delete(colRef.document(id))
                }
            }

            operations.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { op -> op(batch) }
                batch.commit().await()
            }
        }

        syncCollection(FirestoreMapper.ACCOUNTS, snapshot.accounts.map { it.id to FirestoreMapper.accountToMap(it) })
        syncCollection(FirestoreMapper.CATEGORIES, snapshot.categories.map { it.id to FirestoreMapper.categoryToMap(it) })
        syncCollection(FirestoreMapper.TRANSACTIONS, snapshot.transactions.map { it.id to FirestoreMapper.transactionToMap(it) })
        syncCollection(FirestoreMapper.BUDGETS, snapshot.budgets.map { it.id to FirestoreMapper.budgetToMap(it) })
        syncCollection(FirestoreMapper.DEBTS, snapshot.debts.map { it.id to FirestoreMapper.debtToMap(it) })
    }
}

/** Room side of sync: snapshot the whole database, and replace it wholesale. */
class LocalSnapshotStore(private val db: AppDatabase) {

    suspend fun snapshot(): SyncSnapshot = withContext(Dispatchers.IO) {
        SyncSnapshot(
            accounts = db.accountDao().getAllAccounts(),
            categories = db.categoryDao().getAllCategories(),
            transactions = db.transactionDao().getAllTransactions(),
            budgets = db.budgetDao().getAllBudgets(),
            debts = db.debtDao().getAllDebts()
        )
    }

    /**
     * Overwrites local data with [snapshot].
     *
     * Only used for the explicit "pakai cloud" / "pakai lokal" choices, where
     * the user has said one side should win outright. "Gabung" goes through
     * [applyMerged] instead so nothing is dropped.
     */
    suspend fun replaceWith(snapshot: SyncSnapshot) = withContext(Dispatchers.IO) {
        db.withTransaction {
            db.transactionDao().deleteAll()
            db.budgetDao().deleteAll()
            db.debtDao().deleteAll()
            db.accountDao().deleteAll()
            db.categoryDao().deleteAll()

            snapshot.categories.forEach { db.categoryDao().insertCategory(it) }
            snapshot.accounts.forEach { db.accountDao().insertAccount(it) }
            snapshot.transactions.forEach { db.transactionDao().insertTransaction(it) }
            snapshot.budgets.forEach { db.budgetDao().insertAll(listOf(it)) }
            snapshot.debts.forEach { db.debtDao().insertDebt(it) }
        }
    }

    /** Writes the merged set without clearing first: REPLACE upserts by id. */
    suspend fun applyMerged(snapshot: SyncSnapshot) = withContext(Dispatchers.IO) {
        db.withTransaction {
            if (snapshot.categories.isNotEmpty()) db.categoryDao().insertAll(snapshot.categories)
            snapshot.accounts.forEach { db.accountDao().insertAccount(it) }
            snapshot.transactions.forEach { db.transactionDao().insertTransaction(it) }
            if (snapshot.budgets.isNotEmpty()) db.budgetDao().insertAll(snapshot.budgets)
            snapshot.debts.forEach { db.debtDao().insertDebt(it) }
        }
    }
}
