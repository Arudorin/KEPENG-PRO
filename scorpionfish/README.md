# KEPENG PRO — Aplikasi Manajemen Keuangan Pribadi

> **Versi 2.0.0** — Aurora Glass UI, Google Sign-In, Cloud Sync, Offline-First

---

## ✨ Fitur Utama

| Fitur | Deskripsi |
|-------|-----------|
| 🏠 **Beranda** | Saldo total real-time, jatah harian otomatis (saldo − cicilan bulan ini ÷ sisa hari), ringkasan hutang/piutang, meter anggaran, transaksi terbaru |
| 📝 **Transaksi** | Pencatat cepat dengan keypad kaca, filter & pencarian, grup per tanggal, swipe edit/hapus |
| 💰 **Anggaran & Kewajiban** | Anggaran per kategori (merah saat over-budget), hutang/piutang/cicilan dalam satu tab |
| 📊 **Laporan** | Kekayaan bersih, donut pengeluaran per kategori, grafik arus kas 6 bulan, ekspor PDF/CSV |
| ☁️ **Sinkronisasi Cloud** | Google Sign-In → Firebase Firestore, conflict resolution saat login pertama, manual sync & restore |
| 🔐 **Keamanan** | PIN aplikasi (SHA-256), sembunyikan saldo, app lock |
| 🎨 **Aurora Glass UI** | Latar mesh indigo/magenta/cyan/teal, animasi lava-lamp (bisa dimatikan), kartu kaca frosted, gradient indigo→cyan |

---

## 🚀 Quick Start

### Prasyarat
- Android 8.0 (API 26) atau lebih baru
- Android Studio Ladybug+ atau build via CLI
- Firebase project (untuk sync cloud)

### Build & Install
```bash
# Clone
git clone https://github.com/Arudorin/KEPENG-PRO.git
cd KEPENG-PRO

# Siapkan google-services.json (download dari Firebase Console → simpan di app/)
# Lihat bagian Firebase Setup di bawah

# Debug build
./gradlew assembleDebug

# Install ke device
adb install app/build/outputs/apk/debug/app-debug.apk
```

### Release Build
```bash
# Butuh keystore & password di env vars
export KEYSTORE_PATH=/path/to/keystore.jks
export STORE_PASSWORD=xxx
export KEY_PASSWORD=xxx
./gradlew assembleRelease
```

---

## 🔥 Firebase Setup (untuk Sync Cloud)

1. Buat project di [Firebase Console](https://console.firebase.google.com)
2. Enable **Authentication → Google** sign-in method
3. Buat **Firestore Database** (mode production)
4. Deploy security rules:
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
5. Tambahkan Android app di Project Settings → **SHA-1 fingerprint** (debug & release)
6. Download `google-services.json` → simpan di `app/google-services.json` (**jangan commit**)

---

## 📱 Arsitektur

```
app/
├── feature/
│   ├── auth/           # Google Sign-In, conflict resolution
│   ├── home/           # Beranda dengan jatah harian
│   ├── transaction/    # Catat, edit, list, form keypad
│   ├── budget/         # Anggaran + hutang/piutang/cicilan
│   ├── report/         # Laporan + ekspor PDF/CSV
│   ├── settings/       # Preferensi, PIN, sync, backup
│   └── onboarding/     # Setup awal (start day, akun pertama)
├── core/
│   ├── database/       # Room entities, DAOs, migrations
│   ├── repository/     # FinanceRepository, SyncEngine
│   ├── sync/           # FirestoreRepository, SyncManager, Snapshots
│   ├── export/         # BackupCodec (JSON), CsvExporter, ReportPdfExporter
│   ├── datastore/      # PreferencesManager (DataStore)
│   └── security/       # PinHasher (SHA-256)
├── navigation/         # AppNavigation, bottom nav, deep links
└── ui/theme/           # Aurora Glass design system
```

**Stack**: Kotlin, Jetpack Compose, Room, Firebase Auth/Firestore, DataStore, WorkManager, Material3, MPAndroidChart.

---

## 🔄 Alur Sinkronisasi

| Aksi | Perilaku |
|------|----------|
| **Login pertama** | Jika cloud & lokal keduanya punya data → tampilkan dialog pilih: Gabung / Pakai Cloud / Pakai Lokal |
| **Sinkronkan sekarang** | Kirim **seluruh data lokal** ke cloud (overwrite + hapus dokumen yang sudah dihapus di HP). **Tidak menarik data balik.** |
| **Pulihkan dari cloud** | Ambil data dari cloud → gabung ke lokal (merge, tidak menghapus data lokal yang tidak ada di cloud) |
| **Logout** | Tetap di aplikasi (Settings/Home), hapus kredensial Firebase, sync status reset. Tombol **Masuk** memunculkan Google account picker langsung. |

---

## 🧪 Testing

```bash
# Unit tests
./gradlew test

# Instrumented tests (butuh device/emulator)
./gradlew connectedAndroidTest
```

---

## 📄 Lisensi

Proprietary — KEPENG PRO adalah aplikasi pribadi, tidak untuk distribusi komersial.

---

## 🙏 Credits

- **UI Design**: Aurora Glass system (custom)
- **Fonts**: Plus Jakarta Sans, Inter
- **Icons**: Material Icons
- **Charts**: MPAndroidChart
- **Backend**: Firebase Auth & Firestore

---

**KEPENG PRO v2.0.0** — *Offline-first, zero tracking, data milik Anda sepenuhnya.*