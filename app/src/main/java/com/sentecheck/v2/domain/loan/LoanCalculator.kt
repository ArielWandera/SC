package com.sentecheck.v2.domain.loan

import kotlin.math.pow

data class AmortisationRow(
    val month: Int,           // 1-based
    val payment: Long,        // UGX
    val principal: Long,      // UGX portion
    val interest: Long,       // UGX portion
    val remaining: Long       // UGX balance after this payment
)

data class LoanSchedule(
    val monthlyPayment: Long,
    val totalRepayable: Long,
    val totalInterest: Long,
    val rows: List<AmortisationRow>
)

object LoanCalculator {

    /**
     * Flat rate: equal principal + fixed interest every month.
     * Monthly payment = (Principal + Principal × annualRate × termYears) / termMonths
     */
    fun flat(principal: Long, annualRate: Double, termMonths: Int): LoanSchedule {
        require(principal > 0) { "Principal must be positive" }
        require(termMonths > 0) { "Term must be positive" }
        require(annualRate >= 0.0) { "Rate must be non-negative" }

        val termYears = termMonths / 12.0
        val totalRepayable = (principal * (1.0 + annualRate * termYears)).toLong()
        val totalInterest = totalRepayable - principal
        val monthlyPayment = totalRepayable / termMonths
        // Any rounding remainder goes on the last payment
        val lastPaymentAdjust = totalRepayable - (monthlyPayment * termMonths)

        val monthlyPrincipal = principal / termMonths

        val rows = mutableListOf<AmortisationRow>()
        var remaining = principal

        for (m in 1..termMonths) {
            val isLast = m == termMonths
            val pmt = if (isLast) monthlyPayment + lastPaymentAdjust else monthlyPayment
            val principalPortion = if (isLast) remaining else monthlyPrincipal
            val interestPortion = pmt - principalPortion
            remaining -= principalPortion
            rows.add(
                AmortisationRow(
                    month = m,
                    payment = pmt,
                    principal = principalPortion,
                    interest = interestPortion,
                    remaining = remaining.coerceAtLeast(0L)
                )
            )
        }

        return LoanSchedule(
            monthlyPayment = monthlyPayment,
            totalRepayable = totalRepayable,
            totalInterest = totalInterest,
            rows = rows
        )
    }

    /**
     * Reducing balance: interest charged only on outstanding principal.
     * Monthly payment = P × (r/12) / (1 − (1 + r/12)^−n)
     * where r = annual rate, n = term months.
     */
    fun reducing(principal: Long, annualRate: Double, termMonths: Int): LoanSchedule {
        require(principal > 0) { "Principal must be positive" }
        require(termMonths > 0) { "Term must be positive" }
        require(annualRate >= 0.0) { "Rate must be non-negative" }

        // Handle 0% rate edge case: equal principal, no interest
        if (annualRate == 0.0) {
            val pmt = principal / termMonths
            val lastAdjust = principal - pmt * termMonths
            val rows = (1..termMonths).map { m ->
                val isLast = m == termMonths
                val p = if (isLast) pmt + lastAdjust else pmt
                AmortisationRow(month = m, payment = p, principal = p, interest = 0L,
                    remaining = (principal - p * m).coerceAtLeast(0L))
            }
            return LoanSchedule(
                monthlyPayment = pmt,
                totalRepayable = principal,
                totalInterest = 0L,
                rows = rows
            )
        }

        val r = annualRate / 12.0
        val monthlyPaymentExact = principal * r / (1.0 - (1.0 + r).pow(-termMonths))
        val monthlyPayment = monthlyPaymentExact.toLong()

        val rows = mutableListOf<AmortisationRow>()
        var remaining = principal.toDouble()

        for (m in 1..termMonths) {
            val interestExact = remaining * r
            val interest = interestExact.toLong()
            val isLast = m == termMonths
            val payment: Long
            val principalPortion: Long

            if (isLast) {
                // Final payment clears whatever is left
                principalPortion = remaining.toLong()
                payment = principalPortion + interest
            } else {
                payment = monthlyPayment
                principalPortion = (payment - interest).coerceAtLeast(0L)
            }

            remaining -= principalPortion
            rows.add(
                AmortisationRow(
                    month = m,
                    payment = payment,
                    principal = principalPortion,
                    interest = interest,
                    remaining = remaining.toLong().coerceAtLeast(0L)
                )
            )
        }

        val totalRepayable = rows.sumOf { it.payment }
        val totalInterest = totalRepayable - principal

        return LoanSchedule(
            monthlyPayment = monthlyPayment,
            totalRepayable = totalRepayable,
            totalInterest = totalInterest,
            rows = rows
        )
    }
}
