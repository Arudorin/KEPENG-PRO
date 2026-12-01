# Laporan Perbaikan Ekspor/Impor — KEPENG PRO

Tanggal: 2026-11-29
Branch: `Arudorin/fix-export-import`

## Ringkasan

Ekspor/impor sebelumnya hanya menyentuh periode aktif dan memakai clipboard. Sekarang seluruh
data (akun, kategori, semua transaksi, semua anggaran, hutang/piutang, pengaturan aplikasi)
diekspor ke **berkas** melalui Storage Access Framework, dan impor bersifat validatif,
transaksional, serta idempoten.

## Perubahan per Butir Tugas

### 1. `MainViewModel.exportJson()` — ekspor SEMUA data

- Sumber data berubah dari `allAccounts.value` / `periodTransactions.value` menjadi query
  DAO tanpa filter periode: `getAllAccounts()`, `getAllCategories()`, `getAllTransactions()`,
  `getAllBudgets()`, `getAllDebts()` (lewat `FinanceRepository.getAll*List()`).
- Payload memuat seluruh field entitas, bukan subset: `colorHex`, `icon`, `sortOrder`,
  `isArchived`, `isSystem`, `createdAt`, `updatedAt`, `recurringRuleId`, `debtId`,
  `dueDateEpoch`, `totalTenorMonths`, `paidTenorMonths`, dll.
- Pengaturan aplikasi disertakan: `startDay`, `isBalanceHidden`, `isAppLockEnabled`,
  `appPinHash`, `isOnboardingDone`.
- Versi skema eksplisit: `"schemaVersion": 3` (+ `"app": "KEPENG PRO"`, `"exportedAt"`).
- PIN **tidak pernah** diekspor mentah. `PreferencesManager.setAppPin()` sekarang menyimpan
  hash SHA-256 bersalt (`sha256:<64 hex>`), dan nilai lama 4 digit dinormalisasi menjadi hash
  saat ekspor (`PinHasher.normalizeForExport`). `PinLockScreen` memverifikasi lewat
  `PinHasher.matches()`, sehingga pengguna lama yang masih menyimpan PIN mentah tetap bisa
  membuka aplikasi.

### 2. `MainViewModel.importJson()` — validasi + transaksional + idempoten

- `BackupCodec.decode()` memvalidasi:
  - root harus objek JSON dengan `app` = "KEPENG PRO" (bila diisi),
  - `schemaVersion`/`version` 1..3; versi lebih baru atau tidak dikenal ditolak,
  - tiap array harus array; tiap entitas divalidasi per-field (id wajib, enum dikenal,
    `amount > 0`, `periodKey` `YYYY-MM`, dsb.),
  - baris rusak dicatat sebagai kegagalan per entitas, baris valid tetap diimpor,
  - ID duplikat di dalam berkas dideduplikasi (yang terakhir dipakai) + peringatan,
  - anggaran dideduplikasi per `(periodKey, categoryId)`,
  - referensi menggantung (akun/kategori/hutang) dilaporkan sebagai peringatan,
  - berkas kosong / tanpa data yang bisa diimpor ditolak sebagai `SchemaException`.
- `FinanceRepository.importBackup()` menulis **semua** entitas di dalam satu
  `database.withTransaction { ... }`; kegagalan database membatalkan seluruh impor.
- Upsert berbasis ID (`OnConflictStrategy.REPLACE`), sehingga impor berulang tidak membuat
  duplikat. Anggaran total (`categoryId = NULL`) yang tidak dilindungi unique index SQLite
  dibersihkan duplikatnya per periode sebelum upsert.
- Transaksi diimpor langsung ke DAO (bukan `insertTransaction`), agar progres `paidAmount`
  hutang tidak dihitung ulang dan nilainya konsisten dengan cadangan.
- Mengembalikan `Result<ImportReport>`; `ImportReport` berisi `inserted`, `updated`, `failed`,
  daftar `ImportFailure` per entitas, `settingsRestored`, `warnings`, dan `durationMs`.
  `ImportReport.summaryText()` dipakai UI untuk menampilkan laporan rinci.

### 3. `MainViewModel.exportCsv()` — berkas, bukan clipboard

- Output ditulis ke `getExternalFilesDir(DIRECTORY_DOWNLOADS)/KEPENG_PRO/kepeng_transaksi_<tanggal>_<jam>.csv`
  (fallback ke `getExternalFilesDir(null)` lalu `filesDir`).
