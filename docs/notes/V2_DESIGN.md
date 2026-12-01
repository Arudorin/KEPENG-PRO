# KEPENG PRO v2 — Technical Design

**Status:** Draft untuk review  
**Target:** Android (Kotlin + Jetpack Compose, Room, Firebase)  
**Prinsip:** Lazy senior — stdlib/native dulu, diff minimal, tidak ada abstraksi tak perlu.

---

## 1. Arsitektur Data & Sinkronisasi

### 1.1 Prinsip Utama
- **Room = Source of Truth lokal** (offline-first). Semua read/write lewat Room DAOs.
- **Firestore = Cloud sync** saja. Tidak menggantikan Room.
- **Google Sign-In** → Firebase Auth → UID = `ownerId` di setiap dokumen Firestore.
- **Single owner**: satu akun Google = satu scope data. Tidak ada multi-user/tenant.
- **Conflict resolution**: last-write-wins berbasis `updated_at` (server timestamp). Deleted flag (`deleted_at`) untuk soft-delete.

### 1.2 Metadata Sinkronisasi per Entitas
Tambahkan kolom ke tabel Room (migrasi skema):
```kotlin
// Di setiap entitas yang disinkronkan
@ColumnInfo(name = "updated_at") var updatedAt: Long = 0        // epoch ms, server timestamp
@ColumnInfo(name = "deleted_at") var deletedAt: Long = 0        // 0 = aktif, >0 = soft-deleted
@ColumnInfo(name = "sync_version") var syncVersion: Long = 0    // monotonic counter
@ColumnInfo(name = "firestore_doc_id") var firestoreDocId: String? = null  // UUID = doc ID
```
Entitas yang **tidak** disinkronkan: `AppSettings` (lokal saja), `Attachment` (blob lokal, opsional upload terpisah).

### 1.3 Skema Firestore (Collection per Entitas)
```
users/{uid}/
  accounts/{docId}
  categories/{docId}
  transactions/{docId}
  budgets/{docId}
  debts/{docId}
  installments/{docId}
  recurring_rules/{docId}
```
- `docId` = UUID entitas (sudah ada di Room). Tidak perlu ID baru.
- Setiap dokumen wajib punya field `ownerId == uid`.
- Subkoleksi tidak dipakai (flat per user).

### 1.4 Security Rules Firestore
```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{uid}/{collection}/{docId} {
      allow read, write: if request.auth != null && request.auth.uid == uid;
    }
  }
}
```
Hanya pemilik UID yang bisa baca/tulis datanya.

---

## 2. Lapisan Sinkronisasi (Sync Layer)

### 2.1 Komponen Utama
| Komponen | Tanggung Jawab |
|----------|----------------|
| `SyncEngine` | Koordinasi push/pull, antrean operasi, retry/backoff, status UI. |
| `FirestoreRepository` | CRUD ke Firestore (dokumen per entitas), mapping entity ↔ document. |
| `SyncMetadataDao` | Melacak `lastSyncedAt` per tabel, token resume, status konflik. |
| `NetworkMonitor` | `ConnectivityManager` + `NetworkCallback` — trigger sync saat online. |
| `WorkManager` | Periodic sync (15 menit) + expedited saat user buka app / ubah data. |

### 2.2 Alur Push (Local → Cloud)
1. User ubah data → Room DAO insert/update/delete (soft-delete set `deletedAt`).
2. `SyncEngine` catat entitas dirty lewat `SyncMetadataDao` (atau trigger DAO).
3. WorkManager menjalankan `PushWorker`:
   - Query entitas `updatedAt > lastPushedAt` ATAU `deletedAt > 0` DAN `syncVersion` lebih tinggi.
   - Batch write ke Firestore (WriteBatch, 500 ops max).
   - Suksa: update `lastPushedAt`, `syncVersion++`, hapus soft-deleted yg sudah ter-sync.
   - Gagal: exponential backoff, jangan hapus data lokal.

### 2.3 Alur Pull (Cloud → Local)
1. WorkManager menjalankan `PullWorker` (periodic + saat login).
2. Query Firestore `updatedAt > lastPulledAt` untuk tiap koleksi.
3. Upsert ke Room (INSERT OR REPLACE berdasarkan PK UUID).
4. Konflik: bandingkan `updatedAt` server vs lokal → yang lebih baru menang (server timestamp otoritatif).
5. Update `lastPulledAt` per koleksi.

