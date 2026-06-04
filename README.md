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
- Fee efficiency insights — bracket gaps, consolidation savings, fee rate
- Bundle insights — data/voice spend breakdown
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
| Charts | Vico |
| Min SDK | API 26 (Android 8.0) |
| Target SDK | API 34 |
| Internet permission | None — intentionally absent |

---

## System architecture

### Data flow

```
SMS inbox (ContentResolver)          Live SMS (BroadcastReceiver)
           │                                      │
           │  body, simSlot, timestamp            │
           ▼                                      ▼
     ┌─────────────────────────────────────────────────┐
     │               SmsParser.kt                      │
     │  regex matching → ParsedTransaction             │
     │  (never throws, worst case = UNKNOWN / 0)       │
     └───────────────────┬─────────────────────────────┘
                         │ ParsedTransaction
                         ▼
     ┌─────────────────────────────────────────────────┐
     │             SmsRepository.kt                    │
     │  • insertIfNew (dedup by sms_id + content_hash) │
     │  • detectInternalTransfers (cross-SIM pairs)    │
     │  • patchZeroAmountBundles (USSD bundle fix)     │
     │  • syncSince / insertSingle / runBackfill       │
     └───────────────────┬─────────────────────────────┘
                         │ Room entities
                         ▼
     ┌─────────────────────────────────────────────────┐
     │          Room DAO layer (TransactionDao …)      │
     │  suspend queries · PagingSource · Flow          │
     └───────────────────┬─────────────────────────────┘
                         │
           ┌─────────────┴──────────────┐
           ▼                            ▼
  TransactionRepository          Other repositories
  (aggregations, summaries)      (MerchantRepo, PersonRepo …)
           │
           ▼
  UseCases / Domain
  FeeInsightsUseCase
  BundleInsightsUseCase
  GetMonthSummaryUseCase
  ConsistencyCheckUseCase
           │
           ▼
    ViewModels (StateFlow<UiState>)
           │
           ▼
  Compose screens (render only)
```

---

### Database entity-relationship diagram