- Header selalu ada: `ID, Tanggal, Periode, Tipe, JenisTransaksi, Kategori, Akun, AkunTujuan,
  Nominal, HutangID, Catatan`.
- Kolom baru: `Periode` (dihitung dari `startDay` lewat `PeriodResolver`), `HutangID`
  (`debtId`), `JenisTransaksi` (label Indonesia: Pengeluaran/Pemasukan/Transfer).
- Escape RFC 4180 (`CsvFormatter`): field berkoma/kutip/CR/LF dibungkus kutip ganda,
  kutip internal digandakan. Baris diakhiri CRLF. BOM UTF-8 ditambahkan agar Excel membaca
  karakter non-ASCII dengan benar.
- Semua transaksi diekspor (bukan hanya periode aktif).
- Builder dipisah ke `CsvExporter` (murni Kotlin) agar bisa diuji unit.

### 4. `MainViewModel.deleteSampleData()`

- Menghapus transaksi contoh, hutang/piutang contoh, dan anggaran contoh dalam satu transaksi Room.
- **Akun pengguna tidak pernah dihapus** (`accountsKept` hanya melaporkan jumlah akun).
- Data seed baru memakai ID berprefiks `sample-` (`SampleData`), sehingga bisa dikenali tepat.
- Data seed lama (ID acak dari versi sebelumnya) dikenali lewat tanda tangan lengkap
  (catatan + nominal + kategori untuk transaksi; judul + tipe + total untuk hutang), sehingga
  transaksi pengguna dengan catatan mirip tidak ikut terhapus.
- `seedSampleData()` diubah memakai ID tetap tersebut dan tidak menimpa anggaran total yang
  sudah ada; hanya akun non-arsip yang dipakai untuk seed.
- Mengembalikan `Result<SampleDataDeletionReport>` dengan jumlah per kategori.

### 5. `SettingsScreen` — tombol "Hapus Data Contoh"

- Ditambahkan di section **DATA & CADANGAN LOKAL**, dengan dialog konfirmasi.
- Snackbar menampilkan ringkasan hasil penghapusan.

### 6. `SettingsScreen` — ekspor JSON/CSV ke file picker

- Backup JSON: `ActivityResultContracts.CreateDocument("application/json")`
  (`ACTION_CREATE_DOCUMENT`), nama default `kepeng_backup_<yyyyMMdd>.json`.
- Ekspor CSV: `ActivityResultContracts.CreateDocument("text/csv")`.
- Tidak ada lagi `ClipboardManager`/`ClipData` di layar Pengaturan.
- `MainViewModel.writeTextToUri()` menulis byte UTF-8 ke `contentResolver.openOutputStream`
  (mode `wt` dengan fallback `w`).

### 7. Import JSON — file picker

- `ActivityResultContracts.OpenDocument()` (`ACTION_OPEN_DOCUMENT`) dengan filter `*/*`
  agar cadangan `application/json`, `text/plain`, maupun ekstensi lain tetap bisa dipilih.
- `MainViewModel.readTextFromUri()` membaca UTF-8 dan membuang BOM.
- Hasil impor (sukses/gagal per entitas + peringatan) ditampilkan pada dialog "Laporan Impor".

## Berkas yang Diubah / Ditambah

| Berkas | Keterangan |
|---|---|
| `app/src/main/java/com/example/MainViewModel.kt` | exportJson/importJson/exportCsv/deleteSampleData, URI I/O, seed ID tetap |
| `app/src/main/java/com/example/core/export/BackupCodec.kt` | **baru** — encode + validasi skema JSON |
| `app/src/main/java/com/example/core/export/CsvExporter.kt` | **baru** — builder CSV semua transaksi |
| `app/src/main/java/com/example/core/export/CsvFormatter.kt` | **baru** — escape RFC 4180 |
| `app/src/main/java/com/example/core/export/ImportModels.kt` | **baru** — ImportReport, CsvExportResult, BackupData, dll. |
| `app/src/main/java/com/example/core/export/SampleData.kt` | **baru** — penanda & tanda tangan data contoh |
| `app/src/main/java/com/example/core/security/PinHasher.kt` | **baru** — hash/verifikasi/sanitasi PIN |
| `app/src/main/java/com/example/core/database/Daos.kt` | query `getAll*` + delete by ID list/prefix |
| `app/src/main/java/com/example/core/datastore/PreferencesManager.kt` | hash PIN, snapshot & restore settings |
| `app/src/main/java/com/example/core/repository/FinanceRepository.kt` | `importBackup()` transaksional, `deleteSampleData()` |
| `app/src/main/java/com/example/feature/settings/SettingsScreen.kt` | file picker, hapus data contoh, laporan impor |
| `app/src/main/java/com/example/feature/settings/PinLockScreen.kt` | verifikasi PIN via hash |
| `app/src/main/java/com/example/navigation/AppNavigation.kt` | wiring callback baru |
| `app/src/test/java/com/example/ExportImportTest.kt` | **baru** — 9 test Robolectric |

