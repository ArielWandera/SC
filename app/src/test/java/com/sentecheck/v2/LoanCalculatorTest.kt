package com.sentecheck.v2

import com.sentecheck.v2.domain.loan.LoanCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * All expected values verified by hand calculation.
 *
 * Flat rate formula:
 *   totalRepayable = P × (1 + r × t)  where t = termMonths / 12
 *   monthlyPayment = totalRepayable / termMonths
 *
 * Reducing balance formula:
 *   monthlyPayment = P × (r/12) / (1 − (1 + r/12)^−n)
 */
class LoanCalculatorTest {

    // Allow ±1 UGX rounding in Long comparisons
    private fun assertNear(expected: Long, actual: Long, tolerance: Long = 1L) {
        assertTrue(
            "Expected ~$expected but was $actual (tolerance ±$tolerance)",
            abs(expected - actual) <= tolerance
        )
    }

    // -----------------------------------------------------------------------
    // Flat rate
    // -----------------------------------------------------------------------

    @Test
    fun `flat - basic 12-month 24% loan`() {
        // Principal = 1,000,000 | rate = 24% | term = 12 months
        // totalRepayable = 1_000_000 × (1 + 0.24 × 1) = 1_240_000
        // monthlyPayment = 1_240_000 / 12 = 103,333
        val s = LoanCalculator.flat(1_000_000L, 0.24, 12)
        assertNear(1_240_000L, s.totalRepayable)
        assertNear(240_000L, s.totalInterest)
        assertNear(103_333L, s.monthlyPayment, tolerance = 1L)
        assertEquals(12, s.rows.size)
        // Last row balance must be 0
        assertEquals(0L, s.rows.last().remaining)
    }

    @Test
    fun `flat - 1-month loan`() {
        // 500,000 at 12% for 1 month
        // totalRepayable = 500_000 × (1 + 0.12 × 1/12) = 500_000 × 1.01 = 505_000
        // monthlyPayment = 505_000
        val s = LoanCalculator.flat(500_000L, 0.12, 1)
        assertNear(505_000L, s.totalRepayable)
        assertNear(505_000L, s.monthlyPayment)
        assertEquals(1, s.rows.size)
        assertEquals(0L, s.rows.first().remaining)
    }

    @Test
    fun `flat - 0% rate`() {
        // 600,000 at 0% for 6 months → total = 600,000, monthly = 100,000
        val s = LoanCalculator.flat(600_000L, 0.0, 6)
        assertEquals(600_000L, s.totalRepayable)
        assertEquals(0L, s.totalInterest)
        assertNear(100_000L, s.monthlyPayment)
        assertEquals(0L, s.rows.last().remaining)
    }

    @Test
    fun `flat - 36-month loan row count`() {
        val s = LoanCalculator.flat(5_000_000L, 0.18, 36)
        assertEquals(36, s.rows.size)
        assertEquals(0L, s.rows.last().remaining)
        // total of all payments must equal totalRepayable
        val sumPaid = s.rows.sumOf { it.payment }
        assertNear(s.totalRepayable, sumPaid, tolerance = 5L) // small rounding across 36 rows
    }

    @Test
    fun `flat - payment rows sum to totalRepayable`() {
        val s = LoanCalculator.flat(2_000_000L, 0.24, 24)
        val sumPaid = s.rows.sumOf { it.payment }
        assertNear(s.totalRepayable, sumPaid, tolerance = 5L)
    }

    // -----------------------------------------------------------------------
    // Reducing balance
    // -----------------------------------------------------------------------

    @Test
    fun `reducing - basic 12-month 24% loan`() {
        // Principal = 1,000,000 | r = 24% → r/12 = 0.02
        // monthlyPayment = 1_000_000 × 0.02 / (1 − 1.02^−12)
        //                = 20_000 / (1 − 0.78849...) = 20_000 / 0.21152... ≈ 94,560
        val s = LoanCalculator.reducing(1_000_000L, 0.24, 12)
        assertNear(94_560L, s.monthlyPayment, tolerance = 5L)
        assertEquals(12, s.rows.size)
        assertEquals(0L, s.rows.last().remaining)
        // total interest must be less than flat rate for same inputs
        val flatInterest = LoanCalculator.flat(1_000_000L, 0.24, 12).totalInterest
        assertTrue(
            "Reducing interest (${s.totalInterest}) should be less than flat ($flatInterest)",
            s.totalInterest < flatInterest
        )
    }

    @Test
    fun `reducing - 0% rate is equal principal repayment`() {
        val s = LoanCalculator.reducing(1_200_000L, 0.0, 12)
        assertEquals(0L, s.totalInterest)
        assertEquals(1_200_000L, s.totalRepayable)
        assertNear(100_000L, s.monthlyPayment)
        assertEquals(0L, s.rows.last().remaining)
    }

    @Test
    fun `reducing - 1-month loan`() {
        // 1 month: entire principal + 1 month interest
        // monthlyPayment = 800_000 × (0.18/12) / (1 − (1 + 0.18/12)^−1)
        //                = 800_000 × 0.015 / (1 − 1/1.015)
        //                = 12_000 / 0.014778... ≈ 812_000 (full principal + interest)
        val s = LoanCalculator.reducing(800_000L, 0.18, 1)
        assertEquals(1, s.rows.size)
        assertEquals(0L, s.rows.first().remaining)
        // interest should be 800_000 × 0.015 = 12_000
        assertNear(12_000L, s.rows.first().interest, tolerance = 1L)
    }

    @Test
    fun `reducing - 36-month loan row count and balance clears`() {
        val s = LoanCalculator.reducing(5_000_000L, 0.20, 36)
        assertEquals(36, s.rows.size)
        assertEquals(0L, s.rows.last().remaining)
        // Each row: interest decreases monotonically
        for (i in 1 until s.rows.size) {
            assertTrue(
                "Interest should decrease each month in reducing balance",
                s.rows[i].interest <= s.rows[i - 1].interest
            )
        }
    }

    @Test
    fun `reducing - month-by-month row integrity`() {
        val s = LoanCalculator.reducing(3_000_000L, 0.24, 24)
        // For every row: payment = principal + interest
        for (row in s.rows) {
            assertNear(row.payment, row.principal + row.interest, tolerance = 1L)
        }
    }

    // -----------------------------------------------------------------------
    // Edge cases
    // -----------------------------------------------------------------------

    @Test(expected = IllegalArgumentException::class)
    fun `flat - negative principal throws`() {
        LoanCalculator.flat(-1L, 0.24, 12)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `reducing - zero term throws`() {
        LoanCalculator.reducing(1_000_000L, 0.24, 0)
    }
}