```
┌──────────────────────────────────────────────────────────────────────────┐
│  transactions                                                            │
├──────────────────────────────────────────────────────────────────────────┤
│ PK  id              Long                                                 │
│     sms_id          String  UNIQUE                                       │
│     sim_slot        Int     (0 or 1)                                     │
│     raw_body        String?                                              │
│     amount          Long    UGX, decimals stripped                       │
│     type            String  RECEIVED|SENT|MERCHANT_PAYMENT|AIRTIME|      │
│                             DATA_BUNDLE|VOICE_BUNDLE|COMBO_BUNDLE|       │
│                             WITHDRAWAL|SAVINGS_DEPOSIT|SAVINGS_WITHDRAWAL│
│                             LOAN_RECEIVED|LOAN_REPAYMENT|UNKNOWN         │
│ FK  merchant_id     Long?   → merchants.id                               │
│ FK  person_id       Long?   → people.id                                  │
│     timestamp       Long    Unix ms                                      │
│     month_key       String  "2026-05" (Africa/Kampala timezone)          │
│     is_internal_transfer Boolean  cross-SIM self-transfer pair           │
│     is_deleted      Boolean soft delete                                  │
│     fee_and_tax     Long?   withdrawal fee + tax                         │
│     balance         Long?   MoMo wallet balance after this txn           │
│     savings_balance Long?   MoKash savings balance                       │
│     note            String? user annotation                              │
│     content_hash    String  SHA-256(amount|type|minute_ts|merchant_raw)  │
│     parser_version  Int                                                  │
│     device_id       String  UUID                                         │
│     synced_at       Long?   null in v1 (ready for v2 cloud sync)         │
│     server_id       Long?   null in v1                                   │
│     created_at      Long    Unix ms                                      │
└──────────────┬───────────────────────────────────────┬───────────────────┘
               │ merchant_id                           │ person_id
               ▼                                       ▼
┌──────────────────────────────┐   ┌────────────────────────────────────────┐
│  merchants                   │   │  people                                │
├──────────────────────────────┤   ├────────────────────────────────────────┤
│ PK  id           Long        │   │ PK  id             Long                │
│     raw_sender   String      │   │     name           String              │
│     display_name String      │   │     phone_number   String? (E.164)     │
│     category     String      │   │     group_name     String              │
│     confirmed    Boolean     │   │     confirmed      Boolean             │
└──────────────────────────────┘   └────────────────────────────────────────┘
         │                                      │
         │ merchant_id                          │ person_id
         │                                      │
         ▼                                      ▼
┌───────────────────────────────────────────────────────┐
│  transaction_categories           (M:N junction)      │
├───────────────────────────────────────────────────────┤
│ PK  transaction_id  Long  → transactions.id  CASCADE  │
│ PK  category_id     Long  → categories.id    CASCADE  │
└───────────────────────────────────────────────────────┘

┌───────────────────────────────────────────────────────┐
│  person_categories                (M:N junction)      │
├───────────────────────────────────────────────────────┤
│ PK  person_id    Long  → people.id       CASCADE      │
│ PK  category_id  Long  → categories.id  CASCADE       │
└───────────────────────────────────────────────────────┘

┌────────────────────────────────────────────────────────┐
│  categories                                            │
├────────────────────────────────────────────────────────┤
│ PK  id          Long                                   │
│     name        String                                 │
│     direction   String  IN | OUT | BOTH                │
│     color_hex   String  #RRGGBB                        │
│     is_system   Boolean (can rename/recolour, not del) │
│     sort_order  Int                                    │
│     created_at  Long                                   │
│                                                        │
│  Seeded OUT: Betting, Food, Transport, Utilities,      │
│             Shopping, Entertainment, Business, Other   │
│  Seeded IN:  Salary, Business Income, Transfer,        │
│             Gift, Loan Received, Other Income          │
└────────────────────────────────────────────────────────┘

┌──────────────────────────────────┐
│  loans                           │
├──────────────────────────────────┤
│ PK  id           Long            │
│     label        String          │
│     principal    Long   UGX      │
│     rate         Double          │
│     rate_type    String FLAT|REDUCING │
│     term_months  Int             │
│     start_date   Long   Unix ms  │
│     created_at   Long            │
└──────────────┬───────────────────┘
               │ loan_id (1:many)
               ▼
┌──────────────────────────────────┐
│  loan_payments                   │
├──────────────────────────────────┤
│ PK  id            Long           │
│ FK  loan_id       Long → loans.id│
│     amount_paid   Long   UGX     │
│     payment_date  Long   Unix ms │
│     note          String?        │
│     created_at    Long           │
└──────────────────────────────────┘

┌──────────────────────────────────┐    ┌──────────────────────────────────┐
│  sim_profiles                    │    │  user_bundles                    │
├──────────────────────────────────┤    ├──────────────────────────────────┤
│ PK  id           Long            │    │ PK  id           Long            │
│     slot         Int  (0 or 1)   │    │     name         String          │
│     label        String          │    │     data_mb      Int?            │
│                  "MTN MoMo"      │    │     voice_min    Int?            │
│                  "Airtel Money"  │    │     price_ugx    Long            │
│     phone_number String?         │    │     validity_days Int?           │
└──────────────────────────────────┘    └──────────────────────────────────┘

┌──────────────────────────────────┐
│  app_settings                    │
├──────────────────────────────────┤
│ PK  key    String                │
│     value  String                │
│                                  │
│  Keys: last_sync_timestamp,      │
│        onboarding_complete,      │
│        db_version                │
└──────────────────────────────────┘
```

**Indices on transactions:** `month_key`, `merchant_id`, `person_id`, `timestamp`, `sms_id` (UNIQUE), `content_hash`.

---

### Project folder structure