### 2.4 Inisialisasi & Migrasi
- **First sign-in**: Pull semua data cloud → Room (jika Room kosong). Jika Room punya data lokal, push dulu lalu pull (merge).
- **Schema migration Room**: Tambah kolom sync metadata via `RoomDatabase.Migration` (versi +1).
- **Offline-only**: App tetap fully functional. Sync berjalan di background saat online.

---

## 3. Firebase Setup (Checklist)

| Item | Status | Catatan |
|------|--------|---------|
| Firebase Project dibuat | ⬜ | User buat di console.firebase.google.com |
| Google Sign-In enabled | ⬜ | Authentication → Sign-in method → Google |
| Firestore Database created | ⬜ | Mode production, rules di atas |
| `google-services.json` diletakkan di `app/` | ⬜ | **Jangan commit** — tambahkan ke `.gitignore` |
| SHA-1/2 fingerprint ditambahkan | ⬜ | Project settings → Android app |
| `applicationId` di `build.gradle.kts` cocok | ✅ | Sudah `com.example.kepengpro` (cek) |
| `googleServices` plugin diterapkan | ✅ | Sudah di `build.gradle.kts` |

> **Catatan:** `google-services.json` **harus** ada sebelum build. User download dari Firebase Console → simpan di `app/google-services.json`.

---

## 4. UI / UX Improvements (Dari Audit)

| Fitur | Masalah Saat Ini | Solusi v2 |
|-------|------------------|-----------|
| **Tab Anggaran** | `MainTab.BUDGET` ada tapi tidak di-wire ke `BudgetScreen` | Tambah route `budget` di `AppNavigation`, pass `BudgetViewModel`. |
| **Drill-down Kategori → Transaksi** | Kategori dipilih di laporan tapi filter tidak diteruskan ke daftar transaksi | `TransactionListScreen` terima `categoryId?` lewat navigation args; `CategoryReportScreen` navigate dengan arg tersebut. |
| **Tema Terang/Sistem** | Hanya tema gelap hardcoded (`ColorScheme` NeonCrimson) | Tambah `AppSettings.themeMode: Int` (0=system, 1=light, 2=dark). `Theme.kt` baca setting, `MaterialTheme` pakai `isSystemInDarkTheme()` saat system. Settings screen: radio button 3 opsi. |
| **Transaksi Berulang** | Entitas `RecurringRule` ada tapi tidak ada UI manajemen | Buat `RecurringRuleScreen` (list + add/edit), `RecurringRuleViewModel`, route `recurring`. Worker `RecurringWorker` (WorkManager) generate transaksi harian/bulanan sesuai rule. |

### 4.1 Navigasi Baru
```kotlin
// AppNavigation.kt — tambahan route
composable(
  route = "budget",
  arguments = listOf(navArgument("month") { type = NavType.StringType; defaultValue = YearMonth.now().toString() })
) { BudgetScreen(viewModel = hiltViewModel(), month = it.getString()!!) }

composable(
  route = "transactions?categoryId={categoryId}",
  arguments = listOf(navArgument("categoryId") { type = NavType.StringType; nullable = true })
) { TransactionListScreen(viewModel = hiltViewModel(), categoryFilter = it.getString()) }

composable(route = "recurring") { RecurringRuleScreen(viewModel = hiltViewModel()) }
composable(route = "recurring/edit/{ruleId}") { RecurringRuleEditScreen(...) }
composable(route = "settings") { SettingsScreen(viewModel = hiltViewModel()) }
```

### 4.2 Tema — Implementasi Ringkas (Dark Only, Per Spec User)
**Tema gelap saja** — tidak ada toggle terang/sistem. Palet final:

