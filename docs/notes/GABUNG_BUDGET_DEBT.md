# Laporan: Penggabungan Fitur Anggaran (Budget) & Kewajiban (Debt)

**Task ID:** `task_a293d1524b78`
**Branch:** `Arudorin/merge-budget-debt`
**Tanggal:** 2026-11-29
**Status:** Selesai — build `assembleDebug` sukses, 15 unit/UI test lulus

---

## 1. Ringkasan

Tab indeks 2 yang sebelumnya berisi **hanya** `DebtInstallmentScreen` (hutang/piutang/cicilan)
digabung dengan fitur **Anggaran** (`BudgetScreen`) menjadi satu tab bernama
**"Anggaran & Kewajiban"** dengan icon `Icons.Default.CreditCard`.

Satu layar, satu FAB, dua mode internal yang dipilih lewat segmented control:

| Mode | Isi |
|---|---|
| **Anggaran** | Anggaran total periode + anggaran per kategori (perilaku lama dipertahankan) |
| **Hutang/Piutang/Cicilan** | Daftar kewajiban, filter jenis, aksi bayar/cicil, hapus |

Ringkasan **TOTAL KEWAJIBAN** (hutang + piutang + cicilan) selalu tampil di header
di kedua mode, sehingga pengguna punya konteks kewajiban tanpa berpindah mode.

Data kewajiban **tetap persist di Room** (`DebtEntity`, tabel `debts`); tidak ada
perubahan skema database maupun migrasi.

---

## 2. Perubahan File

| File | Aksi | Keterangan |
|---|---|---|
| `app/src/main/java/com/example/feature/budget/BudgetViewModel.kt` | **BARU** | ViewModel dengan akses debt repository: `allDebts`, `insertDebt`, `updateDebt`, `deleteDebt`, `recordDebtPayment` |
| `app/src/main/java/com/example/feature/budget/BudgetScreen.kt` | **DIUBAH** | Layar gabungan: header + ringkasan kewajiban + segmented control + dua section |
| `app/src/main/java/com/example/feature/debt/DebtObligationsSection.kt` | **BARU** | Isi UI kewajiban yang diekstrak dari layar lama: `DebtFilter`, `DebtTotals`, `DebtFilterChips`, `AddDebtWizard`, `DebtItemCard`, `PaymentDialog` |
| `app/src/main/java/com/example/feature/debt/DebtInstallmentScreen.kt` | **DIHAPUS** | Layar mandiri tidak dipakai lagi |
| `app/src/main/java/com/example/navigation/AppNavigation.kt` | **DIUBAH** | Label tab, wiring `BudgetScreen`, hapus `DebtInstallmentScreen` |
| `app/src/main/java/com/example/MainViewModel.kt` | **DIUBAH** | Fungsi mutasi debt (`addDebt`/`updateDebt`/`deleteDebt`/`recordDebtPayment`) dihapus — dipindah ke `BudgetViewModel`. `allDebts` dipertahankan untuk export JSON |
| `app/src/test/java/com/example/BudgetDebtMergeTest.kt` | **BARU** | Unit test logika total & filter kewajiban |
| `app/src/test/java/com/example/BudgetScreenMergeTest.kt` | **BARU** | Robolectric/Compose test layar gabungan |

---

## 3. Detail Implementasi

### 3.1 Tab navigasi (`AppNavigation.kt`)

```kotlin
enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("Beranda", Icons.Default.Home),
    TRANSACTIONS("Transaksi", Icons.Default.Receipt),
    BUDGET("Anggaran & Kewajiban", Icons.Default.CreditCard),  // index 2
    REPORTS("Laporan", Icons.Default.Assessment)
}
```

- `DebtInstallmentScreen` **dihapus** dari import dan dari `when (page)`.
  Tidak ada `showDebtScreen` di basis kode ini; yang ada adalah cabang tab `2`
  yang langsung merender `DebtInstallmentScreen` — cabang itu kini merender `BudgetScreen`.
- Label bottom-nav cukup panjang, jadi untuk item BUDGET dipakai `fontSize = 10.sp`,
  `lineHeight = 11.sp`, `maxLines = 2`, `textAlign = Center`; tab lain tetap 12.sp.
