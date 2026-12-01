# Laporan: Penghapusan Fitur Recurring (Transaksi Berulang)

Tanggal: 2026-11-29
Branch: `Arudorin/remove-recurring`
Base commit: `17fd675` (feat(ui): tema gelap, laporan sisa saldo, ekspor PDF, logo baru)

## Ringkasan

Fitur recurring memang **tidak lengkap** di branch ini. Yang benar-benar ada hanyalah
sisa-sisa data layer: entitas Room `RecurringRule`, kolom `TransactionEntity.recurringRuleId`,
dan pendaftaran entitas di `AppDatabase`. Tidak ada UI, ViewModel, DAO, enum frekuensi,
maupun pemanggilan generator transaksi berulang di kode mana pun (sudah diverifikasi
dengan `git grep` pada seluruh branch: `main`, `Arudorin/audit-code`,
`Arudorin/merge-budget-debt`, `Arudorin/scorpionfish`, `Arudorin/fix-export-import`).

Semua sisa tersebut sudah dihapus, plus migrasi Room baru agar perangkat yang sudah
terpasang tidak kehilangan data transaksi.

## Perubahan per Item Tugas

### 1. Hapus `RecurringScreen.kt`, `RecurringViewModel.kt`, `RecurringRule` entity, `RecurringFrequency` enum

| Item | Status | Keterangan |
|---|---|---|
| `RecurringScreen.kt` | Tidak ada | File tidak pernah ada di repo (semua branch). Tidak ada yang perlu dihapus. |
| `RecurringViewModel.kt` | Tidak ada | File tidak pernah ada di repo. |
| `RecurringFrequency` enum | Tidak ada | Tidak ada enum tersebut. Frekuensi hanya berupa `String` di dalam entitas. |
| `RecurringRule` entity | **DIHAPUS** | `app/src/main/java/com/example/core/database/Entities.kt` — blok `@Entity(tableName = "recurring_rules") data class RecurringRule(...)` dihapus (17 baris). |
| `TransactionEntity.recurringRuleId` | **DIHAPUS** | Kolom `val recurringRuleId: String? = null` dihapus dari `TransactionEntity`. Ini kolom turunan fitur recurring; kalau dibiarkan, skema DB masih menyimpan jejak fitur. |

### 2. Hapus import & usage di `AppNavigation.kt`

Tidak ada perubahan diperlukan. Hasil audit `AppNavigation.kt`:

- `MainTab` enum **hanya** berisi `HOME`, `TRANSACTIONS`, `BUDGET`, `REPORTS` — tidak ada `RECURRING`.
- Tidak ada `recurringViewModel`.
- Tidak ada `showRecurringScreen`.
- Tidak ada `RecurringScreen` di page mana pun. Pager berisi 4 halaman:
  `0 = HomeScreen`, `1 = TransactionListScreen`, `2 = DebtInstallmentScreen`, `3 = ReportScreen`.
- Tidak ada import `com.example.feature.recurring.*`.

Catatan: pada beberapa branch lain, tab ke-3 (`Anggaran`) dipakai untuk `DebtInstallmentScreen`
dan tab ke-4 untuk `ReportScreen`, sehingga tidak ada slot tab yang bisa dihapus tanpa
mengubah UX. **Tidak ada perubahan pada `AppNavigation.kt`.**

### 3. Hapus `generateRecurringTransactions()` di `MainViewModel.kt` onboarding

Tidak ada perubahan diperlukan. `completeOnboarding()` hanya:

1. menyimpan `startDay`,
2. membuat `Account` baru,
3. `repository.insertAccount(newAcc)`,
4. `preferencesManager.setOnboardingDone(true)`.

Tidak ada pemanggilan `generateRecurringTransactions()` (fungsi tersebut tidak ada di
`MainViewModel`, `FinanceRepository`, maupun file lain di repo).

### 4. Hapus recurring DAO di `Daos.kt` & `AppDatabase.kt`

| Item | Status | Keterangan |
|---|---|---|
| DAO recurring di `Daos.kt` | Tidak ada | `Daos.kt` hanya berisi `AccountDao`, `CategoryDao`, `TransactionDao`, `BudgetDao`, `DebtDao`. Tidak ada `RecurringDao`/query `recurring_rules`. **Tidak ada perubahan.** |
| Entitas `RecurringRule::class` di `AppDatabase.kt` | **DIHAPUS** | Dihapus dari daftar `entities = [...]`. |
| `version` database | **3 → 4** | Wajib dinaikkan karena skema berubah (tabel & kolom dihapus). |
| Migrasi | **DITAMBAH** `MIGRATION_3_4` | Didaftarkan di `.addMigrations(MIGRATION_2_3, MIGRATION_3_4)`. |

