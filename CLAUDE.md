# SenteCheck v2 – CLAUDE.md

This file gives full context for every Claude Code session in this project.

---

## What this project is

SenteCheck v2 is a fully offline Android app that reads MTN and Airtel Uganda Mobile Money SMS messages and presents them as clean personal accounting. No backend. No internet. No account. Everything runs on the user's device.

**The user is Wandera Ariel (Ario)** – CS student at IUEA Kampala, Uganda. Developer peer, not a beginner. Be concise and direct.

SMS regex patterns were ported from SenteCheck v1 (Python, `app/services/sms_parser.py` at https://github.com/ArielWandera/SenteCheck). Do not redesign them.

---

## Tech stack

| Layer | Choice |
|-------|--------|
| Language | Kotlin |
| UI | Jetpack Compose |
| Database | Room with SQLCipher (encrypted SQLite) |
| Architecture | MVVM + Repository pattern |
| SMS access | Android ContentResolver + BroadcastReceiver |
| Charts | Vico |
| Min SDK | API 26 (Android 8.0) |
| Target SDK | API 34 |
| Internet permission | NONE – do not add it under any circumstances |

---

## Database schema (current: version 5)

### transactions
| Column | Type | Notes |
|--------|------|-------|
| id | Long PK | autoincrement |
| sms_id | String | original SMS ID – unique index for dedup |
| sim_slot | Int | 0 or 1 |
| raw_body | String? | original SMS text (nullable when user disables storage) |
| amount | Long | UGX whole number – strip decimals |
| type | String | RECEIVED / SENT / MERCHANT_PAYMENT / AIRTIME / WITHDRAWAL / FEE / INTERNAL_TRANSFER / UNKNOWN / LOAN_RECEIVED / LOAN_REPAYMENT |
| merchant_id | Long? | FK → merchants |
| person_id | Long? | FK → people |
| timestamp | Long | Unix ms |
| month_key | String | "2025-03" – computed in EAT (Africa/Kampala) |
| is_internal_transfer | Boolean | default false |
| note | String? | user annotation |
| content_hash | String | SHA-256(amount\|type\|minute_ts\|merchant_raw) – multi-part dedup |
| parser_version | Int | increment SmsParser.VERSION on pattern changes |
| synced_at | Long? | null in v1 |
| device_id | String | UUID on first launch |
| server_id | Long? | null in v1 |
| is_deleted | Boolean | soft delete, false in v1 |
| created_at | Long | Unix ms |

### merchants
| Column | Type | Notes |
|--------|------|-------|
| id | Long PK | |
| raw_sender | String | SMS sender code |
| display_name | String | user-facing name |
| category | String | BETTING / FOOD / TRANSPORT / UTILITIES / SHOPPING / ENTERTAINMENT / BUSINESS / OTHER |
| confirmed | Boolean | true = user confirmed |

### people
| Column | Type | Notes |
|--------|------|-------|
| id | Long PK | |
| name | String | |
| phone_number | String? | normalised to E.164 |
| group_name | String | legacy field – categories now preferred |
| confirmed | Boolean | |

### loans / loan_payments
Loans: id, label, principal (Long UGX), rate (Double), rate_type (FLAT/REDUCING), term_months, start_date, created_at.
Payments: id, loan_id FK, amount_paid, payment_date, note, created_at. Total paid = SUM(amount_paid).

### categories (v5)
id, name, direction (IN/OUT/BOTH), color_hex (#RRGGBB), is_system (system categories can rename/recolour, not delete), sort_order, created_at.
Seeded OUT: Betting #E53935, Food #FB8C00, Transport #1E88E5, Utilities #00897B, Shopping #8E24AA, Entertainment #D81B60, Business #546E7A, Other #90A4AE.
Seeded IN: Salary #43A047, Business Income #0288D1, Transfer #7B1FA2, Gift #F06292, Loan Received #FF8F00, Other Income #78909C.

### transaction_categories / person_categories (v5)
Junction tables (M:N). Composite PK, CASCADE on delete both sides.

### sim_profiles
id, slot (0 or 1), label ("MTN MoMo" / "Airtel Money"), phone_number.

### app_settings
key (PK), value. Keys: last_sync_timestamp, onboarding_complete, db_version.

### user_bundles
User-defined data/voice bundle offers (for bundle insights matching).

---

## SMS parser – IMPORTANT (parser not fully stable)

The parser is built but not fully verified. Do not change patterns without a real SMS sample. Named capture groups map to ParsedTransaction fields.

### Real SMS formats (collected Uganda, March 2026)

**MTN – send to person (out)**
```
Y'ello. You have sent UGX 15,000 to 256700000001, TEST,USER.
Fee:UGX 500.00. Transaction ID:99900000001.
Your Mobile Money balance is now UGX 189,340.27.
```

**MTN – business deduction (out)**
```
Y'ello. DEMO MERCHANT LTD has deducted UGX 89500 at a fee of
UGX 3700 Transaction ID: 99900000002 from your mobile money account.
Message: Merchant Collection. New balance is:UGX 312450.
```

**MTN – cash withdrawal at agent (out)**
```
You have withdrawn UGX 30,000 on 2026-03-25 11:51:59.
Fee: UGX 880, Tax: UGX 85. New balance: UGX 8,642.15.
```

**MTN – deposit from business (in)**
```
You have deposited UGX 25000 from DEMO MERCHANT LTD
on 2026-02-20 11:34:15. New balance: UGX 403820. ID: 99900000003.
```

**MTN – cross-network receive from person (in)**
```
You have received UGX 20000 from Airtel Money on 2026-03-27 23:06:11.
fee:0. Reason: TEST USER , 0700000001. New balance: UGX 87430.
```

**Airtel – cash deposit (in)**
```
CASH DEPOSIT of UGX 55,000 from MTN MOBILE MONEY UGANDA LTD.
Bal UGX 143,210. TID 99900000004.
```

**Airtel – send to person or business (out)**
```
SENT UGX 55,000 to TEST RECIPIENT on 256700000002.
Fee UGX 500.0 Bal UGX 143,210. TID 99900000005.
```

**Airtel – cash withdrawal at agent (out)**
```
WITHDRAWN. TID 99900000006. UGX35,000 with Agent ID: 000000.
Fee UGX 880.Tax UGX 105.Bal UGX 12,890. 07-March-2026 13:23.SUCCESS.
```

**Loan SMS to detect:**
- MTN MoKash: `Your MoKash loan of UGX X has been disbursed to your account` → LOAN_RECEIVED
- Airtel Wewole: `Congratulations! UGX X Wewole loan credited to your Airtel Money` → LOAN_RECEIVED
- Repayment: `Loan repayment of UGX X received. Remaining balance: UGX X` → LOAN_REPAYMENT

### ParsedTransaction
```kotlin
data class ParsedTransaction(
    val amount: Long,           // UGX whole number
    val direction: Direction,   // IN or OUT
    val type: TransactionType,
    val merchantRaw: String?,
    val personName: String?,
    val personPhone: String?,
    val balance: Long?,
    val simSlot: Int,
    val timestamp: Long,
    val rawBody: String
)
```
If no pattern matches but SMS contains "UGX" or "MoMo" → type = UNKNOWN. Never return null.

### Amount parsing rule
Strip commas and decimal part before storing. Use `raw.replace(",", "").toBigDecimal().toLong()`. Never `.toDouble().toLong()` — floating point corrupts large amounts. "45,845.62" → 45845.

### Regex compile rule
Compile all patterns at object level (companion object / top-level val), never inside `parse()`. Recompiling per-call is 1000× slower during backfill.

---

## What's built

All phases complete:
- Room DB v5, SQLCipher, Keystore key management
- Full onboarding (consent, permission, SIM setup, backfill, battery)
- Dashboard (monthly in/out/net, swipe months, ranked spending, SIM filter)
- Transaction list (Paging 3, filters, search, classify bottom sheet)
- Merchant detail (chart, transaction list)
- People screen + person detail (categories, transaction list)
- Loan calculator (flat + reducing, amortisation, payment tracking)
- Insights screen (Fees / Bundles / Spending tabs, donut chart, all-time summary)
- All-time summary screen
- Settings (retention, raw SMS toggle, export CSV, delete all, manage categories, manage merchant categories)
- BroadcastReceiver for live SMS capture
- Biometric lock screen (cold launch + 2-min background timer)
- Category system: `categories`, `transaction_categories`, `person_categories` tables; CategoriesScreen; person category assignment
- MerchantsManageScreen (bulk category reassignment from Settings; preserves per-transaction manual overrides)
- Transaction direct category tagging — category chips in TransactionDetailSheet, persisted to transaction_categories junction
- Reason/Message display in transaction list — contextNote shows "Message:", "Reason:", loan received label, bundle recipient
- Network dot indicators on transaction cards — yellow (MTN), red (Airtel)
- CSV export via FileProvider
- Local crash logger
- WorkManager backfill

**Not yet done / known gaps:**
- SMS parser not fully verified against all real formats above
- Signature tamper detection is a stub (implement before release)
- Baseline Profile not generated
- Coach marks (first-run tooltips)
- App shortcuts
- Bundle type classification needs research: Airtel bundles (gifted + subscription) can be DATA_BUNDLE, VOICE_BUNDLE, or combo. MTN seeded bundles have the same three categories. Current parser uses simple keyword logic (`min` only → VOICE_BUNDLE, else → DATA_BUNDLE). Need real SMS samples for all three types to verify correctness and decide if COMBO needs its own type or best-guess classification.

---

## Navigation

Bottom nav: Home · Transactions · Loans · Settings

Additional routes (no bottom nav): Insights, People, PersonDetail, MerchantDetail, AllTime, Categories, MerchantsManage, Backfill (re-entry), Battery (re-entry).

---

## Security requirements (rules, all implemented)

- **BiometricPrompt**: BIOMETRIC_STRONG OR DEVICE_CREDENTIAL. Prompt on cold launch and on resume after 2+ min background. Never mid-session.
- **No lock screen**: show one-time warning, do not block app. Record in EncryptedSharedPreferences.
- **FLAG_SECURE**: set in every Activity onCreate — blocks screenshots and recent-apps thumbnail.
- **allowBackup=false** + data_extraction_rules.xml excluding DB files.
- **Root detection**: check su paths — warn, do not block. Debuggable release build: non-dismissable block.
- **setInvalidatedByBiometricEnrollment(true)** on Keystore key — new fingerprint invalidates key, force PIN re-auth.
- **EncryptedSharedPreferences** for everything outside Room (device_id, onboarding_complete, prefs, coach marks, etc.).
- **No sensitive logging in release**: gate all Log.d calls with `if (BuildConfig.DEBUG)`.
- **Dependency versions pinned exactly** in build.gradle — no `+` wildcards.
- **ViewModels reset state on onCleared()** — clear StateFlow holding amounts when VM is destroyed.
- **R8 full mode**: `android.enableR8.fullMode=true` in gradle.properties.

---

## Privacy rules – non-negotiable

- No `INTERNET` permission. Ever.
- No analytics, no crash reporting, no third-party SDKs except Room, SQLCipher, Vico, Compose, WorkManager, Paging, Biometric.
- SQLCipher encrypts entire DB. Key in Android Keystore only.
- Uganda DPPA 2019: consent screen before any SMS access. Consent timestamp in EncryptedSharedPreferences. "Delete all my data" in Settings (wipes DB + prefs + Keystore key → resets to onboarding).
- raw_body storage is user-controllable (Settings toggle, default ON).
- CSV export: warn before writing, remind to delete after.

---

## Architecture rules

- MVVM + Repository. Manual DI (constructor injection). No Hilt/Dagger.
- Singletons (AppDatabase, repositories) created in `Application.onCreate()` as `by lazy`.
- ViewModels expose `StateFlow<UiState>` only — never mutable state directly.
- All DB access on `Dispatchers.IO`. Repository functions are `suspend`.
- No business logic in Composables — render state, emit events only.
- Layer: UI → ViewModel → UseCase → Repository → Room DAO.
- Transactions table has sync columns (synced_at, device_id, server_id, is_deleted) ready for v2 cloud sync — unused in v1.
- `NoOpTransactionRemoteDataSource` implements `TransactionRemoteDataSource` interface — swap for Retrofit in v2 without touching ViewModels.
- Room migrations: every schema change needs a `Migration` object in `db/migrations/`. Never `fallbackToDestructiveMigration()` in production.
- Foreign keys enabled via PRAGMA in DB callback. WAL mode enabled.

---

## Coding standards

- `data class` for all models between layers.
- Constants in companion object or top-level `object` — no magic strings inline.
- Parser never throws. Repository functions try/catch DB ops, never crash.
- Loan calculator validates inputs (no divide-by-zero).
- Phone numbers normalised to E.164 Uganda format before storing: `+256XXXXXXXXX`.
- `month_key` computed in `ZoneId.of("Africa/Kampala")` — never device default locale.
- No hardcoded user-visible strings in Composables — use `strings.xml`.
- `window.setFlags(FLAG_SECURE, FLAG_SECURE)` in every Activity.
- Haptic API guard: `HapticFeedbackConstants.CONFIRM/REJECT` require API 30+.
- Tests: SmsParser unit tests against exact SMS strings above. Loan calc unit tests. DAO tests with in-memory DB. No Compose UI tests in v1.

---

## Performance rules

- Indices on transactions: month_key, merchant_id, person_id, timestamp, sms_id (unique).
- Transaction list uses Paging 3 (page size 30) — never load all rows.
- Backfill: batch insert in `database.withTransaction {}`, chunked 100 rows, `Dispatchers.IO`.
- ContentResolver query: filter `body LIKE '%UGX%'` at SQL level, not in Kotlin.
- Regex patterns compiled at object level, not inside parse().
- Chart data computed in ViewModel, not in Composable.
- `@Immutable` on UI model data classes. Stable `key =` on LazyColumn items.
- SQLCipher opens lazily (first access, not app start) to avoid main-thread freeze.
- VACUUM after bulk deletion (Delete all data, auto-retention cleanup).

---

## UI rules (key)

- Dark + light theme, system-following. Dynamic colour disabled.
- Every list screen has an empty state with message and action.
- Every error has a screen with a recovery action — never blank, never crash.
- Amounts: "UGX 1,200,000", no decimals, compact in tight spaces ("UGX 1.2M"). Green incoming, red outgoing.
- Dates: Today/Yesterday/Day-of-week/date depending on age.
- Category colours: Betting #E53935, Food #FB8C00, Transport #1E88E5, Utilities #00897B, Shopping #8E24AA, Entertainment #D81B60, Business #546E7A, Other #90A4AE.
- Dual SIM pill badges on transaction rows (hide if single SIM).
- Freemium gate: max 5 people in free tier (enforced via `LocalFeatureFlags`).
- `adjustResize` + `imePadding()` on bottom sheets with text fields.

---

## Distribution and operations

### Keystore backup – critical
The release keystore (`sentecheck-release.jks`) is the single most critical non-code asset. Loss = cannot ship updates to existing users.
- Store `.jks` in ≥2 offline locations (USB drive, printed export).
- Store passwords in a password manager — never in code or git.
- `sentecheck-release.jks` must be in `.gitignore`.
- Generated with: `keytool -genkey -v -keystore sentecheck-release.jks -alias sentecheck -keyalg RSA -keysize 2048 -validity 10000`

### Build commands
```bash
./gradlew assembleRelease   # APK for sideloading / alpha testing
./gradlew bundleRelease     # AAB for Play Store submission
```
Always test the APK before uploading the AAB. AAB is not directly installable.

### Versioning
```
versionName = MAJOR.MINOR.PATCH
versionCode = MAJOR*10000 + MINOR*100 + PATCH
```
Increment versionCode on every APK that goes to any user. Never two APKs with same versionCode.

### Build variants
- `debug`: no minify, readable
- `staging`: release build type, `applicationIdSuffix ".staging"`, debug signing key — installable alongside production
- `release`: minified, obfuscated, release signed

Always test staging before distributing. Debug builds skip ProGuard and behave differently.

### CI/CD (GitHub Actions)
`.github/workflows/build.yml` runs on push to main:
1. `./gradlew test` — unit tests
2. `./gradlew assembleStaging` — staging APK
3. Upload APK as artifact

### Alpha testing
Distribute APK to 5–10 Uganda MTN/Airtel users (WhatsApp/GitHub Releases) before Play Store. Collect: unknown transaction rate, dashboard correctness, biometric on their device, device model + Android version.

### Dependency CVE review
Run `./gradlew dependencyUpdates` before each release. Check against https://deps.dev or https://ossindex.sonatype.org.

---

## Pre-release checklist

### Uganda DPPA 2019
- [ ] Consent screen before SMS access, timestamp recorded
- [ ] "Delete all my data" implemented and tested (wipes DB + prefs + Keystore key)
- [ ] Data retention policy running on launch (default 2 years)
- [ ] Privacy policy text in-app
- [ ] raw_body toggle in Settings

### OWASP MASVS – Storage
- [ ] SQLCipher encrypting Room DB
- [ ] Keystore storing encryption key
- [ ] EncryptedSharedPreferences for all non-Room storage
- [ ] allowBackup=false in manifest
- [ ] data_extraction_rules.xml excluding DB files
- [ ] No unencrypted sensitive data to external storage (CSV warning implemented)

### OWASP MASVS – Cryptography
- [ ] setInvalidatedByBiometricEnrollment(true) on Keystore key
- [ ] InvalidatedKeyException handled (re-auth with PIN)
- [ ] AES-256 (SQLCipher default + MasterKey.AES256_GCM)

### OWASP MASVS – Authentication
- [ ] BiometricPrompt on cold launch
- [ ] BiometricPrompt on resume after 2+ min
- [ ] DEVICE_CREDENTIAL fallback working
- [ ] No-lock-screen warning shown once and remembered

### OWASP MASVS – Code quality
- [ ] ProGuard/R8 minifyEnabled=true in release
- [ ] proguard-rules.pro protecting Room and SQLCipher
- [ ] No sensitive Logcat in release (BuildConfig.DEBUG gates)
- [ ] All dependency versions pinned exactly
- [ ] Real signature tamper detection implemented (not stub)

### OWASP MASVS – Platform
- [ ] FLAG_SECURE set
- [ ] BroadcastReceiver protected with android:permission="android.permission.BROADCAST_SMS"
- [ ] No implicit Intents exposing transaction data

### Performance (mid-range device: Tecno/Infinix 3GB RAM)
- [ ] Cold start to dashboard < 1.5 seconds
- [ ] Month swipe response < 100ms
- [ ] Backfill 1000 SMS < 8 seconds with progress
- [ ] Transaction list scroll 60fps
- [ ] New SMS → notification < 2 seconds

### Play Store
- [ ] AAB built with `./gradlew bundleRelease`
- [ ] Tested on staging APK first
- [ ] 5+ positive test reports from real Uganda users
- [ ] `android:exported` declared on all receivers/activities
- [ ] Baseline Profile generated (`BaselineProfileRule`)

---

## Landing page (separate task)

Single `index.html`, no frameworks, GitHub Pages. Green (#1a7a4a), mobile-first, Inter font. Sections: Hero + APK download → Demo video → How it works → Features → Privacy → Download CTA → Footer. Open Graph tags for WhatsApp sharing. Full plan in `sentecheck_webpage_video_plan.txt`.
