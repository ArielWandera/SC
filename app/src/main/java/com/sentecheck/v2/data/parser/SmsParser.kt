package com.sentecheck.v2.data.parser

import android.util.Log
import com.sentecheck.v2.BuildConfig
import com.sentecheck.v2.data.util.EAT
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.Instant
import java.time.format.DateTimeFormatter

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
    COMBO_BUNDLE,
    WITHDRAWAL,
    FEE,
    INTERNAL_TRANSFER,
    SAVINGS_DEPOSIT,     // MoMo → MoKash savings (money leaving MoMo wallet)
    SAVINGS_WITHDRAWAL,  // MoKash savings → MoMo (money entering MoMo wallet)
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
    val savingsBalance: Long? = null,
    val dueDate: Long? = null,
    val simSlot: Int,
    val timestamp: Long,
    val rawBody: String,
    val advanceAvailable: Long? = null,  // remaining MoMo Advance credit after this event
    val cardBalance: Long? = null,       // Airtel Virtual Card balance after load
    val loanLimit: Long? = null          // MoKash full loan limit from advisory SMS
)

// ---------------------------------------------------------------------------
// Parser
// ---------------------------------------------------------------------------

object SmsParser {

    const val VERSION = 23

    // Network/system sender names that must never be recorded as person contacts.
    // Any SMS where the captured "name" matches one of these is a cross-network or
    // system notification — not a real peer-to-peer transfer.
    private val SYSTEM_SENDER_NAMES = setOf(
        "airtel money", "mtn mobile money", "mtn momo",
        "mokash", "wewole", "interest", "savings"
    )

    // -----------------------------------------------------------------------
    // MTN patterns — all compiled once at object load time
    // -----------------------------------------------------------------------