Isi `MIGRATION_3_4`:

1. `DROP TABLE IF EXISTS recurring_rules`
2. Rebuild tabel `transactions` tanpa kolom `recurringRuleId`
   (create `transactions_new` → `INSERT ... SELECT` kolom yang tersisa → `DROP TABLE transactions`
   → `RENAME TO transactions`), karena `DROP COLUMN` belum tersedia di SQLite Android 8
   (`minSdk = 26`).
3. Recreate 3 index: `index_transactions_date`, `index_transactions_accountId_date`,
   `index_transactions_categoryId_date`.

Data transaksi lama dipertahankan (semua kolom selain `recurringRuleId` disalin apa adanya).

### 5. Hapus migration columns terkait recurring

- `MIGRATION_2_3` hanya menambahkan `debtId` — tidak terkait recurring, **tetap dipertahankan**.
- Tidak ada migrasi lama lain yang menyentuh `recurring_rules` / `recurringRuleId`
  (fitur ini belum pernah punya migrasi sendiri).
- Penghapusan kolom recurring dilakukan lewat `MIGRATION_3_4` di atas.

### 6. Update version catalog `gradle/libs.versions.toml`

**Tidak ada perubahan.** Tidak ada dependency khusus recurring di `libs.versions.toml`
maupun di `app/build.gradle.kts`. Fitur ini tidak memakai WorkManager, AlarmManager,
atau library penjadwalan apa pun. Grep untuk `recurr|work|alarm|schedul` pada catalog
tidak menemukan entri terkait.

## File yang Diubah

| File | Perubahan |
|---|---|
| `app/src/main/java/com/example/core/database/Entities.kt` | Hapus kolom `recurringRuleId`; hapus entitas `RecurringRule` (−19 baris) |
| `app/src/main/java/com/example/core/database/AppDatabase.kt` | Hapus `RecurringRule::class`; `version` 3 → 4; tambah `MIGRATION_3_4` (+54 baris) |
| `HAPUS_RECURRING.md` | Dokumen laporan ini (baru) |

## Verifikasi

1. **Grep sisa referensi** — `recurr|Recurr|RECURR` pada seluruh `*.kt`, `*.kts`, `*.toml`:
   hanya tersisa di dalam SQL/komentar `MIGRATION_3_4` (memang diperlukan untuk
   `DROP TABLE recurring_rules`).
2. **Build** — `:app:compileDebugKotlin` **BUILD SUCCESSFUL**
   (Gradle 9.3.1, AGP 9.1.1, JDK 22, `--offline`). Tidak ada error; warning yang muncul
   sudah ada sebelumnya (deprecation & opt-in coroutines), bukan akibat perubahan ini.
3. **Unit test compile** — `:app:compileDebugUnitTestKotlin` **BUILD SUCCESSFUL**.
4. **Uji migrasi** — SQL `MIGRATION_3_4` dieksekusi pada database SQLite in-memory
   berisi skema v3 lengkap + 2 baris transaksi + 1 baris `recurring_rules`:
   - tabel `recurring_rules` hilang,
   - kolom `recurringRuleId` hilang dari `transactions`,
   - 2 baris transaksi tetap utuh (id, type, amount, note, debtId, createdAt sama),
   - 3 index transaksi terbentuk kembali.
5. **`git status`** — hanya 2 file kode berubah; tidak ada file tak terduga.

## Yang Belum / Perlu Diperhatikan

- **Tidak ada UI recurring** yang bisa dihapus, jadi tidak ada perubahan navigasi.
  Kalau di branch lain (mis. hasil merge) ternyata ada `RecurringScreen`/tab `RECURRING`,
  penghapusan di branch tersebut perlu dilakukan terpisah.
- **`fallbackToDestructiveMigration()`** masih aktif di `AppDatabase.getInstance()`.
  Ini perilaku lama (bukan bagian tugas), tetapi artinya kalau ada jalur versi DB yang
  tidak tercakup migrasi, data akan dihapus. Sekarang semua jalur 2→3→4 tercakup.
- `kepeng-pro-release.apk` di root masih APK lama (masih memuat fitur recurring di
  skema DB-nya). Perlu rebuild rilis kalau APK itu mau dipakai.
- Dokumen desain `public/assets/aistudio/implementation_b67a8567.md` masih menyebut
  `RecurringRule` dan folder `recurring/` di checklist rencana. Itu dokumen arsip
  perencanaan, bukan kode; sengaja tidak diubah. Update manual kalau ingin bersih total.