## Format Skema JSON (v3)

```json
{
  "app": "KEPENG PRO",
  "schemaVersion": 3,
  "exportedAt": 1764400000000,
  "accounts": [
    { "id": "...", "name": "...", "type": "CASH", "initialBalance": 0,
      "includeInTotal": true, "colorHex": null, "icon": null,
      "sortOrder": 1, "isArchived": false, "createdAt": 0 }
  ],
  "categories": [
    { "id": "...", "name": "...", "kind": "EXPENSE", "parentId": null,
      "colorHex": null, "icon": null, "sortOrder": 0,
      "isArchived": false, "isSystem": false }
  ],
  "transactions": [
    { "id": "...", "type": "EXPENSE", "amount": 45000, "accountId": "...",
      "toAccountId": null, "categoryId": "...", "date": 20700,
      "note": "...", "recurringRuleId": null, "debtId": null,
      "createdAt": 0, "updatedAt": 0 }
  ],
  "budgets": [
    { "id": "...", "periodKey": "2026-11", "categoryId": null, "amount": 5000000 }
  ],
  "debts": [
    { "id": "...", "title": "...", "type": "HUTANG", "contactPerson": null,
      "totalAmount": 0, "paidAmount": 0, "dueDateEpoch": null,
      "monthlyPayment": 0, "totalTenorMonths": 1, "paidTenorMonths": 0,
      "accountId": null, "isSettled": false, "note": null, "createdAt": 0 }
  ],
  "settings": {
    "startDay": 1,
    "isBalanceHidden": false,
    "isAppLockEnabled": true,
    "appPinHash": "sha256:<64 hex>",
    "isOnboardingDone": true
  }
}
```

Cadangan lama dengan field `"version"` dan tanpa `budgets`/`settings` tetap diterima
(`MIN_SCHEMA_VERSION = 1`). Nilai `appPin` mentah 4 digit pada cadangan lama akan
dinormalisasi menjadi hash saat impor; nilai PIN yang tidak valid diabaikan dengan peringatan.

## Verifikasi

Perintah (Gradle 9.3.1 sesuai `gradle/wrapper/gradle-wrapper.properties`, offline ?
repo ini tidak menyertakan skrip `gradlew`, jadi dipakai distribusi Gradle 9.3.1 yang sama):

```
gradle :app:assembleDebug :app:testDebugUnitTest --offline
```

Hasil:

- `assembleDebug` — **BUILD SUCCESSFUL**
- `testDebugUnitTest` — **15 test, 0 gagal** (4 suite)
  - `ExportImportTest` — 9 test: round-trip JSON semua entitas + PIN hash, impor idempoten
    (tidak duplikat), penolakan skema tidak dikenal/lebih baru/berkas kosong, laporan baris
    rusak per entitas, dedupe anggaran total per periode, `deleteSampleData` menjaga akun &
    data pengguna, escape CSV (kutip/koma/newline) + header & kolom Periode/HutangID, hashing PIN.

Catatan lingkungan: `local.properties` dan `debug.keystore` dibuat lokal untuk build (keduanya
di-`.gitignore`), tidak masuk commit.

## Batasan / Sisa

- `RecurringRule` belum diekspor karena tidak termasuk daftar entitas yang diminta dan belum
  ada UI pengelolaannya.
- File picker tidak diuji di perangkat/emulator (hanya kompilasi + unit test); alur
  `ACTION_CREATE_DOCUMENT`/`ACTION_OPEN_DOCUMENT` mengikuti kontrak AndroidX Activity Result.
- Ekspor CSV menulis salinan lokal lebih dulu, lalu menyalin isi yang sama ke URI pilihan
  pengguna; bila pengguna membatalkan picker, salinan lokal tetap ada di folder aplikasi.
