package com.sentecheck.v2.domain.usecase

import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.domain.model.MonthSummary
import com.sentecheck.v2.ui.common.Formatters
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class GetMonthSummaryUseCase(private val repo: TransactionRepository) {
    suspend operator fun invoke(monthKey: String): MonthSummary = coroutineScope {
        val inD  = async { repo.sumInForMonth(monthKey) }
        val outD = async { repo.sumOutForMonth(monthKey) }
        val totalIn  = inD.await()
        val totalOut = outD.await()
        MonthSummary(
            monthKey   = monthKey,
            monthLabel = Formatters.monthLabel(monthKey),
            totalIn    = totalIn,
            totalOut   = totalOut,
            net        = totalIn - totalOut
        )
    }
}
