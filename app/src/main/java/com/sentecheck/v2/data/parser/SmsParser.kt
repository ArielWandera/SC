package com.sentecheck.v2.data.parser

import android.util.Log
import com.sentecheck.v2.BuildConfig
import java.math.BigDecimal
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.Instant

// ---------------------------------------------------------------------------
// Domain types
// ---------------------------------------------------------------------------

enum class Direction { IN, OUT }

enum class TransactionType {
    RECEIVED,
    SENT,
    MERCHANT_PAYMENT,
    AIRTIME,
    DATA_BUNDLE,
    VOICE_BUNDLE,
    WITHDRAWAL,
    FEE,
    INTERNAL_TRANSFER,
    LOAN_RECEIVED,
    LOAN_REPAYMENT,
    UNKNOWN
}

data class ParsedTransaction(
    val amount: Long,
    val direction: Direction,
    val type: TransactionType,
    val merchantRaw: String?,
    val personName: String?,
    val personPhone: String?,
    val balance: Long?,
    val feeAndTax: Long? = null,
    val simSlot: Int,
    val timestamp: Long,
    val rawBody: String
)

// ---------------------------------------------------------------------------
// Parser
// ---------------------------------------------------------------------------

object SmsParser {

    const val VERSION = 4

    private val EAT = ZoneId.of("Africa/Kampala")

    // -----------------------------------------------------------------------
    // MTN patterns — all compiled once at object load time
    // -----------------------------------------------------------------------