    // Current MTN format: "You have sent UGX 25000 to FIRSTNAME LASTNAME, 256XXXXXXXXX on DATE, fee: 500. New balance: 117516."
    private val MTN_SENT_PERSON_NAME_FIRST = Regex(
        """you have sent UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+to\s+(?<name>[A-Z][A-Z ]+?),\s+(?<phone>\d+)\s+on""" +
        """(?:.*?[Ff]ee:?\s*(?:UGX\s*)?(?<fee>[\d,]+(?:\.\d+)?))?""" +
        """(?:.*?[Nn]ew balance:?\s*(?:UGX\s*)?(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // Older MTN format: "Y'ello. You have sent UGX 1,000 to 256700000000, NAME,SURNAME. Fee:UGX 100. Balance is now UGX X."
    private val MTN_SENT_PERSON_PHONE_FIRST = Regex(
        """you have sent UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+to\s+(?<phone>\d+),\s*(?<name>[A-Z ,]+?)\.""" +
        """(?:.*?[Ff]ee:?\s*UGX\s*(?<fee>[\d,]+(?:\.\d+)?))?""" +
        """(?:.*?balance is now UGX\s+(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "MERCHANT NAME has deducted UGX 1,000 at a fee of UGX 100."
    private val MTN_MERCHANT_DEDUCTION = Regex(
        """(?:Y'ello\.\s+)?(?<merchant>.+?)\s+has deducted UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+at a fee of(?:\s+UGX\s*(?<fee>[\d,]+(?:\.\d+)?))?(?:.*?[Nn]ew balance is:?\s*UGX\s+(?<balance>[\d,]+(?:\.\d+)?))?""",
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

    // Current MTN format: "You have received UGX 15000 from DAVID SITTANKYA, 256XXXXXXXXX on DATE. fee:0. New balance: UGX 132516."
    private val MTN_RECEIVED_PERSON = Regex(
        """you have received UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+from\s+(?<name>[A-Z][A-Z ]+?),\s+(?<phone>\d+)\s+on""" +
        """(?:.*?[Ff]ee:?\s*(?:UGX\s*)?(?<fee>[\d,]+(?:\.\d+)?))?""" +
        """(?:.*?[Nn]ew balance:?\s*(?:UGX\s*)?(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "You have received UGX 1,000 from Airtel Money on YYYY-MM-DD. Reason: FIRST LAST, 0700000000."
    private val MTN_RECEIVED_CROSS_NETWORK = Regex(
        """you have received UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+from\s+(?<source>.+?)\s+on""" +
        """(?:.*?[Rr]eason:\s*(?<name>[A-Z ]+?)\s*,\s*(?<phone>\d+))?""" +
        """(?:.*?[Nn]ew balance:\s*UGX\s+(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "An adjustment has been made and 31120 UGX has been added to your mobile money account..."
    // Glovo refunds, operator corrections, etc. — confirmed MoMo wallet credit.
    private val MTN_ADJUSTMENT = Regex(
        """An adjustment has been made and\s+(?<amount>[\d,]+(?:\.\d+)?)\s+UGX has been added""" +
        """(?:.*?[Nn]ew balance:\s*(?<balance>[\d,]+(?:\.\d+)?)\s+UGX)?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "Hello, MERCHANT has successfully refunded 10000 UGX to your mobile money account..."
    private val MTN_REFUND = Regex(
        """Hello,\s+(?<merchant>.+?)\s+has successfully refunded\s+(?<amount>[\d,]+(?:\.\d+)?)\s+UGX to your mobile money""" +
        """(?:.*?[Nn]ew balance:\s*(?<balance>[\d,]+(?:\.\d+)?)\s+UGX)?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // -----------------------------------------------------------------------
    // Airtel patterns
    // -----------------------------------------------------------------------

    // Airtel received from person or cross-SIM (MTN → Airtel): amount first, TID at end.
    // "RECEIVED UGX 15,000 from 256778556703,ARIEL EMMANUEL WANDERA,hehe. Balance UGX 18,158. Trans ID:147110652467."
    private val AIRTEL_RECEIVED_PERSON_ALT = Regex(
        """^RECEIVED UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+from\s+(?<phone>\d+),\s*(?<name>[^,.\n]+?)(?:,[^.]+)?\.\s*(?:Balance|Bal)\s+UGX\s+(?<balance>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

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

    // "SENT UGX 1,000 to FIRST LAST NAME on 256700000000. Fee UGX 500.0 Bal UGX 10,000."
    private val AIRTEL_SENT = Regex(
        """SENT UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+to\s+(?<name>.+?)\s+on\s+(?<phone>\d+)\.""" +
        """(?:.*?Fee UGX\s+(?<fee>[\d,]+(?:\.\d+)?))?""" +
        """.*?Bal UGX\s+(?<balance>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "You have been debited UGX 200,000. Fee UGX 1,000. Bal UGX 810,568. TID 144265752826."
    private val AIRTEL_DEBITED = Regex(
        """you have been debited UGX\s+(?<amount>[\d,]+(?:\.\d+)?)""" +
        """(?:.*?Fee UGX\s+(?<fee>[\d,]+(?:\.\d+)?))?""" +
        """(?:.*?Bal UGX\s+(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "Topup successful: UGX 1,000 for 0700000000. Bal: UGX 10,000."
    private val AIRTEL_AIRTIME = Regex(
        """[Tt]opup successful:\s*UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+for\s+(?<phone>\d+)""" +
        """(?:.*?Bal:\s*UGX\s+(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "SUCCESS. TID #1234567890. Your card *6966 has been loaded with UGX 50,000."
    // Airtel MoMo → prepaid card top-up. Money leaves the MoMo wallet.
    private val AIRTEL_CARD_LOAD = Regex(
        """Your card \*\d+\s+has been loaded with UGX\s+(?<amount>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE)
    )

    // "PAID UGX X to MERCHANT Charge UGX Y, TID ... Bal UGX Z Date: DD-Mon-YYYY HH:MM."
    // Airtel virtual card / card-present payment. Different from AIRTEL_BEERAKO: starts with "PAID UGX" not "PAID.TID".
    private val AIRTEL_CARD_PAYMENT = Regex(
        """^PAID UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+to\s+(?<merchant>.+?)\s+Charge\s+UGX\s+(?<fee>[\d,]+(?:\.\d+)?)[,.]?.*?Bal\s+UGX\s+(?<balance>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "PAID.TID 000000000000. UGX 1,000 to AIRTEL BEERAKO AIRTIME LOAN RECOVERIES Charge UGX 0. Bal UGX 10,000."
    private val AIRTEL_BEERAKO = Regex(
        """^PAID\..*?UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+to\s+(?<merchant>.+?)\s+Charge\s+UGX\s+(?<fee>[\d,]+(?:\.\d+)?).*?Bal\s+UGX\s+(?<balance>[\d,]+(?:\.\d+)?)""",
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

    // "Y'ello. UGX 18041 has been used to repay your OVERDRAFT on 2026-05-29 17:23:28.Transaction ID 41038745760"
    // MTN auto-deducts the outstanding MoMo Advance when incoming money arrives. Same TID as the
    // RECEIVED SMS that triggered it — both are stored as separate transactions.
    private val MTN_OVERDRAFT_REPAYMENT = Regex(
        """UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+has been used to repay your OVERDRAFT""",
        setOf(RegexOption.IGNORE_CASE)
    )

    // "You have used UGX 11550 with access fee UGX 318 on DATE from MOMOADVANCE.
    //  Your available MOMOADVANCE balance is UGX 12488. Transaction Id: XXXXXXXXXX."
    // Companion notification to a merchant deduction — the advance covered the payment.
    // We extract the remaining credit but don't store a separate transaction (same TID as the deduction).
    private val MTN_MOMO_ADVANCE_USED = Regex(
        """from MOMOADVANCE\..*?available MOMOADVANCE balance is UGX\s+(?<available>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "SUCCESS. TID #XXXXXX. Your card *XXXX has been loaded with UGX X,XXX.XX on DATE.
    //  New card bal: X,XXX.XX."  (AirtelWeb sender)
    private val AIRTEL_WEB_CARD_LOAD = Regex(
        """Your card \*(?<last4>\d+)\s+has been loaded with UGX\s+(?<amount>[\d,]+(?:\.\d+)?)""" +
        """(?:.*?New card bal:\s*(?<cardBal>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "SENT.TID 000000000000. UGX 1,000 to FIRST LAST 256700000000. Fee UGX 100. Bal UGX 10,000."
    private val AIRTEL_SENT_TID = Regex(
        """^SENT\.TID\s+\d+\.\s*UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+to\s+(?<name>[A-Za-z ]+?)\s+(?<phone>\d{9,12})""" +
        """(?:.*?Fee\s+UGX\s+(?<fee>[\d,]+(?:\.\d+)?))?""" +
        """.*?Bal\s+UGX\s+(?<balance>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // -----------------------------------------------------------------------
    // MTN MoKash savings patterns
    // -----------------------------------------------------------------------

    // "MoKash has deducted UGX 180000 from your mobile money account. Message :Auto savings Request. Your new savings balance is UGX 180226"
    // This is the MoKash side notification of a MoMo→Savings deposit.
    private val MTN_MOKASH_DEDUCTION = Regex(
        """MoKash has deducted UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+from your mobile money account""" +
        """(?:.*?[Nn]ew savings balance is UGX\s+(?<savings>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "You have transferred 180000.00 UGX to MoKash . (256780063125) from your mobile money account XXXXXX at DATE. Your new balance: 121671.62 UGX."
    // This is the MoMo side notification of a MoMo→Savings deposit (has MoMo balance).
    private val MTN_SAVINGS_DEPOSIT_TRANSFER = Regex(
        """transferred\s+(?<amount>[\d,]+(?:\.\d+)?)\s+UGX to MoKash""" +
        """(?:.*?[Nn]ew balance:\s*(?<balance>[\d,]+(?:\.\d+)?)\s+UGX)?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "You have transferred UGX 180000 from your MoKash account on 03/05/2026. MoKash balance is UGX 316."
    // This is the MoKash side notification of a Savings→MoMo withdrawal (has remaining savings balance).
    private val MTN_MOKASH_WITHDRAWAL = Regex(
        """You have transferred UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+from your MoKash account""" +
        """(?:.*?MoKash balance is UGX\s+(?<savings>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "You have received 180000 UGX from ARIEL EMMANUEL WANDERA (256778556703) on your mobile money account at DATE. Your new balance:189730 UGX."
    // This is the MoMo side notification of a Savings→MoMo withdrawal (has MoMo balance). Amount before UGX.
    private val MTN_SAVINGS_WITHDRAWAL_RECEIVE = Regex(
        """received\s+(?<amount>[\d,]+(?:\.\d+)?)\s+UGX from\s+(?<name>[^(]+?)\s*\((?<phone>\d+)\)\s+on your mobile money account""" +
        """(?:.*?[Nn]ew balance:\s*(?<balance>[\d,]+(?:\.\d+)?)\s+UGX)?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "You have transferred 180000 UGX to NAME (PHONE) from your mobile money account XXXXXXX CBA-SAVINGS at DATE."
    // This is the MTN MoMo merchant duplicate notification of a Savings→MoMo withdrawal. Balance field is blank.
    private val MTN_CBA_SAVINGS = Regex(
        """You have transferred\s+(?<amount>[\d,]+(?:\.\d+)?)\s+UGX to .+?from your mobile money account .+?CBA-SAVINGS""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // -----------------------------------------------------------------------
    // Loan patterns (MTN MoKash + Airtel Wewole)
    // -----------------------------------------------------------------------

    // "Y'ello. Your loan has been successfully processed. A fee of UGX X has been applied.
    //  Your outstanding balance is UGX Y, due on DD/MM/YYYY."
    // Second SMS for the same MoKash loan — carries fee and total owed. principal = outstanding - fee.
    // Merged into the first LOAN_RECEIVED record via the 5-minute window in SmsRepository.
    private val MTN_MOKASH_LOAN_PROCESSED = Regex(
        """loan has been successfully processed.*?fee of UGX\s+(?<fee>[\d,]+(?:\.\d+)?).*?outstanding balance is UGX\s+(?<outstanding>[\d,]+(?:\.\d+)?)(?:.*?due on\s+(?<due>\d{2}/\d{2}/\d{4}))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val DUE_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy")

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

    // "RECEIVED UGX24,000 from Wewole TID 148186270551. Bal UGX 24,000 Date: ..."
    // Generic Airtel received-from-service: business name only, no phone number.
    private val AIRTEL_RECEIVED_FROM_SERVICE = Regex(
        """^RECEIVED UGX\s*(?<amount>[\d,]+(?:\.\d+)?)\s+from\s+(?<sender>[A-Za-z][A-Za-z ]+?)\s+TID\s+\d+.*?(?:Bal|Balance)\s+UGX\s*(?<balance>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "UGX 24,000 loan was paid to your Airtel Money at 18:18 26/05/2026."
    // Wewole confirmation SMS — second message after the RECEIVED. Merged into the first record.
    private val WEWOLE_LOAN_CONFIRMATION = Regex(
        """UGX\s*(?<amount>[\d,]+(?:\.\d+)?)\s+loan was paid to your Airtel Money""",
        RegexOption.IGNORE_CASE
    )

    private val LOAN_SERVICE_NAMES = setOf("wewole", "jumo", "mokash", "beerako loan")

    // "Good news! Your loan of UGX 24,000 was paid into your Airtel Money account.
    //  UGX 26,879 will be collected on 09/06/2026."
    // Wewole secondary SMS — contains repayment amount + due date.
    private val WEWOLE_LOAN_TERMS = Regex(
        """Good news!\s+Your loan of UGX\s*(?<principal>[\d,]+(?:\.\d+)?)\s+was paid into your Airtel Money account\.\s+UGX\s*(?<repayment>[\d,]+(?:\.\d+)?)\s+will be collected on\s+(?<due>\d{2}/\d{2}/\d{4})""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "Loan repayment of UGX X received. Remaining balance: UGX X"
    private val LOAN_REPAYMENT = Regex(
        """[Ll]oan repayment of UGX\s+(?<amount>[\d,]+(?:\.\d+)?)""",
        setOf(RegexOption.IGNORE_CASE)
    )

    // "Confirmed. Loan of UGX. 68000 repaid from Momo ON 22/03/2026 at 12:39 AM..."
    // MoKash confirmation SMS — "UGX." quirky format (period after UGX).
    private val MTN_MOKASH_LOAN_REPAID = Regex(
        """Confirmed\.\s+Loan of UGX[.\s]+(?<amount>[\d,]+(?:\.\d+)?)\s+repaid from Momo""",
        setOf(RegexOption.IGNORE_CASE)
    )

    // "Y'ello. You have repaid loan UGX 6116 from your Mobile Money account on DATE at TIME.
    //  Your loan balance is UGX 0. Ref XXXXXXXXXX"
    // Second MoKash repayment notification format — sent when the loan is fully cleared.
    private val MTN_MOKASH_LOAN_REPAID_ALT = Regex(
        """you have repaid loan UGX\s+(?<amount>[\d,]+(?:\.\d+)?)\s+from your Mobile Money account""",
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


    // "Bundle loaded worth UGX 250/- . New balance: UGX 1,040,879.14. Transaction ID: 36355300129."
    // Older MTN MoMo bundle confirmation — shows MoMo balance, confirming wallet deduction.
    private val MTN_BUNDLE_LOADED_WORTH = Regex(
        """Bundle loaded worth UGX\s+(?<amount>[\d,]+(?:\.\d+)?)/""" +
        """(?:.*?[Nn]ew balance:\s*UGX\s+(?<balance>[\d,]+(?:\.\d+)?))?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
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
        // Pending payment approval requests — not completed transactions, discard silently
        if (body.contains("My Approvals", ignoreCase = true) &&
            body.contains("allow payment", ignoreCase = true)) {
            return ParsedTransaction(0L, Direction.OUT, TransactionType.UNKNOWN, null, null, null, null, simSlot = simSlot, timestamp = timestamp, rawBody = body)
        }
        return tryMtnMoKashDeduction(body, simSlot, timestamp)
            ?: tryMtnSavingsDepositTransfer(body, simSlot, timestamp)
            ?: tryMtnMoKashWithdrawal(body, simSlot, timestamp)
            ?: tryMtnSavingsWithdrawalReceive(body, simSlot, timestamp)
            ?: tryCbaSavingsTransfer(body, simSlot, timestamp)
            ?: tryMtnSentPerson(body, simSlot, timestamp)
            ?: tryMtnMerchantDeduction(body, simSlot, timestamp)
            ?: tryMtnWithdrawal(body, simSlot, timestamp)
            ?: tryMtnDepositFromBusiness(body, simSlot, timestamp)
            ?: tryMtnReceivedPerson(body, simSlot, timestamp)
            ?: tryMtnReceivedCrossNetwork(body, simSlot, timestamp)
            ?: tryMtnAdjustment(body, simSlot, timestamp)
            ?: tryMtnRefund(body, simSlot, timestamp)
            ?: tryMtnAirtime(body, simSlot, timestamp)
            ?: tryMtnPaidToMerchant(body, simSlot, timestamp)
            ?: tryMtnPaidMerchantDebit(body, simSlot, timestamp)
            ?: tryAirtelReceivedFromService(body, simSlot, timestamp)
            ?: tryAirtelReceivedPersonAlt(body, simSlot, timestamp)
            ?: tryAirtelReceivedPerson(body, simSlot, timestamp)
            ?: tryAirtelBundleGifted(body, simSlot, timestamp)
            ?: tryAirtelBundleSubscription(body, simSlot, timestamp)
            ?: tryAirtelCashDeposit(body, simSlot, timestamp)
            ?: tryAirtelSent(body, simSlot, timestamp)
            ?: tryAirtelSentTid(body, simSlot, timestamp)
            ?: tryAirtelCardLoad(body, simSlot, timestamp)
            ?: tryAirtelCardPayment(body, simSlot, timestamp)
            ?: tryAirtelBeerako(body, simSlot, timestamp)
            ?: tryAirtelDebited(body, simSlot, timestamp)
            ?: tryAirtelWithdrawal(body, simSlot, timestamp)
            ?: tryAirtelAirtime(body, simSlot, timestamp)
            ?: tryMtnMoKashLoanProcessed(body, simSlot, timestamp)
            ?: tryMtnLoanReceived(body, simSlot, timestamp)
            ?: tryAirtelLoanReceived(body, simSlot, timestamp)
            ?: tryWewoleLoanTerms(body, simSlot, timestamp)
            ?: tryWewoleLoanConfirmation(body, simSlot, timestamp)
            ?: tryMtnOverdraftRepayment(body, simSlot, timestamp)
            ?: tryMtnMomoAdvanceRepayment(body, simSlot, timestamp)
            ?: tryMtnMomoAdvanceNotification(body, simSlot, timestamp)
            ?: tryMtnMoKashLoanLimit(body, simSlot, timestamp)
            ?: tryLoanRepayment(body, simSlot, timestamp)
            ?: tryMtnMoKashLoanRepaid(body, simSlot, timestamp)
            ?: tryMtnVoiceBundleLoaded(body, simSlot, timestamp)
            ?: tryMtnDataBundleLoaded(body, simSlot, timestamp)
            ?: tryMtnBundleLoadedWorth(body, simSlot, timestamp)
            ?: tryMtnNamedBundleLoaded(body, simSlot, timestamp)
            ?: tryDataBundle(body, simSlot, timestamp)
            ?: tryVoiceBundle(body, simSlot, timestamp)
            ?: unknown(body, simSlot, timestamp)
    }

    // -----------------------------------------------------------------------
    // MTN parsers
    // -----------------------------------------------------------------------

    private fun tryMtnSentPerson(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        // Try current format first (name before phone)
        MTN_SENT_PERSON_NAME_FIRST.find(body)?.let { m ->
            val fee = m.groups["fee"]?.value?.let { parseAmount(it) } ?: 0L
            return ParsedTransaction(
                amount      = parseAmount(m.groups["amount"]!!.value),
                direction   = Direction.OUT,
                type        = TransactionType.SENT,
                merchantRaw = null,
                personName  = m.groups["name"]?.value?.trim()?.titleCase(),
                personPhone = m.groups["phone"]?.value?.let { normalizeUgandaPhone(it) },
                balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
                feeAndTax   = if (fee > 0) fee else null,
                simSlot     = simSlot,
                timestamp   = ts,
                rawBody     = body
            )
        }
        // Fall back to older format (phone before name)
        val m = MTN_SENT_PERSON_PHONE_FIRST.find(body) ?: return null
        val fee = m.groups["fee"]?.value?.let { parseAmount(it) } ?: 0L
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.OUT,
            type        = TransactionType.SENT,
            merchantRaw = null,
            personName  = m.groups["name"]?.value?.trim()?.titleCase(),
            personPhone = m.groups["phone"]?.value?.let { normalizeUgandaPhone(it) },
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            feeAndTax   = if (fee > 0) fee else null,
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    private fun tryMtnMerchantDeduction(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("has deducted", ignoreCase = true)) return null
        val m = MTN_MERCHANT_DEDUCTION.find(body) ?: return null
        val fee = m.groups["fee"]?.value?.let { parseAmount(it) } ?: 0L
        return ParsedTransaction(
            amount    = parseAmount(m.groups["amount"]!!.value),
            direction = Direction.OUT,
            type      = TransactionType.MERCHANT_PAYMENT,
            merchantRaw = m.groups["merchant"]?.value?.trim(),
            personName  = null,
            personPhone = null,
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            feeAndTax   = if (fee > 0) fee else null,
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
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

    private fun tryMtnReceivedPerson(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("received", ignoreCase = true)) return null
        val m = MTN_RECEIVED_PERSON.find(body) ?: return null
        val name = m.groups["name"]?.value?.trim() ?: ""
        // Network and system senders occasionally appear in the person-receive format.
        // Guard them here so tryMtnReceivedCrossNetwork gets a chance to classify them correctly.
        if (SYSTEM_SENDER_NAMES.any { name.lowercase().contains(it) }) return null
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.IN,
            type        = TransactionType.RECEIVED,
            merchantRaw = null,
            personName  = name.titleCase(),
            personPhone = m.groups["phone"]?.value?.let { normalizeUgandaPhone(it) },
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    private fun tryMtnReceivedCrossNetwork(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("received", ignoreCase = true)) return null
        val m = MTN_RECEIVED_CROSS_NETWORK.find(body) ?: return null
        val amountGroup = m.groups["amount"] ?: return null
        val source = m.groups["source"]?.value?.trim() ?: ""
        // Check INTEREST PAYOUT before MoKash — interest payouts may also say "from MoKash"
        // and must stay as RECEIVED, not be reclassified as LOAN_RECEIVED.
        val isInterest = source.contains("INTEREST PAYOUT", ignoreCase = true)
        val isLoan = !isInterest && source.contains("MoKash", ignoreCase = true)
        val type = if (isLoan) TransactionType.LOAN_RECEIVED else TransactionType.RECEIVED
        val merchantRaw = when {
            isInterest -> "MTN MoMo"
            isLoan     -> "MTN MoKash"
            else       -> null
        }
        return ParsedTransaction(
            amount = parseAmount(amountGroup.value),
            direction = Direction.IN,
            type = type,
            merchantRaw = merchantRaw,
            personName = if (isLoan || isInterest) null else m.groups["name"]?.value?.trim()?.titleCase(),
            personPhone = if (isLoan || isInterest) null else m.groups["phone"]?.value?.let { normalizeUgandaPhone(it) },
            balance = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    private fun tryMtnAdjustment(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("adjustment has been made", ignoreCase = true)) return null
        val m = MTN_ADJUSTMENT.find(body) ?: return null
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.IN,
            type        = TransactionType.RECEIVED,
            merchantRaw = null,
            personName  = null,
            personPhone = null,
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    private fun tryMtnRefund(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("successfully refunded", ignoreCase = true)) return null
        val m = MTN_REFUND.find(body) ?: return null
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.IN,
            type        = TransactionType.RECEIVED,
            merchantRaw = m.groups["merchant"]?.value?.trim()
                ?.let { it.substringBefore("(").trim().takeIf { s -> s.isNotBlank() } },
            personName  = null,
            personPhone = null,
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    // -----------------------------------------------------------------------
    // Airtel parsers
    // -----------------------------------------------------------------------

    private fun tryAirtelReceivedPersonAlt(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.trimStart().startsWith("RECEIVED UGX", ignoreCase = true)) return null
        val m = AIRTEL_RECEIVED_PERSON_ALT.find(body) ?: return null
        val name = m.groups["name"]?.value?.trim() ?: ""
        if (SYSTEM_SENDER_NAMES.any { name.lowercase().contains(it) }) return null
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.IN,
            type        = TransactionType.RECEIVED,
            merchantRaw = null,
            personName  = if (name.isNotEmpty()) name.titleCase() else null,
            personPhone = m.groups["phone"]?.value?.let { normalizeUgandaPhone(it) },
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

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
            merchantRaw = null,   // carrier (e.g. "MTN MOBILE MONEY UGANDA LTD") is not a merchant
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
        val fee = m.groups["fee"]?.value?.let { parseAmount(it) } ?: 0L
        val isPerson = name.isNotEmpty() && name.any { it.isLetter() }
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.OUT,
            type        = TransactionType.SENT,
            merchantRaw = if (!isPerson) name else null,
            personName  = if (isPerson) name.titleCase() else null,
            personPhone = phone?.let { normalizeUgandaPhone(it) },
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            feeAndTax   = if (fee > 0) fee else null,
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    private fun tryAirtelDebited(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("you have been debited", ignoreCase = true)) return null
        val m = AIRTEL_DEBITED.find(body) ?: return null
        val fee = m.groups["fee"]?.value?.let { parseAmount(it) } ?: 0L
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.OUT,
            type        = TransactionType.MERCHANT_PAYMENT,
            merchantRaw = null,
            personName  = null,
            personPhone = null,
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            feeAndTax   = if (fee > 0) fee else null,
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    private fun tryAirtelCardLoad(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("has been loaded with UGX", ignoreCase = true)) return null
        if (!body.contains("Your card", ignoreCase = true)) return null
        // Try the richer AirtelWeb format first ("New card bal: X"), then fall back
        val m = AIRTEL_WEB_CARD_LOAD.find(body) ?: AIRTEL_CARD_LOAD.find(body) ?: return null
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.OUT,
            type        = TransactionType.MERCHANT_PAYMENT,
            merchantRaw = "Airtel Virtual Card",
            personName  = null,
            personPhone = null,
            balance     = null,
            cardBalance = m.groups["cardBal"]?.value?.let { parseAmount(it) },
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    // "Y'ello! Utilizing your loan limit of UGX 152,400 and paying in 30 days encourages it to grow."
    // Advisory SMS from MTNMoKash — no transaction, just carries the full loan limit figure.
    private val MTN_MOKASH_LOAN_LIMIT = Regex(
        """Utilizing your loan limit of UGX\s+(?<limit>[\d,]+(?:\.\d+)?)""",
        RegexOption.IGNORE_CASE
    )

    // "You have used UGX X with access fee UGX Y from MOMOADVANCE. Your available MOMOADVANCE balance is UGX Z."
    private fun tryMtnMoKashLoanLimit(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        val m = MTN_MOKASH_LOAN_LIMIT.find(body) ?: return null
        return ParsedTransaction(
            amount    = 0L, direction = Direction.OUT, type = TransactionType.UNKNOWN,
            merchantRaw = null, personName = null, personPhone = null, balance = null,
            loanLimit = parseAmount(m.groups["limit"]!!.value),
            simSlot = simSlot, timestamp = ts, rawBody = body
        )
    }

    // This is a companion notification to the actual merchant deduction (same TID). We don't create a
    // transaction — just carry the available advance balance so the repository can persist it.
    private fun tryMtnMomoAdvanceNotification(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("from MOMOADVANCE", ignoreCase = true)) return null
        val m = MTN_MOMO_ADVANCE_USED.find(body) ?: return null
        return ParsedTransaction(
            amount          = 0L,
            direction       = Direction.OUT,
            type            = TransactionType.UNKNOWN,
            merchantRaw     = null,
            personName      = null,
            personPhone     = null,
            balance         = null,
            advanceAvailable = parseAmount(m.groups["available"]!!.value),
            simSlot         = simSlot,
            timestamp       = ts,
            rawBody         = body
        )
    }

    private fun tryAirtelCardPayment(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.trimStart().startsWith("PAID UGX", ignoreCase = true)) return null
        val m = AIRTEL_CARD_PAYMENT.find(body) ?: return null
        val fee = m.groups["fee"]?.value?.let { parseAmount(it) } ?: 0L
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.OUT,
            type        = TransactionType.MERCHANT_PAYMENT,
            merchantRaw = m.groups["merchant"]?.value?.trim(),
            personName  = null,
            personPhone = null,
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            feeAndTax   = if (fee > 0) fee else null,
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    private fun tryAirtelBeerako(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.trimStart().startsWith("PAID.", ignoreCase = true)) return null
        val m = AIRTEL_BEERAKO.find(body) ?: return null
        val merchant = m.groups["merchant"]?.value?.trim()
        val fee = m.groups["fee"]?.value?.let { parseAmount(it) } ?: 0L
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
            feeAndTax   = if (fee > 0) fee else null,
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
    // MTN MoKash savings parsers
    // -----------------------------------------------------------------------

    private fun tryMtnMoKashDeduction(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("MoKash has deducted", ignoreCase = true)) return null
        val m = MTN_MOKASH_DEDUCTION.find(body) ?: return null
        return ParsedTransaction(
            amount         = parseAmount(m.groups["amount"]!!.value),
            direction      = Direction.OUT,
            type           = TransactionType.SAVINGS_DEPOSIT,
            merchantRaw    = "MTN MoKash",
            personName     = null,
            personPhone    = null,
            balance        = null,
            savingsBalance = m.groups["savings"]?.value?.let { parseAmount(it) },
            simSlot        = simSlot,
            timestamp      = ts,
            rawBody        = body
        )
    }

    private fun tryMtnSavingsDepositTransfer(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("to MoKash", ignoreCase = true)) return null
        val m = MTN_SAVINGS_DEPOSIT_TRANSFER.find(body) ?: return null
        return ParsedTransaction(
            amount         = parseAmount(m.groups["amount"]!!.value),
            direction      = Direction.OUT,
            type           = TransactionType.SAVINGS_DEPOSIT,
            merchantRaw    = "MTN MoKash",
            personName     = null,
            personPhone    = null,
            balance        = m.groups["balance"]?.value?.let { parseAmount(it) },
            savingsBalance = null,
            simSlot        = simSlot,
            timestamp      = ts,
            rawBody        = body
        )
    }

    private fun tryMtnMoKashWithdrawal(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("from your MoKash account", ignoreCase = true)) return null
        val m = MTN_MOKASH_WITHDRAWAL.find(body) ?: return null
        return ParsedTransaction(
            amount         = parseAmount(m.groups["amount"]!!.value),
            direction      = Direction.IN,
            type           = TransactionType.SAVINGS_WITHDRAWAL,
            merchantRaw    = "MTN MoKash",
            personName     = null,
            personPhone    = null,
            balance        = null,
            savingsBalance = m.groups["savings"]?.value?.let { parseAmount(it) },
            simSlot        = simSlot,
            timestamp      = ts,
            rawBody        = body
        )
    }

    private fun tryMtnSavingsWithdrawalReceive(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        // ORDERING DEPENDENCY: this must be tested before tryMtnReceivedPerson in parse().
        // Both match "you have received UGX X from NAME". The discriminator is
        // "on your mobile money account" — if MTN removes that phrase this falls through
        // to tryMtnReceivedPerson and the user's own name gets recorded as sender.
        if (!body.contains("on your mobile money account", ignoreCase = true)) return null
        val m = MTN_SAVINGS_WITHDRAWAL_RECEIVE.find(body) ?: return null
        return ParsedTransaction(
            amount         = parseAmount(m.groups["amount"]!!.value),
            direction      = Direction.IN,
            type           = TransactionType.SAVINGS_WITHDRAWAL,
            merchantRaw    = "MTN MoKash",
            personName     = null,
            personPhone    = null,
            balance        = m.groups["balance"]?.value?.let { parseAmount(it) },
            savingsBalance = null,
            simSlot        = simSlot,
            timestamp      = ts,
            rawBody        = body
        )
    }

    private fun tryCbaSavingsTransfer(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("CBA-SAVINGS", ignoreCase = true)) return null
        val m = MTN_CBA_SAVINGS.find(body) ?: return null
        return ParsedTransaction(
            amount         = parseAmount(m.groups["amount"]!!.value),
            direction      = Direction.IN,
            type           = TransactionType.SAVINGS_WITHDRAWAL,
            merchantRaw    = "MTN MoKash",
            personName     = null,
            personPhone    = null,
            balance        = null,
            savingsBalance = null,
            simSlot        = simSlot,
            timestamp      = ts,
            rawBody        = body
        )
    }

    // -----------------------------------------------------------------------
    // Loan parsers
    // -----------------------------------------------------------------------

    private fun tryMtnMoKashLoanProcessed(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("loan has been successfully processed", ignoreCase = true)) return null
        val m = MTN_MOKASH_LOAN_PROCESSED.find(body) ?: return null
        val fee = parseAmount(m.groups["fee"]!!.value)
        val outstanding = parseAmount(m.groups["outstanding"]!!.value)
        val principal = outstanding - fee
        if (principal <= 0L) return null
        val dueDate = m.groups["due"]?.value?.let {
            runCatching {
                LocalDate.parse(it, DUE_DATE_FORMATTER)
                    .atStartOfDay(EAT)
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull()
        }
        // Return LOAN_RECEIVED with the derived principal so the 5-minute merge in SmsRepository
        // can find the existing record (from the disbursement SMS) and patch in the fee and due date.
        return ParsedTransaction(
            amount      = principal,
            direction   = Direction.IN,
            type        = TransactionType.LOAN_RECEIVED,
            merchantRaw = "MTN MoKash",
            personName  = null,
            personPhone = null,
            balance     = null,
            feeAndTax   = fee,
            dueDate     = dueDate,
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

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

    // "RECEIVED UGX24,000 from Wewole TID 148186270551. Bal UGX 24,000 Date: ..."
    // Handles Airtel received-from-service SMSes where sender is a business name (no phone number).
    private fun tryAirtelReceivedFromService(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.trimStart().startsWith("RECEIVED UGX", ignoreCase = true)) return null
        val m = AIRTEL_RECEIVED_FROM_SERVICE.find(body) ?: return null
        val sender = m.groups["sender"]!!.value.trim()
        if (sender.any { it.isDigit() }) return null  // phone-number format → handled by ReceivedPersonAlt
        val isLoan = LOAN_SERVICE_NAMES.any { sender.lowercase().contains(it) }
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.IN,
            type        = if (isLoan) TransactionType.LOAN_RECEIVED else TransactionType.RECEIVED,
            merchantRaw = sender,
            personName  = null,
            personPhone = null,
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    // "UGX 24,000 loan was paid to your Airtel Money at 18:18 26/05/2026."
    // Simple Wewole confirmation — merges into the already-stored LOAN_RECEIVED record.
    private fun tryWewoleLoanConfirmation(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        val m = WEWOLE_LOAN_CONFIRMATION.find(body) ?: return null
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.IN,
            type        = TransactionType.LOAN_RECEIVED,
            merchantRaw = "Wewole",
            personName  = null,
            personPhone = null,
            balance     = null,
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    // "Good news! Your loan of UGX 24,000 was paid into your Airtel Money account.
    //  UGX 26,879 will be collected on 09/06/2026."
    // Wewole terms SMS — carries repayment amount + due date; merges into disbursement record.
    private fun tryWewoleLoanTerms(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.startsWith("Good news!", ignoreCase = true)) return null
        val m = WEWOLE_LOAN_TERMS.find(body) ?: return null
        val principal  = parseAmount(m.groups["principal"]!!.value)
        val repayment  = parseAmount(m.groups["repayment"]!!.value)
        val fee        = (repayment - principal).coerceAtLeast(0L)
        val dueDate    = m.groups["due"]?.value?.let {
            runCatching {
                LocalDate.parse(it, DUE_DATE_FORMATTER).atStartOfDay(EAT).toInstant().toEpochMilli()
            }.getOrNull()
        }
        return ParsedTransaction(
            amount      = principal,
            direction   = Direction.IN,
            type        = TransactionType.LOAN_RECEIVED,
            merchantRaw = "Wewole",
            personName  = null,
            personPhone = null,
            balance     = null,
            feeAndTax   = fee.takeIf { it > 0 },
            dueDate     = dueDate,
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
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

    private fun tryMtnMoKashLoanRepaid(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        val m = MTN_MOKASH_LOAN_REPAID.find(body)
            ?: MTN_MOKASH_LOAN_REPAID_ALT.find(body)
            ?: return null
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.OUT,
            type        = TransactionType.LOAN_REPAYMENT,
            merchantRaw = null,
            personName  = null,
            personPhone = null,
            balance     = null,
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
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
            merchantRaw = null,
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
            merchantRaw = null,
            personName = null,
            personPhone = null,
            balance = null,
            simSlot = simSlot,
            timestamp = ts,
            rawBody = body
        )
    }

    // "Kirabo Voice Bundle loaded: 40 minutes to call all UG local networks expiring at 11:00 on 04-03-2026."
    // "Gaga4Dayzzz data bundle loaded: 5GB + 20 Minutes expiring on Thursday at 6AM."
    // Name-first format — bundle name leads the SMS, no UGX amount. Cost resolved via balance delta.
    // Runs after tryMtnDataBundleLoaded ("bundle loaded for") and tryMtnBundleLoadedWorth ("bundle loaded worth")
    // so those guards are not needed here — anything still matching has neither phrase.
    private fun tryMtnNamedBundleLoaded(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("bundle loaded", ignoreCase = true)) return null
        if (body.contains("bundle loaded for", ignoreCase = true)) return null
        if (body.contains("bundle loaded worth", ignoreCase = true)) return null
        val hasData  = body.contains("GB", ignoreCase = true) || body.contains("MB", ignoreCase = true)
        val hasVoice = body.contains("minute", ignoreCase = true)
        val type = when {
            hasData && hasVoice -> TransactionType.COMBO_BUNDLE
            hasVoice            -> TransactionType.VOICE_BUNDLE
            else                -> TransactionType.DATA_BUNDLE
        }
        return ParsedTransaction(
            amount = 0L, direction = Direction.OUT, type = type,
            merchantRaw = null, personName = null, personPhone = null, balance = null,
            simSlot = simSlot, timestamp = ts, rawBody = body
        )
    }

    private fun tryMtnBundleLoadedWorth(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("Bundle loaded worth", ignoreCase = true)) return null
        val m = MTN_BUNDLE_LOADED_WORTH.find(body) ?: return null
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.OUT,
            type        = TransactionType.DATA_BUNDLE,
            merchantRaw = null,
            personName  = null,
            personPhone = null,
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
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
        // Strip trailing terminal/store numeric code (e.g. "ECOMART SUPERMARKET 610434" → "ECOMART SUPERMARKET")
        val merchant = m.groups["merchant"]?.value?.trim()
            ?.replace(Regex("""\s+\d{4,}\s*$"""), "")?.trim()
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.OUT,
            type        = TransactionType.MERCHANT_PAYMENT,
            merchantRaw = merchant,
            personName  = null,
            personPhone = null,
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            simSlot     = simSlot,
            timestamp   = ts,
            rawBody     = body
        )
    }

    private fun tryMtnOverdraftRepayment(body: String, simSlot: Int, ts: Long): ParsedTransaction? {
        if (!body.contains("repay your OVERDRAFT", ignoreCase = true)) return null
        val m = MTN_OVERDRAFT_REPAYMENT.find(body) ?: return null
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
        val fee = m.groups["fee"]?.value?.let { parseAmount(it) } ?: 0L
        return ParsedTransaction(
            amount      = parseAmount(m.groups["amount"]!!.value),
            direction   = Direction.OUT,
            type        = TransactionType.SENT,
            merchantRaw = null,
            personName  = m.groups["name"]?.value?.trim()?.titleCase(),
            personPhone = m.groups["phone"]?.value?.let { normalizeUgandaPhone(it) },
            balance     = m.groups["balance"]?.value?.let { parseAmount(it) },
            feeAndTax   = if (fee > 0) fee else null,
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