| Token | Value | Usage |
|-------|-------|-------|
| `BackgroundBase` | `#0B0E18` – `#11131D` | Root surface |
| `CardSurface` | `rgba(25,27,38,0.65)` – `rgba(35,38,54,0.45)` | Frosted glass cards |
| `PrimaryAccent` | `#6366F1` (Electric Indigo) | Primary actions, links |
| `SecondaryAccent` | `#06B6D4` / `#38BDF8` (Cyan/Aqua) | Secondary actions, info |
| `HighlightGlow` | Neon Magenta + Soft Teal | Ambient mesh, chart highlights |
| `TextPrimary` | `#F8FAFC` | Headlines, numbers |
| `TextSecondary` | `#94A3B8` | Labels, metadata |
| `BorderStroke` | `rgba(255,255,255,0.08)` – `rgba(99,102,241,0.2)` | 1px borders, dividers |

**Effects**:
- `backdrop-filter: blur(16px)` layered semi-transparency
- Subtle radial glow behind key cards/charts
- Rounded corners 16–20px (`rounded-2xl`), inner shadow
- Elevated cards: brighter translucent overlay + `border-t border-white/15`

**Typography**:
- Font: Plus Jakarta Sans / Inter
- Weight: Bold numerals, Medium labels, Semi-bold headers

**Implementasi**:
```kotlin
// AppSettings.kt — HAPUS themeMode, tema tetap gelap
// Color.kt — ganti DarkColors dengan palet di atas
// Theme.kt — sederhana, tanpa branching light/dark
@Composable
fun KepengTheme(content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = DarkColors, typography = KepengTypography, content = content)
}
```

---

## 5. Dependensi & Versi (Sudah Ada / Perlu Tambah)

| Dep | Versi (libs.versions.toml) | Catatan |
|-----|----------------------------|---------|
| Firebase BOM | 34.17.0 | ✅ |
| Google Services Plugin | 4.4.2 | ✅ |
| Firebase Auth | `firebase-auth-ktx` | ✅ (via BOM) |
| Firebase Firestore | `firebase-firestore-ktx` | ✅ (via BOM) |
| Google Sign-In | `play-services-auth` 21.2.0 | ✅ |
| WorkManager | `androidx.work:work-runtime-ktx` 2.9.1 | ✅ (biasanya ada) |
| Room | 2.7.0 | ✅ |
| Navigation Compose | 2.8.4 | ✅ |
| **Tambah:** `kotlinx-coroutines-play-services` | 1.8.0 | Untuk `GoogleSignInClient` await |

> Tidak perlu dependency baru besar. Semua Firebase/Auth/Firestore/WorkManager sudah di BOM.

---

## 6. Rencana Implementasi (Fase)

| Fase | Cakupan | Estimasi | Dependensi |
|------|---------|----------|------------|
| **0** | `google-services.json` diletakkan user, build OK | User | Firebase project ready |
| **1** | Google Sign-In UI + AuthViewModel + simpan UID ke `AppSettings` | 1-2 hari | Fase 0 |
| **2** | Migrasi Room: tambah kolom sync metadata (versi DB +1) | 0.5 hari | Fase 1 |
| **3** | `FirestoreRepository` + `SyncEngine` (push/pull manual dulu) | 2-3 hari | Fase 2 |
| **4** | WorkManager periodic sync + NetworkMonitor trigger | 1 hari | Fase 3 |
| **5** | Security Rules deploy, test offline→online | 0.5 hari | Fase 3 |
| **6** | UI: wire Budget tab, drill-down kategori, tema, recurring | 2-3 hari | Bisa paralel fase 3-4 |
| **7** | Uji end-to-end: 2 perangkat, offline edit, conflict | 1 hari | Fase 5-6 |

**Total:** ~8-11 hari kerja. Bisa dipangkas kalau UI dikerjakan paralel.

---

## 7. Testing & Verifikasi

| Tes | Kriteria Sukses |
|-----|-----------------|
| Unit: `SyncEngine` push/pull | Data lokal ↔ cloud konsisten, conflict resolution benar. |
| Integration: Sign-in → first sync | Room kosong → pull all cloud; Room punya data → merge benar. |
| Offline edit → online | Edit offline, online → sync dalam <5 detik, tidak duplikat. |
| Multi-device | Perangkat A & B login akun sama → data sama <10 detik. |
| UI: Budget tab | Buka tab Anggaran → `BudgetScreen` tampil, data anggaran benar. |
| UI: Category drill-down | Klik kategori di laporan → buka transaksi terfilter kategori tsb. |
|| UI: Theme toggle | Ganti tema → persisten, tidak restart, kontras aman. ||
|| UI: Dark theme spec | Palet custom gelap (BackgroundBase `#0B0E18`, Primary `#6366F1`, dll) terpakai, kontras ≥ 4.5:1. ||
| UI: Recurring | Tambah rule bulanan → transaksi muncul otomatis tiap bulan. |

