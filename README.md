# Kepeng Pro

> **Offline-first personal finance, budget & debt tracker with Aurora Glass UI**

Kepeng Pro is an Android personal finance application built with an offline-first architecture. Track balances across multiple accounts, manage daily transactions, monitor category budgets alongside debt/receivable obligations in one unified view, export backups, and optionally sync across devices via Firebase.

---

## Core Features

| Feature | Description |
|---------|-------------|
| **Multi-Account Management** | Manage multiple wallets/accounts with real-time total balance, daily allowance calculation, and balance hiding. |
| **Transactions** | Fast entry with a custom glass keypad, search & filtering, date grouping, and swipe-to-edit/delete actions. |
| **Merged Budget & Debt Obligations** | Track category budgets (with over-budget alerts) alongside debts, receivables, and installments in a single unified tab. |
| **Reports & Analytics** | Net worth overview, category expense breakdown, 6-month cash flow charts, and PDF/CSV reporting. |
| **JSON/CSV/PDF Export & Import** | Full JSON backup export/import (`BackupCodec`), CSV transaction export, and formatted PDF reports. |
| **PIN Lock & Security** | Application PIN lock (SHA-256 hashed), hide balance toggle, and local-first data storage. |
| **Firebase Cloud Sync** | Optional Google Sign-In with Firebase Auth & Cloud Firestore, first-login conflict resolution (Merge / Use Cloud / Use Local), manual sync, and cloud restore. |
| **Aurora Glass UI** | Dark indigo/magenta/cyan/teal mesh background with optional lava-lamp animation, frosted glass cards, and indigo-to-cyan accents. |

---

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose, Material 3, Aurora Glass custom design system
- **Local Persistence:** Room (SQLite), Jetpack DataStore
- **Cloud & Auth:** Firebase Authentication (Google Sign-In), Cloud Firestore
- **Background Work:** WorkManager
- **Charts:** MPAndroidChart

---

## Architecture

```text
app/src/main/java/...
├── feature/
│   ├── auth/           # Google Sign-In & sync conflict resolution
│   ├── home/           # Dashboard, total balance & daily allowance
│   ├── transaction/    # Transaction list, filters & glass keypad form
│   ├── budget/         # Merged Budgets + Debt/Receivable obligations
│   ├── report/         # Net worth, charts & PDF/CSV export
│   ├── settings/       # Preferences, PIN lock, sync & backup
│   └── onboarding/     # Initial period & first account setup
├── core/
│   ├── database/       # Room entities, DAOs & migrations
│   ├── repository/     # FinanceRepository & SyncEngine
│   ├── sync/           # FirestoreRepository, SyncManager & Snapshots
│   ├── export/         # BackupCodec (JSON), CsvExporter & ReportPdfExporter
│   ├── datastore/      # PreferencesManager (DataStore)
│   └── security/       # PinHasher (SHA-256)
├── navigation/         # AppNavigation, bottom navigation & deep links
└── ui/theme/           # Aurora Glass tokens, colors, shapes & typography
```

---

## Setup Instructions

### Prerequisites

- Android Studio (Ladybug or newer) or JDK 17 + Android SDK
- Android 8.0 (API 26) or higher
- A Firebase project (optional, required for Google Sign-In and Cloud Sync)

### 1. Firebase Setup (`app/google-services.json`)

1. Create a project in the [Firebase Console](https://console.firebase.google.com).
2. Enable **Authentication → Sign-in method → Google**.
3. Create a **Cloud Firestore** database (production mode) and deploy user-scoped security rules:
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
4. Register an Android app in **Project Settings** with package name `com.arudorin.kepengpro` and add your debug/release SHA-1 fingerprints.
5. Download `google-services.json` and place it at:
   ```text
   app/google-services.json
   ```
   > **Note:** Do not commit `app/google-services.json` to version control.

### 2. Release Keystore & Signing Setup

Generate a fresh release keystore **outside the repository** (do not store keystores or secrets inside the repo):

```bash
keytool -genkey -v -keystore ~/kepeng-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
```

Provide signing credentials via environment variables when building a release APK/AAB:

**Linux / macOS:**
```bash
export KEYSTORE_PATH="$HOME/kepeng-release.jks"
export STORE_PASSWORD="your-store-password"
export KEY_PASSWORD="your-key-password"
./gradlew assembleRelease
```

**Windows (PowerShell):**
```powershell
$env:KEYSTORE_PATH = "$HOME\kepeng-release.jks"
$env:STORE_PASSWORD = "your-store-password"
$env:KEY_PASSWORD = "your-key-password"
.\gradlew.bat assembleRelease
```

---

## Build & Test Commands

### Debug Build

**Windows (PowerShell / CMD):**
```powershell
.\gradlew.bat assembleDebug
```

**Linux / macOS:**
```bash
./gradlew assembleDebug
```

### Unit Tests

**Windows (PowerShell / CMD):**
```powershell
.\gradlew.bat testDebugUnitTest
```

**Linux / macOS:**
```bash
./gradlew testDebugUnitTest
```

### Instrumented Tests (requires connected device or emulator)

```bash
./gradlew connectedAndroidTest
```