- Kartu "Hutang & cicilan" di Beranda (`onNavigateDebts`) sekarang juga mengeset
  `budgetSection = BudgetSection.DEBT` sebelum pindah ke halaman 2, jadi pengguna
  langsung mendarat di mode kewajiban, bukan mode anggaran.

### 3.2 `BudgetViewModel`

```kotlin
class BudgetViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = FinanceRepository(AppDatabase.getInstance(application))

    val allDebts: StateFlow<List<DebtEntity>> =
        repository.allDebts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun insertDebt(debt: DebtEntity)
    fun updateDebt(debt: DebtEntity)
    fun deleteDebt(id: String)
    fun recordDebtPayment(debt: DebtEntity, paymentAmount: Long, accountId: String, note: String?)
}
```

Semua operasi memakai `FinanceRepository` yang sudah ada, sehingga
`recordDebtPayment` tetap otomatis membuat transaksi (pengeluaran untuk
hutang/cicilan, pemasukan untuk piutang) dan memotong/menambah saldo akun.

> **Catatan deviasi kecil dari brief:** brief meminta `BudgetViewModel` memiliki
> akses `allDebts, insertDebt, updateDebt, deleteDebt, recordDebtPayment` — keempatnya
> ada. `MainViewModel` tetap menyimpan `allDebts` (hanya baca) karena dipakai export
> JSON dan kartu ringkasan di Beranda; fungsi mutasinya sudah dipindah agar tidak
> ada dua jalur tulis yang berbeda.

### 3.3 `BudgetScreen` (layar gabungan)

Struktur:

```
Scaffold (satu FAB, target tergantung section)
└── Column
    ├── Header: "Anggaran & Kewajiban" + "Periode: ..." + tombol "Salin Lalu" (hanya mode Anggaran)
    ├── ObligationSummaryCard  ← TOTAL KEWAJIBAN + rincian Hutang / Cicilan / Piutang
    ├── BudgetSectionSelector  ← segmented control: [Anggaran] [Hutang/Piutang/Cicilan]
    └── when (section)
        ├── BUDGET -> BudgetSectionContent  (anggaran total + list per kategori)
        └── DEBT   -> DebtSectionContent    (filter chip + list DebtItemCard)
```

State `selectedSection` di-**hoist** ke `MainApp` (parameter `selectedSection` /
`onSectionSelected`) supaya tautan dari Beranda bisa membuka mode kewajiban secara
programatik. FAB memakai test tag berbeda per mode:

| Mode | test tag FAB | Aksi |
|---|---|---|
| Anggaran | `fab_add_budget` | Buka dialog anggaran kategori (atau total) |
| Kewajiban | `fab_add_debt` | Buka `AddDebtWizard` 3 langkah |

Segmented control memakai test tag `segment_budget` dan `segment_debt`.

### 3.4 Ringkasan total kewajiban

Perhitungan terpusat dan dapat diuji (`DebtObligationsSection.kt`):

```kotlin
data class DebtTotals(val hutang: Long, val piutang: Long, val cicilan: Long) {
    val total: Long get() = hutang + piutang + cicilan
}

fun calculateDebtTotals(debts: List<DebtEntity>): DebtTotals
```

Aturan: hanya catatan `!isSettled`, nilai `totalAmount - paidAmount`, dan
di-`coerceAtLeast(0)` agar kelebihan bayar tidak membuat angka negatif.

### 3.5 Dialog & wizard

- `BudgetFormDialog` tidak berubah (anggaran total / kategori).
- `AddDebtWizard` tetap 3 langkah (jenis → nominal & tenor → pihak & detail).
  Tombol simpan diubah labelnya menjadi **"SIMPAN KEWAJIBAN ✓"** agar tidak
  membingungkan dengan anggaran.
- `PaymentDialog` tidak berubah: validasi nominal ≤ sisa, pilih akun, keterangan.
- Snackbar untuk kedua domain tetap muncul (budget: "Anggaran berhasil disimpan!";
  kewajiban: tambah / hapus / bayar).

---

## 4. Verifikasi

