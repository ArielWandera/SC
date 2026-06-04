package com.sentecheck.v2.data.repository

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.telephony.SubscriptionManager
import android.util.Log
import com.sentecheck.v2.BuildConfig
import com.sentecheck.v2.data.bundle.BundleCatalog
import com.sentecheck.v2.data.bundle.BundleType
import com.sentecheck.v2.data.db.AppDatabase
import com.sentecheck.v2.data.db.entity.Loan
import com.sentecheck.v2.data.db.entity.Merchant
import com.sentecheck.v2.data.db.entity.Person
import com.sentecheck.v2.data.db.entity.SimProfile
import com.sentecheck.v2.data.db.entity.Transaction
import com.sentecheck.v2.data.parser.ParsedTransaction
import com.sentecheck.v2.data.parser.SmsParser
import com.sentecheck.v2.data.parser.TransactionType
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import com.sentecheck.v2.data.util.EAT
import java.security.MessageDigest
import java.time.Instant

private const val TAG = "SmsRepository"

// Card loads (AirtelWeb → "Airtel Virtual Card") and card payments
// (AirtelMoney → "AM Global Pay") are the same Airtel virtual card service.
private val MERCHANT_ALIASES = mapOf(
    "AM Global Pay"     to "Airtel Virtual Card",
    "Airtel Money Card" to "Airtel Virtual Card"
)

// Matches transaction IDs across MTN and Airtel SMS formats:
//   "Financial Transaction Id: 40640544459"  (MoKash savings)
//   "Transaction ID:39528486017"             (MTN sent/received)
//   "ID: 40430615663"                        (MTN merchant payment — both SMS variants)
//   "Trans ID:147379162108"                  (Airtel colon format)
//   "TID 143779125168"                       (Airtel space format, e.g. SENT + MyAirtel App SMS)
// Requiring 10+ digits avoids matching small unrelated numbers.
private val FINANCIAL_TID_REGEX = Regex(
    """(?:Financial Transaction Id|Transaction ID|Trans ID|\bTID|\bID)[:\s]+(\d{10,})""",
    RegexOption.IGNORE_CASE
)

