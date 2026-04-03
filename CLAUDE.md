# SenteCheck v2 – CLAUDE.md

This file gives full context for every Claude Code session in this project.
Read it completely before writing any code.

---

## What this project is

SenteCheck v2 is a fully offline Android app that reads MTN and Airtel Uganda
Mobile Money SMS messages and presents them as clean personal accounting.

It is a companion product to SenteCheck v1 (a betting-specific tracker with a
Telegram bot and Railway backend). v2 is for the general public – anyone who
wants to understand their MoMo spending. No backend. No internet. No account.
No Telegram required. Everything runs on the user's device.

**The user is Wandera Ariel (Ario)** – CS student at IUEA Kampala, Uganda.
He built v1 from scratch and understands the full stack. Treat him as a
developer peer, not a beginner. Be concise and direct.

---

## Relationship to v1

SenteCheck v1 lives at: https://github.com/ArielWandera/SenteCheck

The ONLY asset shared between v1 and v2 is the SMS regex logic.
The v1 Python parser (app/services/sms_parser.py) contains tested, real-world
regex patterns collected from actual Uganda MTN and Airtel SMS in March 2026.
Port these patterns to Kotlin – do not redesign them.

Everything else (database, UI, architecture) is new and specific to v2.

---

## Tech stack

| Layer | Choice |
|-------|--------|
| Language | Kotlin |
| UI | Jetpack Compose |
| Database | Room with SQLCipher (encrypted SQLite) |
| Architecture | MVVM + Repository pattern |
| SMS access | Android ContentResolver (content://sms/inbox) + BroadcastReceiver |
| Charts | Vico |
| Min SDK | API 26 (Android 8.0) |
| Target SDK | API 34 |
| Internet permission | NONE – do not add it under any circumstances |

---

## Database schema

### transactions
```
id              Long        PK autoincrement
sms_id          String      original SMS ID from inbox (for deduplication)
sim_slot        Int         0 or 1
raw_body        String      original SMS text
amount          Long        UGX whole number – strip decimals from SMS before storing
type            String      RECEIVED / SENT / MERCHANT_PAYMENT / AIRTIME /
                            WITHDRAWAL / FEE / INTERNAL_TRANSFER / UNKNOWN /
                            LOAN_RECEIVED / LOAN_REPAYMENT
merchant_id     Long?       FK → merchants (nullable)
person_id       Long?       FK → people (nullable)
timestamp       Long        Unix ms
month_key       String      format "2025-03" – computed in EAT (Africa/Kampala)
is_internal_transfer Boolean default false
note            String?     optional user note
content_hash    String      SHA-256 of (amount|type|minute_ts|merchant_raw) – for multi-part SMS dedup
parser_version  Int         version of SmsParser that produced this row – increment on pattern changes
synced_at       Long?       null in v1 – Unix ms when synced to backend (v2)
device_id       String      UUID generated on first launch – identifies this device (v2 sync)
server_id       Long?       null in v1 – assigned by backend on sync (v2)
is_deleted      Boolean     false in v1 – soft delete for sync conflict resolution (v2)
created_at      Long        Unix ms
```

### merchants
```
id              Long        PK autoincrement
raw_sender      String      original SMS sender code (e.g. "PEGASUS AGG")
display_name    String      user-facing name (e.g. "Betway Uganda")
category        String      BETTING / FOOD / TRANSPORT / UTILITIES /
                            SHOPPING / ENTERTAINMENT / BUSINESS / OTHER
confirmed       Boolean     true = user confirmed, false = auto-detected
```

### people
```
id              Long        PK autoincrement
name            String
phone_number    String?
group_name      String      FAMILY / FRIENDS / BUSINESS / OTHER
```

### loans
```
id              Long        PK autoincrement
label           String      user-given name (e.g. "SACCO loan March")
principal       Long        UGX
rate            Double      annual interest rate as decimal (e.g. 0.24 for 24%)
rate_type       String      FLAT or REDUCING
term_months     Int         total loan duration
start_date      Long        Unix ms
created_at      Long        Unix ms
```
Do NOT add `paid_so_far` – use loan_payments table instead.

### loan_payments
```
id              Long        PK autoincrement
loan_id         Long        FK → loans (cascade delete)
amount_paid     Long        UGX
payment_date    Long        Unix ms
note            String?     e.g. "partial", "penalty", "early payoff"
created_at      Long        Unix ms
```
Total paid = `SELECT SUM(amount_paid) FROM loan_payments WHERE loan_id = ?`
This correctly handles irregular payments, early payoff, penalties, and
gives a full payment history with dates.

### sim_profiles
```
id              Long        PK autoincrement
slot            Int         0 or 1
label           String      e.g. "MTN MoMo" or "Airtel Money"
phone_number    String
```

### app_settings
```
key             String      PK
value           String
```
Key entries: `last_sync_timestamp`, `onboarding_complete`, `db_version`

---

## SMS parser – port from v1

The v1 Python parser has been tested against real Uganda SMS. Port each
pattern directly to Kotlin. Named capture groups map to ParsedTransaction
fields. Do not change the patterns without a real SMS sample to test against.

### Real SMS formats (collected Uganda, March 2026)

**MTN – send to person (out)**
```
Y'ello. You have sent UGX 2,000 to 256750066399, ESTELLA,WANDERA.
Fee:UGX 100.00. Transaction ID:39528486017.
Your Mobile Money balance is now UGX 45,845.62.
```

**MTN – business deduction (out)**
```
Y'ello. ELIA INVESTMENTS LIMITED has deducted UGX 10000 at a fee of
UGX 550 Transaction ID: 39528094560 from your mobile money account.
Message: Merchant Collection. New balance is:UGX 4946.
```

**MTN – cash withdrawal at agent (out)**
```
You have withdrawn UGX 25,000 on 2026-03-25 11:51:59.
Fee: UGX 880, Tax: UGX 125. New balance: UGX 28,945.62.
```

**MTN – deposit from business (in)**
```
You have deposited UGX 650000 from ELIA INVESTMENTS LIMITED
on 2026-02-20 11:34:15. New balance: UGX 786818. ID: 38690154516.
```

**MTN – cross-network receive from person (in)**
```
You have received UGX 40000 from Airtel Money on 2026-03-27 23:06:11.
fee:0. Reason: ESTELLA WANDERA , 0750066399. New balance: UGX 47946.
```

**Airtel – cash deposit (in)**
```
CASH DEPOSIT of UGX 2,000 from MTN MOBILE MONEY UGANDA LTD.
Bal UGX 278,767. TID 143779280993.
```

**Airtel – send to person or business (out)**
```
SENT UGX 40,000 to ARIEL EMMANUEL WANDERA on 256778556703.
Fee UGX 500.0 Bal UGX 276,767. TID 143779125168.
```

**Airtel – cash withdrawal at agent (out)**
```
WITHDRAWN. TID 142289013602. UGX25,000 with Agent ID: 234328.
Fee UGX 880.Tax UGX 125.Bal UGX 458,402. 07-March-2026 13:23.SUCCESS.
```

### ParsedTransaction data class
```kotlin
data class ParsedTransaction(
    val amount: Long,           // UGX, whole number
    val direction: Direction,   // IN or OUT
    val type: TransactionType,
    val merchantRaw: String?,   // raw sender or name from SMS
    val personName: String?,    // if identified as person
    val personPhone: String?,
    val balance: Long?,         // post-transaction balance if present
    val simSlot: Int,
    val timestamp: Long,
    val rawBody: String
)
```

If no pattern matches but the SMS contains "UGX" or "MoMo" keywords,
return type = UNKNOWN. Never return null – always return something.

### Amount parsing – strip decimals before storing
MTN SMS sometimes includes decimals in balances and amounts:
"Your Mobile Money balance is now UGX 45,845.62"
The `amount` column is `Long` (whole UGX). Strip decimals and commas before storing:

```kotlin
fun parseAmount(raw: String): Long {
    // Remove commas, then drop anything after the decimal point
    return raw.replace(",", "").toBigDecimal().toLong()
}
// "45,845.62" → 45845
// "2,000"    → 2000
// "650000"   → 650000
```

Apply `parseAmount()` to every captured group before constructing ParsedTransaction.
Never use `.toDouble().toLong()` – floating point rounding can corrupt large amounts.

### Loan-related SMS to detect (add to parser)
```
MTN MoKash: "Your MoKash loan of UGX X has been disbursed to your account"
Airtel Wewole: "Congratulations! UGX X Wewole loan credited to your Airtel Money"
Repayment: "Loan repayment of UGX X received. Remaining balance: UGX X"
```
These should be typed as LOAN_RECEIVED or LOAN_REPAYMENT.

---

## Features and build order

### Phase 1 – Foundation (build first, nothing else works without this)
1. Room entities + DAOs for all tables above
2. SQLCipher setup – encryption key generated on first launch, stored in Android Keystore
3. SmsParser.kt – port all patterns from v1, add loan patterns
4. Unit tests for SmsParser against the exact SMS strings above
5. SmsRepository.kt – queries ContentResolver, runs parser, deduplicates by sms_id, inserts to DB

### Phase 2 – Onboarding
1. Welcome screen
2. SMS permission request screen (explain clearly: "messages never leave this phone")
3. SIM setup – detect SIMs, let user label each one (MTN MoMo / Airtel / Data Only)
4. Backfill screen – let user choose how far back to import (100 / 500 / 1000 / All)
   Show estimated count, progress bar during import
5. Battery optimisation screen – open directly to system settings via
   ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS

### Phase 3 – Core UI
1. Dashboard screen (home):
   - Current month in/out/net at top
   - Swipe left/right to change month
   - Ranked outgoing list (who got most money this month)
   - Toggle: All | Money In | Money Out
2. Transaction list screen – full list, newest first, with filters
3. Merchant detail screen – total spent, monthly chart, all transactions
4. People screen – list of tagged people, add/edit

### Phase 4 – Loan Calculator
Standalone screen accessible from bottom nav or Settings.

**Flat rate loan:**
```
Monthly payment = (Principal + Principal × Rate × Term) / Term
Total repayable = Principal × (1 + Rate × Term)
```

**Reducing balance loan:**
```
Monthly payment = Principal × (Rate/12) / (1 - (1 + Rate/12)^-Term)
Each month: interest = remaining_balance × (Rate/12)
            principal_portion = monthly_payment - interest
            remaining_balance -= principal_portion
```

Show: monthly payment, total interest, total repayable, full amortisation schedule.
Store loan in loans table. Record payments in loan_payments table (user taps "Mark payment
made" – inserts a row; total paid = SUM of loan_payments for that loan_id).

### Phase 5 – Live capture + Polish
1. BroadcastReceiver for new SMS – parse and insert immediately, show notification
2. On every app open: check SMS inbox since last_sync, insert any missed messages
3. Export to CSV (Downloads folder, no internet needed)
4. Settings screen: SIM management, re-run backfill, export, battery optimisation shortcut

---

## Navigation structure

Bottom nav – 4 items:
1. Home (Dashboard)
2. Transactions
3. Loans
4. Settings

Settings contains: SIM profiles, merchant list, export, re-run backfill,
battery optimisation, about/privacy (text only, no URL needed).

---

## Security requirements

### App-level access control
The app handles financial transaction history. It must lock itself when not
in active use. Use Android's built-in BiometricPrompt – no custom PIN screen needed.

Android handles the fallback chain automatically:
- Phone has fingerprint – uses fingerprint
- Phone has face unlock – uses face unlock
- Phone has no biometrics but has a PIN/pattern/password – asks for that instead
- Phone has no lock screen at all – warn the user once, do not block the app

This means the app reuses whatever the user already set up on their phone.
No separate SenteCheck password. No extra friction.

**When to prompt:**
- On every cold launch (app not in memory)
- When app returns from background after more than 2 minutes
- Never mid-session while user is actively using the app

**Implementation:**
```kotlin
// Use AndroidX Biometric library
// BIOMETRIC_STRONG OR DEVICE_CREDENTIAL = fingerprint/face OR phone PIN/pattern/password
// Android picks whichever is available on that specific device
val promptInfo = BiometricPrompt.PromptInfo.Builder()
    .setTitle("SenteCheck")
    .setSubtitle("Verify your identity to continue")
    .setAllowedAuthenticators(
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL
    )
    .build()
```

If the device has no lock screen at all, show a one-time warning:
"Your phone has no screen lock. Your financial data is unprotected.
Set a PIN or fingerprint in phone Settings."
Do not block the app – just warn once and remember the warning was shown
in app_settings so it never appears again.

### Backup prevention
Add to AndroidManifest.xml to prevent transaction data appearing in
device backups or Android Auto Backup:
```xml
android:allowBackup="false"
android:dataExtractionRules="@xml/data_extraction_rules"
```
data_extraction_rules.xml should exclude all database files.

### Screenshot prevention
Prevent the app appearing in the recent apps thumbnail and block screenshots:
```kotlin
// In every Activity's onCreate:
window.setFlags(
    WindowManager.LayoutParams.FLAG_SECURE,
    WindowManager.LayoutParams.FLAG_SECURE
)
```
This stops someone casually screenshotting financial data and means
the recent apps view shows a blank screen instead of transaction amounts.

### Root and tamper detection
On a rooted phone the Android Keystore is weaker and SQLCipher's key could
theoretically be extracted. On debug/tampered APKs the app could be instrumented.

Add these checks on every launch, before the biometric prompt:

```kotlin
object SecurityCheck {
    fun isDeviceSecure(context: Context): SecurityStatus {
        val isRooted = checkRooted()
        val isDebuggable = (context.applicationInfo.flags and
            ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val isTampered = checkSignature(context)
        return SecurityStatus(isRooted, isDebuggable, isTampered)
    }

    private fun checkRooted(): Boolean {
        val paths = arrayOf("/system/app/Superuser.apk", "/sbin/su",
            "/system/bin/su", "/system/xbin/su", "/data/local/xbin/su")
        return paths.any { File(it).exists() }
    }

    private fun checkSignature(context: Context): Boolean {
        // Compare APK signature against known release signature hash
        // Returns true if signature does not match (tampered)
        // Implement with PackageManager.GET_SIGNING_CERTIFICATES
        return false // stub – implement before release
    }
}
```

On rooted device: show a warning dialog – "Your device is rooted. Financial
data may be less secure." – but do NOT block the app. User's choice.
On debuggable/tampered build in production: block with a non-dismissable alert.

### Memory protection
When app goes to background, sensitive UI state should be cleared from memory.
In your ViewModels, reset any StateFlow holding transaction amounts to empty
state on `onCleared()` or when the lifecycle moves to STOPPED.

Never log amounts, balances, or phone numbers in production builds:
```kotlin
// Use BuildConfig to gate all sensitive logging
if (BuildConfig.DEBUG) {
    Log.d(TAG, "Transaction amount: $amount")
}
// In release builds this line is compiled out entirely
```

### EncryptedSharedPreferences – required
Any data stored outside Room must use Jetpack EncryptedSharedPreferences.
Never use plain SharedPreferences for any app data – it writes unencrypted
XML to the filesystem readable by anyone with file access.

```kotlin
val masterKey = MasterKey.Builder(context)
    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
    .build()

val prefs = EncryptedSharedPreferences.create(
    context,
    "sentecheck_secure_prefs",
    masterKey,
    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
)
```
Use this for: device_id, onboarding_complete, last_sync_timestamp,
security warning shown flag, and any other non-DB app state.

### Biometric key invalidation – critical
Without this, someone who steals the phone and enrolls their own fingerprint
can bypass biometric auth entirely. Set this flag when generating the
SQLCipher key in Android Keystore:

```kotlin
val keyGenParameterSpec = KeyGenParameterSpec.Builder(
    KEY_ALIAS,
    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
)
    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
    .setUserAuthenticationRequired(true)
    .setInvalidatedByBiometricEnrollment(true)  // ← critical line
    .build()
```

When a new fingerprint is enrolled, the key is automatically invalidated.
On next launch, detect the InvalidatedKeyException, prompt the user with
their device PIN/password to re-derive the key, and generate a new key.

### ProGuard/R8 obfuscation – required for release builds
Without obfuscation, the APK can be decompiled and your encryption scheme
read in plain class names. Enable in app/build.gradle:

```gradle
buildTypes {
    release {
        minifyEnabled true
        shrinkResources true
        proguardFiles getDefaultProguardFile('proguard-android-optimize.txt'),
                      'proguard-rules.pro'
    }
    debug {
        minifyEnabled false  // keep readable during development
    }
}
```

Add to proguard-rules.pro – protect Room entities and SQLCipher:
```
-keep class net.sqlcipher.** { *; }
-keep class androidx.room.** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase { *; }
```

### Raw SMS data minimization – decision required before first commit
Storing the full raw SMS body (`raw_body`) retains names, phone numbers,
and personal data beyond what the parser extracts. This conflicts with the
data minimization principle under Uganda DPPA 2019.

Decision made: store raw_body encrypted (SQLCipher handles this) but make
it deletable independently. Add a user-facing toggle in Settings:
"Store original SMS text – lets you re-parse if formats change" (default ON).
When OFF, raw_body is set to null after successful parsing. This gives
technically-aware users control while keeping the default safe for most.

### Consent screen – Uganda DPPA 2019 legal requirement
Reading SMS is processing personal data under Uganda's Data Protection and
Privacy Act 2019. Explicit informed consent is legally required before any
SMS access is requested. This is non-negotiable.

Build a consent screen as the very first screen (before SMS permission):
- What the app reads: mobile money SMS only, filtered by keywords
- What is stored: transaction amounts, merchant names, timestamps, optionally raw SMS
- What is NOT done: no data leaves the device, no server, no account
- User rights: can delete all data at any time via Settings → Delete all data
- Two buttons: "I understand, continue" and "Exit"
- Record consent timestamp in EncryptedSharedPreferences

Do not proceed to SMS permission request until consent is given.

### Clear all data – DPPA right to erasure
Uganda DPPA gives users the legal right to erasure of their personal data.
Settings must include a "Delete all my data" option that:
1. Shows a confirmation dialog ("This permanently deletes all transactions,
   merchants, people, and loans. This cannot be undone.")
2. Wipes the entire Room database
3. Clears all EncryptedSharedPreferences
4. Deletes the Keystore key
5. Resets the app to first-launch state (consent screen shows again)

### Data retention policy
Data must not accumulate indefinitely. Add to Settings:
"Auto-delete transactions older than: 1 year / 2 years / 3 years / Never"
Default: 2 years. Run the cleanup on every app launch after the backfill check.
Store the user's choice in EncryptedSharedPreferences.

### CSV export security
The Downloads folder is readable by other apps. Exporting financial data
there moves it from an encrypted database into an unencrypted plain text file.

Before writing the export file:
1. Show a dialog: "This file will be saved unencrypted to your Downloads
   folder and may be readable by other apps. Continue?"
2. After export, show the file path and a reminder: "Delete this file when
   you no longer need it."

Consider offering app-private storage export as an alternative (only
accessible via Android's file picker, not by other apps directly).

### Dependency version pinning
Pin all third-party library versions exactly in build.gradle – no `+` or
`latest.release` wildcards. A supply chain attack on a compromised library
version bypasses all app-level security.

```gradle
// Good – exact version pinned
implementation "net.zetetic:android-database-sqlcipher:4.5.4"

// Bad – resolves to unknown future version
implementation "net.zetetic:android-database-sqlcipher:4.+"
```

Review dependency versions before every release against known CVEs at
https://deps.dev or https://ossindex.sonatype.org

### What you do NOT need in v1
- Login/registration – there is no server, no account
- Encryption of individual fields – SQLCipher encrypts the whole DB
- Certificate pinning – no network calls yet (see architecture section below)
- Session tokens – not applicable yet

---

## Required AndroidManifest.xml permissions and receiver declaration

### Permissions
```xml
<!-- SMS access – core functionality -->
<uses-permission android:name="android.permission.READ_SMS" />
<uses-permission android:name="android.permission.RECEIVE_SMS" />

<!-- Notifications (Android 13+) -->
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />

<!-- Haptic feedback -->
<uses-permission android:name="android.permission.VIBRATE" />

<!-- Battery optimization exemption request -->
<uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" />

<!-- NEVER add INTERNET – it must not appear anywhere in this file -->
```

### BroadcastReceiver declaration
From Android 12 (API 31), every BroadcastReceiver that receives external
system broadcasts MUST declare `android:exported`. SMS_RECEIVED is a system
broadcast – without `exported="true"` the receiver is silently ignored on
API 31+ devices. This is the most common reason the app would appear to work
on an old phone but not a new one.

```xml
<receiver
    android:name=".receiver.SmsReceiver"
    android:exported="true"
    android:permission="android.permission.BROADCAST_SMS">
    <intent-filter android:priority="999">
        <action android:name="android.provider.Telephony.SMS_RECEIVED" />
    </intent-filter>
</receiver>
```

The `android:permission="android.permission.BROADCAST_SMS"` attribute ensures
only the system SMS service can trigger this receiver – no other app can
spoof an SMS_RECEIVED intent to inject fake transactions.

### compileSdk and targetSdk
```gradle
android {
    compileSdk = 34
    defaultConfig {
        minSdk = 26
        targetSdk = 34
    }
}
```

---

## Privacy rules – non-negotiable

- No `INTERNET` permission in AndroidManifest.xml. Ever.
- No analytics, no crash reporting, no third-party SDKs except Room, SQLCipher, Vico, Compose.
- SQLCipher encrypts the entire database. Key lives in Android Keystore only.
- Privacy policy text (display in-app, no external link needed for v1):
  "SenteCheck reads your SMS messages to detect mobile money transactions.
   All data is stored encrypted on your device. Nothing is transmitted
   to any server. SenteCheck has no internet access by design."

---

## Freemium gate (soft, v1)

Free tier: up to 5 saved people in the People table.
When user tries to add a 6th, show a soft paywall screen.
Do not implement payment processing in v1 – just the gate and a
"Coming soon" message. Payment via MoMo will be added in v2.

---

## Architecture – designed for future internet features

The app is offline-only in v1 but the architecture must support adding cloud
sync, user accounts, and a backend in v2 without rewriting the core logic.
The way to do this is a strict layered architecture with stub remote sources
built in from day one.

**None of the stubs below add any attack surface in v1.** They are Kotlin
interfaces and no-op classes. No network socket is ever opened. No data
leaves the device. The stubs only become active when `INTERNET` permission
is explicitly added in a future version.

### Layer structure

```
UI (Compose screens)
        ↕  events / state
ViewModels (StateFlow<UiState>)
        ↕  calls
UseCases (one class per business operation)
        ↕  calls
Repositories (coordinate local + remote)
        ↕                    ↕
LocalDataSource        RemoteDataSource  → no-op stub in v1
(Room DAOs)            (real Retrofit in v2)
```

**Why UseCases:** They contain the business logic (e.g. GetMonthSummaryUseCase,
DetectInternalTransfersUseCase). When you add internet features, the UseCase
decides whether to fetch from remote or use local cache – the ViewModel never
changes.

**Why stub RemoteDataSource:** Define the interface now, implement as no-op.
When v2 adds a backend, swap the no-op for Retrofit. Repository, UseCase,
and ViewModel are untouched.

```kotlin
// Define the contract now
interface TransactionRemoteDataSource {
    suspend fun syncTransactions(since: Long): List<TransactionDto>
    suspend fun pushTransaction(transaction: TransactionDto): Boolean
}

// v1 implementation – does absolutely nothing, returns empty results
class NoOpTransactionRemoteDataSource : TransactionRemoteDataSource {
    override suspend fun syncTransactions(since: Long) = emptyList<TransactionDto>()
    override suspend fun pushTransaction(transaction: TransactionDto) = true
}
// v2 adds: class RetrofitTransactionRemoteDataSource(api: SenteCheckApi) : ...
```

### Sync metadata – add to transactions table from day one

Cheap to add now, expensive to add later (would require migrating every row):

```
synced_at   Long?   null = not synced yet. Unix ms when synced. Null in all v1 rows.
device_id   String  UUID generated once on first launch. Identifies this device.
server_id   Long?   null until backend assigns one. Null in all v1 rows.
is_deleted  Boolean soft delete flag for conflict resolution. false in all v1 rows.
```

These columns sit unused in the encrypted database. No data leaves the device.
When cloud sync is added in v2, the migration is trivial – no backfill needed.

### Auth layer stub

No login in v1 but define the interface so future code has a clean slot to fill:

```kotlin
interface AuthRepository {
    suspend fun getCurrentUser(): LocalUser   // always returns local user in v1
    suspend fun isAuthenticated(): Boolean    // always true in v1
    suspend fun getAuthToken(): String?       // always null in v1
}

data class LocalUser(
    val deviceId: String,
    val displayName: String = "You",
    val isRemoteAccount: Boolean = false     // false in all v1 users
)
```

### Network security config – prepare now, costs nothing

Create `res/xml/network_security_config.xml` even though there's no network yet:

```xml
<?xml version="1.0" encoding="utf-8"?>
<network-security-config>
    <base-config cleartextTrafficPermitted="false">
        <trust-anchors>
            <certificates src="system" />
        </trust-anchors>
    </base-config>
</network-security-config>
```

This actually improves v1 security – it blocks cleartext HTTP if any
third-party library accidentally tries to make a plain HTTP call.
When internet is added in v2, certificate pinning goes here. No other
file needs to change.

### What changes in v2 vs what stays the same

**Changes:**
- Add `INTERNET` permission to manifest
- Implement `RetrofitTransactionRemoteDataSource`
- Implement `RemoteAuthRepository` with real login
- Add certificate pinning to network_security_config.xml

**Does not change – zero rewrite needed:**
- All ViewModels
- All UseCases
- All Room entities and DAOs
- All Compose screens
- SMS parser
- Loan calculator
- Biometric auth flow

---

## Coding standards and testing

### Testing rules
Every non-trivial piece of logic must have a unit test before moving on.
Do not skip tests to go faster – a broken parser or wrong loan calculation
is worse than a missing feature.

**What must be tested:**

| Component | Test type | Notes |
|-----------|-----------|-------|
| SmsParser.kt | Unit tests | Test every pattern against the exact real SMS strings in this file. Also test edge cases: extra spaces, different capitalisation, missing balance field. |
| Loan calculations | Unit tests | Test flat rate and reducing balance against manually verified numbers. Test edge cases: 1-month loan, 0% rate, very large principal. |
| Internal transfer detection | Unit tests | Test matching logic with same amount + within 5 min window, and non-matching cases. |
| Month aggregation queries | DAO tests | Use Room's in-memory database (no SQLCipher needed for tests). Assert totals, rankings, empty months. |
| SmsRepository deduplication | Unit/integration | Insert same sms_id twice – assert only one row in DB. |

**Test file locations:**
- `app/src/test/` – pure JVM unit tests (parser, loan calc, detection logic)
- `app/src/androidTest/` – instrumented tests (Room DAO tests using in-memory DB)

**Never test:**
- Compose UI in v1 (too slow, too fragile for early development)
- The ContentResolver SMS query (requires real device – test manually)

### Error handling
- Parser never throws – always returns a ParsedTransaction, worst case with type = UNKNOWN
- Repository functions use try/catch around DB operations, log errors to Logcat, never crash the app
- Loan calculator never divides by zero – validate inputs before calculating
- If SQLCipher fails to open (wrong key / corrupted DB) – show a clear error screen, do not silently crash

### Kotlin style
- Use `data class` for all models passed between layers
- ViewModels expose `StateFlow<UiState>` – never expose mutable state directly
- Repository functions are `suspend` – all DB access runs on `Dispatchers.IO`
- No business logic in Composables – they only render state and emit events
- Constants go in a companion object or top-level `object`, never magic strings inline

### Room migrations
- Every schema change needs a Migration object – never use `fallbackToDestructiveMigration()` in production builds
- Migration files go in `db/migrations/` with clear names: `Migration_1_2.kt`
- Test migrations with `MigrationTestHelper` before deploying

### Dependency injection
- Use manual DI for v1 (pass dependencies through constructors) – no Hilt/Dagger until the project is stable
- AppDatabase and repositories are singletons created in `Application.onCreate()`

### Git commits
- Commit after each working feature or test suite, not at the end of the day
- Commit message format: `Add SmsParser unit tests` / `Fix reducing balance calculation` / `Add loan screen UI`
- Never commit a broken build
- Do NOT add Co-Authored-By or any Claude/AI credit lines to commit messages

---

## Performance requirements

### Database indices – define on every entity
Without indices, queries do full table scans. As transaction count grows
(months of MoMo history) this becomes noticeably slow.

Required indices on the `transactions` table:
```kotlin
@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["month_key"]),           // dashboard monthly queries
        Index(value = ["merchant_id"]),          // merchant detail screen
        Index(value = ["person_id"]),            // people detail screen
        Index(value = ["timestamp"]),            // time-range queries
        Index(value = ["sms_id"], unique = true) // deduplication – must be unique
    ]
)
```

Required indices on `known_merchants`:
```kotlin
@Entity(
    tableName = "known_merchants",
    indices = [Index(value = ["raw_sender"])]   // lookup during every parse
)
```

### Transaction list – Paging 3, not loading all rows
A user with 2 years of MoMo history has 500–2000 transactions. Loading all
into memory at once wastes RAM and makes the list slow to open.

Use Jetpack Paging 3:
```kotlin
// DAO
@Query("SELECT * FROM transactions ORDER BY timestamp DESC")
fun getTransactionsPaged(): PagingSource<Int, Transaction>

// Repository
fun getTransactions(): Flow<PagingData<Transaction>> =
    Pager(PagingConfig(pageSize = 30, prefetchDistance = 10)) {
        transactionDao.getTransactionsPaged()
    }.flow

// ViewModel
val transactions = repository.getTransactions()
    .cachedIn(viewModelScope)
```

Page size of 30 means the first 30 rows load instantly. User scrolls to
get more – each page loads in the background before they reach it.

### Backfill – batch insert, background thread, progress reporting
Never insert rows one at a time in a loop. Never run on the main thread.

```kotlin
// Parse all SMS first, then insert in a single transaction
suspend fun runBackfill(limit: Int): Flow<BackfillProgress> = flow {
    val smsList = querySmsInbox(limit)           // one ContentResolver call
    val parsed = smsList
        .filter { isMoMoSms(it.body) }
        .map { sms -> parser.parse(sms) }        // CPU work on Default dispatcher

    emit(BackfillProgress(found = parsed.size, inserted = 0))

    // Single DB transaction – vastly faster than N individual inserts
    database.withTransaction {
        parsed.chunked(100).forEachIndexed { chunkIndex, chunk ->
            transactionDao.insertAll(chunk)       // batch insert
            emit(BackfillProgress(
                found = parsed.size,
                inserted = (chunkIndex + 1) * 100
            ))
        }
    }
}.flowOn(Dispatchers.IO)   // entire flow runs on IO thread
```

Chunking into 100-row batches balances memory and speed. A single
`database.withTransaction {}` block is 10–50x faster than individual inserts.

### ContentResolver query – filter at source, not in Kotlin
Never fetch all SMS and filter in Kotlin. Filter at the query level:

```kotlin
fun querySmsInbox(since: Long): List<RawSms> {
    val projection = arrayOf("_id", "address", "body", "date", "subscription_id")
    val selection = "date > ? AND body LIKE '%UGX%'"  // pre-filter at DB level
    val selectionArgs = arrayOf(since.toString())
    val sortOrder = "date DESC"

    return contentResolver.query(
        Uri.parse("content://sms/inbox"),
        projection,     // only request columns you need – never null/SELECT *
        selection,
        selectionArgs,
        sortOrder
    )?.use { cursor ->
        buildList {
            while (cursor.moveToNext()) { add(cursor.toRawSms()) }
        }
    } ?: emptyList()
}
```

The `body LIKE '%UGX%'` pre-filter at the SQL level eliminates non-MoMo
SMS before they ever reach Kotlin. On a phone with 10,000 SMS this makes
a significant difference.

### Regex – compile once at object level, never inside functions
If regex patterns are created inside the parse function they are recompiled
on every call. With 1000 SMS in a backfill this means 1000 compilations.

```kotlin
// WRONG – recompiles on every parse() call
fun parse(body: String): ParsedTransaction {
    val pattern = Regex("you have sent UGX\\s+(?<amount>[\\d,]+)")  // ← bad
    ...
}

// CORRECT – compiled once when the object is loaded
object SmsParser {
    private val MTN_SENT = Regex(
        "you have sent UGX\\s+(?<amount>[\\d,]+(?:\\.\\d+)?).*" +
        "balance is now UGX\\s+(?<balance>[\\d,]+(?:\\.\\d+)?)",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    // all other patterns here at object level

    fun parse(body: String): ParsedTransaction { ... }
}
```

### BroadcastReceiver – goAsync() for safe background work
Android kills a BroadcastReceiver after 10 seconds if onReceive() hasn't
returned. Parsing + DB insert can exceed this on a slow device.

```kotlin
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()  // tell Android we need more time

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val messages = getMessagesFromIntent(intent)
                messages.forEach { sms ->
                    val parsed = SmsParser.parse(sms.messageBody)
                    if (parsed.type != TransactionType.UNKNOWN_NON_MOMO) {
                        repository.insert(parsed)
                        showTransactionNotification(context, parsed)
                    }
                }
            } finally {
                pendingResult.finish()  // must always be called
            }
        }
    }
}
```

### SQLCipher – open off the main thread
SQLCipher key derivation on first open takes 200–500ms. On the main
thread this causes a visible freeze on launch.

```kotlin
// In Application.onCreate() – initialise lazily, off main thread
class SenteCheckApp : Application() {
    val database: AppDatabase by lazy {
        // This block executes on first access, not at app startup
        Room.databaseBuilder(this, AppDatabase::class.java, "sentecheck.db")
            .openHelperFactory(SupportFactory(getEncryptionKey()))
            .build()
    }
}
```

The ViewModel accesses the database only when needed (not at app start),
so the key derivation happens in the background while the auth screen is
showing – invisible to the user.

### Compose performance – stable types and lazy keys
Without these, the entire transaction list recomposes on any state change.

```kotlin
// Mark data classes as stable so Compose knows when to skip recomposition
@Immutable
data class TransactionUiModel(
    val id: Long,
    val amount: String,      // pre-formatted "UGX 10,000" – format in ViewModel
    val merchant: String,
    val category: TransactionCategory,
    val dateLabel: String    // pre-formatted "Today, 11:32 PM"
)

// Use stable keys in LazyColumn so rows are not destroyed and recreated on scroll
LazyColumn {
    items(
        items = transactions,
        key = { transaction -> transaction.id }  // ← stable key
    ) { transaction ->
        TransactionRow(transaction)
    }
}
```

Pre-format amounts and dates in the ViewModel (once), not in the
composable (on every recomposition).

### ViewModel – derivedStateOf for computed values
```kotlin
// WRONG – recomputes totalOut on every state emission
val totalOut = transactions.value.filter { it.direction == OUT }.sumOf { it.amount }

// CORRECT – only recomputes when transactions actually changes
val totalOut by derivedStateOf {
    transactions.value.filter { it.direction == OUT }.sumOf { it.amount }
}
```

### Chart data – compute in ViewModel, not in composable
Vico chart data must be built in the ViewModel and passed as stable state.
Never compute chart entries inside a composable – it runs on every frame.

```kotlin
// ViewModel
val chartEntries: StateFlow<List<FloatEntry>> = monthlyTotals
    .map { totals -> totals.mapIndexed { i, t -> entryOf(i.toFloat(), t.amount.toFloat()) } }
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

// Composable – just renders, never computes
val entries by viewModel.chartEntries.collectAsStateWithLifecycle()
Chart(entries = entries)
```

### Baseline Profile – 30–40% faster startup
Jetpack Compose apps without a Baseline Profile compile hot code paths
at runtime on first launch. This makes the first open feel slow.

Add to `app/src/main/baseline-prof.txt`:
```
# Compose core
HSPLandroidx/compose/runtime/ComposerImpl;->**(**)**
HSPLandroidx/compose/ui/platform/**;->**(**)**
# Your critical screens
HSPLcom/sentecheck/v2/ui/dashboard/**;->**(**)**
HSPLcom/sentecheck/v2/data/SmsParser;->**(**)**
```

Generate properly using `BaselineProfileRule` in your benchmark module
before release. This is a one-time setup that ships with the APK.

### Room – WAL mode for concurrent reads
Write-Ahead Logging allows reads and writes to happen simultaneously.
Without it, a backfill write blocks the UI from reading data.

```kotlin
Room.databaseBuilder(context, AppDatabase::class.java, "sentecheck.db")
    .openHelperFactory(SupportFactory(key))
    .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)  // ← add this
    .build()
```

### R8 full mode – smaller APK, faster startup
Beyond security obfuscation, R8 full mode aggressively removes dead code
and optimises bytecode. Add to `gradle.properties`:
```
android.enableR8.fullMode=true
```
Expect 10–20% APK size reduction and measurably faster cold start.

### Performance budget – targets to test against
Before each release, verify these on a mid-range device (not a flagship):

| Metric | Target |
|--------|--------|
| Cold start to dashboard | < 1.5 seconds |
| Month swipe response | < 100ms |
| Backfill 1000 SMS | < 8 seconds with progress shown |
| Transaction list scroll | 60fps, no jank |
| Search results appear | < 300ms after typing stops |
| New SMS → notification | < 2 seconds from SMS arrival |

Test on a mid-range device (Tecno or Infinix, 3GB RAM) – not just a
flagship Samsung. Your actual users will have lower-end hardware.

---

## UI/UX requirements

### Empty states – required for every list screen
A blank screen feels broken. Every screen that can have no data must have
a designed empty state with an icon, message, and a next-action button.

| Screen | Empty state message | Action |
|--------|--------------------|----|
| Dashboard (no transactions) | "No transactions yet. Make sure the app has SMS permission and a MoMo SMS has arrived." | Open Settings |
| Transaction list (filtered, no results) | "No transactions in [month]." | Clear filter |
| Merchants (none classified) | "No merchants yet. They appear here as transactions arrive." | – |
| People (none added) | "No people added yet." | Add person button |
| Loans (none added) | "No loans tracked. Tap + to add one." | Add loan button |
| Search (no results) | "No results for '[query]'." | – |

### Loading states
Define skeleton screens (grey placeholder shapes, not spinners) for:
- Dashboard on app open while DB queries run
- Transaction list while filtering
- Backfill progress: show a progress bar with count ("Importing 347 of 1,000 messages...")
- Loan amortisation schedule generation

Never show a blank screen while data is loading – always show a skeleton
or progress indicator within 100ms of the user action.

### Error states with recovery paths
Every error must have a screen with a clear message and a single action.
Never crash. Never show a blank screen.

| Error | Message | Recovery action |
|-------|---------|-----------------|
| SMS permission revoked | "SenteCheck needs SMS access to work. You revoked permission." | Button: "Re-grant permission" → opens app settings |
| Biometric fails 3 times | "Too many failed attempts." | Button: "Use device PIN instead" |
| Database fails to open | "Could not open secure storage. This may happen after an OS update." | Button: "Reset app" (with warning) |
| Biometric key invalidated (new fingerprint enrolled) | "Your security credentials changed. Please verify with your PIN to continue." | PIN prompt |
| No lock screen set | One-time warning banner: "No screen lock detected. Your financial data is unprotected. Set a PIN in Settings." | Button: "Open phone settings" |

### Unknown merchant flow
When transactions with type=UNKNOWN exist the user must be made aware.
Do not silently accumulate unknown transactions.

- Show a badge count on the Transactions bottom nav item: red dot with count
- At the top of the Transaction list, show a dismissable banner:
  "3 transactions need labelling" with a "Review" button
- On each unknown transaction row, show a yellow "?" badge
- When user taps an unknown transaction, show a bottom sheet:
  "Who is [SENDER NAME]?" with a text field for display name and
  category picker – not a separate screen, stays in context
- After classifying, show a brief snackbar: "Got it. Future payments from
  [NAME] will be labelled automatically." with an Undo button (5 seconds)

### Dark mode – required
The app must support both light and dark themes, following the system setting.
Define two complete colour sets in your theme:

Light theme:
- Background: #F5FAF7
- Surface: #FFFFFF
- Primary: #1a7a4a
- On-primary: #FFFFFF
- Text primary: #1A1A1A
- Text secondary: #666666
- Error: #B00020

Dark theme:
- Background: #0F1F17
- Surface: #1A2E22
- Primary: #4CAF80  (lighter green – #1a7a4a fails contrast on dark bg)
- On-primary: #000000
- Text primary: #F0F0F0
- Text secondary: #AAAAAA
- Error: #CF6679

Use MaterialTheme with dynamic color disabled (dynamic color ignores your
green palette on Android 12+).

### Accessibility
- Every image and icon must have a contentDescription
- Every interactive element must have a minimum touch target of 48×48dp
- Verify WCAG AA contrast ratio (4.5:1 for normal text, 3:1 for large text)
  for both light and dark themes – use https://webaim.org/resources/contrastchecker
- All text must scale with system font size (use sp units, never dp for text)
- Do not convey information by colour alone – always pair colour with text or icon
  (e.g. incoming = green + upward arrow, not just green)
- Test with TalkBack enabled before every release

### Number and date formatting

Amounts:
- Always prefix with "UGX " (with space)
- Use comma thousands separator: UGX 1,200,000 not UGX 1200000
- For very large amounts use compact notation in tight spaces: UGX 1.2M
- Never show decimals for UGX (whole numbers only)
- Incoming (positive) amounts: green text, no sign or + sign
- Outgoing (negative) amounts: red text, − prefix

Dates on transaction rows:
- Same day: "Today, 11:32 PM"
- Yesterday: "Yesterday, 3:15 PM"
- This week: "Monday, 3:15 PM"
- Older: "27 Mar, 3:15 PM"
- Different year: "27 Mar 2025"

Month selector on dashboard: "March 2026" – full month name, 4-digit year.

### Haptic feedback
Use haptic feedback for financial confirmations to make actions feel real:
- Classifying a merchant: light tick (HapticFeedbackConstants.CONFIRM)
- Marking a loan payment: medium tick (HapticFeedbackConstants.CONFIRM)
- Deleting data: strong tick (HapticFeedbackConstants.REJECT)
- Long press on transaction: standard long-press feedback (built-in)

### Onboarding progress indicator
The 5-screen onboarding must show a step indicator so users know where they are.
Use a simple dot indicator or "Step 2 of 5" text below the heading.
Back button must be visible and functional on screens 2–5.
"Skip" must be available on the Battery Optimisation screen (screen 5) only.

### Undo after classification
Immediately after a user classifies a merchant (via the bottom sheet), show
a snackbar at the bottom of the screen:
"ELIA INVESTMENTS LIMITED → Business. Undo?"
The snackbar stays visible for 5 seconds. If tapped, revert the classification
and re-show the bottom sheet. If dismissed or timeout, commit permanently.

### Confirmation dialogs for destructive actions
Every destructive action needs a confirmation dialog with specific text:

Delete a single transaction:
- Title: "Delete this transaction?"
- Body: "UGX 10,000 to ELIA INVESTMENTS on 27 Mar. This cannot be undone."
- Buttons: "Cancel" | "Delete"

Delete a person:
- Title: "Remove [NAME]?"
- Body: "Their transactions will remain but will no longer be linked to this person."
- Buttons: "Cancel" | "Remove"

Delete all data (Clear all data in Settings):
- Title: "Delete everything?"
- Body: "This permanently removes all transactions, merchants, people, loans, and settings. The app will reset to first launch. This cannot be undone."
- Type the word DELETE to confirm (extra friction for irreversible action)
- Buttons: "Cancel" | "Delete everything" (red, only enabled after typing)

### Notification design
BroadcastReceiver sends a notification on new transaction detected.

- Channel name: "Transactions" – user can mute this channel in phone settings
- Channel importance: IMPORTANCE_LOW (no sound – the MoMo SMS itself already made sound)
- Notification text: "UGX 10,000 from ELIA INVESTMENTS recorded"
- Tap action: opens transaction detail screen directly (not just the app)
- Group notifications if multiple arrive quickly – show "3 new transactions recorded"
- Do NOT send a notification for transactions discovered during backfill –
  only for live BroadcastReceiver captures

### Dual SIM visual distinction
On transaction rows and in the dashboard, show which SIM a transaction
came from using a subtle pill badge:
- SIM 1 label (e.g. "MTN"): yellow pill, dark text
- SIM 2 label (e.g. "Airtel"): red pill, white text
- Labels come from the user's sim_profiles setup in onboarding
- Show on transaction rows, merchant detail, and people detail
- Hide if user only has one active MoMo SIM (no need for distinction)

### Loan amortisation table UX
A 3-year loan has 36 rows. A 5-year loan has 60 rows.
Do not show all rows by default – it overwhelms users.

Structure:
- Top: summary card (monthly payment, total interest, total repayable)
- Below: next 3 upcoming payments shown by default
- "Show full schedule" expandable section with all rows
- Each row: Month N | Payment UGX X | Principal UGX X | Interest UGX X | Remaining UGX X
- Highlight the current month row in the expanded table
- Paid months shown with a green checkmark

### Month navigation
- Swipe left = go back one month, swipe right = go forward (up to current month)
- Cannot swipe past the current month (future months have no data)
- Cannot swipe past the earliest month with a transaction
- At the boundary, the swipe gesture is blocked with a subtle bounce animation
- Tap the month label ("March 2026") to open a month/year picker for
  jumping directly to any month that has data

### Category visual treatment
Each merchant category must have a distinct colour and icon for fast scanning:

| Category | Colour | Icon |
|----------|--------|------|
| BETTING | Red #E53935 | 🎲 |
| FOOD | Orange #FB8C00 | 🍔 |
| TRANSPORT | Blue #1E88E5 | 🚗 |
| UTILITIES | Teal #00897B | ⚡ |
| SHOPPING | Purple #8E24AA | 🛍️ |
| ENTERTAINMENT | Pink #D81B60 | 🎬 |
| BUSINESS | Dark grey #546E7A | 💼 |
| OTHER | Light grey #90A4AE | ○ |

Show as a small coloured pill on transaction rows. Show as a larger chip
on the merchant detail screen. Filter chips on the transaction list use
these same colours.

### First-time use coach marks
After onboarding completes and the dashboard loads for the first time,
show one-time coach marks (tooltips with dimmed background):

1. Point at the month label: "Swipe left and right to browse months"
2. Point at the ranked list: "This shows who received the most of your money"
3. Point at the toggle bar: "Switch between all transactions, money in, and money out"

Coach marks are shown once only. Record in EncryptedSharedPreferences:
`coach_marks_shown = true`. Never show again after that.

### Tablet and large screen support
On screens wider than 600dp, use a two-pane layout:
- Left pane: transaction list (fixed width ~360dp)
- Right pane: transaction detail or merchant detail

This does not need to be built in v1 but the navigation architecture
must support it – use Jetpack Navigation with NavigationSuiteScaffold
so the two-pane layout can be added without restructuring navigation.

---

## What NOT to build in v1

- Kenya M-Pesa or Tanzania Vodacom SMS patterns
- Cloud sync or web dashboard
- Actual payment processing for premium
- Play Store submission flow
- Multi-language support (English only)
- Any network request of any kind

---

## Landing page (separate task, after app works)

Single `index.html` file. No frameworks. Hosted on GitHub Pages.
Design: green (#1a7a4a primary), mobile-first, Inter font.
Sections: Hero with APK download → Demo video → How it works →
Features → Privacy statement → Download CTA → Footer.
Open Graph tags for WhatsApp preview sharing.
Full plan is in `sentecheck_webpage_video_plan.txt` in this repo.

---

## Pre-release security and compliance checklist

Do not release publicly until every item below is checked.

### Uganda DPPA 2019
- [ ] Consent screen shown before any SMS access
- [ ] Consent timestamp recorded
- [ ] "Delete all my data" option in Settings implemented and tested
- [ ] Data retention policy implemented (default 2 years)
- [ ] Privacy policy text displayed in-app (no external URL needed)
- [ ] raw_body storage is user-controllable

### OWASP MASVS – Storage
- [ ] SQLCipher encrypting the Room database
- [ ] Android Keystore storing the encryption key
- [ ] EncryptedSharedPreferences used for all non-Room storage
- [ ] allowBackup=false in manifest
- [ ] data_extraction_rules.xml excluding DB files
- [ ] No sensitive data written to external storage unencrypted (CSV warning implemented)

### OWASP MASVS – Cryptography
- [ ] setInvalidatedByBiometricEnrollment(true) set on Keystore key
- [ ] InvalidatedKeyException handled gracefully (re-auth with PIN)
- [ ] AES-256 used (SQLCipher default and MasterKey.AES256_GCM)

### OWASP MASVS – Authentication
- [ ] BiometricPrompt on cold launch
- [ ] BiometricPrompt on resume after 2+ minutes background
- [ ] DEVICE_CREDENTIAL fallback working on non-biometric devices
- [ ] No-lock-screen warning shown once and remembered

### OWASP MASVS – Code quality
- [ ] ProGuard/R8 minifyEnabled=true in release build
- [ ] proguard-rules.pro protecting Room and SQLCipher classes
- [ ] No sensitive data in Logcat in release builds (BuildConfig.DEBUG gates)
- [ ] All dependency versions pinned exactly
- [ ] Real tamper/signature detection implemented (not stub)

### OWASP MASVS – Platform
- [ ] FLAG_SECURE set (no screenshots, blank in recent apps)
- [ ] BroadcastReceiver for SMS not exported unnecessarily (android:exported=false where possible)
- [ ] No implicit Intents exposing transaction data to other apps

---

## Relationship summary

| | SenteCheck v1 | SenteCheck v2 |
|---|---|---|
| Purpose | Betting tracker | General MoMo accounting |
| Backend | FastAPI + Railway | None |
| Database | PostgreSQL (cloud) | Room + SQLCipher (on-device) |
| Interface | Telegram bot | Native Android (Compose) |
| Internet | Required | Forbidden |
| Users | Bettors (Ario + future) | Anyone with MTN/Airtel Uganda |
| Shared asset | – | SMS regex patterns (ported) |

---

## Senior engineering details

### WorkManager for background backfill
The BroadcastReceiver's `goAsync()` approach works for single live SMS (fast).
But backfill (importing 1000+ SMS) can take 5–30 seconds. Use WorkManager
for the backfill so it survives process death, screen-off, and the OS killing
the app to reclaim memory.

```kotlin
class BackfillWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        return try {
            val limit = inputData.getInt("limit", 500)
            smsRepository.runBackfill(limit).collect { progress ->
                setProgress(workDataOf("inserted" to progress.inserted, "found" to progress.found))
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}

// Enqueue from ViewModel/onboarding – one-time, keep only if not already running
val request = OneTimeWorkRequestBuilder<BackfillWorker>()
    .setInputData(workDataOf("limit" to selectedLimit))
    .build()
WorkManager.getInstance(context).enqueueUniqueWork(
    "backfill",
    ExistingWorkPolicy.KEEP,  // do not re-enqueue if already running
    request
)
```

Observe progress in the backfill screen via `WorkManager.getWorkInfoByIdLiveData()`.

### Multi-part SMS deduplication via content_hash
Some MoMo SMS are long and arrive as 2–3 concatenated parts. The SMS inbox
may store them as separate rows before they're merged. Deduplication by
`sms_id` alone may miss this – two partial messages have different IDs but
are the same transaction.

Add a `content_hash` column to the transactions table:
```
content_hash  String   SHA-256 of (amount + type + timestamp_rounded_to_minute + merchant_raw)
```

On insert, check for an existing row with the same content_hash within a
±60-second window. If found, skip insertion. This catches multi-part duplicates
and also prevents duplicate notifications if the BroadcastReceiver fires twice
(which Android allows in some OEM implementations).

```kotlin
// Round timestamp to nearest minute before hashing
val minuteTs = (timestamp / 60_000L) * 60_000L
val hash = sha256("$amount|$type|$minuteTs|$merchantRaw")
```

### Phone number normalization to E.164
Phone numbers appear in SMS in many formats: `0750066399`, `256750066399`,
`+256750066399`, `0750 066 399`. These all refer to the same person.
If you store them as-is, the same contact appears 4 times in the People list.

Normalize all phone numbers to E.164 Uganda format before storing:
```kotlin
fun normalizeUgandaPhone(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return when {
        digits.startsWith("256") && digits.length == 12 -> "+$digits"
        digits.startsWith("0") && digits.length == 10   -> "+256${digits.drop(1)}"
        digits.length == 9                               -> "+256$digits"
        else -> raw  // unrecognized format – store as-is
    }
}
```

Apply normalization in SmsParser before setting `personPhone`. Apply again
when user types a phone number in the People screen.

### Subscription_id to SIM slot index
The SMS ContentResolver returns `subscription_id` (a logical ID assigned by
the OS that can be any integer). This is NOT the same as SIM slot (0 or 1).
Use `SubscriptionManager.getSlotIndex(subscriptionId)` to convert:

```kotlin
val subscriptionManager = context.getSystemService(SubscriptionManager::class.java)
val slotIndex = subscriptionManager.getSlotIndex(subscriptionId)
// slotIndex is 0 or 1 – use this to populate sim_slot on Transaction
```

On a single-SIM phone `getSlotIndex` may return `INVALID_SIM_SLOT_INDEX (-1)`.
Handle this: store slot = 0 as the default. Never crash on -1.

### Parser version tracking and retroactive re-parse
When SMS patterns are improved (new format added, bug fixed), old transactions
parsed with the old parser become inaccurate. Without version tracking, there
is no way to know which rows need re-parsing.

Add `parser_version` (Int) to the transactions table.
Increment `SmsParser.VERSION` whenever patterns change (start at 1).

On app startup after an upgrade:
```kotlin
// In SmsRepository, after DB opens
suspend fun reParseStaleTransactions(currentVersion: Int) {
    val stale = transactionDao.getByParserVersion(lessThan = currentVersion)
    stale.forEach { txn ->
        val reparsed = SmsParser.parse(txn.rawBody)
        transactionDao.update(txn.copy(
            type = reparsed.type,
            amount = reparsed.amount,
            merchantRaw = reparsed.merchantRaw,
            parserVersion = currentVersion
        ))
    }
}
```

Only triggers when `parser_version < SmsParser.VERSION`. No-op on normal launches.

### Keystore key loss – recovery path
Android Keystore keys can be lost if the user clears all app data, performs a
factory reset, or (in rare cases) after some OEM OS updates. On next launch,
`getEncryptionKey()` throws `KeyStoreException`.

This is a recoverable situation – the encrypted database is unreadable without
the key, so the user must reset the app. Handle this explicitly:

```kotlin
try {
    val key = getEncryptionKey()
    openDatabase(key)
} catch (e: KeyStoreException) {
    // Key is gone – database is permanently unreadable
    showKeyLossScreen()  // "Your encryption key was lost. Data must be reset."
}
```

The key loss screen must:
1. Explain what happened in plain language
2. Offer only one option: "Reset app" (delete DB + prefs, restart onboarding)
3. NOT offer a "Recover data" option – there is no recovery without the key
4. This is distinct from biometric key invalidation (new fingerprint enrolled),
   which is recoverable via PIN re-auth

### Database integrity and foreign key enforcement
SQLite does not enforce foreign keys by default. Room does not enable them
by default either. Without enforcement, orphaned rows accumulate silently
(e.g. a transaction pointing to a deleted merchant).

Enable in the database builder:
```kotlin
Room.databaseBuilder(context, AppDatabase::class.java, "sentecheck.db")
    .openHelperFactory(SupportFactory(key))
    .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
    .addCallback(object : RoomDatabase.Callback() {
        override fun onOpen(db: SupportSQLiteDatabase) {
            db.execSQL("PRAGMA foreign_keys = ON")
        }
    })
    .build()
```

Run an integrity check on first open after an upgrade:
```kotlin
override fun onOpen(db: SupportSQLiteDatabase) {
    db.execSQL("PRAGMA foreign_keys = ON")
    if (BuildConfig.DEBUG) {
        val cursor = db.query("PRAGMA integrity_check")
        cursor.use {
            if (it.moveToFirst() && it.getString(0) != "ok") {
                Log.e("DB", "Integrity check failed: ${it.getString(0)}")
            }
        }
    }
}
```

### Internal transfer false-positive prevention
When a user sends money from MTN to Airtel (or vice versa), both SMS arrive
within seconds: one "SENT UGX X" on SIM 0 and one "RECEIVED UGX X" on SIM 1.
This is an internal transfer and must NOT be counted as spending + income –
that would double the numbers on the dashboard.

Detection logic:
```kotlin
// Run after every insert, or as a batch job on app open
suspend fun detectInternalTransfers() {
    val window = 5 * 60 * 1000L  // 5 minutes in ms
    val unmatched = transactionDao.getUnflaggedTransactions()

    unmatched.forEach { txn ->
        if (txn.type == SENT || txn.type == RECEIVED) {
            val counterpart = transactionDao.findCounterpart(
                amount = txn.amount,
                direction = if (txn.type == SENT) RECEIVED else SENT,
                otherSlot = if (txn.simSlot == 0) 1 else 0,
                withinMs = window,
                aroundTimestamp = txn.timestamp
            )
            if (counterpart != null) {
                transactionDao.markBothAsInternalTransfer(txn.id, counterpart.id)
            }
        }
    }
}
```

Mark both rows `is_internal_transfer = true`. Exclude them from all
dashboard totals and spending calculations. Show them in the transaction
list with a special "Transfer between SIMs" label – do not hide them entirely.

### FileProvider for CSV export
On Android 7+, passing a `file://` URI to another app (e.g. Files app,
email client) causes a `FileUriExposedException` and the share fails silently.
Use `FileProvider` to get a safe `content://` URI instead.

In `AndroidManifest.xml`:
```xml
<provider
    android:name="androidx.core.content.FileProvider"
    android:authorities="${applicationId}.fileprovider"
    android:exported="false"
    android:grantUriPermissions="true">
    <meta-data
        android:name="android.support.FILE_PROVIDER_PATHS"
        android:resource="@xml/file_provider_paths" />
</provider>
```

`res/xml/file_provider_paths.xml`:
```xml
<paths>
    <external-files-path name="exports" path="exports/" />
</paths>
```

When sharing the CSV:
```kotlin
val file = File(context.getExternalFilesDir("exports"), "sentecheck_export.csv")
val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
val intent = Intent(Intent.ACTION_SEND).apply {
    type = "text/csv"
    putExtra(Intent.EXTRA_STREAM, uri)
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
context.startActivity(Intent.createChooser(intent, "Share export"))
```

### Android 13+ POST_NOTIFICATIONS permission
From Android 13 (API 33), apps must request `POST_NOTIFICATIONS` at runtime
before showing any notification. Without it, the "new transaction" notification
is silently dropped on API 33+ devices.

In `AndroidManifest.xml`:
```xml
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
```

Request at runtime (do this during onboarding, after SMS permission is granted):
```kotlin
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    ActivityCompat.requestPermissions(
        activity,
        arrayOf(Manifest.permission.POST_NOTIFICATIONS),
        REQUEST_CODE_NOTIFICATIONS
    )
}
```

Show a rationale screen before requesting: "Allow SenteCheck to notify you
when a new MoMo transaction is detected." User can deny and the app still works –
notifications are a convenience, not required for core function.

### Samsung and OEM battery optimization
On Samsung, Xiaomi, Tecno, Infinix, and other OEM devices, aggressive battery
management kills background processes and BroadcastReceivers even when the
system battery optimisation is disabled. This means the SMS receiver stops
working after a few hours unless the user exempts the app.

`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (standard Android) handles stock
Android and Pixel devices. For Samsung specifically, you must also direct users to:
Settings → Device Care → Battery → Background usage limits → Never sleeping apps.

In the onboarding Battery screen, detect the manufacturer:
```kotlin
val manufacturer = Build.MANUFACTURER.lowercase()
val instructions = when {
    manufacturer.contains("samsung") ->
        "Open Settings → Device Care → Battery → Background usage limits → " +
        "Add SenteCheck to 'Never sleeping apps'"
    manufacturer.contains("xiaomi") || manufacturer.contains("redmi") ->
        "Open Settings → Apps → Manage apps → SenteCheck → Battery saver → No restrictions"
    manufacturer.contains("tecno") || manufacturer.contains("infinix") ->
        "Open Settings → Battery → Power saving exclusions → Add SenteCheck"
    else -> null  // standard Android – ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS is enough
}
```

Show manufacturer-specific instructions if available. Always also trigger
`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` regardless of manufacturer.

### Local crash logging
No Crashlytics (would require internet + Firebase). For debugging crashes in
the field, write a local crash log to the app's private storage:

```kotlin
class LocalCrashHandler(private val context: Context) : Thread.UncaughtExceptionHandler {
    private val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        try {
            val logFile = File(context.filesDir, "crash_log.txt")
            logFile.appendText(
                "\n---\n${Date()}\n${throwable.stackTraceToString()}\n"
            )
        } catch (_: Exception) { /* never let the crash handler crash */ }
        defaultHandler?.uncaughtException(thread, throwable)
    }
}

// In Application.onCreate():
Thread.setDefaultUncaughtExceptionHandler(LocalCrashHandler(this))
```

The log file is in app-private storage (not accessible to other apps). Add a
"Share diagnostic log" option in Settings → About that shares the file via
FileProvider. User initiates this voluntarily when reporting a bug to you.
Rotate the log: keep only the last 50KB to prevent unbounded growth.

### Database VACUUM after bulk deletion
SQLite does not release disk space after row deletions – the space is marked
free but the file stays the same size. After "Delete all data" or the annual
auto-delete cleanup, run VACUUM to compact the database:

```kotlin
suspend fun vacuumDatabase() = withContext(Dispatchers.IO) {
    database.openHelper.writableDatabase.execSQL("VACUUM")
}
```

Call this after any bulk deletion. It rewrites the entire DB file so it can
take 1–3 seconds for large databases – run it on a background coroutine,
never on the main thread.

### LeakCanary – debug builds only
Memory leaks in ViewModels and Repositories accumulate over a session.
Add LeakCanary as a debug-only dependency:

```gradle
debugImplementation 'com.squareup.leakcanary:leakcanary-android:2.12'
```

No code changes needed – LeakCanary hooks automatically. It shows a
notification when a leak is detected. Fix any leaks before first public release.
Never add LeakCanary to release builds – it adds overhead and is not needed.

---

## Remaining engineering details

### Explicit timezone handling – East Africa Time (EAT)
Ugandan users are in EAT (UTC+3). `month_key` must be computed in EAT,
not the device's default locale (which could be set to UTC or another zone
if the user's device is misconfigured).

```kotlin
val EAT = ZoneId.of("Africa/Kampala")  // UTC+3, no DST

fun computeMonthKey(epochMs: Long): String {
    val local = Instant.ofEpochMilli(epochMs).atZone(EAT)
    return "${local.year}-${local.monthValue.toString().padStart(2, '0')}"
}

fun formatTransactionDate(epochMs: Long): String {
    return Instant.ofEpochMilli(epochMs).atZone(EAT)
        .format(DateTimeFormatter.ofPattern("d MMM, h:mm a"))
}
```

Never use `Date()`, `Calendar.getInstance()`, or `LocalDate.now()` without
specifying the timezone. These methods use the device's default zone.

### Strings in strings.xml – no hardcoded text in composables
Every user-visible string must be in `res/values/strings.xml`. This is not
just for future localisation – it makes the app reviewable and makes copy
changes a one-line edit rather than a code change.

Bad:
```kotlin
Text("No transactions yet. Make sure the app has SMS permission...")
```
Good:
```kotlin
Text(stringResource(R.string.empty_dashboard_message))
```

This applies to: error messages, button labels, dialog text, notification
text, onboarding copy, empty states, confirmation dialogs, and snackbar messages.

### Keyboard handling in bottom sheets
When the "classify merchant" bottom sheet opens with a text field, the
keyboard pushes the bottom sheet up. Without explicit handling, the sheet
can be partially covered or the text field can be hidden behind the keyboard.

In the Activity manifest:
```xml
android:windowSoftInputMode="adjustResize"
```

In the bottom sheet composable:
```kotlin
BottomSheetScaffold(
    sheetContent = {
        // Wrap content in a Column with imePadding() to push content above keyboard
        Column(modifier = Modifier.imePadding()) {
            MerchantClassifySheet(...)
        }
    }
)
```

Test this on a device with a soft keyboard. The text field must always be
visible when the keyboard is open. Never use `adjustPan` – it moves the
entire screen up and breaks the layout.

### Numeric input with real-time formatting for loans
When the user types a loan principal (e.g. "10000000"), format it in real time
as "10,000,000" with comma separators. This is critical for large Ugandan amounts
where a missing zero is a UGX 1,000,000 error.

```kotlin
@Composable
fun FormattedAmountField(value: Long?, onValueChange: (Long?) -> Unit) {
    var displayText by remember { mutableStateOf(value?.formatWithCommas() ?: "") }

    OutlinedTextField(
        value = displayText,
        onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }
            displayText = digits.toLongOrNull()?.formatWithCommas() ?: digits
            onValueChange(digits.toLongOrNull())
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        prefix = { Text("UGX ") }
    )
}

fun Long.formatWithCommas(): String = String.format("%,d", this)
```

Apply to: loan principal field, loan amount-paid field, manual transaction
entry (if added). The user types raw digits, sees formatted display.

### Transaction editing – what is and is not editable
Transactions come from SMS and represent real events. Editing the amount or
timestamp would create a false financial record. Define clearly what can be
edited:

**Editable:**
- `note` – user annotation, free text
- `merchant_id` – re-classify to a different merchant
- `person_id` – link to a different person
- `type` – allow correcting UNKNOWN to correct type

**Not editable (SMS truth, do not allow editing):**
- `amount`
- `timestamp`
- `raw_body`
- `sim_slot`

If a user tap-holds a transaction and selects "Edit", show only the editable
fields. Grey out or hide the non-editable fields. Include a footnote:
"Amount and date come from your SMS and cannot be changed."

### Onboarding re-entry from Settings
After initial setup, the user may need to re-run parts of onboarding:
add a new SIM, re-grant SMS permission, run another backfill, or update
battery settings after changing phones.

In Settings, expose each step as a separate action:
- "Manage SIM profiles" → SIM setup screen (screens 3 of onboarding)
- "Import more SMS" → Backfill screen (screen 4 of onboarding)
- "Battery settings" → Battery screen (screen 5 of onboarding)
- "SMS permission" → Opens app permission settings directly

These re-use the same composables as onboarding. Use a boolean parameter
`isOnboarding: Boolean` to control whether the Back button and step indicator
are shown. In re-entry mode, Back just pops to Settings.

### Permission re-grant detection on onResume
When the user revokes SMS permission in phone Settings while the app is in
the background, the app resumes without knowing permission was lost. Incoming
SMS are silently missed.

In the main Activity's `onResume()`:
```kotlin
override fun onResume() {
    super.onResume()
    val hasSmsPermission = ContextCompat.checkSelfPermission(
        this, Manifest.permission.READ_SMS
    ) == PackageManager.PERMISSION_GRANTED

    if (!hasSmsPermission) {
        navController.navigate("permission_revoked_screen")
    }
}
```

The permission revoked screen (already specified in Error States) must be
shown immediately. Do not let the user access the dashboard without SMS
permission – the data will be stale and they won't know why.

### Haptic API level guard
`HapticFeedbackConstants.CONFIRM` and `REJECT` were added in API 30.
Calling them on API 26–29 devices crashes or silently fails. Always guard:

```kotlin
fun View.performHapticFeedbackCompat(type: Int) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        performHapticFeedback(type)
    } else {
        // Fallback for API 26-29
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }
}
```

Call `performHapticFeedbackCompat(HapticFeedbackConstants.CONFIRM)` throughout
the app instead of calling `performHapticFeedback` directly.

### Split notification channels
Separate notification channels give users fine-grained control. Define
two channels instead of one:

```kotlin
// Channel 1: New transactions (low importance – no sound, no heads-up)
NotificationChannel(
    "transactions",
    "New transactions",
    NotificationManager.IMPORTANCE_LOW
).apply {
    description = "Shown when a new MoMo transaction is detected"
}

// Channel 2: Alerts (default importance – used for key invalidation, permission revoked)
NotificationChannel(
    "alerts",
    "Alerts",
    NotificationManager.IMPORTANCE_DEFAULT
).apply {
    description = "Security and permission alerts"
}
```

Key invalidation (new fingerprint enrolled) must use the "alerts" channel
so it is not silenced if the user muted "transactions".

### Premium feature flag architecture
The freemium gate (people limit) is currently a hardcoded `if (count >= 5)`
check. Before shipping, wrap this in a feature flag interface so it can be
controlled remotely in v2 without a code change:

```kotlin
interface FeatureFlags {
    val maxFreePeople: Int
    val isPremium: Boolean
}

// v1 implementation – all values are hardcoded local constants
class LocalFeatureFlags(private val prefs: EncryptedSharedPreferences) : FeatureFlags {
    override val maxFreePeople: Int get() = 5
    override val isPremium: Boolean
        get() = prefs.getBoolean("is_premium", false)
}

// v2: RemoteFeatureFlags fetches from backend, falls back to LocalFeatureFlags
```

In every UseCase that needs to gate premium features, inject `FeatureFlags`,
not a raw constant. When v2 adds a backend, swap `LocalFeatureFlags` for
`RemoteFeatureFlags` – no UseCase changes needed.

### App shortcuts
Add Android App Shortcuts so users can jump to common actions from the
home screen long-press menu.

Static shortcuts (in `res/xml/shortcuts.xml`, declared in manifest):
- "Add loan" → opens Loans screen with Add dialog open
- "View this month" → opens Dashboard at current month

Dynamic shortcuts (created in code at runtime):
- "Classify [N] transactions" – only shown when UNKNOWN transactions exist
  Create via `ShortcutManager.setDynamicShortcuts()` after every backfill/parse

```xml
<!-- AndroidManifest.xml, inside <activity> tag -->
<meta-data
    android:name="android.app.shortcuts"
    android:resource="@xml/shortcuts" />
```

---

## Distribution and operations

### APK signing keystore – backup procedure
The release keystore is the single most critical non-code asset. If it is
lost, you can never ship an update to users who have the installed app –
they would have to uninstall and reinstall. Google Play enforces this.

**Before first release:**
1. Generate with `keytool -genkey -v -keystore sentecheck-release.jks -alias sentecheck -keyalg RSA -keysize 2048 -validity 10000`
2. Store the `.jks` file in at least two offline locations (USB drive, printed PDF export)
3. Store the key password and alias password in a password manager (not in code or git)
4. Add `sentecheck-release.jks` to `.gitignore` immediately – never commit it
5. Document the alias name and validity period in a private note

If the keystore is lost: the app is effectively dead for existing users.
There is no recovery path with Google Play.

### Semantic versioning strategy
```
versionName = MAJOR.MINOR.PATCH   e.g. "1.0.0"
versionCode = MAJOR*10000 + MINOR*100 + PATCH   e.g. 10000 for 1.0.0
```

- PATCH: bug fixes, no new features (1.0.0 → 1.0.1)
- MINOR: new features, backward-compatible schema migration (1.0.0 → 1.1.0)
- MAJOR: breaking change, full data migration required (1.0.0 → 2.0.0)

Increment `versionCode` on every APK build that goes to any user.
Never release two different APKs with the same versionCode.

### Staging build variant
Add a `staging` build variant alongside `debug` and `release`. Staging uses
the release build type (minified, obfuscated, signed) but with a different
`applicationIdSuffix` so it can be installed alongside the production APK:

```gradle
buildTypes {
    debug { ... }
    staging {
        initWith(release)
        applicationIdSuffix ".staging"
        versionNameSuffix "-staging"
        signingConfig signingConfigs.debug  // use debug key for staging
    }
    release { ... }
}
```

Always test the staging variant before distributing to anyone – debug builds
skip ProGuard and behave differently.

### CI/CD with GitHub Actions
Add a `.github/workflows/build.yml` that runs on every push to `main`:
1. Run unit tests: `./gradlew test`
2. Run instrumented tests in emulator (optional – only if you have them)
3. Build the staging APK: `./gradlew assembleStagging`
4. Upload staging APK as a GitHub Actions artifact

This costs nothing (GitHub free tier). Catches broken builds before you
flash the APK to a test device. The workflow should fail fast – if tests
fail, the APK is not built.

```yaml
name: Build and Test
on: [push, pull_request]
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { java-version: '21', distribution: 'temurin' }
      - run: ./gradlew test
      - run: ./gradlew assembleStaging
      - uses: actions/upload-artifact@v4
        with:
          name: staging-apk
          path: app/build/outputs/apk/staging/
```

### Alpha/beta testing distribution
Before public release, distribute via direct APK to 5–10 test users
(friends, IUEA classmates) who actually use MTN/Airtel Uganda.

Use Firebase App Distribution (free, no backend needed – it's just file hosting)
or a private GitHub Release (upload APK to a draft release, share the link).

Collect feedback via WhatsApp or a simple Google Form:
- "Did any transactions appear as UNKNOWN?"
- "Was the dashboard total correct for last month?"
- "Did the biometric lock work on your phone?"
- "Model and Android version of your test device?"

Do not submit to Google Play until you have at least 5 positive test reports
from real Uganda MTN/Airtel users on real devices.

### Exact dependency versions – pinned list

Use these exact versions as of March 2026. Update only with a specific reason.

```gradle
// Core
implementation "org.jetbrains.kotlin:kotlin-stdlib:1.9.22"
implementation "androidx.core:core-ktx:1.12.0"
implementation "androidx.appcompat:appcompat:1.6.1"
implementation "androidx.lifecycle:lifecycle-viewmodel-ktx:2.7.0"
implementation "androidx.lifecycle:lifecycle-runtime-ktx:2.7.0"
implementation "androidx.lifecycle:lifecycle-runtime-compose:2.7.0"

// Compose
implementation platform("androidx.compose:compose-bom:2024.02.00")
implementation "androidx.compose.ui:ui"
implementation "androidx.compose.ui:ui-tooling-preview"
implementation "androidx.compose.material3:material3"
implementation "androidx.activity:activity-compose:1.8.2"
implementation "androidx.navigation:navigation-compose:2.7.7"

// Room + SQLCipher
implementation "androidx.room:room-runtime:2.6.1"
implementation "androidx.room:room-ktx:2.6.1"
kapt "androidx.room:room-compiler:2.6.1"
implementation "net.zetetic:android-database-sqlcipher:4.5.4"
implementation "androidx.sqlite:sqlite-ktx:2.4.0"

// Security
implementation "androidx.security:security-crypto:1.1.0-alpha06"
implementation "androidx.biometric:biometric:1.2.0-alpha05"

// Paging
implementation "androidx.paging:paging-runtime-ktx:3.2.1"
implementation "androidx.paging:paging-compose:3.2.1"

// WorkManager
implementation "androidx.work:work-runtime-ktx:2.9.0"

// Charts
implementation "com.patrykandpatrick.vico:compose:1.13.0"
implementation "com.patrykandpatrick.vico:compose-m3:1.13.0"

// Debug only
debugImplementation "androidx.compose.ui:ui-tooling"
debugImplementation "com.squareup.leakcanary:leakcanary-android:2.12"
```

Run `./gradlew dependencyUpdates` (with the Versions plugin) before each
release to check for security patches in dependencies.

---

## Final engineering gaps

### Search
The performance budget mentions search (< 300ms). Here is the full spec.

Search covers all months, all transaction types. Triggered from a search icon
in the top bar of the Transactions screen. Searches against:
- `raw_body` (contains the merchant name as it appeared in SMS)
- `display_name` from the linked merchant
- `name` from the linked person
- `note`

```kotlin
// DAO
@Query("""
    SELECT t.* FROM transactions t
    LEFT JOIN merchants m ON t.merchant_id = m.id
    LEFT JOIN people p ON t.person_id = p.id
    WHERE t.raw_body LIKE '%' || :query || '%'
       OR m.display_name LIKE '%' || :query || '%'
       OR p.name LIKE '%' || :query || '%'
       OR t.note LIKE '%' || :query || '%'
    ORDER BY t.timestamp DESC
""")
fun search(query: String): PagingSource<Int, Transaction>
```

Debounce the search input by 300ms in the ViewModel before querying:
```kotlin
searchQuery
    .debounce(300)
    .distinctUntilChanged()
    .flatMapLatest { query -> repository.search(query) }
```

Show results count: "12 results for 'ELIA'". Clear search restores the
normal transaction list. Search does not filter by the current month –
it searches everything.

### People auto-linking
When a new transaction arrives with `personPhone` set (from the parser),
check if that E.164-normalised number matches any existing row in the
`people` table. If it matches, set `person_id` automatically.

```kotlin
suspend fun autoLinkPerson(transaction: ParsedTransaction): Long? {
    if (transaction.personPhone == null) return null
    val normalized = normalizeUgandaPhone(transaction.personPhone)
    return peopleDao.findByPhone(normalized)?.id
}
```

When `personName` is present but `personPhone` is null (some cross-network
SMS only carry the name), do NOT auto-link by name – names are not unique
enough. Only auto-link by phone number.

When a user manually creates a Person with a phone number, retroactively
update all existing transactions that match that number:
```kotlin
suspend fun retroLinkTransactions(personId: Long, phone: String) {
    transactionDao.linkPersonByPhone(personId, normalizeUgandaPhone(phone))
}
```

### Tapjacking protection for destructive actions
An overlay app could cover the "Delete everything" confirmation dialog and
trick the user into tapping it without seeing what they're confirming.
Add `filterTouchesWhenObscured` to all destructive action buttons:

```kotlin
Button(
    onClick = { onDeleteConfirmed() },
    modifier = Modifier.pointerInteropFilter { event ->
        // Reject touches that passed through an obscuring window
        event.flags and MotionEvent.FLAG_WINDOW_IS_OBSCURED != 0
    }
)
```

Or via XML if using a View-based dialog:
```xml
android:filterTouchesWhenObscured="true"
```

Apply to: "Delete everything" button, "Delete this transaction" button,
"Remove person" button. Not needed on low-stakes actions.

### Play Store: AAB not APK
Google Play requires Android App Bundle (`.aab`) format, not a raw APK.
Direct sideloading (sending via WhatsApp, GitHub Releases) uses the APK.
These are built with different Gradle commands:

```bash
# For sideloading / alpha testing
./gradlew assembleRelease          # produces .apk

# For Play Store submission
./gradlew bundleRelease            # produces .aab
```

The AAB is NOT directly installable on a device – Play distributes it
as optimised per-device APKs. Always test the APK before uploading the AAB.

### Uninstall warning – data is not recoverable
All data is stored in the app's encrypted private storage. Uninstalling the
app deletes everything permanently – there is no cloud backup.

Add a one-line warning in Settings → About:
"⚠ Uninstalling SenteCheck deletes all your transactions, loans, and data
permanently. Export a CSV backup before uninstalling."

Also mention this on the CSV export screen as a secondary use case:
"Export a CSV if you plan to uninstall or change phones."