```
app/src/main/java/com/sentecheck/v2/
├── data/
│   ├── bundle/           BundleCatalog.kt — known MTN/Airtel bundle offers
│   ├── db/
│   │   ├── dao/          TransactionDao, MerchantDao, PersonDao, LoanDao,
│   │   │                 SimProfileDao, UserBundleDao, CategoryDao
│   │   ├── entity/       Transaction, Merchant, Person, Loan, LoanPayment,
│   │   │                 SimProfile, UserBundle, Category
│   │   ├── migrations/   Migration objects — one per version bump
│   │   └── AppDatabase.kt
│   ├── parser/           SmsParser.kt — all regex patterns + ParsedTransaction
│   ├── prefs/            SecurePrefs.kt — EncryptedSharedPreferences wrapper
│   └── repository/
│       ├── SmsRepository.kt        insert, dedup, detect pairs, patch bundles
│       └── TransactionRepository.kt  aggregations, summaries, paged queries
├── domain/
│   ├── bundle/           BundleInsightsUseCase.kt
│   ├── fee/              FeeInsightsUseCase.kt, FeeTable.kt (bracket tables)
│   ├── flags/            LocalFeatureFlags — freemium gate (max 5 people free)
│   ├── loan/             LoanCalculator.kt — flat + reducing balance
│   ├── model/            DomainModels.kt
│   ├── remote/           TransactionRemoteDataSource (no-op stub for v2)
│   └── usecase/          GetMonthSummaryUseCase, GetRankedSpendersUseCase,
│                         ConsistencyCheckUseCase
├── export/               CsvExporter.kt
├── navigation/           AppNavigation.kt — Screen sealed class + NavHost
├── notification/         TransactionNotifier.kt — two channels
├── receiver/             SmsReceiver.kt — live capture
├── security/
│   ├── BiometricLockManager.kt
│   ├── DatabaseKeyManager.kt     SQLCipher key in Android Keystore
│   └── KeystoreManager.kt
├── ui/
│   ├── alltime/          AllTimeSummaryScreen + ViewModel
│   ├── common/           Formatters.kt, UiModels.kt, shared composables
│   ├── dashboard/        DashboardScreen + ViewModel
│   ├── insights/         InsightsScreen + ViewModel (Fees/Bundles/Spending tabs)
│   ├── loans/            LoanScreen + ViewModel
│   ├── lock/             LockScreen, NoLockScreenWarning
│   ├── main/             MainScaffold — bottom nav
│   ├── merchants/        MerchantDetailScreen, MerchantsManageScreen
│   ├── onboarding/       5-screen flow (consent → permission → SIM → backfill → battery)
│   ├── people/           PeopleScreen, PersonDetailScreen
│   ├── settings/         SettingsScreen + ViewModel
│   ├── theme/            Color.kt, Theme.kt, Type.kt
│   └── transactions/     TransactionListScreen, TransactionDetailSheet
├── worker/               BackfillWorker.kt
├── MainActivity.kt       Biometric gate + catch-up sync on cold launch
└── SenteCheckApp.kt      Application class — lazy DB + repo singletons
```

---

### Key flows

#### Backfill (first launch or re-import)

```
BackfillWorker (WorkManager)
       │  query ContentResolver for SMS body LIKE '%UGX%'
       ▼
SmsParser.parse(body, simSlot, timestamp)
       │  returns ParsedTransaction
       ▼
SmsRepository.insertIfNew()
  dedup: sms_id UNIQUE → skip duplicates
         content_hash → skip near-duplicates
  batch 100 rows inside database.withTransaction{}
       │
       ▼
patchZeroAmountBundles()   ← fix USSD bundle SMSes (no price in body)
       │
       ▼
detectInternalTransfers()  ← pair cross-SIM SENT/RECEIVED within 10-min window
```

#### Live SMS capture

```
SmsReceiver.onReceive()   ← fires on SMS_RECEIVED broadcast
       │
       ▼
smsRepository.insertSingle(body, simSlot, timestamp)
  isMoMoSms() check → skip non-MoMo, skip pre-approval SMSes
  parse → dedup → insert
       │  if new row inserted
       ▼
detectInternalTransfers()  ← re-check recent window
       │
       ▼
TransactionNotifier.notify()  ← notification on live_transactions channel
```

