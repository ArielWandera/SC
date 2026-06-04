package com.sentecheck.v2.domain.fee

import com.sentecheck.v2.data.db.dao.WithdrawalRow
import com.sentecheck.v2.data.repository.TransactionRepository
import java.util.Calendar
import kotlin.math.roundToInt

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
    val spendingBreakdown: List<SpendingBreakdownItem>,
    val withdrawalEfficiency: Int,    // avg(amount/bracketTop)*100, 0–100
    val feeRatePct: Double,           // totalFees / totalWithdrawn * 100
    val optimalFeeRatePct: Double,    // fees-at-bracket-tops / sum(tops) * 100
    val consolidationSavings: Long,   // UGX saved if same-day withdrawals were combined
    val consolidationGroups: Int      // days with >1 withdrawal on same SIM
)

class FeeInsightsUseCase(private val repository: TransactionRepository) {

    suspend operator fun invoke(
        monthKey: String,
        simNetworkBySlot: Map<Int, SimNetwork> = mapOf(0 to SimNetwork.MTN, 1 to SimNetwork.AIRTEL)
    ): MonthInsights {
        val rows    = repository.withdrawalsForMonth(monthKey)
        val network = simNetworkBySlot[0] ?: SimNetwork.MTN   // used for typical/suggested (slot 0 default)

        val insights    = rows.map { it.toInsight(simNetworkBySlot[it.simSlot] ?: network) }
        val totalFees   = insights.sumOf { it.feePaid }
        val totalLeft   = insights.sumOf { it.leftOnTable }
        val typical     = rows.map { it.amount }.median()
        val suggested   = typical?.let { FeeTable.withdrawalBracketTop(it, network) }

        val totalWithdrawn  = rows.sumOf { it.amount }
        val efficiency      = if (insights.isEmpty()) 100
            else (insights.sumOf { it.amount.toDouble() / it.bracketTop } / insights.size * 100)
                .roundToInt().coerceIn(0, 100)
        val feeRate         = if (totalWithdrawn == 0L) 0.0
            else totalFees.toDouble() / totalWithdrawn * 100
        val sumOptimalFees  = insights.sumOf { FeeTable.withdrawalFeeWithTax(it.bracketTop, simNetworkBySlot[0] ?: network) }
        val sumBracketTops  = insights.sumOf { it.bracketTop }
        val optimalRate     = if (sumBracketTops == 0L) 0.0
            else sumOptimalFees.toDouble() / sumBracketTops * 100
        val (consolidationGroups, consolidationSavings) = computeConsolidation(rows, simNetworkBySlot)

        return MonthInsights(
            withdrawalCount      = rows.size,
            totalFeesPaid        = totalFees,
            totalLeftOnTable     = totalLeft,
            typicalAmount        = typical,
            suggestedAmount      = suggested,
            withdrawals          = insights,
            spendingBreakdown    = buildSpendingBreakdown(monthKey),
            withdrawalEfficiency = efficiency,
            feeRatePct           = feeRate,
            optimalFeeRatePct    = optimalRate,
            consolidationSavings = consolidationSavings,
            consolidationGroups  = consolidationGroups
        )
    }

    private fun computeConsolidation(
        rows: List<WithdrawalRow>,
        simNetworkBySlot: Map<Int, SimNetwork>
    ): Pair<Int, Long> {
        if (rows.size < 2) return Pair(0, 0L)
        val cal = Calendar.getInstance()
        data class DaySlot(val year: Int, val day: Int, val slot: Int)
        fun WithdrawalRow.key(): DaySlot {
            cal.timeInMillis = timestamp
            return DaySlot(cal.get(Calendar.YEAR), cal.get(Calendar.DAY_OF_YEAR), simSlot)
        }
        val groups = rows.groupBy { it.key() }.values.filter { it.size > 1 }
        var totalSavings = 0L
        for (group in groups) {
            val net         = simNetworkBySlot[group[0].simSlot] ?: SimNetwork.MTN
            val actualFees  = group.sumOf { it.feeAndTax ?: FeeTable.withdrawalFeeWithTax(it.amount, net) }
            val combinedFee = FeeTable.withdrawalFeeWithTax(group.sumOf { it.amount }, net)
            totalSavings   += maxOf(0L, actualFees - combinedFee)
        }
        return Pair(groups.size, totalSavings)
    }

    private suspend fun buildSpendingBreakdown(monthKey: String): List<SpendingBreakdownItem> {
        val labelMap = mapOf(
            "MERCHANT_PAYMENT" to "Merchant payments",
            "SENT"             to "Sent to people",
            "WITHDRAWAL"       to "Cash withdrawals",
            "AIRTIME"          to "Airtime",
            "DATA_BUNDLE"      to "Data bundles",
            "VOICE_BUNDLE"     to "Voice bundles",
            "COMBO_BUNDLE"     to "Combo bundles"
        )
        val rows  = repository.spendingByTypeForMonth(monthKey).filter { it.total > 0 }
        val total = rows.sumOf { it.total }
        if (total == 0L) return emptyList()
        return rows.sortedByDescending { it.total }.map { row ->
            SpendingBreakdownItem(
                label   = labelMap[row.type] ?: row.type,
                amount  = row.total,
                percent = (row.total * 100L / total).toInt()
            )
        }
    }

    private fun WithdrawalRow.toInsight(network: SimNetwork): WithdrawalInsight {
        val fee = feeAndTax ?: FeeTable.withdrawalFeeWithTax(amount, network)
        val top = FeeTable.withdrawalBracketTop(amount, network)
        return WithdrawalInsight(
            amount      = amount,
            feePaid     = fee,
            bracketTop  = top,
            leftOnTable = top - amount
        )
    }

    private fun List<Long>.median(): Long? {
        if (isEmpty()) return null
        val sorted = sorted()
        return if (sorted.size % 2 == 0)
            (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2
        else
            sorted[sorted.size / 2]
    }
}
