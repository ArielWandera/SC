package com.sentecheck.v2

import com.sentecheck.v2.data.parser.Direction
import com.sentecheck.v2.data.parser.SmsParser
import com.sentecheck.v2.data.parser.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class SmsParserTest {

    // -----------------------------------------------------------------------
    // MTN — send to person
    // -----------------------------------------------------------------------

    @Test
    fun `MTN sent to person - amount direction type`() {
        val sms = """Y'ello. You have sent UGX 2,000 to 256700000001, TEST,USER.
Fee:UGX 100.00. Transaction ID:11111111111.
Your Mobile Money balance is now UGX 45,845.62."""
        val result = SmsParser.parse(sms, simSlot = 0)
        assertEquals(2000L, result.amount)
        assertEquals(Direction.OUT, result.direction)
        assertEquals(TransactionType.SENT, result.type)
    }

    @Test
    fun `MTN sent to person - phone normalised to E164`() {
        val sms = """Y'ello. You have sent UGX 2,000 to 256700000001, TEST,USER.
Fee:UGX 100.00. Transaction ID:11111111111.
Your Mobile Money balance is now UGX 45,845.62."""
        val result = SmsParser.parse(sms, simSlot = 0)
        assertEquals("+256700000001", result.personPhone)
    }

    @Test
    fun `MTN sent to person - balance strips decimals`() {
        val sms = """Y'ello. You have sent UGX 2,000 to 256700000001, TEST,USER.
Fee:UGX 100.00. Transaction ID:11111111111.
Your Mobile Money balance is now UGX 45,845.62."""
        val result = SmsParser.parse(sms, simSlot = 0)
        assertEquals(45845L, result.balance)
    }

    // -----------------------------------------------------------------------
    // MTN — business deduction (merchant payment)
    // -----------------------------------------------------------------------

    @Test
    fun `MTN merchant deduction - amount and type`() {
        val sms = """Y'ello. EXAMPLE MERCHANT LTD has deducted UGX 10000 at a fee of
UGX 550 Transaction ID: 22222222222 from your mobile money account.
Message: Merchant Collection. New balance is:UGX 4946."""
        val result = SmsParser.parse(sms, simSlot = 0)
        assertEquals(10000L, result.amount)
        assertEquals(Direction.OUT, result.direction)
        assertEquals(TransactionType.MERCHANT_PAYMENT, result.type)
    }

    @Test
    fun `MTN merchant deduction - merchant name extracted`() {
        val sms = """Y'ello. EXAMPLE MERCHANT LTD has deducted UGX 10000 at a fee of
UGX 550 Transaction ID: 22222222222 from your mobile money account.
Message: Merchant Collection. New balance is:UGX 4946."""
        val result = SmsParser.parse(sms, simSlot = 0)
        assertNotNull(result.merchantRaw)
        assertEquals("EXAMPLE MERCHANT LTD", result.merchantRaw!!.trim())
    }

    @Test
    fun `MTN merchant deduction - balance extracted`() {
        val sms = """Y'ello. EXAMPLE MERCHANT LTD has deducted UGX 10000 at a fee of
UGX 550 Transaction ID: 22222222222 from your mobile money account.
Message: Merchant Collection. New balance is:UGX 4946."""
        val result = SmsParser.parse(sms, simSlot = 0)
        assertEquals(4946L, result.balance)
    }

    // -----------------------------------------------------------------------
    // MTN — cash withdrawal at agent
    // -----------------------------------------------------------------------

    @Test
    fun `MTN withdrawal - amount direction type`() {
        val sms = """You have withdrawn UGX 25,000 on 2026-01-01 11:51:59.
Fee: UGX 880, Tax: UGX 125. New balance: UGX 28,945.62."""
        val result = SmsParser.parse(sms, simSlot = 0)
        assertEquals(25000L, result.amount)
        assertEquals(Direction.OUT, result.direction)
        assertEquals(TransactionType.WITHDRAWAL, result.type)
    }

    @Test
    fun `MTN withdrawal - balance strips decimals and commas`() {
        val sms = """You have withdrawn UGX 25,000 on 2026-01-01 11:51:59.
Fee: UGX 880, Tax: UGX 125. New balance: UGX 28,945.62."""
        val result = SmsParser.parse(sms, simSlot = 0)
        assertEquals(28945L, result.balance)
    }

    // -----------------------------------------------------------------------
    // MTN — deposit from business
    // -----------------------------------------------------------------------

    @Test
    fun `MTN deposit from business - amount direction type`() {
        val sms = """You have deposited UGX 650000 from EXAMPLE BUSINESS LTD
on 2026-01-01 11:34:15. New balance: UGX 786818. ID: 33333333333."""
        val result = SmsParser.parse(sms, simSlot = 0)
        assertEquals(650000L, result.amount)
        assertEquals(Direction.IN, result.direction)
        assertEquals(TransactionType.RECEIVED, result.type)
    }

    @Test
    fun `MTN deposit from business - merchant name`() {
        val sms = """You have deposited UGX 650000 from EXAMPLE BUSINESS LTD
on 2026-01-01 11:34:15. New balance: UGX 786818. ID: 33333333333."""
        val result = SmsParser.parse(sms, simSlot = 0)
        assertNotNull(result.merchantRaw)
        assert(result.merchantRaw!!.contains("EXAMPLE BUSINESS"))
    }

    // -----------------------------------------------------------------------
    // MTN — cross-network receive from person
    // -----------------------------------------------------------------------

    @Test
    fun `MTN cross-network receive - amount direction type`() {
        val sms = """You have received UGX 40000 from Airtel Money on 2026-01-01 23:06:11.
fee:0. Reason: TEST USER , 0700000002. New balance: UGX 47946."""
        val result = SmsParser.parse(sms, simSlot = 0)
        assertEquals(40000L, result.amount)
        assertEquals(Direction.IN, result.direction)
        assertEquals(TransactionType.RECEIVED, result.type)
    }

    @Test
    fun `MTN cross-network receive - phone normalised`() {
        val sms = """You have received UGX 40000 from Airtel Money on 2026-01-01 23:06:11.
fee:0. Reason: TEST USER , 0700000002. New balance: UGX 47946."""
        val result = SmsParser.parse(sms, simSlot = 0)
        assertEquals("+256700000002", result.personPhone)
    }

    // -----------------------------------------------------------------------
    // Airtel — cash deposit
    // -----------------------------------------------------------------------

    @Test
    fun `Airtel cash deposit - amount direction type`() {
        val sms = "CASH DEPOSIT of UGX 2,000 from MTN MOBILE MONEY UGANDA LTD. Bal UGX 278,767. TID 44444444444."
        val result = SmsParser.parse(sms, simSlot = 1)
        assertEquals(2000L, result.amount)
        assertEquals(Direction.IN, result.direction)
        assertEquals(TransactionType.RECEIVED, result.type)
    }

    @Test
    fun `Airtel cash deposit - balance extracted`() {
        val sms = "CASH DEPOSIT of UGX 2,000 from MTN MOBILE MONEY UGANDA LTD. Bal UGX 278,767. TID 44444444444."
        val result = SmsParser.parse(sms, simSlot = 1)
        assertEquals(278767L, result.balance)
    }

    // -----------------------------------------------------------------------
    // Airtel — sent
    // -----------------------------------------------------------------------

    @Test
    fun `Airtel sent - amount direction type`() {
        val sms = "SENT UGX 40,000 to TEST USER NAME on 256700000003. Fee UGX 500.0 Bal UGX 276,767. TID 55555555555."
        val result = SmsParser.parse(sms, simSlot = 1)
        assertEquals(40000L, result.amount)
        assertEquals(Direction.OUT, result.direction)
        assertEquals(TransactionType.SENT, result.type)
    }

    @Test
    fun `Airtel sent - balance extracted`() {
        val sms = "SENT UGX 40,000 to TEST USER NAME on 256700000003. Fee UGX 500.0 Bal UGX 276,767. TID 55555555555."
        val result = SmsParser.parse(sms, simSlot = 1)
        assertEquals(276767L, result.balance)
    }

    @Test
    fun `Airtel sent - phone normalised`() {
        val sms = "SENT UGX 40,000 to TEST USER NAME on 256700000003. Fee UGX 500.0 Bal UGX 276,767. TID 55555555555."
        val result = SmsParser.parse(sms, simSlot = 1)
        assertEquals("+256700000003", result.personPhone)
    }

    // -----------------------------------------------------------------------
    // Airtel — cash withdrawal
    // -----------------------------------------------------------------------

    @Test
    fun `Airtel withdrawal - amount direction type`() {
        val sms = "WITHDRAWN. TID 66666666666. UGX25,000 with Agent ID: 000001. Fee UGX 880.Tax UGX 125.Bal UGX 458,402. 01-January-2026 13:23.SUCCESS."
        val result = SmsParser.parse(sms, simSlot = 1)
        assertEquals(25000L, result.amount)
        assertEquals(Direction.OUT, result.direction)
        assertEquals(TransactionType.WITHDRAWAL, result.type)
    }

    @Test
    fun `Airtel withdrawal - balance extracted`() {
        val sms = "WITHDRAWN. TID 66666666666. UGX25,000 with Agent ID: 000001. Fee UGX 880.Tax UGX 125.Bal UGX 458,402. 01-January-2026 13:23.SUCCESS."
        val result = SmsParser.parse(sms, simSlot = 1)
        assertEquals(458402L, result.balance)
    }

    // -----------------------------------------------------------------------
    // Loan patterns
    // -----------------------------------------------------------------------

    @Test
    fun `MTN MoKash loan received`() {
        val sms = "Your MoKash loan of UGX 500,000 has been disbursed to your account. Repay by..."
        val result = SmsParser.parse(sms)
        assertEquals(500000L, result.amount)
        assertEquals(Direction.IN, result.direction)
        assertEquals(TransactionType.LOAN_RECEIVED, result.type)
    }

    @Test
    fun `Airtel Wewole loan received`() {
        val sms = "Congratulations! UGX 200,000 Wewole loan credited to your Airtel Money account."
        val result = SmsParser.parse(sms)
        assertEquals(200000L, result.amount)
        assertEquals(Direction.IN, result.direction)
        assertEquals(TransactionType.LOAN_RECEIVED, result.type)
    }

    @Test
    fun `Loan repayment`() {
        val sms = "Loan repayment of UGX 50,000 received. Remaining balance: UGX 450,000."
        val result = SmsParser.parse(sms)
        assertEquals(50000L, result.amount)
        assertEquals(Direction.OUT, result.direction)
        assertEquals(TransactionType.LOAN_REPAYMENT, result.type)
    }

    // -----------------------------------------------------------------------
    // parseAmount edge cases
    // -----------------------------------------------------------------------

    @Test
    fun `parseAmount strips commas and decimals`() {
        assertEquals(45845L, SmsParser.parseAmount("45,845.62"))
        assertEquals(2000L, SmsParser.parseAmount("2,000"))
        assertEquals(650000L, SmsParser.parseAmount("650000"))
        assertEquals(0L, SmsParser.parseAmount("0.00"))
        assertEquals(1200000L, SmsParser.parseAmount("1,200,000.00"))
    }

    // -----------------------------------------------------------------------
    // Phone normalisation edge cases
    // -----------------------------------------------------------------------

    @Test
    fun `normalizeUgandaPhone handles all formats`() {
        assertEquals("+256700000001", SmsParser.normalizeUgandaPhone("0700000001"))
        assertEquals("+256700000001", SmsParser.normalizeUgandaPhone("256700000001"))
        assertEquals("+256700000001", SmsParser.normalizeUgandaPhone("+256700000001"))
        assertEquals("+256700000001", SmsParser.normalizeUgandaPhone("700000001"))
    }

    // -----------------------------------------------------------------------
    // Unknown SMS — never throws, returns UNKNOWN
    // -----------------------------------------------------------------------

    @Test
    fun `non-MoMo SMS returns UNKNOWN, never throws`() {
        val sms = "Your OTP code is 123456. Do not share this with anyone."
        val result = SmsParser.parse(sms)
        assertEquals(TransactionType.UNKNOWN, result.type)
        assertEquals(0L, result.amount)
    }

    @Test
    fun `empty string returns UNKNOWN without throwing`() {
        val result = SmsParser.parse("")
        assertEquals(TransactionType.UNKNOWN, result.type)
    }

    // -----------------------------------------------------------------------
    // sim_slot is preserved
    // -----------------------------------------------------------------------

    @Test
    fun `simSlot is preserved in result`() {
        val sms = "CASH DEPOSIT of UGX 2,000 from MTN MOBILE MONEY UGANDA LTD. Bal UGX 278,767. TID 44444444444."
        val result = SmsParser.parse(sms, simSlot = 1)
        assertEquals(1, result.simSlot)
    }

    // -----------------------------------------------------------------------
    // Airtel — card load (Airtel MoMo → prepaid card top-up)
    // -----------------------------------------------------------------------

    @Test
    fun `Airtel card load - amount direction type`() {
        // Real format: "SUCCESS. TID #1234567890. Your card *6966 has been loaded with UGX 50,000."
        val sms = "SUCCESS. TID #77777777777. Your card *6966 has been loaded with UGX 50,000."
        val result = SmsParser.parse(sms, simSlot = 1)
        assertEquals(50000L, result.amount)
        assertEquals(Direction.OUT, result.direction)
        assertEquals(TransactionType.MERCHANT_PAYMENT, result.type)
    }

    @Test
    fun `Airtel card load - merchant name set`() {
        val sms = "SUCCESS. TID #77777777777. Your card *6966 has been loaded with UGX 50,000."
        val result = SmsParser.parse(sms, simSlot = 1)
        assertNotNull(result.merchantRaw)
    }

    // -----------------------------------------------------------------------
    // Pre-approval SMS — must be discarded (UNKNOWN, amount 0)
    // -----------------------------------------------------------------------

    @Test
    fun `MTN pre-approval SMS returns UNKNOWN with zero amount`() {
        // These contain "My Approvals" + "allow payment" — pending approvals, not real transactions
        val sms = "My Approvals. SOME MERCHANT wants to deduct UGX 5000. Please allow payment by dialling *170*5#."
        val result = SmsParser.parse(sms, simSlot = 0)
        assertEquals(TransactionType.UNKNOWN, result.type)
        assertEquals(0L, result.amount)
    }

    // -----------------------------------------------------------------------
    // Real SMS from device (June 2026)
    // -----------------------------------------------------------------------

    @Test
    fun `Real MTN sent to person - June 4 2026`() {
        val sms = "Y'ello. You have sent UGX 15,000 to 256700000001, TEST,USER. Fee:UGX 500.00. Transaction ID:99900000001. Your Mobile Money balance is now UGX 189,340.27.Thank you for using MTN Mobile Money."
        val result = SmsParser.parse(sms, simSlot = 1)
        assertEquals(15000L, result.amount)
        assertEquals(Direction.OUT, result.direction)
        assertEquals(TransactionType.SENT, result.type)
        assertEquals(189340L, result.balance)
    }

    @Test
    fun `Real MTN DStv merchant payment - June 4 2026`() {
        val sms = "Y'ello. DStv GOtv  . has deducted UGX 89500 at a fee of UGX 3700 Transaction ID: 99900000002 from your mobile money account. Message: Multichoice DSTV GOTV Payment. New balance is:UGX 312450. Your Bonus was: 0. Be safe. Do NOT share your Mobile Money PIN."
        val result = SmsParser.parse(sms, simSlot = 1)
        assertEquals(89500L, result.amount)
        assertEquals(Direction.OUT, result.direction)
        assertEquals(TransactionType.MERCHANT_PAYMENT, result.type)
        assertEquals(312450L, result.balance)
    }

    @Test
    fun `Real MTN deposit from person - June 4 2026`() {
        val sms = "You have deposited UGX 25000 from DEMO USER on 2026-06-04 16:19:22. New balance: UGX 403820. ID: 99900000003. Do NOT share your Mobile Money PIN."
        val result = SmsParser.parse(sms, simSlot = 1)
        assertEquals(25000L, result.amount)
        assertEquals(Direction.IN, result.direction)
        assertEquals(TransactionType.RECEIVED, result.type)
    }

    @Test
    fun `Real MTN withdrawal - June 2 2026`() {
        val sms = "You have withdrawn UGX 30,000 on 2026-06-02 19:53:40. Fee: UGX 880, Tax: UGX 85. New balance: UGX 8,642.15."
        val result = SmsParser.parse(sms, simSlot = 1)
        assertEquals(30000L, result.amount)
        assertEquals(Direction.OUT, result.direction)
        assertEquals(TransactionType.WITHDRAWAL, result.type)
        assertEquals(8642L, result.balance)
    }

    @Test
    fun `Real MTN MoKash loan repayment - June 4 2026`() {
        val sms = "Y'ello. You have repaid loan UGX 4500 from your Mobile Money account on 04/06/2026 at 4:36 PM.Your loan balance is UGX 0.Ref 99900000004"
        val result = SmsParser.parse(sms, simSlot = 1)
        assertEquals(4500L, result.amount)
        assertEquals(Direction.OUT, result.direction)
        assertEquals(TransactionType.LOAN_REPAYMENT, result.type)
    }

    @Test
    fun `Real Airtel sent to person - real format`() {
        val sms = "SENT UGX 55,000 to TEST RECIPIENT on 256700000002. Fee UGX 500.0 Bal UGX 143,210. TID 99900000005."
        val result = SmsParser.parse(sms, simSlot = 0)
        assertEquals(55000L, result.amount)
        assertEquals(Direction.OUT, result.direction)
        assertEquals(TransactionType.SENT, result.type)
        assertEquals(143210L, result.balance)
        assertEquals("+256700000002", result.personPhone)
    }

    @Test
    fun `Real Airtel received from person - June 3 2026`() {
        val sms = "RECEIVED UGX 20,000 from 256700000002,TEST RECIPIENT,dhhshs. Balance UGX 87,430. TID:99900000006."
        val result = SmsParser.parse(sms, simSlot = 0)
        assertEquals(20000L, result.amount)
        assertEquals(Direction.IN, result.direction)
        assertEquals(TransactionType.RECEIVED, result.type)
        assertEquals(87430L, result.balance)
    }

    @Test
    fun `Real Airtel withdrawal with agent - June 3 2026`() {
        val sms = "WITHDRAWN. TID 99900000007. UGX35,000 with Agent ID: 000000.Fee UGX 880.Tax UGX 105.Bal UGX 12,890. 03-June-2026 19:56."
        val result = SmsParser.parse(sms, simSlot = 0)
        assertEquals(35000L, result.amount)
        assertEquals(Direction.OUT, result.direction)
        assertEquals(TransactionType.WITHDRAWAL, result.type)
        assertEquals(12890L, result.balance)
    }

    @Test
    fun `Real Airtel card top-up - June 4 2026`() {
        val sms = "SUCCESS. TID #000001. Your card *0000 has been loaded with UGX 25,000.00 on 04-06-2026 16:25. New card bal: 48,230.00."
        val result = SmsParser.parse(sms, simSlot = 0)
        assertEquals(25000L, result.amount)
        assertEquals(Direction.OUT, result.direction)
        assertEquals(TransactionType.MERCHANT_PAYMENT, result.type)
    }

    @Test
    fun `Real Airtel payment to merchant - June 4 2026`() {
        val sms = "PAID UGX 8,000 to AM Global Pay Charge UGX 0, TID 99900000008. Bal UGX 5,120 Date: 04-June-2026 17:25."
        val result = SmsParser.parse(sms, simSlot = 0)
        assertEquals(8000L, result.amount)
        assertEquals(Direction.OUT, result.direction)
        assertEquals(TransactionType.MERCHANT_PAYMENT, result.type)
        assertEquals(5120L, result.balance)
    }

    @Test
    fun `Real MTN Kirabo voice bundle - June 3 2026`() {
        val sms = "Y'ello, you have loaded a Kirabo Voice Bundle of 40 minutes for 256700000001 expiring at 00:21 on 04-06-2026."
        val result = SmsParser.parse(sms, simSlot = 1)
        assertEquals(TransactionType.VOICE_BUNDLE, result.type)
    }

    @Test
    fun `Real MTN data bundle - June 2 2026`() {
        val sms = "Data bundle loaded for 0700000001: 2GB expiring: in 3 days 10:49 on 05-06-2026. Buy a data bundle to qualify for a Boosta of 3GB at 3k valid for 3hrs. Dial *100*22#."
        val result = SmsParser.parse(sms, simSlot = 1)
        assertEquals(TransactionType.DATA_BUNDLE, result.type)
    }

    @Test
    fun `Real MTN MoMo Advance usage - June 3 2026`() {
        val sms = "You have used UGX 18000 with access fee UGX 619 on 2026-06-03 19:54:29 from MOMOADVANCE. Your available MOMOADVANCE balance is UGX 3420. Transaction Id: 99900000009."
        val result = SmsParser.parse(sms, simSlot = 1)
        assertEquals(Direction.OUT, result.direction)
    }

    @Test
    fun `MTN MoKash loan repayment - amount and type`() {
        val sms = "Y'ello. You have repaid loan UGX 4500 from your Mobile Money account on 04/06/2026 at 4:36 PM.Your loan balance is UGX 0.Ref 99900000004"
        val result = SmsParser.parse(sms, simSlot = 1)
        assertEquals(4500L, result.amount)
        assertEquals(Direction.OUT, result.direction)
        assertEquals(TransactionType.LOAN_REPAYMENT, result.type)
    }
}