    // "Y'ello. You have sent UGX 1,000 to 256700000000, NAME,SURNAME. Fee:UGX 100."
    private val MTN_SENT_PERSON = Regex(
        """you have sent UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+to\s+(?<phone>\d+),\s*(?<name>[A-Z ,]+?)\.""" +
        """(?:.*?[Ff]ee:?\s*UGX\s*(?<fee>[\d,]+(?:\.\d+)?))?""" +
        """(?:.*?balance is now UGX\s+(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "MERCHANT NAME has deducted UGX 1,000 at a fee of UGX 100."
    private val MTN_MERCHANT_DEDUCTION = Regex(
        """(?:Y'ello\.\s+)?(?<merchant>.+?)\s+has deducted UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+at a fee of(?:.*?[Nn]ew balance is:?\s*UGX\s+(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "You have withdrawn UGX 1,000 on YYYY-MM-DD. Fee: UGX 100, Tax: UGX 50."
    private val MTN_WITHDRAWAL = Regex(
        """you have withdrawn UGX\s+(?<amount>[\d,]+(?:\.\d+)?)""" +
        """(?:.*?[Ff]ee:\s*UGX\s+(?<fee>[\d,]+(?:\.\d+)?))?""" +
        """(?:.*?[Tt]ax:\s*UGX\s+(?<tax>[\d,]+(?:\.\d+)?))?""" +
        """(?:.*?[Nn]ew balance:\s*UGX\s+(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "You have deposited UGX 1,000 from MERCHANT NAME on YYYY-MM-DD."
    private val MTN_DEPOSIT_FROM_BUSINESS = Regex(
        """you have deposited UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+from\s+(?<merchant>.+?)\s+on.*?""" +
        """(?:[Nn]ew balance:\s*UGX\s+(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "You have bought UGX 1,000 airtime. New MoMo balance: UGX 10,000."
    private val MTN_AIRTIME = Regex(
        """you have bought UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+airtime""" +
        """(?:.*?[Nn]ew\s+(?:MoMo\s+)?balance:\s*UGX\s+(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "You have received UGX 1,000 from Airtel Money on YYYY-MM-DD. Reason: FIRST LAST, 0700000000."
    private val MTN_RECEIVED_CROSS_NETWORK = Regex(
        """you have received UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+from\s+(?<source>.+?)\s+on""" +
        """(?:.*?[Rr]eason:\s*(?<name>[A-Z ]+?)\s*,\s*(?<phone>\d+))?""" +
        """(?:.*?[Nn]ew balance:\s*UGX\s+(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // -----------------------------------------------------------------------
    // Airtel patterns
    // -----------------------------------------------------------------------

    // "RECEIVED. TID 000000000000. UGX 1,000 from 700000000, FIRST LAST. Bal UGX 10,000."
    private val AIRTEL_RECEIVED_PERSON = Regex(
        """RECEIVED\.\s*TID\s+\d+\.\s*UGX\s*(?<amount>[\d,]+(?:\.\d+)?)\s+from\s+(?<phone>\d+),\s*(?<name>[^.]+?)\.\s*Bal\s+UGX\s+(?<balance>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "You have gifted 0700000000 3day 2.2GB and charged 1,000shs."
    private val AIRTEL_BUNDLE_GIFTED = Regex(
        """you have gifted\s+(?<phone>\d+).*?charged\s+(?<amount>[\d,]+)\s*shs""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "You have successfully subscribed to BUNDLE_NAME and charged 1,000 shs."
    private val AIRTEL_BUNDLE_SUBSCRIPTION = Regex(
        """you have successfully subscribed to\s+(?<bundle>.+?)\s+and charged\s+(?<amount>[\d,]+)\s*shs""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "CASH DEPOSIT of UGX 1,000 from SOURCE NAME."
    private val AIRTEL_CASH_DEPOSIT = Regex(
        """CASH DEPOSIT of UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+from\s+(?<source>.+?)\.""" +
        """\s*Bal UGX\s+(?<balance>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "SENT UGX 1,000 to FIRST LAST NAME on 256700000000."
    private val AIRTEL_SENT = Regex(
        """SENT UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+to\s+(?<name>.+?)\s+on\s+(?<phone>\d+)\.""" +
        """.*?Bal UGX\s+(?<balance>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "Topup successful: UGX 1,000 for 0700000000. Bal: UGX 10,000."
    private val AIRTEL_AIRTIME = Regex(
        """[Tt]opup successful:\s*UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+for\s+(?<phone>\d+)""" +
        """(?:.*?Bal:\s*UGX\s+(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "PAID.TID 000000000000. UGX 1,000 to AIRTEL BEERAKO AIRTIME LOAN RECOVERIES Charge UGX 0. Bal UGX 10,000."
    private val AIRTEL_BEERAKO = Regex(
        """^PAID\..*?UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+to\s+(?<merchant>.+?)\s+Charge.*?Bal\s+UGX\s+(?<balance>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "WITHDRAWN. TID 000000000000. UGX 1,000 with Agent ID: 000000. Fee UGX 100. Tax UGX 50. Bal UGX 10,000."
    private val AIRTEL_WITHDRAWAL = Regex(
        """WITHDRAWN\..*?UGX\s*(?<amount>[\d,]+(?:\.\d+)?)""" +
        """(?:.*?Fee UGX\s+(?<fee>[\d,]+(?:\.\d+)?))?""" +
        """(?:.*?Tax UGX\s+(?<tax>[\d,]+(?:\.\d+)?))?""" +
        """.*?Bal UGX\s+(?<balance>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "You have paid UGX 1,000 to MERCHANT NAME on 2026-01-01. New balance is: UGX 10,000."
    private val MTN_PAID_TO_MERCHANT = Regex(
        """you have paid UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+to\s+(?<merchant>.+?)\s+on\b""" +
        """(?:.*?[Nn]ew balance(?:\s+is)?:?\s*(?:UGX\s+)?(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "You have paid MERCHANT NAME UGX 1,000. Fee: UGX 0. New balance: UGX 10,000."
    private val MTN_PAID_MERCHANT_DEBIT = Regex(
        """you have paid (?<merchant>.+?)\s+UGX\s+(?<amount>[\d,]+(?:\.\d+)?)""" +
        """(?:.*?[Nn]ew balance(?:\s+is)?:?\s*(?:UGX\s+)?(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "Y'ello. You have repaid UGX 1,000 on 2026-01-01. Your Loan is fully settled."
    private val MTN_MOMO_ADVANCE_REPAYMENT = Regex(
        """you have repaid UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+on""",
        setOf(RegexOption.IGNORE_CASE)
    )

    // "SENT.TID 000000000000. UGX 1,000 to FIRST LAST 256700000000. Fee UGX 100. Bal UGX 10,000."
    private val AIRTEL_SENT_TID = Regex(
        """^SENT\.TID\s+\d+\.\s*UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+to\s+(?<name>[A-Za-z ]+?)\s+(?<phone>\d{9,12})""" +
        """.*?Bal\s+UGX\s+(?<balance>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // -----------------------------------------------------------------------
    // Loan patterns (MTN MoKash + Airtel Wewole)
    // -----------------------------------------------------------------------

    // "Your MoKash loan of UGX X has been disbursed to your account"
    private val MTN_LOAN_RECEIVED = Regex(
        """(?:MoKash|mokash).*?loan of UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+has been disbursed""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "Congratulations! UGX X Wewole loan credited to your Airtel Money"
    private val AIRTEL_LOAN_RECEIVED = Regex(
        """UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+Wewole loan credited""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "Loan repayment of UGX X received. Remaining balance: UGX X"
    private val LOAN_REPAYMENT = Regex(
        """[Ll]oan repayment of UGX\s+(?<amount>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE)
    )

    // -----------------------------------------------------------------------
    // MTN bundle USSD confirmations — no price in message, amount resolved later
    // -----------------------------------------------------------------------

    // "Y'ello, you have loaded a BUNDLE NAME of 40 minutes for 256700000000 expiring..."
    private val MTN_VOICE_BUNDLE_LOADED = Regex(
        """you have loaded a (?<bundle>[^.]+?)\s+(?:of \d|expiring)""",
        setOf(RegexOption.IGNORE_CASE)
    )

    // "Data bundle loaded for 0700000000: 2GB expiring: in 3 days..."
    private val MTN_DATA_BUNDLE_LOADED = Regex(
        """[Dd]ata bundle loaded for\s+(?<phone>\d+)""",
        setOf(RegexOption.IGNORE_CASE)
    )

    // -----------------------------------------------------------------------
    // Airtime / data bundle / voice bundle detection
    // -----------------------------------------------------------------------

    // "DATA BUNDLE of UGX 5,000 purchased", "data bundle worth UGX 3,000",
    // "internet bundle of UGX 2,000", "data pack for UGX 1,000"
    private val DATA_BUNDLE_PATTERN = Regex(
        """(?:data\s*bundle|data\s*pack|data\s*booster|internet\s*bundle|internet\s*pack)""" +
        """.*?UGX\s*(?<amount>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "VOICE BUNDLE of UGX 2,000 purchased", "voice bundle worth UGX 1,000",
    // "talktime bundle for UGX 500"
    private val VOICE_BUNDLE_PATTERN = Regex(
        """(?:voice\s*bundle|talktime\s*bundle|voice\s*pack|talk\s*bundle)""" +
        """.*?UGX\s*(?<amount>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // -----------------------------------------------------------------------
    // Public API
    // -----------------------------------------------------------------------

    /**
     * Parse a single SMS body. Never returns null — worst case returns UNKNOWN.
     */
    fun parse(body: String, simSlot: Int = 0, timestamp: Long = System.currentTimeMillis()): ParsedTransaction {
        return tryMtnSentPerson(body, simSlot, timestamp)
            ?: tryMtnMerchantDeduction(body, simSlot, timestamp)
            ?: tryMtnWithdrawal(body, simSlot, timestamp)
            ?: tryMtnDepositFromBusiness(body, simSlot, timestamp)
            ?: tryMtnReceivedCrossNetwork(body, simSlot, timestamp)
            ?: tryMtnAirtime(body, simSlot, timestamp)
            ?: tryMtnPaidToMerchant(body, simSlot, timestamp)
            ?: tryMtnPaidMerchantDebit(body, simSlot, timestamp)
            ?: tryAirtelReceivedPerson(body, simSlot, timestamp)
            ?: tryAirtelBundleGifted(body, simSlot, timestamp)
            ?: tryAirtelBundleSubscription(body, simSlot, timestamp)
            ?: tryAirtelCashDeposit(body, simSlot, timestamp)
            ?: tryAirtelSent(body, simSlot, timestamp)
            ?: tryAirtelSentTid(body, simSlot, timestamp)
            ?: tryAirtelBeerako(body, simSlot, timestamp)
            ?: tryAirtelWithdrawal(body, simSlot, timestamp)
            ?: tryAirtelAirtime(body, simSlot, timestamp)
            ?: tryMtnLoanReceived(body, simSlot, timestamp)
            ?: tryAirtelLoanReceived(body, simSlot, timestamp)
            ?: tryMtnMomoAdvanceRepayment(body, simSlot, timestamp)
            ?: tryLoanRepayment(body, simSlot, timestamp)
            ?: tryMtnVoiceBundleLoaded(body, simSlot, timestamp)
            ?: tryMtnDataBundleLoaded(body, simSlot, timestamp)
            ?: tryDataBundle(body, simSlot, timestamp)
            ?: tryVoiceBundle(body, simSlot, timestamp)
            ?: unknown(body, simSlot, timestamp)
    }

    // -----------------------------------------------------------------------
    // MTN parsers
    // -----------------------------------------------------------------------

    private fun tryMtnSentPerson(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        val m = MTN_SENT_PERSON.find(body) ?: return null
        return ParsedTransaction(
            amount = parseAmount(m.groups["amount"]!!.value),
            direction = Direction.OUT,
            type = TransactionType.SENT,
            merchantRaw = null,
            personName = m.groups["name"]?.value?.trim()?.titleCase(),
            personPhone = m.groups["phone"]?.value?.let { normalizeUgandaPhone(it) },
            balance = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    private fun tryMtnMerchantDeduction(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("has deducted", ignoreCase = true)) return null
        val m = MTN_MERCHANT_DEDUCTION.find(body) ?: return null
        return ParsedTransaction(
            amount = parseAmount(m.groups["amount"]!!.value),
            direction = Direction.OUT,
            type = TransactionType.MERCHANT_PAYMENT,
            merchantRaw = m.groups["merchant"]?.value?.trim(),
            personName = null,
            personPhone = null,
            balance = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    private fun tryMtnWithdrawal(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("withdrawn", ignoreCase = true)) return null
        // Skip Airtel WITHDRAWN (handled separately)
        if (body.trimStart().startsWith("WITHDRAWN", ignoreCase = true)) return null
        val m = MTN_WITHDRAWAL.find(body) ?: return null
        val fee = m.groups["fee"]?.value?.let { parseAmount(it) } ?: 0L
        val tax = m.groups["tax"]?.value?.let { parseAmount(it) } ?: 0L
        return ParsedTransaction(
            amount = parseAmount(m.groups["amount"]!!.value),
            direction = Direction.OUT,
            type = TransactionType.WITHDRAWAL,
            merchantRaw = null,
            personName = null,
            personPhone = null,
            balance = m.groups["balance"]?.value?.let { parseAmount(it) },
            feeAndTax = if (fee > 0 || tax > 0) fee + tax else null,
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    private fun tryMtnDepositFromBusiness(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("deposited", ignoreCase = true)) return null
        val m = MTN_DEPOSIT_FROM_BUSINESS.find(body) ?: return null
        return ParsedTransaction(
            amount = parseAmount(m.groups["amount"]!!.value),
            direction = Direction.IN,
            type = TransactionType.RECEIVED,
            merchantRaw = m.groups["merchant"]?.value?.trim(),
            personName = null,
            personPhone = null,
            balance = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    private fun tryMtnReceivedCrossNetwork(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("received", ignoreCase = true)) return null
        val m = MTN_RECEIVED_CROSS_NETWORK.find(body) ?: return null
        val amountGroup = m.groups["amount"] ?: return null
        return ParsedTransaction(
            amount = parseAmount(amountGroup.value),
            direction = Direction.IN,
            type = TransactionType.RECEIVED,
            merchantRaw = m.groups["source"]?.value?.trim(),
            personName = m.groups["name"]?.value?.trim()?.titleCase(),
            personPhone = m.groups["phone"]?.value?.let { normalizeUgandaPhone(it) },
            balance = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    // -----------------------------------------------------------------------
    // Airtel parsers
    // -----------------------------------------------------------------------

    private fun tryAirtelReceivedPerson(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.trimStart().startsWith("RECEIVED.", ignoreCase = true)) return null
        val m = AIRTEL_RECEIVED_PERSON.find(body) ?: return null
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.IN,
            type        = TransactionType.RECEIVED,
            merchantRaw = null,
            personName  = m.groups["name"]?.value?.trim()?.titleCase(),
            personPhone = m.groups["phone"]?.value?.let { normalizeUgandaPhone(it) },
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    private fun tryAirtelBundleGifted(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("you have gifted", ignoreCase = true)) return null
        val m = AIRTEL_BUNDLE_GIFTED.find(body) ?: return null
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.OUT,
            type        = TransactionType.DATA_BUNDLE,
            merchantRaw = null,
            personName  = null,
            personPhone = m.groups["phone"]?.value?.let { normalizeUgandaPhone(it) },
            balance     = null,
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    private fun tryAirtelBundleSubscription(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("successfully subscribed", ignoreCase = true)) return null
        val m = AIRTEL_BUNDLE_SUBSCRIPTION.find(body) ?: return null
        val bundle = m.groups["bundle"]?.value ?: ""
        val isVoice = bundle.contains("min", ignoreCase = true) &&
                      !bundle.contains("mb", ignoreCase = true) &&
                      !bundle.contains("gb", ignoreCase = true)
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.OUT,
            type        = if (isVoice) TransactionType.VOICE_BUNDLE else TransactionType.DATA_BUNDLE,
            merchantRaw = null,
            personName  = null,
            personPhone = null,
            balance     = null,
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    private fun tryAirtelCashDeposit(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("CASH DEPOSIT", ignoreCase = true)) return null
        val m = AIRTEL_CASH_DEPOSIT.find(body) ?: return null
        return ParsedTransaction(
            amount = parseAmount(m.groups["amount"]!!.value),
            direction = Direction.IN,
            type = TransactionType.RECEIVED,
            merchantRaw = m.groups["source"]?.value?.trim(),
            personName = null,
            personPhone = null,
            balance = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    private fun tryAirtelSent(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.trimStart().startsWith("SENT", ignoreCase = true)) return null
        val m = AIRTEL_SENT.find(body) ?: return null
        val name = m.groups["name"]?.value?.trim() ?: ""
        val phone = m.groups["phone"]?.value
        // Distinguish person vs business: if name is all-caps with 2+ words, treat as person
        val isPerson = name.isNotEmpty() && name.any { it.isLetter() }
        return ParsedTransaction(
            amount = parseAmount(m.groups["amount"]!!.value),
            direction = Direction.OUT,
            type = TransactionType.SENT,
            merchantRaw = if (!isPerson) name else null,
            personName = if (isPerson) name.titleCase() else null,
            personPhone = phone?.let { normalizeUgandaPhone(it) },
            balance = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    private fun tryAirtelBeerako(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.trimStart().startsWith("PAID.", ignoreCase = true)) return null
        val m = AIRTEL_BEERAKO.find(body) ?: return null
        val merchant = m.groups["merchant"]?.value?.trim()
        val isLoan = merchant != null && (
            merchant.contains("BEERAKO", ignoreCase = true) ||
            merchant.contains("LOAN", ignoreCase = true)
        )
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.OUT,
            type        = if (isLoan) TransactionType.LOAN_REPAYMENT else TransactionType.MERCHANT_PAYMENT,
            merchantRaw = merchant,
            personName  = null,
            personPhone = null,
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    private fun tryAirtelWithdrawal(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.trimStart().startsWith("WITHDRAWN", ignoreCase = true)) return null
        val m = AIRTEL_WITHDRAWAL.find(body) ?: return null
        val fee = m.groups["fee"]?.value?.let { parseAmount(it) } ?: 0L
        val tax = m.groups["tax"]?.value?.let { parseAmount(it) } ?: 0L
        return ParsedTransaction(
            amount = parseAmount(m.groups["amount"]!!.value),
            direction = Direction.OUT,
            type = TransactionType.WITHDRAWAL,
            merchantRaw = null,
            personName = null,
            personPhone = null,
            balance = m.groups["balance"]?.value?.let { parseAmount(it) },
            feeAndTax = if (fee > 0 || tax > 0) fee + tax else null,
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    // -----------------------------------------------------------------------
    // Loan parsers
    // -----------------------------------------------------------------------

    private fun tryMtnLoanReceived(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        val m = MTN_LOAN_RECEIVED.find(body) ?: return null
        return ParsedTransaction(
            amount = parseAmount(m.groups["amount"]!!.value),
            direction = Direction.IN,
            type = TransactionType.LOAN_RECEIVED,
            merchantRaw = "MTN MoKash",
            personName = null,
            personPhone = null,
            balance = null,
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    private fun tryAirtelLoanReceived(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        val m = AIRTEL_LOAN_RECEIVED.find(body) ?: return null
        return ParsedTransaction(
            amount = parseAmount(m.groups["amount"]!!.value),
            direction = Direction.IN,
            type = TransactionType.LOAN_RECEIVED,
            merchantRaw = "Airtel Wewole",
            personName = null,
            personPhone = null,
            balance = null,
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    private fun tryLoanRepayment(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        val m = LOAN_REPAYMENT.find(body) ?: return null
        return ParsedTransaction(
            amount = parseAmount(m.groups["amount"]!!.value),
            direction = Direction.OUT,
            type = TransactionType.LOAN_REPAYMENT,
            merchantRaw = null,
            personName = null,
            personPhone = null,
            balance = null,
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    private fun tryDataBundle(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        val m = DATA_BUNDLE_PATTERN.find(body) ?: return null
        return ParsedTransaction(
            amount = parseAmount(m.groups["amount"]!!.value),
            direction = Direction.OUT,
            type = TransactionType.DATA_BUNDLE,
            merchantRaw = null,
            personName = null,
            personPhone = null,
            balance = null,
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    private fun tryVoiceBundle(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        val m = VOICE_BUNDLE_PATTERN.find(body) ?: return null
        return ParsedTransaction(
            amount = parseAmount(m.groups["amount"]!!.value),
            direction = Direction.OUT,
            type = TransactionType.VOICE_BUNDLE,
            merchantRaw = null,
            personName = null,
            personPhone = null,
            balance = null,
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    private fun tryMtnAirtime(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("airtime", ignoreCase = true)) return null
        val m = MTN_AIRTIME.find(body) ?: return null
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.OUT,
            type        = TransactionType.AIRTIME,
            merchantRaw = null,
            personName  = null,
            personPhone = null,
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    private fun tryAirtelAirtime(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("Topup successful", ignoreCase = true)) return null
        val m = AIRTEL_AIRTIME.find(body) ?: return null
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.OUT,
            type        = TransactionType.AIRTIME,
            merchantRaw = null,
            personName  = null,
            personPhone = m.groups["phone"]?.value?.let { normalizeUgandaPhone(it) },
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    private fun tryMtnVoiceBundleLoaded(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("you have loaded a", ignoreCase = true)) return null
        MTN_VOICE_BUNDLE_LOADED.find(body) ?: return null
        return ParsedTransaction(
            amount = 0L,
            direction = Direction.OUT,
            type = TransactionType.VOICE_BUNDLE,
            merchantRaw = "MTN",
            personName = null,
            personPhone = null,
            balance = null,
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    private fun tryMtnDataBundleLoaded(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("bundle loaded for", ignoreCase = true)) return null
        MTN_DATA_BUNDLE_LOADED.find(body) ?: return null
        return ParsedTransaction(
            amount = 0L,
            direction = Direction.OUT,
            type = TransactionType.DATA_BUNDLE,
            merchantRaw = "MTN",
            personName = null,
            personPhone = null,
            balance = null,
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    private fun unknown(body: String, simSlot: Int, ts: Long): ParsedTransaction {
        if (BuildConfig.DEBUG) {
            Log.w("SmsParser", "UNKNOWN — SIM$simSlot:\n$body")
        }
        return ParsedTransaction(
            amount = 0L,
            direction = Direction.OUT,
            type = TransactionType.UNKNOWN,
            merchantRaw = null,
            personName = null,
            personPhone = null,
            balance = null,
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    private fun tryMtnPaidToMerchant(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("you have paid UGX", ignoreCase = true)) return null
        val m = MTN_PAID_TO_MERCHANT.find(body) ?: return null
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.OUT,
            type        = TransactionType.MERCHANT_PAYMENT,
            merchantRaw = m.groups["merchant"]?.value?.trim(),
            personName  = null,
            personPhone = null,
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    private fun tryMtnPaidMerchantDebit(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("you have paid", ignoreCase = true)) return null
        if (body.contains("you have paid UGX", ignoreCase = true)) return null
        val m = MTN_PAID_MERCHANT_DEBIT.find(body) ?: return null
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.OUT,
            type        = TransactionType.MERCHANT_PAYMENT,
            merchantRaw = m.groups["merchant"]?.value?.trim(),
            personName  = null,
            personPhone = null,
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    private fun tryMtnMomoAdvanceRepayment(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("you have repaid", ignoreCase = true)) return null
        val m = MTN_MOMO_ADVANCE_REPAYMENT.find(body) ?: return null
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.OUT,
            type        = TransactionType.LOAN_REPAYMENT,
            merchantRaw = "MTN MoMo Advance",
            personName  = null,
            personPhone = null,
            balance     = null,
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    private fun tryAirtelSentTid(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.trimStart().startsWith("SENT.TID", ignoreCase = true)) return null
        val m = AIRTEL_SENT_TID.find(body) ?: return null
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.OUT,
            type        = TransactionType.SENT,
            merchantRaw = null,
            personName  = m.groups["name"]?.value?.trim()?.titleCase(),
            personPhone = m.groups["phone"]?.value?.let { normalizeUgandaPhone(it) },
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    // -----------------------------------------------------------------------
    // Utilities
    // -----------------------------------------------------------------------

    /**
     * Strip commas, drop decimals. Never use toDouble() — floating point can corrupt large amounts.
     * "45,845.62" → 45845    "2,000" → 2000    "650000" → 650000
     */
    fun parseAmount(raw: String): Long =
        raw.replace(",", "").trim().toBigDecimal().toLong()

    /**
     * Normalise Uganda phone numbers to E.164 (+256XXXXXXXXX).
     */
    fun normalizeUgandaPhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.startsWith("256") && digits.length == 12 -> "+$digits"
            digits.startsWith("0") && digits.length == 10   -> "+256${digits.drop(1)}"
            digits.length == 9                               -> "+256$digits"
            else -> raw
        }
    }

    private fun String.titleCase(): String =
        split(" ").joinToString(" ") { word ->
            word.lowercase().replaceFirstChar { it.uppercase() }
        }
}