---

## 8. Risiko & Mitigasi

| Risiko | Mitigasi |
|--------|----------|
| `google-services.json` tidak disiapkan user | Dokumentasi langkah di README/DESIGN, build gagal cepat dengan pesan jelas. |
| Conflict resolution salah (data hilang) | Log `updatedAt` lokal vs server, simpan snapshot sebelum overwrite, test case konflik sengaja. |
| Firestore quota/biaya | Single user, data keuangan ringan (~ribuan dokumen). Batasi batch 500, pull per koleksi. |
| Room migration gagal | Test migrasi di device/emulator bersih, `fallbackToDestructiveMigration()` hanya dev. |
| Recurring worker tidak jalan (Doze) | `WorkManager` dengan `setRequiresCharging(false)`, `setBackoffCriteria`, `PeriodicWorkRequest` 15 menit min. |

---

## 9. Keputusan Butuh Persetujuan User

1. **Konfirmasi Firebase project**: Siap buat / sudah ada? Butuh `google-services.json` sebelum Fase 1.
2. **Tema terang**: Warna `LightColors` — apakah pakai palette NeonCrimson/Mint yang dicerahkan, atau palette terang terpisah? (Saran: derivasi otomatis dari `DarkColors` dengan luminance flip, cek kontras).
3. **Recurring rule frequency**: Harian, mingguan, bulanan, kustom (cron-like)? Mulai dengan 3 opsi dulu.
4. **Budget period**: Bulanan saja, atau mingguan/tahunan? Saat ini `BudgetScreen` pakai `YearMonth`.
5. **Sync indicator UI**: Icon cloud di toolbar (syncing/synced/error) — mau ditambah?

---

## 10. File Yang Akan Diubah (Ringkasan)

```
app/src/main/java/com/example/
├── core/
│   ├── database/
│   │   ├── Entities.kt              // + sync metadata columns
│   │   ├── AppDatabase.kt           // + Migration
│   │   └── dao/                     // SyncMetadataDao baru
│   ├── repository/
│   │   ├── FinanceRepository.kt     // + sync trigger hooks
│   │   ├── FirestoreRepository.kt   // BARU
│   │   └── SyncEngine.kt            // BARU
│   └── sync/
│       ├── SyncWorker.kt            // BARU (WorkManager)
│       ├── NetworkMonitor.kt        // BARU
│       └── ConflictResolver.kt      // BARU
├── feature/
│   ├── auth/
│   │   ├── AuthViewModel.kt         // BARU (Google Sign-In)
│   │   └── SignInScreen.kt          // BARU
│   ├── budget/
│   │   └── BudgetScreen.kt          // SUDAH ADA, wiring nav
│   ├── transaction/
│   │   └── TransactionListScreen.kt // + categoryFilter arg
│   ├── recurring/
│   │   ├── RecurringRuleScreen.kt   // BARU
│   │   ├── RecurringRuleEditScreen.kt // BARU
│   │   └── RecurringRuleViewModel.kt // BARU
│   └── settings/
│       ├── SettingsScreen.kt        // BARU (theme, sync status)
│       └── SettingsViewModel.kt     // BARU
├── navigation/
│   └── AppNavigation.kt             // + routes baru
└── ui/theme/
    ├── Color.kt                     // + LightColors
    └── Theme.kt                     // baca AppSettings.themeMode
```

---

## 11. Catatan Antislop (DURING Mode)

- Tidak buat interface `Syncable` kalau hanya 1 implementasi.
- Tidak bikin `SyncManager` + `SyncEngine` + `SyncCoordinator` — cukup `SyncEngine` saja.
- `LightColors` dihitung dari `DarkColors` (invert luminance), bukan palet baru manual.
- `RecurringWorker` pakai `WorkManager` existing, bukan `AlarmManager` custom.
- Hapus kode komentar/placeholder Firebase yang lama saat implementasi.

---

**Review ini sebelum lanjut implementasi. Tanda tangan / komentar di file ini atau balas chat.**