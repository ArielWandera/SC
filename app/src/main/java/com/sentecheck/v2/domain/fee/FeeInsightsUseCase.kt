package com.sentecheck.v2.domain.fee

import com.sentecheck.v2.data.db.dao.WithdrawalRow
import com.sentecheck.v2.data.repository.TransactionRepository

data class WithdrawalInsight(
    val amount: Long,
    val feePaid: Long,
    val bracketTop: Long,
    val leftOnTable: Long   // bracketTop - amount; 0 if already at top
)

data class SpendingBreakdownItem(
    val label: String,
    val amount: Long,
    val percent: Int   // share of total outflow, 0-100
)

data class MonthInsights(
    val withdrawalCount: Int,
    val totalFeesPaid: Long,
    val totalLeftOnTable: Long,
    val typicalAmount: Long?,
    val suggestedAmount: Long?,
    val withdrawals: List<WithdrawalInsight>,
    val spendingBreakdown: List<SpendingBreakdownItem>
)

class FeeInsightsUseCase(private val repository: TransactionRepository) {

    suspend operator fun invoke(monthKey: String, network: SimNetwork = SimNetwork.MTN): MonthInsights {
        val rows = repository.withdrawalsForMonth(monthKey)

        val insights = rows.map { it.toInsight(network) }
        val totalFees = insights.sumOf { it.feePaid }
        val totalLeft = insights.sumOf { it.leftOnTable }
        val typical = rows.map { it.amount }.median()
        val suggested = typical?.let { FeeTable.withdrawalBracketTop(it, network) }

        val breakdown = buildSpendingBreakdown(monthKey)

        return MonthInsights(
            withdrawalCount  = rows.size,
            totalFeesPaid    = totalFees,
            totalLeftOnTable = totalLeft,
            typicalAmount    = typical,
            suggestedAmount  = suggested,
            withdrawals      = insights,
            spendingBreakdown = breakdown
        )
    }

    private suspend fun buildSpendingBreakdown(monthKey: String): List<SpendingBreakdownItem> {
        val categories = listOf(
            "Merchant Payments" to repository.sumByTypeForMonth(monthKey, "MERCHANT_PAYMENT"),
            "Sent to People"    to repository.sumByTypeForMonth(monthKey, "SENT"),
            "Cash Withdrawals"  to repository.sumWithdrawalsForMonth(monthKey),
            "Airtime"           to repository.sumAirtimeForMonth(monthKey),
            "Data Bundles"      to repository.sumDataBundlesForMonth(monthKey),
            "Voice Bundles"     to repository.sumVoiceBundlesForMonth(monthKey)
        ).filter { it.second > 0 }

        val total = categories.sumOf { it.second }
        if (total == 0L) return emptyList()

        return categories
            .sortedByDescending { it.second }
            .map { (label, amount) ->
                SpendingBreakdownItem(
                    label   = label,
                    amount  = amount,
                    percent = (amount * 100L / total).toInt()
                )
            }
    }

    private fun WithdrawalRow.toInsight(network: SimNetwork): WithdrawalInsight {
        val fee = feeAndTax ?: FeeTable.withdrawalFeeWithTax(amount, network)
        val top = FeeTable.withdrawalBracketTop(amount, network)
        return WithdrawalInsight(
            amount       = amount,
            feePaid      = fee,
            bracketTop   = top,
            leftOnTable  = top - amount
        )
    }

    private fun List<Long>.median(): Long? {
        if (isEmpty()) return null
        val sorted = sorted()
        return if (sorted.size % 2 == 0) {
            (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2
        } else {
            sorted[sorted.size / 2]
        }
    }
}
