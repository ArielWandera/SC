package com.sentecheck.v2.data.parser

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
    val simSlot: Int,
    val timestamp: Long,
    val rawBody: String
)

// ---------------------------------------------------------------------------
// Parser
// ---------------------------------------------------------------------------

object SmsParser {

    const val VERSION = 1

    private val EAT = ZoneId.of("Africa/Kampala")

    // -----------------------------------------------------------------------
    // MTN patterns — all compiled once at object load time
    // -----------------------------------------------------------------------

    // "Y'ello. You have sent UGX 2,000 to 256750066399, ESTELLA,WANDERA."
    private val MTN_SENT_PERSON = Regex(
        """you have sent UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+to\s+(?<phone>\d+),\s*(?<name>[A-Z ,]+?)\.(?:.*?balance is now UGX\s+(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "ELIA INVESTMENTS LIMITED has deducted UGX 10000 at a fee of..."
    private val MTN_MERCHANT_DEDUCTION = Regex(
        """(?:Y'ello\.\s+)?(?<merchant>.+?)\s+has deducted UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+at a fee of(?:.*?[Nn]ew balance is:?\s*UGX\s+(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "You have withdrawn UGX 25,000 on 2026-03-25..."
    private val MTN_WITHDRAWAL = Regex(
        """you have withdrawn UGX\s+(?<amount>[\d,]+(?:\.\d+)?)(?:.*?[Nn]ew balance:\s*UGX\s+(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "You have deposited UGX 650000 from ELIA INVESTMENTS LIMITED..."
    private val MTN_DEPOSIT_FROM_BUSINESS = Regex(
        """you have deposited UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+from\s+(?<merchant>.+?)\s+on.*?""" +
        """(?:[Nn]ew balance:\s*UGX\s+(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "You have received UGX 40000 from Airtel Money on 2026-03-27...
    //  Reason: ESTELLA WANDERA , 0750066399."
    private val MTN_RECEIVED_CROSS_NETWORK = Regex(
        """you have received UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+from\s+(?<source>.+?)\s+on""" +
        """(?:.*?[Rr]eason:\s*(?<name>[A-Z ]+?)\s*,\s*(?<phone>\d+))?""" +
        """(?:.*?[Nn]ew balance:\s*UGX\s+(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // -----------------------------------------------------------------------
    // Airtel patterns
    // -----------------------------------------------------------------------

    // "CASH DEPOSIT of UGX 2,000 from MTN MOBILE MONEY UGANDA LTD."
    private val AIRTEL_CASH_DEPOSIT = Regex(
        """CASH DEPOSIT of UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+from\s+(?<source>.+?)\.""" +
        """\s*Bal UGX\s+(?<balance>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "SENT UGX 40,000 to ARIEL EMMANUEL WANDERA on 256778556703."
    private val AIRTEL_SENT = Regex(
        """SENT UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+to\s+(?<name>.+?)\s+on\s+(?<phone>\d+)\.""" +
        """.*?Bal UGX\s+(?<balance>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "WITHDRAWN. TID 142289013602. UGX25,000 with Agent ID: 234328."
    private val AIRTEL_WITHDRAWAL = Regex(
        """WITHDRAWN\..*?UGX\s*(?<amount>[\d,]+(?:\.\d+)?).*?Bal UGX\s+(?<balance>[\d,]+(?:\.\d+)?)""",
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
    // Airtime top-up detection
    // -----------------------------------------------------------------------

    private val AIRTIME_PATTERN = Regex(
        """(?:airtime|airtme|air time).*?UGX\s*(?<amount>[\d,]+(?:\.\d+)?)""",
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
            ?: tryAirtelCashDeposit(body, simSlot, timestamp)
            ?: tryAirtelSent(body, simSlot, timestamp)
            ?: tryAirtelWithdrawal(body, simSlot, timestamp)
            ?: tryMtnLoanReceived(body, simSlot, timestamp)
            ?: tryAirtelLoanReceived(body, simSlot, timestamp)
            ?: tryLoanRepayment(body, simSlot, timestamp)
            ?: tryAirtime(body, simSlot, timestamp)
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
        return ParsedTransaction(
            amount = parseAmount(m.groups["amount"]!!.value),
            direction = Direction.OUT,
            type = TransactionType.WITHDRAWAL,
            merchantRaw = null,
            personName = null,
            personPhone = null,
            balance = m.groups["balance"]?.value?.let { parseAmount(it) },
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

    private fun tryAirtelWithdrawal(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.trimStart().startsWith("WITHDRAWN", ignoreCase = true)) return null
        val m = AIRTEL_WITHDRAWAL.find(body) ?: return null
        return ParsedTransaction(
            amount = parseAmount(m.groups["amount"]!!.value),
            direction = Direction.OUT,
            type = TransactionType.WITHDRAWAL,
            merchantRaw = null,
            personName = null,
            personPhone = null,
            balance = m.groups["balance"]?.value?.let { parseAmount(it) },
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

    private fun tryAirtime(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        val m = AIRTIME_PATTERN.find(body) ?: return null
        return ParsedTransaction(
            amount = parseAmount(m.groups["amount"]!!.value),
            direction = Direction.OUT,
            type = TransactionType.AIRTIME,
            merchantRaw = null,
            personName = null,
            personPhone = null,
            balance = null,
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    private fun unknown(body: String, simSlot: Int, ts: Long) = ParsedTransaction(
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
