package com.sentecheck.v2

import com.sentecheck.v2.domain.fee.FeeOptimizer
import com.sentecheck.v2.domain.fee.FeeTable
import com.sentecheck.v2.domain.fee.SimNetwork
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FeeOptimizerTest {

    // -----------------------------------------------------------------------
    // FeeTable — withdrawal fee lookup
    // -----------------------------------------------------------------------

    @Test fun `withdrawal fee bottom of bracket`() {
        assertEquals(880L, FeeTable.withdrawalFee(15_001))
    }

    @Test fun `withdrawal fee top of bracket`() {
        assertEquals(880L, FeeTable.withdrawalFee(30_000))
    }

    @Test fun `withdrawal fee one above bracket top moves to next bracket`() {
        assertEquals(1_100L, FeeTable.withdrawalFee(30_001))
    }

    @Test fun `withdrawal fee lowest bracket`() {
        assertEquals(350L, FeeTable.withdrawalFee(500))
    }

    @Test fun `withdrawal fee exactly at lowest bracket top`() {
        assertEquals(350L, FeeTable.withdrawalFee(2_500))
    }

    @Test fun `withdrawal fee MTN 1M bracket`() {
        assertEquals(4_950L, FeeTable.withdrawalFee(1_000_000))
    }

    @Test fun `withdrawal fee MTN above 1M`() {
        assertEquals(8_250L, FeeTable.withdrawalFee(1_000_001))
    }

    @Test fun `withdrawal fee Airtel caps at 1M bracket`() {
        // Airtel doesn't have brackets above 1M — last bracket applies
        assertEquals(4_950L, FeeTable.withdrawalFee(2_000_000, SimNetwork.AIRTEL))
    }

    @Test fun `withdrawal fee with tax adds 15 percent`() {
        val fee = FeeTable.withdrawalFee(25_000)           // 880
        val withTax = FeeTable.withdrawalFeeWithTax(25_000)
        assertEquals(fee + (fee * 0.15).toLong(), withTax)
        assertEquals(1_012L, withTax)   // 880 + 132
    }

    // -----------------------------------------------------------------------
    // FeeTable — bracket top
    // -----------------------------------------------------------------------

    @Test fun `bracket top for 24000 is 30000`() {
        assertEquals(30_000L, FeeTable.withdrawalBracketTop(24_000))
    }

    @Test fun `bracket top when exactly at top`() {
        assertEquals(30_000L, FeeTable.withdrawalBracketTop(30_000))
    }

    @Test fun `bracket top one above is next bracket`() {
        assertEquals(45_000L, FeeTable.withdrawalBracketTop(30_001))
    }

    // -----------------------------------------------------------------------
    // FeeOptimizer — tip logic
    // -----------------------------------------------------------------------

    @Test fun `tip returned when extra is within 5000`() {
        // 24000 is in the 15001-30000 bracket; bracketTop = 30000; extra = 6000 — too large
        assertNull(FeeOptimizer.withdrawalTip(24_000))
    }

    @Test fun `tip returned when extra is exactly 5000`() {
        // 25000 → bracketTop = 30000, extra = 5000 — at limit, should return tip
        val tip = FeeOptimizer.withdrawalTip(25_000)
        assertNotNull(tip)
        assertEquals(30_000L, tip!!.suggestedAmount)
        assertEquals(5_000L,  tip.freeExtra)
    }

    @Test fun `tip returned when extra is 1`() {
        // 29999 → bracketTop = 30000, extra = 1
        val tip = FeeOptimizer.withdrawalTip(29_999)
        assertNotNull(tip)
        assertEquals(30_000L, tip!!.suggestedAmount)
        assertEquals(1L,      tip.freeExtra)
    }

    @Test fun `no tip when exactly at bracket top`() {
        // 30000 → bracketTop = 30000, extra = 0
        assertNull(FeeOptimizer.withdrawalTip(30_000))
    }

    @Test fun `no tip when extra exceeds 5000`() {
        // 20000 → bracketTop = 30000, extra = 10000 — too aggressive
        assertNull(FeeOptimizer.withdrawalTip(20_000))
    }

    @Test fun `tip fee matches fee_and_tax for that bracket`() {
        val tip = FeeOptimizer.withdrawalTip(29_000)  // extra = 1000, in 15001-30000 bracket
        assertNotNull(tip)
        assertEquals(FeeTable.withdrawalFeeWithTax(29_000), tip!!.feeEither)
    }

    @Test fun `tip works for Airtel network`() {
        val tip = FeeOptimizer.withdrawalTip(29_999, SimNetwork.AIRTEL)
        assertNotNull(tip)
        assertEquals(30_000L, tip!!.suggestedAmount)
    }
}
