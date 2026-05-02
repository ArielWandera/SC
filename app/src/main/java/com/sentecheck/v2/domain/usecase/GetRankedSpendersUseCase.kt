package com.sentecheck.v2.domain.usecase

import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.domain.model.RankedSpender

class GetRankedSpendersUseCase(private val repo: TransactionRepository) {
    suspend operator fun invoke(monthKey: String): List<RankedSpender> {
        val merchantTotals = repo.topMerchantsForMonth(monthKey)
        val spenders = merchantTotals.mapNotNull { mt ->
            val merchant = repo.getMerchantById(mt.merchant_id) ?: return@mapNotNull null
            RankedSpender(
                merchantId = merchant.id,
                name       = merchant.displayName,
                amount     = mt.total,
                category   = merchant.category
            )
        }.toMutableList()

        listOf(
            Triple("WITHDRAWAL",   "Cash Withdrawals", repo.sumWithdrawalsForMonth(monthKey)),
            Triple("AIRTIME",      "Airtime",          repo.sumAirtimeForMonth(monthKey)),
            Triple("DATA_BUNDLE",  "Data Bundles",     repo.sumDataBundlesForMonth(monthKey)),
            Triple("VOICE_BUNDLE", "Voice Bundles",    repo.sumVoiceBundlesForMonth(monthKey))
        ).forEachIndexed { i, (type, label, total) ->
            if (total > 0) {
                spenders.add(RankedSpender(
                    merchantId    = -(i + 1).toLong(),
                    name          = label,
                    amount        = total,
                    category      = "OTHER",
                    aggregateType = type
                ))
            }
        }

        return spenders.sortedByDescending { it.amount }
    }
}
