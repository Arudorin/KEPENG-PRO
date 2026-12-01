package com.arudorin.kepengpro.core.export

import com.arudorin.kepengpro.core.database.Account
import com.arudorin.kepengpro.core.database.Category
import com.arudorin.kepengpro.core.database.TransactionEntity
import com.arudorin.kepengpro.core.database.TransactionType
import com.arudorin.kepengpro.core.time.DateUtils
import com.arudorin.kepengpro.core.time.PeriodResolver
import java.time.format.DateTimeFormatter

/**
 * Pembentuk isi CSV ekspor transaksi. Dipisah dari ViewModel agar bisa diuji tanpa Android.
 * Semua transaksi (bukan hanya periode aktif) diekspor, dengan header tetap dan escape RFC 4180.
 */
object CsvExporter {
    val HEADER = listOf(
        "ID",
        "Tanggal",
        "Periode",
        "Tipe",
        "JenisTransaksi",
        "Kategori",
        "Akun",
        "AkunTujuan",
        "Nominal",
        "HutangID",
        "Catatan"
    )

    fun build(
        transactions: List<TransactionEntity>,
        accounts: List<Account>,
        categories: List<Category>,
        startDay: Int,
        includeBom: Boolean = true
    ): String {
        val accountsMap = accounts.associateBy { it.id }
        val categoriesMap = categories.associateBy { it.id }

        val sb = StringBuilder()
        if (includeBom) sb.append('\uFEFF')
        sb.append(CsvFormatter.row(*HEADER.toTypedArray()))

        transactions.forEach { tx ->
            val date = DateUtils.fromEpochDay(tx.date)
            val period = PeriodResolver.resolve(date, startDay)
            val type = TransactionType.entries.firstOrNull { it.name == tx.type }
            val categoryName = tx.categoryId?.let { categoriesMap[it]?.name }
                ?: if (tx.type == TransactionType.TRANSFER.name) "Transfer" else "-"
            val accountName = accountsMap[tx.accountId]?.name ?: "-"
            val toAccountName = tx.toAccountId?.let { accountsMap[it]?.name } ?: ""

            sb.append(
                CsvFormatter.row(
                    tx.id,
                    date.format(DateTimeFormatter.ISO_LOCAL_DATE),
                    period.key,
                    tx.type,
                    type?.displayName ?: tx.type,
                    categoryName,
                    accountName,
                    toAccountName,
                    tx.amount.toString(),
                    tx.debtId ?: "",
                    tx.note ?: ""
                )
            )
        }
        return sb.toString()
    }
}
