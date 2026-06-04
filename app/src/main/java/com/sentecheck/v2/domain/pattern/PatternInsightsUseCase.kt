package com.sentecheck.v2.domain.pattern

import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.ui.common.Formatters
import java.time.LocalDate
import java.time.YearMonth

data class PatternInsights(
    val activeDays: Int,
    val daysInMonth: Int,
    val biggestOutgoingAmount: Long?,
    val biggestOutgoingType: String?,
    val biggestOutgoingDate: Long?,
    val biggestIncomingAmount: Long?,
    val biggestIncomingType: String?,
    val biggestIncomingDate: Long?,
    val incomeBySource: Map<String, Long>
)

class PatternInsightsUseCase(private val repository: TransactionRepository) {

    suspend operator fun invoke(monthKey: String): PatternInsights {
        val activeDays      = repository.activeDaysForMonth(monthKey)
        val biggestOut      = repository.biggestOutgoingForMonth(monthKey)
        val biggestIn       = repository.biggestIncomingForMonth(monthKey)
        val incomeRows      = repository.incomeByTypeForMonth(monthKey)

        val ym = YearMonth.parse(monthKey)
        val daysInMonth = ym.lengthOfMonth()

        return PatternInsights(
            activeDays            = activeDays,
            daysInMonth           = daysInMonth,
            biggestOutgoingAmount = biggestOut?.amount,
            biggestOutgoingType   = biggestOut?.type,
            biggestOutgoingDate   = biggestOut?.timestamp,
            biggestIncomingAmount = biggestIn?.amount,
            biggestIncomingType   = biggestIn?.type,
            biggestIncomingDate   = biggestIn?.timestamp,
            incomeBySource        = incomeRows.associate { it.type to it.total }
        )
    }
}
