package com.arudorin.kepengpro.core.export

/**
 * Penanda data simulasi. ID berprefiks memudahkan penghapusan data contoh
 * tanpa menyentuh akun atau data buatan pengguna.
 */
object SampleData {
    const val ID_PREFIX = "sample-"
    const val BUDGET_ID_PREFIX = "sample-budget-"

    const val TX_SALARY_ID = "sample-tx-salary"
    const val TX_LUNCH_ID = "sample-tx-lunch"
    const val TX_COFFEE_ID = "sample-tx-coffee"
    const val TX_FUEL_ID = "sample-tx-fuel"
    const val TX_ELECTRICITY_ID = "sample-tx-electricity"

    val TRANSACTION_IDS = listOf(
        TX_SALARY_ID,
        TX_LUNCH_ID,
        TX_COFFEE_ID,
        TX_FUEL_ID,
        TX_ELECTRICITY_ID
    )

    const val NOTE_SALARY = "Gaji Bulanan"
    const val NOTE_LUNCH = "Makan siang ayam geprek & es teh"
    const val NOTE_COFFEE = "Kopi susu sore"
    const val NOTE_FUEL = "Isi Pertamax motor"
    const val NOTE_ELECTRICITY = "Token listrik PLN"

    val TRANSACTION_NOTES = listOf(
        NOTE_SALARY,
        NOTE_LUNCH,
        NOTE_COFFEE,
        NOTE_FUEL,
        NOTE_ELECTRICITY
    )

    /**
     * Tanda tangan data seed lama (ID-nya acak): catatan + nominal + kategori harus
     * cocok semuanya agar transaksi pengguna dengan catatan mirip tidak ikut terhapus.
     */
    val LEGACY_TRANSACTION_SIGNATURES: Set<Triple<String, Long, String?>> = setOf(
        Triple(NOTE_SALARY, 7_500_000L, "CAT_INC_1"),
        Triple(NOTE_LUNCH, 45_000L, "CAT_EXP_1"),
        Triple(NOTE_COFFEE, 28_000L, "CAT_EXP_1"),
        Triple(NOTE_FUEL, 50_000L, "CAT_EXP_3"),
        Triple(NOTE_ELECTRICITY, 175_000L, "CAT_EXP_4")
    )

    const val DEBT_LAPTOP_ID = "sample-debt-laptop"
    const val DEBT_FRIEND_ID = "sample-debt-friend"
    const val DEBT_VEHICLE_ID = "sample-debt-vehicle"

    val DEBT_IDS = listOf(DEBT_LAPTOP_ID, DEBT_FRIEND_ID, DEBT_VEHICLE_ID)

    const val TITLE_LAPTOP = "Cicilan Laptop Kantor"
    const val TITLE_FRIEND = "Pinjaman ke Rekan Kerja"
    const val TITLE_VEHICLE = "Kredit Kendaraan Bermotor"

    val DEBT_TITLES = listOf(TITLE_LAPTOP, TITLE_FRIEND, TITLE_VEHICLE)

    /** Tanda tangan hutang seed lama: judul + tipe + total nominal. */
    val LEGACY_DEBT_SIGNATURES: Set<Triple<String, String, Long>> = setOf(
        Triple(TITLE_LAPTOP, "CICILAN", 12_000_000L),
        Triple(TITLE_FRIEND, "PIUTANG", 1_500_000L),
        Triple(TITLE_VEHICLE, "HUTANG", 18_000_000L)
    )
}