// Matches Airtel/MTN "FAILED TRANSACTION. TID : XXXX..." — extracts the TID.
private val FAILED_TID_REGEX = Regex(
    """FAILED TRANSACTION.*?TID\s*:\s*(\d{10,})""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
)

data class RawSms(
    val id: String,
    val address: String,
    val body: String,
    val date: Long,
    val subscriptionId: Int,
    val serviceCenter: String = "",
    val nativeSimSlot: Int = -1   // OEM sim_slot column (Samsung, some others); -1 if absent
)

data class BackfillProgress(
    val found: Int,
    val inserted: Int
)

class SmsRepository(
    private val context: Context,
    private val database: AppDatabase,
    private val deviceId: String,
    private val securePrefs: com.sentecheck.v2.data.prefs.SecurePrefs? = null
) {

    private val transactionDao  = database.transactionDao()
    private val merchantDao     = database.merchantDao()
    private val personDao       = database.personDao()
    private val simProfileDao   = database.simProfileDao()
    private val loanDao         = database.loanDao()
    private val userBundleDao   = database.userBundleDao()

    // Loaded once per repository lifetime; cleared if needed
    private var cachedSimProfiles: List<SimProfile>? = null
    // In-memory SMSC→slot cache; loaded from SecurePrefs once, updated as new mappings are learned
    private var smscSlotCache: MutableMap<String, Int> = mutableMapOf()

    // -----------------------------------------------------------------------
    // Backfill — import historical SMS in batch
    // -----------------------------------------------------------------------

    fun runBackfill(limit: Int): Flow<BackfillProgress> = channelFlow {
        val smsList = querySmsInbox(since = 0L, limit = limit)
        if (smsList == null) {
            // null = SecurityException: permission revoked — signal with found = -1
            send(BackfillProgress(found = -1, inserted = 0))
            return@channelFlow
        }

        // Diagnostic: log all distinct sender addresses from financial SMS so we can
        // build an accurate SenderAllowlist from real device data. Debug builds only.
        if (BuildConfig.DEBUG) {
            val senderAddresses = smsList.map { it.address }.toSortedSet()
            Log.d(TAG, "=== SENDER ADDRESS DIAGNOSTIC (${senderAddresses.size} unique) ===")
            senderAddresses.forEach { addr -> Log.d(TAG, "  SENDER: [$addr]") }
            Log.d(TAG, "=== END SENDER DIAGNOSTIC ===")
        }

        val momoSms = smsList.filter { isMoMoSms(it.body) }
        send(BackfillProgress(found = momoSms.size, inserted = 0))
        if (momoSms.isEmpty()) return@channelFlow

        val simSlotCache = mutableMapOf<String, Int>()
        val parsed = momoSms.map { sms ->
            // Cache by address only for network-named senders; body-based fallback runs per-SMS.
            val slot = resolveSimSlot(sms.subscriptionId, sms.address, sms.body, sms.serviceCenter, sms.nativeSimSlot)
            sms to SmsParser.parse(sms.body, simSlot = slot, timestamp = sms.date)
        }

        var inserted = 0
        // One transaction per chunk: process death mid-backfill commits completed chunks
        parsed.chunked(100).forEach { chunk ->
            database.withTransaction {
                chunk.forEach { (sms, parsedTxn) ->
                    if (insertIfNew(sms, parsedTxn)) inserted++
                }
            }
            send(BackfillProgress(found = momoSms.size, inserted = inserted))
        }

        if (inserted > 0) {
            patchZeroAmountBundles()
            detectInternalTransfers()
            retroactiveMarkInternalTransfers()
        }
        if (BuildConfig.DEBUG) Log.d(TAG, "Backfill complete: $inserted/${momoSms.size} inserted")
    }.flowOn(Dispatchers.IO)

    // -----------------------------------------------------------------------
    // Incremental sync — called on every app open
    // -----------------------------------------------------------------------

    suspend fun syncSince(since: Long): Int = withContext(Dispatchers.IO) {
        val smsList = querySmsInbox(since = since) ?: return@withContext 0
        val momoSms = smsList.filter { isMoMoSms(it.body) }
        var inserted = 0
        val simSlotCache = mutableMapOf<String, Int>()

        database.withTransaction {
            momoSms.forEach { sms ->
                val slot = resolveSimSlot(sms.subscriptionId, sms.address, sms.body, sms.serviceCenter, sms.nativeSimSlot)
                val parsed = SmsParser.parse(sms.body, simSlot = slot, timestamp = sms.date)
                if (insertIfNew(sms, parsed)) inserted++
            }
        }
        if (inserted > 0) {
            patchZeroAmountBundles()
            detectInternalTransfers()
            retroactiveMarkInternalTransfers()
        }
        inserted
    }

    // -----------------------------------------------------------------------
    // Single SMS insert (used by BroadcastReceiver)
    // -----------------------------------------------------------------------

    suspend fun insertSingle(sms: RawSms): ParsedTransaction? = withContext(Dispatchers.IO) {
        if (!isMoMoSms(sms.body)) return@withContext null
        val slot = resolveSimSlot(sms.subscriptionId, sms.address, sms.body, sms.serviceCenter, sms.nativeSimSlot)
        val parsed = SmsParser.parse(sms.body, simSlot = slot, timestamp = sms.date)
        val inserted = insertIfNew(sms, parsed)
        if (inserted) {
            detectInternalTransfers()
            retroactiveMarkInternalTransfers()
        }
        if (inserted) parsed else null
    }

    // -----------------------------------------------------------------------
    // Internal: insert only if not already present
    // -----------------------------------------------------------------------

    private suspend fun insertIfNew(sms: RawSms, parsed: ParsedTransaction): Boolean {
        // Persist side-channel data even if this SMS doesn't create a transaction
        parsed.advanceAvailable?.let { securePrefs?.updateMomoAdvanceAvailable(it, parsed.timestamp) }
        parsed.cardBalance?.let      { securePrefs?.updateAirtelCardBalance(it, parsed.timestamp) }
        parsed.loanLimit?.let        { securePrefs?.mokashLoanLimit       = it }

        // Skip non-MoMo unknowns that have 0 amount
        if (parsed.type == TransactionType.UNKNOWN && parsed.amount == 0L) return false

        // Card load pair dedup: AirtelWeb "Your card has been loaded" and AirtelMoney
        // "PAID UGX X to AM Global Pay" are two sides of the same card-funding event.
        // cardBalance was already saved to SecurePrefs above. Skip whichever arrives second.
        val isCardLoadSms = parsed.type == TransactionType.MERCHANT_PAYMENT &&
            (sms.body.contains("has been loaded with UGX", ignoreCase = true) ||
             sms.body.contains("AM Global Pay", ignoreCase = true))
        if (isCardLoadSms &&
            transactionDao.findCardLoadCounterpart(parsed.amount, parsed.simSlot, parsed.timestamp) != null) {
            return false
        }

        // Primary dedup: sms_id
        if (transactionDao.existsBySmsId(sms.id) > 0) return false

        // FAILED TRANSACTION: the money was reversed — soft-delete the original SENT and skip insert.
        FAILED_TID_REGEX.find(sms.body)?.groupValues?.getOrNull(1)?.let { tid ->
            val original = transactionDao.findByRawBodyLike("%$tid%")
            if (original != null) {
                transactionDao.softDelete(original.id)
                if (BuildConfig.DEBUG) Log.d(TAG, "FAILED TXN: soft-deleted original #${original.id} (TID $tid)")
            }
            return false
        }

        // Multi-SMS merge for operations that generate 2–3 SMS per event:
        // • MoKash savings deposit/withdrawal: savings-side, MoMo-side, CBA merchant (all ~3 min apart)
        // • MoKash loan: disbursement SMS + fee/terms SMS. The fee SMS derives principal = outstanding - fee
        //   and has the same amount as the disbursement, so findSavingsCounterpart finds it correctly.
        val isMergeType = parsed.type == TransactionType.SAVINGS_DEPOSIT ||
                          parsed.type == TransactionType.SAVINGS_WITHDRAWAL ||
                          parsed.type == TransactionType.LOAN_RECEIVED
        if (isMergeType) {
            val existing = transactionDao.findSavingsCounterpart(
                amount   = parsed.amount,
                type     = parsed.type.name,
                simSlot  = parsed.simSlot,
                ts       = parsed.timestamp
            )
            if (existing != null) {
                parsed.balance?.let         { transactionDao.patchBalanceIfNull(existing.id, it) }
                parsed.savingsBalance?.let  { transactionDao.patchSavingsBalanceIfNull(existing.id, it) }
                parsed.feeAndTax?.let       { transactionDao.patchFeeAndTaxIfNull(existing.id, it) }
                // When the MoKash fee SMS arrives, patch the auto-created Loan with the real rate and due date
                if (parsed.type == TransactionType.LOAN_RECEIVED) {
                    val fee = parsed.feeAndTax
                    val dueDate = parsed.dueDate
                    if ((fee != null || dueDate != null) && existing.amount > 0) {
                        val rate = if (fee != null) (fee.toDouble() / existing.amount.toDouble()) * 100.0 else 0.0
                        loanDao.patchDueDateAndRate(
                            txnId   = existing.id,
                            dueDate = dueDate ?: 0L,
                            rate    = rate
                        )
                    }
                }
                return false  // merged into existing record — not a new insert
            }
        }

        // Secondary dedup: content_hash (multi-part SMS protection, 60-second window)
        val hash = contentHash(parsed)
        if (transactionDao.findByContentHash(hash, parsed.timestamp) != null) return false

        // Tertiary dedup: exact raw_body match (handles retransmissions hours later)
        if (transactionDao.findByRawBody(sms.body) != null) return false

        // Quaternary dedup: transaction ID present in both SMS variants for the same event.
        // Covers MoKash savings pairs AND MTN merchant payment pairs (two SMS per payment,
        // different formats, different merchant names, same ID number).
        // Exception: RECEIVED + LOAN_REPAYMENT may share a TID when MTN auto-deducts a MoMo
        // Advance overdraft from an incoming transfer — both events belong in the transaction log.
        FINANCIAL_TID_REGEX.find(sms.body)?.groupValues?.getOrNull(1)?.let { tid ->
            val existing = transactionDao.findByRawBodyLike("%$tid%")
            if (existing != null) {
                val isOverdraftPair =
                    (parsed.type == TransactionType.LOAN_REPAYMENT && existing.type == "RECEIVED") ||
                    (parsed.type == TransactionType.RECEIVED && existing.type == "LOAN_REPAYMENT")
                if (!isOverdraftPair) return false
            }
        }

        val merchantId = parsed.merchantRaw?.takeIf { it.isNotBlank() }
            ?.let { getOrCreateMerchant(it) }
        val basePersonId = parsed.personPhone?.takeIf { it.isNotBlank() }
            ?.let { getOrCreatePerson(it, parsed.personName) }
        // Withdrawals are self-transactions — link to "Me" so they appear in Me's detail screen
        val personId = if (parsed.type == TransactionType.WITHDRAWAL && basePersonId == null) {
            getOrCreateSelfPerson()
        } else {
            basePersonId
        }
        val entity = parsed.toEntity(
            smsId       = sms.id,
            contentHash = hash,
            deviceId    = deviceId,
            merchantId  = merchantId,
            personId    = personId
        )
        val rowId = transactionDao.insert(entity)
        if (rowId != -1L && parsed.type == TransactionType.LOAN_RECEIVED) {
            val existingLoan = loanDao.findBySourceTransaction(rowId)
            if (existingLoan == null) {
                val raw = parsed.merchantRaw ?: ""
                val label = when {
                    raw.contains("Wewole",  ignoreCase = true) -> "Wewole Loan"
                    raw.contains("MoKash",  ignoreCase = true) -> "MoKash Loan"
                    raw.contains("Advance", ignoreCase = true) -> "MoMo Advance"
                    raw.isNotBlank()                           -> "$raw Loan"
                    else                                       -> "Loan"
                }
                loanDao.insertLoan(
                    Loan(
                        label               = label,
                        principal           = parsed.amount,
                        rate                = 0.0,
                        rateType            = "FLAT",
                        termMonths          = 1,
                        startDate           = parsed.timestamp,
                        dueDate             = parsed.dueDate,
                        sourceTransactionId = rowId,
                        createdAt           = System.currentTimeMillis()
                    )
                )
            }
        }
        return rowId != -1L
    }

    // -----------------------------------------------------------------------
    // Bundle amount patching — resolves bundle cost via balance delta + catalog
    // -----------------------------------------------------------------------

    suspend fun patchZeroAmountBundles() = withContext(Dispatchers.IO) {
        // Reset implausibly-patched bundles so the algorithm gets a clean shot
        transactionDao.getBundlesWithImplausibleAmount().forEach { bundle ->
            transactionDao.patchAmount(bundle.id, 0L)
        }

        val catalogPrices = buildCatalogPriceMap()
        val processed = mutableSetOf<Long>()

        transactionDao.getZeroAmountBundles().forEach { bundle ->
            if (bundle.id in processed) return@forEach
            val prev = transactionDao.getLatestTxnWithBalanceBefore(bundle.timestamp, bundle.simSlot)
            val next = transactionDao.getEarliestTxnWithBalanceAfter(bundle.timestamp, bundle.simSlot)
            if (BuildConfig.DEBUG) Log.d(TAG, "PATCH bundle#${bundle.id} type=${bundle.type} ts=${bundle.timestamp} slot=${bundle.simSlot} | prev=${prev?.id}(bal=${prev?.balance}) | next=${next?.id}(type=${next?.type} bal=${next?.balance} amt=${next?.amount} fee=${next?.feeAndTax})")
            if (prev == null || next == null) {
                if (BuildConfig.DEBUG) Log.d(TAG, "PATCH skip#${bundle.id}: prev=${prev != null} next=${next != null}")
                return@forEach
            }
            val window = transactionDao.getZeroBundlesInWindow(bundle.simSlot, prev.timestamp, next.timestamp)
            if (BuildConfig.DEBUG) Log.d(TAG, "PATCH window for #${bundle.id}: size=${window.size} ids=${window.map { it.id }}")
            if (window.size == 1) {
                tryPatchSingle(bundle, prev, next)
            } else {
                if (tryPatchGroup(window, prev, next, catalogPrices)) {
                    processed.addAll(window.map { it.id })
                }
            }
        }
    }

    private suspend fun tryPatchSingle(bundle: Transaction, prev: Transaction, next: Transaction) {
        val balBefore = balanceBeforeTransaction(next) ?: return

        // MoMo Advance: account was in debt when the next transaction landed, so
        // balBefore < 0. The delta math incorrectly includes the debt repayment.
        // Fall back to catalog price; soft-delete if no catalog match.
        if (balBefore < 0) {
            val catalogPrice = tryPriceFromCatalog(bundle)
            if (BuildConfig.DEBUG) Log.d(TAG, "PATCH single#${bundle.id}: balBefore=$balBefore (MoMo Advance) catalog=$catalogPrice")
            if (catalogPrice != null && catalogPrice > 0L) transactionDao.patchAmount(bundle.id, catalogPrice)
            else transactionDao.softDelete(bundle.id)
            return
        }

        val rawCost = (prev.balance ?: return) - balBefore
        val nonBundleNet = transactionDao.getNonBundleNetDropInWindow(
            bundle.simSlot, prev.timestamp, next.timestamp
        ) ?: 0L
        val cost = rawCost - nonBundleNet

        // If cost is more than 2× the catalog price, the delta is inflated by untracked
        // transactions (missing SMS). Prefer the catalog price in that case.
        val catalogPrice = tryPriceFromCatalog(bundle)
        val resolved = when {
            cost <= 0L                                         -> 0L
            catalogPrice != null && cost > catalogPrice * 2L  -> catalogPrice
            else                                               -> cost
        }
        if (BuildConfig.DEBUG) Log.d(TAG, "PATCH single#${bundle.id}: rawCost=$rawCost nonBundleNet=$nonBundleNet cost=$cost catalog=$catalogPrice resolved=$resolved")
        when {
            resolved <= 0L             -> transactionDao.softDelete(bundle.id)
            resolved in 100L..150_000L -> transactionDao.patchAmount(bundle.id, resolved)
            else -> if (BuildConfig.DEBUG) Log.d(TAG, "PATCH single#${bundle.id}: resolved=$resolved out of range — skipping")
        }
    }

    // Resolves a group of back-to-back zero-amount bundles using catalog prices.
    // Each bundle can be MoMo-funded (catalog price) or airtime-funded (cost = 0).
    // Finds the unique price assignment that sums to the total balance drop.
    // If no unique solution exists, all bundles stay at 0 and are retried next sync.
    private suspend fun tryPatchGroup(
        bundles: List<Transaction>,
        prev: Transaction,
        next: Transaction,
        catalogPrices: Map<String, List<Long>>
    ): Boolean {
        val balBefore = balanceBeforeTransaction(next) ?: return false

        // MoMo Advance: debt repayment inflates the delta for the whole group.
        // Fall back to catalog price per bundle; soft-delete those with no catalog match.
        if (balBefore < 0) {
            if (BuildConfig.DEBUG) Log.d(TAG, "PATCH group: balBefore=$balBefore (MoMo Advance) — using catalog fallback")
            bundles.forEach { b ->
                val cp = tryPriceFromCatalog(b)
                if (cp != null && cp > 0L) transactionDao.patchAmount(b.id, cp)
                else transactionDao.softDelete(b.id)
            }
            return true
        }

        val totalDrop = (prev.balance ?: return false) - balBefore
        val nonBundleNet = transactionDao.getNonBundleNetDropInWindow(
            bundles.first().simSlot, prev.timestamp, next.timestamp
        ) ?: 0L
        val adjustedDrop = totalDrop - nonBundleNet
        if (BuildConfig.DEBUG) Log.d(TAG, "PATCH group${bundles.map { it.id }}: prevBal=${prev.balance} balBeforeNext=$balBefore totalDrop=$totalDrop nonBundleNet=$nonBundleNet adjustedDrop=$adjustedDrop")

        if (adjustedDrop < 0L) {
            if (BuildConfig.DEBUG) Log.d(TAG, "PATCH group: adjustedDrop negative — skip")
            return false
        }

        // Airtime check: if bundles account for zero net balance change, all were airtime-funded.
        if (adjustedDrop == 0L) {
            bundles.forEach { transactionDao.softDelete(it.id) }
            return true
        }

        // Step 1: try per-bundle catalog lookup using the raw SMS body (size/minutes/series).
        // This gives exact prices when the SMS body contains enough info (e.g. "2GB", "25 minutes").
        val catalogPricePerBundle = bundles.associateWith { tryPriceFromCatalog(it) }
        val allCatalogKnown = catalogPricePerBundle.values.all { it != null }
        val catalogSum = catalogPricePerBundle.values.sumOf { it ?: 0L }

        if (allCatalogKnown && catalogSum == adjustedDrop) {
            if (BuildConfig.DEBUG) Log.d(TAG, "PATCH group: catalog exact match sum=$catalogSum")
            bundles.forEach { b ->
                val price = catalogPricePerBundle[b]!!
                transactionDao.patchAmount(b.id, price)
            }
            return true
        }

        if (allCatalogKnown && catalogSum < adjustedDrop) {
            if (BuildConfig.DEBUG) Log.d(TAG, "PATCH group: catalog sum ($catalogSum) < adjustedDrop ($adjustedDrop) — using delta")
        }

        // Step 2: try findUniqueSolution with catalog price lists.
        val candidates = bundles.map { b ->
            val prices = listOf(0L) + (catalogPrices[b.type] ?: emptyList())
            b to prices
        }
        val solution = findUniqueSolution(candidates, adjustedDrop)
        if (solution != null) {
            if (BuildConfig.DEBUG) Log.d(TAG, "PATCH group: unique solution found")
            solution.forEach { (bundle, price) ->
                when {
                    price == 0L             -> transactionDao.softDelete(bundle.id)
                    price in 100L..150_000L -> transactionDao.patchAmount(bundle.id, price)
                }
            }
            return true
        }

        // Step 3: distribute adjustedDrop evenly across all bundles.
        val n = bundles.size.toLong()
        val priceFloor = adjustedDrop / n
        val remainder  = adjustedDrop % n
        if (BuildConfig.DEBUG) Log.d(TAG, "PATCH group: floor division n=$n floor=$priceFloor rem=$remainder")
        if (priceFloor in 100L..150_000L) {
            bundles.forEachIndexed { idx, bundle ->
                val price = if (idx == 0) priceFloor + remainder else priceFloor
                transactionDao.patchAmount(bundle.id, price)
            }
            return true
        }

        return false
    }

    // Exhaustive search for a unique assignment of prices to bundles that sums to target.
    // Stops early once two solutions are found. Typically ≤3 bundles × ≤20 catalog prices.
    private fun findUniqueSolution(
        candidates: List<Pair<Transaction, List<Long>>>,
        target: Long
    ): Map<Transaction, Long>? {
        val solutions = mutableListOf<Map<Transaction, Long>>()

        fun search(index: Int, remaining: Long, current: Map<Transaction, Long>) {
            if (solutions.size > 1) return
            if (index == candidates.size) {
                if (remaining == 0L) solutions.add(current)
                return
            }
            val (bundle, prices) = candidates[index]
            for (price in prices) {
                if (price > remaining) continue
                search(index + 1, remaining - price, current + (bundle to price))
            }
        }

        search(0, target, emptyMap())
        return if (solutions.size == 1) solutions[0] else null
    }

    private suspend fun buildCatalogPriceMap(): Map<String, List<Long>> {
        val map = mutableMapOf<String, MutableSet<Long>>()

        fun add(type: BundleType, price: Long) {
            val key = when (type) {
                BundleType.DATA  -> "DATA_BUNDLE"
                BundleType.VOICE -> "VOICE_BUNDLE"
                BundleType.COMBO -> "COMBO_BUNDLE"
            }
            map.getOrPut(key) { mutableSetOf() }.add(price)
        }

        BundleCatalog.all.forEach { add(it.type, it.price) }
        userBundleDao.getAllList().forEach { add(BundleType.valueOf(it.type), it.price) }

        return map.mapValues { (_, prices) -> prices.sorted() }
    }

    // Try to determine a bundle's price directly from its SMS text by matching catalog entries.
    // Extracts size (MB/GB) and/or minutes from the raw body, then finds a unique catalog entry.
    // Returns the catalog price if exactly one entry matches, null if ambiguous or no match.
    private suspend fun tryPriceFromCatalog(bundle: Transaction): Long? {
        val body = bundle.rawBody?.lowercase() ?: return null

        // Extract data size: "2gb" → 2000, "300mb" → 300, "2.8gb" → 2800
        val sizeMb: Int? = run {
            val gbMatch = Regex("""(\d+(?:\.\d+)?)\s*gb""").find(body)
            val mbMatch = Regex("""(\d+(?:\.\d+)?)\s*mb""").find(body)
            when {
                gbMatch != null -> (gbMatch.groupValues[1].toDouble() * 1000).toInt()
                mbMatch != null -> mbMatch.groupValues[1].toDouble().toInt()
                else -> null
            }
        }

        // Extract minutes: "25 minutes", "40 min"
        val minutes: Int? = Regex("""(\d+)\s*min""").find(body)?.groupValues?.get(1)?.toIntOrNull()

        // Validity days: "in 3 days", "3 day"
        val validityDays: Int? = Regex("""(?:in\s+)?(\d+)\s*days?""").find(body)?.groupValues?.get(1)?.toIntOrNull()

        // Series name clues in body
        val seriesHint: String? = when {
            body.contains("gaganite") || body.contains("gaga nite") || body.contains("gaga night") -> "GagaNite"
            body.contains("gaga4dayzzz") || body.contains("gaga4day") || body.contains("gaga weekday") -> "Gaga4Dayzzz"
            body.contains("gaga weekend") || body.contains("gaga wknd") -> "Gaga Weekend"
            body.contains("gaga4pulse") || body.contains("gaga pulse") -> "Gaga4Pulse"
            body.contains("night bundle") || body.contains("night data") -> "Night Bundle"
            body.contains("freaky weekend") || body.contains("freakyfriday") -> "Freaky Friday"
            body.contains("mega 4 dayz") || body.contains("mega4dayz") -> "Mega 4 Dayz"
            body.contains("chillax") -> "Chillax"
            body.contains("freedomvoicesuper") || body.contains("freedom voice super") -> "FreedomVoiceSuper"
            body.contains("freedom") -> "Freedom"
            else -> null
        }

        // Narrow to the SIM's network so MTN and Airtel entries at the same size/minutes don't collide
        val networkHint = if (bundle.simSlot == 0) "MTN" else "AIRTEL"

        val candidates = BundleCatalog.all.filter { offer ->
            if (offer.needsVerification) return@filter false
            if (offer.network != networkHint) return@filter false
            val typeMatches = when (bundle.type) {
                "DATA_BUNDLE"  -> offer.type == BundleType.DATA
                "VOICE_BUNDLE" -> offer.type == BundleType.VOICE
                "COMBO_BUNDLE" -> offer.type == BundleType.COMBO
                else           -> false
            }
            if (!typeMatches) return@filter false
            if (seriesHint != null && !offer.series.equals(seriesHint, ignoreCase = true)) return@filter false
            if (sizeMb != null && offer.sizeMb != null && offer.sizeMb != sizeMb) return@filter false
            if (minutes != null && offer.minutes != null && offer.minutes != minutes) return@filter false
            if (validityDays != null && offer.validityDays > 0 && offer.validityDays != validityDays) return@filter false
            // Must match at least one extracted dimension
            (sizeMb != null && offer.sizeMb == sizeMb) ||
            (minutes != null && offer.minutes == minutes) ||
            (seriesHint != null && offer.series.equals(seriesHint, ignoreCase = true))
        }

        if (BuildConfig.DEBUG) Log.d(TAG, "CATALOG lookup #${bundle.id}: sizeMb=$sizeMb min=$minutes days=$validityDays series=$seriesHint → ${candidates.size} candidates: ${candidates.map { "${it.id}=${it.price}" }}")

        return if (candidates.size == 1) candidates[0].price else null
    }

    private fun balanceBeforeTransaction(txn: Transaction): Long? {
        val bal = txn.balance ?: return null
        // IN-direction types: balance = bal_before + amount → bal_before = bal - amount
        val inTypes = setOf("RECEIVED", "LOAN_RECEIVED", "SAVINGS_WITHDRAWAL")
        return if (txn.type in inTypes) {
            bal - txn.amount
        } else {
            bal + txn.amount + (txn.feeAndTax ?: 0L)
        }
    }

    // -----------------------------------------------------------------------
    // Internal transfer detection — run after backfill
    // -----------------------------------------------------------------------

    suspend fun detectInternalTransfers() = withContext(Dispatchers.IO) {
        val window = 15 * 60 * 1000L
        val unmatched = transactionDao.getUnflaggedTransactions()
        val profiles = cachedSimProfiles ?: simProfileDao.getAllList().also { cachedSimProfiles = it }
        val ownNumbers = profiles.map { it.phoneNumber }.filter { it.isNotBlank() }.toSet()
        val mePersonId = getOrCreateSelfPerson()

        unmatched.forEach { txn ->
            val counterpartType = when (txn.type) {
                "SENT", "MERCHANT_PAYMENT" -> "RECEIVED"
                "RECEIVED" -> "SENT"
                else -> return@forEach
            }
            val otherSlot = if (txn.simSlot == 0) 1 else 0
            val counterpart = transactionDao.findCounterpart(
                amount          = txn.amount,
                type            = counterpartType,
                simSlot         = otherSlot,
                aroundTimestamp = txn.timestamp,
                withinMs        = window
            ) ?: transactionDao.findAlreadyMarkedCounterpart(
                // Fallback: the other leg was already marked in a previous session before this one
                // was in the DB. Just link this orphaned leg to the same pair.
                amount          = txn.amount,
                type            = counterpartType,
                simSlot         = otherSlot,
                aroundTimestamp = txn.timestamp,
                withinMs        = window
            ) ?: return@forEach

            // If either transaction is linked to a person, verify that person's phone is one
            // of the user's own SIM numbers. Without this check, any coincidental SENT+RECEIVED
            // pair with the same amount from different people on different SIMs would be wrongly
            // flagged — suppressing real transactions from totals and corrupting the balance.
            if (txn.personId != null || counterpart.personId != null) {
                // Only reject the match when we have own-number data that positively identifies
                // the person as someone else. When ownNumbers is empty (user didn't save SIM
                // phone numbers during onboarding) we trust the counterpart pattern — same amount,
                // opposite direction, opposite SIM slot, within 5 minutes is already very specific.
                if (ownNumbers.isNotEmpty()) {
                    val txnPhone = txn.personId?.let { personDao.getById(it)?.phoneNumber }
                    val ctpPhone = counterpart.personId?.let { personDao.getById(it)?.phoneNumber }
                    if (txnPhone != null && txnPhone !in ownNumbers) {
                        if (BuildConfig.DEBUG) Log.d(TAG, "Internal transfer blocked: txn#${txn.id} personPhone=$txnPhone not in ownNumbers=$ownNumbers")
                        return@forEach
                    }
                    if (ctpPhone != null && ctpPhone !in ownNumbers) {
                        if (BuildConfig.DEBUG) Log.d(TAG, "Internal transfer blocked: counterpart#${counterpart.id} personPhone=$ctpPhone not in ownNumbers=$ownNumbers")
                        return@forEach
                    }
                }
            }

            if (BuildConfig.DEBUG) Log.d(TAG, "Internal transfer: txn#${txn.id} type=${txn.type} slot=${txn.simSlot} ↔ txn#${counterpart.id} type=${counterpart.type} slot=${counterpart.simSlot} amount=${txn.amount}")
            transactionDao.markBothAsInternalTransferFull(txn.id, counterpart.id, mePersonId)
        }
    }

    // Links any already-flagged internal-transfer records to the "Me" person without touching their type.
    suspend fun retroactiveMarkInternalTransfers() = withContext(Dispatchers.IO) {
        val stale = transactionDao.getInternalTransfersNotYetTyped()
        if (stale.isEmpty()) return@withContext
        val mePersonId = getOrCreateSelfPerson()
        stale.forEach { txn ->
            transactionDao.update(txn.copy(personId = mePersonId))
        }
        if (BuildConfig.DEBUG) Log.d(TAG, "retroactiveMarkInternalTransfers: linked ${stale.size} to Me person")
    }

    suspend fun retroactiveLinkWithdrawalsToSelf() = withContext(Dispatchers.IO) {
        val meId = getOrCreateSelfPerson()
        transactionDao.linkWithdrawalsToSelf(meId)
        if (BuildConfig.DEBUG) Log.d(TAG, "retroactiveLinkWithdrawalsToSelf: done (meId=$meId)")
    }

    private suspend fun getOrCreateSelfPerson(): Long {
        personDao.findByNameAndGroup("Me", "SELF")?.let { return it.id }
        val id = personDao.insertIfAbsent(
            com.sentecheck.v2.data.db.entity.Person(
                name        = "Me",
                phoneNumber = null,
                groupName   = "SELF",
                confirmed   = true
            )
        )
        if (id != -1L) return id
        return personDao.findByNameAndGroup("Me", "SELF")?.id ?: id
    }

    // -----------------------------------------------------------------------
    // Re-parse stale transactions after parser upgrade
    // -----------------------------------------------------------------------

    suspend fun reParseStaleTransactions() = withContext(Dispatchers.IO) {
        val stale = transactionDao.getByParserVersion(SmsParser.VERSION)
        stale.forEach { txn ->
            if (txn.rawBody == null) return@forEach
            try {
                val reparsed = SmsParser.parse(txn.rawBody, simSlot = txn.simSlot, timestamp = txn.timestamp)
                val newMerchantId = reparsed.merchantRaw?.takeIf { it.isNotBlank() }
                    ?.let { getOrCreateMerchant(it) }
                // For bundle notification types, the parser now returns merchantRaw=null.
                // Do NOT fall back to the old merchant_id — it would preserve the stale "MTN" entry.
                val isBundleType = reparsed.type == TransactionType.DATA_BUNDLE ||
                                   reparsed.type == TransactionType.VOICE_BUNDLE ||
                                   reparsed.type == TransactionType.COMBO_BUNDLE
                val merchantId = when {
                    newMerchantId != null -> newMerchantId
                    isBundleType          -> null
                    else                  -> txn.merchantId
                }
                val personId = reparsed.personPhone?.takeIf { it.isNotBlank() }
                    ?.let { getOrCreatePerson(it, reparsed.personName) }
                    ?: txn.personId
                transactionDao.update(
                    txn.copy(
                        type           = reparsed.type.name,
                        amount         = reparsed.amount,
                        merchantId     = merchantId,
                        personId       = personId,
                        balance        = reparsed.balance ?: txn.balance,
                        savingsBalance = reparsed.savingsBalance,
                        feeAndTax      = reparsed.feeAndTax ?: txn.feeAndTax,
                        parserVersion  = SmsParser.VERSION
                    )
                )
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.e(TAG, "Re-parse failed for txn ${txn.id}", e)
            }
        }
        // After re-parse, re-attempt bundle price patching. Check the re-parsed types in the DB
        // rather than the original stale types: UNKNOWN→DATA_BUNDLE transitions would be missed
        // by checking stale types, leaving those bundles stuck at amount=0.
        if (stale.isNotEmpty()) {
            patchZeroAmountBundles()
        }
    }

    // -----------------------------------------------------------------------
    // Retroactive: clean up FAILED TRANSACTION records already stored as UNKNOWN
    // -----------------------------------------------------------------------

    suspend fun retroactiveHandleFailedTransactions() = withContext(Dispatchers.IO) {
        val unknowns = transactionDao.getUnknownTransactions()
        var cleaned = 0
        unknowns.forEach { txn ->
            val body = txn.rawBody ?: return@forEach
            val tid = FAILED_TID_REGEX.find(body)?.groupValues?.getOrNull(1) ?: return@forEach
            // Soft-delete the original SENT (may or may not exist)
            val original = transactionDao.findByRawBodyLike("%$tid%")
            if (original != null && original.id != txn.id) {
                transactionDao.softDelete(original.id)
            }
            // Soft-delete the UNKNOWN FAILED record itself
            transactionDao.softDelete(txn.id)
            cleaned++
        }
        if (BuildConfig.DEBUG && cleaned > 0) Log.d(TAG, "retroactiveHandleFailedTransactions: cleaned $cleaned")
    }

    // -----------------------------------------------------------------------
    // Debug: log and re-parse stored UNKNOWN transactions
    // -----------------------------------------------------------------------

    suspend fun reParseUnknowns() = withContext(Dispatchers.IO) {
        val unknowns = transactionDao.getUnknownTransactions()
        if (BuildConfig.DEBUG) Log.d(TAG, "reParseUnknowns: ${unknowns.size} stored unknowns")
        unknowns.forEach { txn ->
            val body = txn.rawBody ?: run {
                if (BuildConfig.DEBUG) Log.w(TAG, "UNKNOWN id=${txn.id} has no rawBody")
                return@forEach
            }
            if (BuildConfig.DEBUG) Log.w(TAG, "UNKNOWN id=${txn.id} SIM${txn.simSlot}:\n$body")
            val reparsed = SmsParser.parse(body, simSlot = txn.simSlot, timestamp = txn.timestamp)
            if (reparsed.type != TransactionType.UNKNOWN) {
                if (BuildConfig.DEBUG) Log.d(TAG, "  → re-parsed as ${reparsed.type}")
                val merchantId = reparsed.merchantRaw?.takeIf { it.isNotBlank() }
                    ?.let { getOrCreateMerchant(it) }
                transactionDao.update(
                    txn.copy(
                        type          = reparsed.type.name,
                        amount        = reparsed.amount,
                        merchantId    = merchantId,
                        parserVersion = SmsParser.VERSION
                    )
                )
            }
        }
    }

    // -----------------------------------------------------------------------
    // Retroactive dedup — run once after backfill or on upgrade
    // -----------------------------------------------------------------------

    suspend fun retroactiveDedup(): Int = withContext(Dispatchers.IO) {
        var removed = 0
        val all = transactionDao.getAllWithRawBody()

        // 1. Exact body duplicates — same SMS retransmitted hours later
        all.groupBy { it.rawBody!! }
            .values.filter { it.size > 1 }
            .forEach { group ->
                val keepId = group.minOf { it.id }
                group.filter { it.id != keepId }.forEach {
                    transactionDao.softDelete(it.id)
                    removed++
                }
            }

        // 2. Financial Transaction Id duplicates — same savings event, different SMS bodies
        // (also covers MTN merchant payments where two SMS are sent for the same transaction
        //  with different merchant name formats, e.g. "BUNGA BETHEL 318926" vs "BUNGA BETHEL SUPERMARKET")
        val codeStylePattern = Regex("""\s+\d{5,}$""")
        all.mapNotNull { txn ->
            FINANCIAL_TID_REGEX.find(txn.rawBody!!)?.groupValues?.getOrNull(1)?.let { tid -> tid to txn }
        }
            .groupBy { it.first }
            .values.filter { it.size > 1 }
            .forEach { group ->
                val keepId = group.minOf { it.second.id }
                var keptTxn = group.first { it.second.id == keepId }.second

                group.filter { it.second.id != keepId }.forEach { (_, removedTxn) ->
                    val keptMerchantId    = keptTxn.merchantId
                    val removedMerchantId = removedTxn.merchantId
                    if (keptMerchantId != null && removedMerchantId != null
                            && keptMerchantId != removedMerchantId) {
                        val km = merchantDao.getById(keptMerchantId)
                        val rm = merchantDao.getById(removedMerchantId)
                        // Prefer the descriptive name over a code-suffixed one ("NAME 318926")
                        if (km != null && rm != null
                                && codeStylePattern.containsMatchIn(km.rawSender)
                                && !codeStylePattern.containsMatchIn(rm.rawSender)) {
                            transactionDao.update(keptTxn.copy(merchantId = removedMerchantId))
                            keptTxn = keptTxn.copy(merchantId = removedMerchantId)
                            merchantDao.deleteIfNoTransactions(keptMerchantId)
                        }
                    }

                    transactionDao.softDelete(removedTxn.id)
                    // Clean up the merchant that was only referenced by this duplicate
                    if (removedMerchantId != null && removedMerchantId != keptTxn.merchantId) {
                        merchantDao.deleteIfNoTransactions(removedMerchantId)
                    }
                    removed++
                }
            }

        // 3. Wewole loan duplicates — 3 SMS per loan (RECEIVED + terms + confirmation),
        //    all LOAN_RECEIVED, all within 30 minutes. Old 5-min window missed them.
        transactionDao.getAllLoanReceived()
            .groupBy { it.amount to it.simSlot }
            .values.filter { it.size > 1 }
            .forEach { group ->
                val sorted = group.sortedBy { it.timestamp }
                val clusters = mutableListOf<MutableList<Transaction>>()
                sorted.forEach { txn ->
                    val cluster = clusters.lastOrNull()
                        ?.takeIf { it.last().timestamp + 1_800_000L >= txn.timestamp }
                    if (cluster != null) cluster.add(txn) else clusters.add(mutableListOf(txn))
                }
                clusters.filter { it.size > 1 }.forEach { cluster ->
                    // Keep the record with the most data (balance + feeAndTax preferred)
                    val keep = cluster.maxByOrNull { txn ->
                        (if (txn.balance != null) 2 else 0) + (if (txn.feeAndTax != null) 1 else 0)
                    } ?: cluster.first()
                    cluster.filter { it.id != keep.id }.forEach { dup ->
                        keep.balance   ?: dup.balance?.let   { transactionDao.patchBalanceIfNull(keep.id, it) }
                        keep.feeAndTax ?: dup.feeAndTax?.let { transactionDao.patchFeeAndTaxIfNull(keep.id, it) }
                        transactionDao.softDelete(dup.id)
                        removed++
                    }
                }
            }

        // 4. Card load pair duplicates — AirtelWeb "card loaded" + AirtelMoney "PAID to AM Global Pay"
        //    both stored as MERCHANT_PAYMENT for "Airtel Virtual Card", same amount/simSlot, ≤2h apart.
        transactionDao.getAllWithRawBody()
            .filter { it.type == "MERCHANT_PAYMENT" &&
                (it.rawBody!!.contains("has been loaded with UGX", ignoreCase = true) ||
                 it.rawBody!!.contains("AM Global Pay", ignoreCase = true)) }
            .groupBy { it.amount to it.simSlot }
            .values.filter { it.size > 1 }
            .forEach { group ->
                val sorted = group.sortedBy { it.timestamp }
                sorted.zipWithNext().forEach { (a, b) ->
                    if (b.timestamp - a.timestamp <= 7_200_000L) {
                        // Keep AirtelMoney "PAID" (has wallet balance); soft-delete AirtelWeb "loaded"
                        val (keep, drop) = if (a.rawBody!!.contains("PAID UGX", ignoreCase = true))
                            a to b else b to a
                        keep.balance ?: drop.balance?.let { transactionDao.patchBalanceIfNull(keep.id, it) }
                        transactionDao.softDelete(drop.id)
                        removed++
                    }
                }
            }

        if (BuildConfig.DEBUG) Log.d(TAG, "retroactiveDedup: removed $removed duplicates")
        removed
    }

    // -----------------------------------------------------------------------
    // Side-channel data refresh — run on every app open to keep advance/card
    // balances current without relying on backfill processing order.
    // -----------------------------------------------------------------------

    suspend fun refreshSideChannelData() = withContext(Dispatchers.IO) {
        val projection  = arrayOf("body", "date")
        val cr          = context.contentResolver

        // Most recent MOMOADVANCE available balance
        cr.query(
            Uri.parse("content://sms/inbox"),
            projection,
            "body LIKE '%MOMOADVANCE balance is UGX%'",
            null,
            "date DESC LIMIT 1"
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val body = cursor.getString(cursor.getColumnIndexOrThrow("body"))
                val date = cursor.getLong(cursor.getColumnIndexOrThrow("date"))
                SmsParser.parse(body, simSlot = 0, timestamp = date)
                    .advanceAvailable?.let { securePrefs?.updateMomoAdvanceAvailable(it, date) }
            }
        }

        // Most recent Airtel virtual card balance
        cr.query(
            Uri.parse("content://sms/inbox"),
            projection,
            "body LIKE '%New card bal:%'",
            null,
            "date DESC LIMIT 1"
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val body = cursor.getString(cursor.getColumnIndexOrThrow("body"))
                val date = cursor.getLong(cursor.getColumnIndexOrThrow("date"))
                SmsParser.parse(body, simSlot = 1, timestamp = date)
                    .cardBalance?.let { securePrefs?.updateAirtelCardBalance(it, date) }
            }
        }
    }

    // -----------------------------------------------------------------------
    // ContentResolver query
    // -----------------------------------------------------------------------

    private fun querySmsInbox(since: Long, limit: Int = Int.MAX_VALUE): List<RawSms>? {
        val projection = arrayOf("_id", "address", "body", "date", "sub_id", "service_center")
        // MTN USSD bundle confirmations ("you have loaded a…", "Data bundle loaded for…") contain
        // no "UGX" — they'd be silently excluded by a UGX-only filter. Include all known
        // financial-SMS keywords so backfill doesn't miss them.
        val bodyFilter = """(
            body LIKE '%UGX%'
            OR body LIKE '%MoMo%'
            OR body LIKE '%Mobile Money%'
            OR body LIKE '%MoKash%'
            OR body LIKE '%bundle loaded%'
            OR body LIKE '%you have loaded a%'
            OR body LIKE '%Wewole%'
        )"""
        val selection = if (since > 0) "date > ? AND $bodyFilter" else bodyFilter
        val selectionArgs = if (since > 0) arrayOf(since.toString()) else null
        val sortOrder = if (limit < Int.MAX_VALUE) "date DESC LIMIT $limit" else "date DESC"

        return try {
            context.contentResolver.query(
                Uri.parse("content://sms/inbox"),
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idIdx    = cursor.getColumnIndexOrThrow("_id")
                val addrIdx  = cursor.getColumnIndexOrThrow("address")
                val bodyIdx  = cursor.getColumnIndexOrThrow("body")
                val dateIdx  = cursor.getColumnIndexOrThrow("date")
                val subIdx   = cursor.getColumnIndex("sub_id")
                val scIdx    = cursor.getColumnIndex("service_center")
                val slotIdx  = cursor.getColumnIndex("sim_slot")  // Samsung/OEM extension
                buildList {
                    while (cursor.moveToNext()) {
                        add(
                            RawSms(
                                id             = cursor.getString(idIdx),
                                address        = cursor.getString(addrIdx) ?: "",
                                body           = cursor.getString(bodyIdx) ?: "",
                                date           = cursor.getLong(dateIdx),
                                subscriptionId = if (subIdx  >= 0) cursor.getInt(subIdx)    else -1,
                                serviceCenter  = if (scIdx   >= 0) cursor.getString(scIdx)  ?: "" else "",
                                nativeSimSlot  = if (slotIdx >= 0) cursor.getInt(slotIdx)   else -1
                            )
                        )
                    }
                }
            } ?: emptyList()
        } catch (e: SecurityException) {
            if (BuildConfig.DEBUG) Log.e(TAG, "SMS permission denied", e)
            null  // distinct from empty: caller must handle as permission revoked
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "ContentResolver query failed", e)
            emptyList()
        }
    }

    private fun isMoMoSms(body: String): Boolean {
        // Pending approval / authorization requests — not completed transactions
        if (body.contains("My Approvals", ignoreCase = true)) return false
        if (body.contains("requested a withdrawal", ignoreCase = true) &&
            body.contains("authorize", ignoreCase = true)) return false
        if (body.contains("preapproval", ignoreCase = true) &&
            body.contains("canceled", ignoreCase = true)) return false
        return body.contains("UGX", ignoreCase = true) ||
            body.contains("MoMo", ignoreCase = true) ||
            body.contains("Mobile Money", ignoreCase = true) ||
            body.contains("MoKash", ignoreCase = true) ||
            body.contains("bundle loaded", ignoreCase = true) ||
            body.contains("you have loaded a", ignoreCase = true) ||
            body.contains("Wewole", ignoreCase = true)
    }

    private suspend fun resolveSimSlot(
        subscriptionId: Int,
        address: String = "",
        body: String = "",
        serviceCenter: String = "",
        nativeSimSlot: Int = -1
    ): Int {
        // Tier 0: OEM sim_slot column — most reliable, set by the device firmware (Samsung, etc.)
        if (nativeSimSlot >= 0) return nativeSimSlot

        val profiles = cachedSimProfiles ?: simProfileDao.getAllList().also { cachedSimProfiles = it }

        // Tier 1: Address-based — network sender names map 1:1 to a SIM.
        val resolvedByAddress: Int? = if (address.isNotBlank()) {
            val isMtn    = address.contains("MTN",    ignoreCase = true)
            val isAirtel = address.contains("Airtel", ignoreCase = true)
            when {
                isMtn    -> profiles.find { it.label.contains("MTN",    ignoreCase = true) }?.slot
                isAirtel -> profiles.find { it.label.contains("Airtel", ignoreCase = true) }?.slot
                else     -> null
            }
        } else null

        if (resolvedByAddress != null) {
            // Learn: record this SMSC → slot so future service SMSes on the same SIM are resolved correctly.
            if (serviceCenter.isNotBlank() && !smscSlotCache.containsKey(serviceCenter)) {
                if (smscSlotCache.isEmpty()) {
                    smscSlotCache = securePrefs?.smscSlotMap?.toMutableMap() ?: mutableMapOf()
                }
                smscSlotCache[serviceCenter] = resolvedByAddress
                securePrefs?.smscSlotMap = smscSlotCache
            }
            return resolvedByAddress
        }

        // Tier 2: SMSC-based — set by network infrastructure, reliable even for service SMSes.
        if (serviceCenter.isNotBlank()) {
            if (smscSlotCache.isEmpty()) {
                smscSlotCache = securePrefs?.smscSlotMap?.toMutableMap() ?: mutableMapOf()
            }
            smscSlotCache[serviceCenter]?.let { return it }
        }

        // Tier 3: Body keywords — last resort before subscription ID.
        if (body.isNotBlank()) {
            val lower = body.lowercase()
            val bodyHasAirtel = "airtel money" in lower
            val bodyHasMtn    = "mtn mobile money" in lower || "mtn momo" in lower ||
                                 "mokash" in lower || lower.startsWith("y'ello")
            if (bodyHasAirtel && !bodyHasMtn)
                profiles.find { it.label.contains("Airtel", ignoreCase = true) }?.let { return it.slot }
            if (bodyHasMtn && !bodyHasAirtel)
                profiles.find { it.label.contains("MTN",    ignoreCase = true) }?.let { return it.slot }
        }

        // Tier 4: subscription ID (unreliable on Mediatek but better than nothing).
        if (subscriptionId < 0) return 0
        return try {
            val slot = SubscriptionManager.getSlotIndex(subscriptionId)
            if (slot == SubscriptionManager.INVALID_SIM_SLOT_INDEX) 0 else slot
        } catch (_: Exception) { 0 }
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private suspend fun getOrCreatePerson(normalizedPhone: String, name: String?): Long? {
        personDao.findByPhone(normalizedPhone)?.let { return it.id }
        if (name.isNullOrBlank()) return null
        val id = personDao.insertIfAbsent(
            Person(name = name.trim(), phoneNumber = normalizedPhone, groupName = "OTHER", confirmed = false)
        )
        // insertIfAbsent returns -1 on conflict (race condition); fall back to lookup
        return if (id != -1L) id else personDao.findByPhone(normalizedPhone)?.id
    }

    private suspend fun getOrCreateMerchant(rawSender: String): Long? {
        val resolved = MERCHANT_ALIASES[rawSender] ?: rawSender
        merchantDao.findByRawSender(resolved)?.let { return it.id }
        val newMerchant = Merchant(
            rawSender   = resolved,
            displayName = resolved,
            category    = "OTHER",
            confirmed   = false
        )
        val id = merchantDao.insert(newMerchant)
        return if (id != -1L) id else null
    }

    private fun contentHash(parsed: ParsedTransaction): String {
        val minuteTs = (parsed.timestamp / 60_000L) * 60_000L
        // personPhone (or name as fallback) disambiguates two transactions from different
        // people with the same amount in the same minute — without it they'd collide and one
        // would be silently dropped.
        val person = parsed.personPhone ?: parsed.personName ?: ""
        val input = "${parsed.amount}|${parsed.type.name}|$minuteTs|${parsed.merchantRaw ?: ""}|$person"
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun computeMonthKey(epochMs: Long): String {
        val local = Instant.ofEpochMilli(epochMs).atZone(EAT)
        return "${local.year}-${local.monthValue.toString().padStart(2, '0')}"
    }

    private fun ParsedTransaction.toEntity(
        smsId: String,
        contentHash: String,
        deviceId: String,
        merchantId: Long? = null,
        personId: Long? = null
    ) = Transaction(
        smsId = smsId,
        simSlot = simSlot,
        rawBody = rawBody,
        amount = amount,
        type = type.name,
        merchantId = merchantId,
        personId = personId,
        timestamp = timestamp,
        monthKey = computeMonthKey(timestamp),
        isInternalTransfer = false,
        note = null,
        feeAndTax = feeAndTax,
        balance = balance,
        savingsBalance = savingsBalance,
        contentHash = contentHash,
        parserVersion = SmsParser.VERSION,
        syncedAt = null,
        deviceId = deviceId,
        serverId = null,
        isDeleted = false,
        createdAt = System.currentTimeMillis()
    )
}
