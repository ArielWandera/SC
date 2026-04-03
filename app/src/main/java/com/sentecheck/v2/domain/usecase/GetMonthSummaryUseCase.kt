package com.sentecheck.v2.domain.usecase

import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.domain.model.MonthSummary
import com.sentecheck.v2.ui.common.Formatters

class GetMonthSummaryUseCase(private val repo: TransactionRepository) {
    suspend operator fun invoke(monthKey: String): MonthSummary {
        val totalIn  = repo.sumInForMonth(monthKey)
        val totalOut = repo.sumOutForMonth(monthKey)
        return MonthSummary(
            monthKey   = monthKey,
            monthLabel = Formatters.monthLabel(monthKey),
            totalIn    = totalIn,
            totalOut   = totalOut,
            net        = totalIn - totalOut
        )
    }
}