### 4.1 Build

```
gradle testDebugUnitTest assembleDebug
BUILD SUCCESSFUL
app/build/outputs/apk/debug/app-debug.apk  (24.4 MB)
```

Lingkungan: Gradle 9.3.1, JDK 21, compileSdk 36.1, Android SDK lokal.

### 4.2 Test

| Test class | Jumlah | Hasil |
|---|---|---|
| `BudgetDebtMergeTest` (logika total/filter/label tab) | 4 | Lulus |
| `BudgetScreenMergeTest` (Compose/Robolectric) | 5 | Lulus |
| `VisualSystemTest` (regresi palet) | 2 | Lulus |
| `ExampleUnitTest` | 3 | Lulus |
| `ExampleRobolectricTest` | 1 | Lulus |
| **Total** | **15** | **0 gagal** |

Cakupan `BudgetScreenMergeTest`:

1. Judul "Anggaran & Kewajiban", `TOTAL KEWAJIBAN`, dan kedua segmen tampil.
2. Mode Anggaran menampilkan "Anggaran Per Kategori" dan FAB `fab_add_budget`.
3. Mode Kewajiban menampilkan judul kewajiban, FAB `fab_add_debt`, dan
   "Anggaran Per Kategori" tidak ada.
4. Klik `segment_debt` memanggil callback perubahan section.
5. Ringkasan menampilkan sisa kewajiban yang benar (`Rp 10.000.000`).

### 4.3 Warning yang tersisa

Tidak ada error kompilasi. Warning yang muncul bersifat lama/pre-existing
(deprecation `Locale`, `fallbackToDestructiveMigration`, `Icons.Filled.*` auto-mirrored,
opt-in `flatMapLatest` di `MainViewModel`). Warning baru dari pekerjaan ini sudah
dibersihkan (cek `debt.monthlyPayment != null` yang selalu true dihapus).

---

## 5. Yang Belum / Catatan Lanjutan

1. **Edit kewajiban** — `updateDebt` sudah tersedia di `BudgetViewModel`, tetapi
   belum ada tombol edit di UI (sama seperti sebelumnya: hanya tambah, bayar, hapus).
   Perlu dialog edit jika ingin fitur penuh.
2. **Rekonsiliasi setelah edit** — `updateDebt` langsung menimpa `paidAmount`;
   bila nanti dipakai untuk mengubah nominal, progres pembayaran perlu dihitung ulang.
3. **Label bottom-nav** — "Anggaran & Kewajiban" memakan dua baris pada layar sempit.
   Alternatif yang dipertimbangkan: "Anggaran" saja di nav dengan judul penuh di
   header layar. Saat ini dipilih label penuh sesuai brief (ukuran font dikecilkan).
4. **`MainViewModel.addDebt` dkk. dihapus** — bila ada branch lain yang masih
   memanggil fungsi tersebut, merge akan bentrok; pindahkan pemanggilnya ke
   `BudgetViewModel`.
5. **`debug.keystore` & `local.properties`** dibuat lokal untuk build dan
   keduanya sudah masuk `.gitignore` (tidak ikut di-commit).

---

## 6. Checklist Brief

- [x] Tab BUDGET (index 2) diganti nama menjadi "Anggaran & Kewajiban", icon `CreditCard`
- [x] `DebtInstallmentScreen` terintegrasi di `BudgetScreen` via segmented control internal
      (`Anggaran | Hutang/Piutang/Cicilan`)
- [x] `BudgetViewModel` dengan `allDebts`, `insertDebt`, `updateDebt`, `deleteDebt`,
      `recordDebtPayment`
- [x] `DebtInstallmentScreen` dihapus dari `AppNavigation.kt` (tidak ada `showDebtScreen`
      di basis kode ini)
- [x] FAB `BudgetScreen` menangani dua mode: anggaran kategori vs kewajiban (debt)
- [x] Ringkasan total kewajiban (hutang + piutang + cicilan) di header `BudgetScreen`
- [x] Data debt tetap persist di Room (`DebtEntity`), hanya UI yang digabung
- [x] Laporan `GABUNG_BUDGET_DEBT.md` di root worktree
