# SenteCheck v2

A fully offline Android app that reads MTN and Airtel Uganda Mobile Money SMS
messages and presents them as clean personal accounting. No backend. No
internet. No account. Everything stays on your device.

Built by [Wandera Ariel](https://github.com/ArielWandera).

---

## What it does

- Parses MTN and Airtel Uganda MoMo SMS automatically
- Shows monthly in/out/net summary with swipeable month navigation
- Ranks who received the most of your money each month
- Full transaction list with search and filtering
- Merchant detail screens with monthly spending charts
- People tracker with send/receive totals
- Loan calculator (flat rate and reducing balance) with full amortisation schedule
- Live capture — notifies you the moment a new transaction arrives
- Biometric lock (fingerprint, face, or PIN) on every launch
- All data encrypted at rest with SQLCipher + Android Keystore

---

## Tech stack

| Layer | Choice |
|-------|--------|
| Language | Kotlin |
| UI | Jetpack Compose + Material3 |
| Database | Room + SQLCipher (encrypted SQLite) |
| Architecture | MVVM + Repository + UseCases (manual DI, no Hilt) |
| SMS access | ContentResolver + BroadcastReceiver |
| Background | WorkManager (backfill), goAsync (live capture) |
| Auth | AndroidX BiometricPrompt |
| Paging | Jetpack Paging 3 |
| Min SDK | API 26 (Android 8.0) |
| Target SDK | API 34 |
| Internet permission | None — intentionally absent |

---

## Project structure

```
app/src/main/java/com/sentecheck/v2/
├── data/
│   ├── db/
│   │   ├── dao/          Room DAOs (TransactionDao, MerchantDao, PersonDao, LoanDao …)
│   │   ├── entity/       Room entities (Transaction, Merchant, Person, Loan …)
│   │   └── AppDatabase.kt
│   ├── parser/           SmsParser.kt — regex patterns ported from v1 Python parser
│   ├── prefs/            SecurePrefs.kt — EncryptedSharedPreferences wrapper
│   └── repository/       SmsRepository.kt, TransactionRepository.kt
├── domain/
│   ├── auth/             AuthRepository stub (no-op in v1)
│   ├── flags/            FeatureFlags — freemium gate (max 5 free people)
│   ├── loan/             LoanCalculator.kt — flat + reducing balance
│   ├── model/            DomainModels.kt — MonthSummary, RankedSpender …
│   ├── remote/           TransactionRemoteDataSource stub (no-op in v1)
│   └── usecase/          GetMonthSummaryUseCase, GetRankedSpendersUseCase
├── export/               CsvExporter.kt
├── navigation/           AppNavigation.kt — Screen sealed class + NavHost
├── notification/         TransactionNotifier.kt — two channels
├── receiver/             SmsReceiver.kt — live capture via BroadcastReceiver
├── security/
│   ├── BiometricLockManager.kt   lock state, 2-min background timeout
│   ├── DatabaseKeyManager.kt     SQLCipher key wrapped in Keystore
│   └── KeystoreManager.kt        AES-GCM Keystore operations
├── ui/
│   ├── common/           Formatters.kt, UiModels.kt
│   ├── dashboard/        DashboardScreen + ViewModel
│   ├── loans/            LoanScreen + ViewModel
│   ├── lock/             LockScreen, NoLockScreenWarning
│   ├── main/             MainScaffold — bottom navigation bar
│   ├── merchants/        MerchantDetailScreen + ViewModel
│   ├── onboarding/       5-screen onboarding flow + shared ViewModel
│   ├── people/           PeopleScreen + ViewModel
│   ├── settings/         SettingsScreen + ViewModel
│   ├── theme/            Color.kt, Theme.kt, Type.kt
│   └── transactions/     TransactionListScreen + ViewModel
├── worker/               BackfillWorker.kt — WorkManager task for bulk import
├── MainActivity.kt       AppCompatActivity — biometric gate + catch-up sync
└── SenteCheckApp.kt      Application class — lazy singletons
```

---

## Building

### Debug APK (for development/testing)

```bash
./gradlew assembleDebug
# output: app/build/outputs/apk/debug/app-debug.apk
```

### Release APK (signed, minified)

1. Copy `keystore.properties.example` to `keystore.properties`
2. Fill in your keystore path and passwords (see *Signing* section below)
3. Run:

```bash
./gradlew assembleRelease
# output: app/build/outputs/apk/release/app-release.apk
```

### Run unit tests

```bash
./gradlew :app:testDebugUnitTest
```

Tests cover: `SmsParser` (all Uganda MTN/Airtel patterns), `LoanCalculator`
(flat + reducing, edge cases, row integrity).

---

## Installing on a device

### Via Android Studio
1. Connect phone via USB, enable USB debugging
2. Run → Run 'app' in Android Studio

### Via ADB (command line)
```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

### Sideloading (no USB)
1. Copy `app-debug.apk` to the phone (WhatsApp, USB drive, etc.)
2. On the phone: Settings → Apps → Special app access → Install unknown apps
3. Enable for the file manager or browser you used to transfer it
4. Open the APK and install

---

## First launch checklist (testing)

Work through these in order on a real MTN/Airtel Uganda device:

### Onboarding
- [ ] Consent screen appears first — "I understand, continue" proceeds, "Exit" closes app
- [ ] SMS permission request explains why (financial SMS only, nothing leaves device)
- [ ] SIM setup detects your SIMs — label each one (MTN MoMo / Airtel Money)
- [ ] Backfill: choose a count (start with 100), progress bar updates, count shown
- [ ] Battery screen: opens system settings for battery optimisation exemption
- [ ] On Samsung: shows Samsung-specific instructions for "Never sleeping apps"

### Biometric lock
- [ ] Lock screen appears on cold launch with "Unlock" button
- [ ] Fingerprint/face/PIN prompt fires immediately on `onStart`
- [ ] After unlock: dashboard loads
- [ ] Background the app for >2 minutes, return — lock screen reappears
- [ ] Background for <2 minutes — stays unlocked

### Dashboard
- [ ] Month selector shows current month
- [ ] IN / OUT / NET totals match your actual MoMo history
- [ ] Left arrow navigates to previous months
- [ ] Ranked spenders list shows merchants with category colours
- [ ] Tapping a merchant opens its detail screen

### Transaction list
- [ ] All transactions listed, newest first
- [ ] Unknown transaction badge shows on tab if any exist
- [ ] Search finds by merchant name and SMS content
- [ ] SIM transfer pairs are labelled "SIM transfer" not counted as spending

### Live capture
- [ ] Receive a real MoMo SMS while the app is backgrounded
- [ ] Notification appears within 2 seconds
- [ ] Open app — new transaction is in the list

### Loans
- [ ] Add a flat rate loan — preview card updates in real time
- [ ] Add a reducing balance loan — monthly payment is lower than flat for same inputs
- [ ] Amortisation table: last row balance is 0
- [ ] "Show full schedule" expands all rows
- [ ] Mark payment: reduces shown balance

### Settings
- [ ] CSV export: warning dialog appears, file downloads, share sheet opens
- [ ] "Delete all my data": requires typing DELETE, then resets to onboarding

---

## Signing

The release keystore lives **outside** the repository at:
```
C:\Users\dell\AndroidStudioProjects\sentecheck-release.jks
```

`keystore.properties` (git-ignored) points to it:
```
storeFile=../../sentecheck-release.jks
storePassword=sentecheck2026
keyAlias=sentecheck
keyPassword=sentecheck2026
```

**Back up `sentecheck-release.jks` immediately** — to a USB drive and a
password manager. Losing the keystore means you can never ship an update
to users who have the installed app. Google Play enforces signature matching
on every update.

To regenerate (only if the original is lost — this breaks updates for existing users):
```bash
keytool -genkey -v -keystore sentecheck-release.jks -alias sentecheck \
        -keyalg RSA -keysize 2048 -validity 10000
```

---

## Updating the app

### Adding new SMS regex patterns
1. Collect the exact real SMS text from a device
2. Add/update the pattern in `SmsParser.kt`
3. Increment `SmsParser.VERSION`
4. `reParseStaleTransactions()` will automatically re-parse old rows on next launch

### Adding a database column
1. Add the field to the Room entity
2. Write a `Migration(from, to)` object in `db/migrations/`
3. Register it in `AppDatabase`
4. **Never** use `fallbackToDestructiveMigration()` — it wipes user data

### Versioning
```
versionName = MAJOR.MINOR.PATCH
versionCode = MAJOR×10000 + MINOR×100 + PATCH
```
Current: `versionName = "1.0.0"`, `versionCode = 10000`

Increment `versionCode` on every APK you distribute. Two APKs with the
same `versionCode` will confuse Android.

---

## Security model

| Concern | How it's handled |
|---------|-----------------|
| Database encryption | SQLCipher with a 256-bit key |
| Key storage | Android Keystore (hardware-backed on most devices) |
| App-level auth | BiometricPrompt — fingerprint, face, or PIN |
| Background timeout | Re-locks after 2 minutes |
| Screenshots | `FLAG_SECURE` — blank in recent apps |
| Backups | `allowBackup="false"`, DB excluded from extraction rules |
| Plaintext HTTP | Blocked by `network_security_config.xml` |
| Sideload credential export | CSV export shows unencrypted-file warning |
| Data deletion right | Settings → Delete all my data (Uganda DPPA 2019) |

---

## Relationship to SenteCheck v1

v1 is a Telegram bot + FastAPI backend for bet tracking.
v2 shares only the SMS regex patterns (ported to Kotlin from `app/services/sms_parser.py`).
Everything else — database, UI, architecture — is new.

v1 repo: https://github.com/ArielWandera/SenteCheck