#### Cross-SIM transfer detection

User sends UGX 40,000 from MTN → Airtel. Two SMS arrive: one SENT (slot 0), one RECEIVED (slot 1). Both are the user's own money.

```
For each unmatched SENT (slot A):
   Find RECEIVED (slot B, slot B ≠ slot A)
     where amount == SENT.amount
     and   |timestamp difference| ≤ 10 minutes
     and   RECEIVED.rawBody contains cross-network keyword
           ("Airtel Money" / "MTN Mobile Money" / "from MTN")
     and   RECEIVED.personPhone matches user's own number

   On match:
     UPDATE both rows: is_internal_transfer = 1
     Link via person_id = "Me" person record

Transaction list filter:
  AND NOT (is_internal_transfer = 1 AND type IN ('RECEIVED', 'INTERNAL_TRANSFER'))
  → Shows only the SENT leg, hides the reverse leg and orphaned rows
```

---

### Security model

| Concern | Implementation |
|---------|---------------|
| DB encryption | SQLCipher — AES-256 |
| Key storage | Android Keystore (hardware-backed) |
| Key invalidation | `setInvalidatedByBiometricEnrollment(true)` — new fingerprint forces PIN re-auth |
| Stale DB on data wipe | `hasDatabaseKey()` before `getOrCreateDatabaseKey()`. Fresh key + existing DB file → delete stale file before Room opens (prevents "file is not a database" crash) |
| App auth | `BiometricPrompt` — BIOMETRIC_STRONG OR DEVICE_CREDENTIAL |
| Background timeout | Re-locks after 2 minutes |
| Screenshots | `FLAG_SECURE` on every Activity |
| Backups | `allowBackup="false"` + `data_extraction_rules.xml` excluding DB |
| Prefs storage | `EncryptedSharedPreferences` — same AES key via Keystore |
| Release logs | All `Log.d` gated on `BuildConfig.DEBUG` |
| Internet | `INTERNET` permission absent from manifest |
| Uganda DPPA 2019 | Consent before SMS access · timestamp stored · "Delete all my data" wipes DB + prefs + Keystore key |

---

### SMS parser pattern catalogue

All patterns are `Regex` vals in the `SmsParser` companion object — compiled once at class load, never inside `parse()`.

#### MTN patterns

| Constant | Matches |
|----------|---------|
| `MTN_SENT` | `Y'ello. You have sent UGX X to PHONE, NAME.` |
| `MTN_MERCHANT_DEDUCTION` | `NAME has deducted UGX X at a fee of UGX Y...` |
| `MTN_WITHDRAWAL` | `You have withdrawn UGX X on DATE. Fee: UGX Y, Tax: UGX Z.` |
| `MTN_RECEIVED_FROM_PERSON` | `You have received UGX X from NAME on DATE.` |
| `MTN_RECEIVED_FROM_AIRTEL` | `...from Airtel Money... Reason: NAME, PHONE.` |
| `MTN_DEPOSIT_FROM_BUSINESS` | `You have deposited UGX X from MERCHANT on DATE.` |
| `MTN_BUNDLE_LOADED_WORTH` | `Bundle loaded worth UGX X/-.` |
| `MTN_ADJUSTMENT` | `An adjustment has been made and X UGX has been added...` |
| `MTN_REFUND` | `Hello, MERCHANT has successfully refunded X UGX...` |
| `MTN_MOKASH_LOAN_RECEIVED` | `Your MoKash loan of UGX X has been disbursed...` |
| `MTN_MOKASH_LOAN_REPAID` | `Confirmed. Loan of UGX. X repaid from Momo...` |
| `MTN_MOKASH_DEDUCTION` | MoKash savings deposit (money leaves MoMo) |
| `MTN_MOKASH_WITHDRAWAL` | MoKash savings withdrawal (money enters MoMo) |

