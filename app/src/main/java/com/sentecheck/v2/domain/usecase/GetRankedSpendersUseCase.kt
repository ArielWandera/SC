package com.sentecheck.v2.domain.usecase

import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.domain.model.RankedSpender

class GetRankedSpendersUseCase(private val repo: TransactionRepository) {
    suspend operator fun invoke(monthKey: String): List<RankedSpender> {
        val merchantTotals = repo.topMerchantsForMonth(monthKey)
        return merchantTotals.mapNotNull { mt ->
            val merchant = repo.getMerchantById(mt.merchant_id) ?: return@mapNotNull null
            RankedSpender(
                merchantId = merchant.id,
                name       = merchant.displayName,
                amount     = mt.total,
                category   = merchant.category
            )
        }
    }
}