#### Airtel patterns

| Constant | Matches |
|----------|---------|
| `AIRTEL_CASH_DEPOSIT` | `CASH DEPOSIT of UGX X from MTN MOBILE MONEY UGANDA LTD.` |
| `AIRTEL_SENT` | `SENT UGX X to NAME on PHONE.` |
| `AIRTEL_WITHDRAWAL` | `WITHDRAWN. TID X. UGXY with Agent ID: Z.` |
| `AIRTEL_RECEIVED_PERSON` | `RECEIVED UGX X from NAME PHONE.` |
| `AIRTEL_RECEIVED_PERSON_ALT` | `RECEIVED UGX X from PHONE,NAME,...` |
| `AIRTEL_BEERAKO` | `PAID.TID X. UGX X to MERCHANT...` |
| `AIRTEL_CARD_LOAD` | `Your card *XXXX has been loaded with UGX X.` |
| `AIRTEL_WEWOLE_LOAN` | `Congratulations! UGX X Wewole loan credited...` |

#### Pre-approval skip
Any body containing both `"My Approvals"` and `"allow payment"` → immediately returns `UNKNOWN, amount=0` before any pattern runs.

#### Amount rule
`raw.replace(",", "").toBigDecimal().toLong()` — never `.toDouble()`. Floating point corrupts amounts above ~9 million UGX.

---

## Building

### Debug APK

```bash
./gradlew assembleDebug
# output: app/build/outputs/apk/debug/app-debug.apk
```

### Staging APK (release build, debug signing)

```bash
./gradlew assembleStaging
```

### Release APK

```bash
./gradlew assembleRelease
```

### Play Store AAB

```bash
./gradlew bundleRelease
```

Always test the staging APK on a real device before uploading the AAB. AAB is not directly installable.

### Unit tests

```bash
./gradlew :app:testDebugUnitTest
```

Covers: `SmsParser` (all Uganda MTN/Airtel formats, Airtel card load, pre-approval skip, amount edge cases, phone normalisation), `LoanCalculator`, `FeeTable`.

### Instrumented tests (device or emulator required)

```bash
./gradlew :app:connectedDebugAndroidTest
```

Covers: `TransactionDao` (soft delete, internal transfer filter on all three paged queries, sum exclusions, balance rows, unknown count), `MigrationTest`.

---

## Updating the app

### Adding a new SMS pattern

1. Collect the exact real SMS text from a device
2. Add the `Regex` constant in `SmsParser` companion object (NOT inside `parse()`)
3. Add `tryXxx()` function and wire it into the `parse()` chain
4. Add a `SmsParserTest` case using the real SMS text
5. Increment `SmsParser.VERSION` before shipping — triggers `reParseStaleTransactions()` on next launch

### Adding a database column

1. Add the field to the Room entity
2. Write `Migration(from, to)` in `db/migrations/`
3. Register it in `AppDatabase.addMigrations()`
4. Bump `AppDatabase.DATABASE_VERSION`
5. Never use `fallbackToDestructiveMigration()` — it wipes user data

### Versioning

```
versionName = MAJOR.MINOR.PATCH
versionCode = MAJOR×10000 + MINOR×100 + PATCH
```

Increment `versionCode` on every APK distributed. Two APKs with the same `versionCode` will confuse Android.

---

## Installing on device

```bash
# USB
adb install app/build/outputs/apk/debug/app-debug.apk

# Wireless (Android 11+)
adb connect <ip>:<port>
adb install app-debug.apk
```

---

## Signing

The release keystore lives outside the repository. `keystore.properties` (git-ignored) points to it. Back it up to a USB drive and a password manager — losing it means you can never publish an update to existing users.

---

## Relationship to SenteCheck v1

v1 is a Telegram bot + FastAPI backend. v2 shares only the SMS regex patterns (ported from `app/services/sms_parser.py`). Everything else is new.

v1 repo: https://github.com/ArielWandera/SenteCheck
