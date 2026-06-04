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

        // People you sent money to
        repo.topPeopleSentForMonth(monthKey).forEach { ps ->
            spenders.add(RankedSpender(
                merchantId = -(1000L + ps.personId),
                name       = ps.personName,
                amount     = ps.total,
                category   = "OTHER",
                personId   = ps.personId
            ))
        }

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

        val savingsDeposit    = repo.sumByTypeForMonth(monthKey, "SAVINGS_DEPOSIT")
        val savingsWithdrawal = repo.sumByTypeForMonth(monthKey, "SAVINGS_WITHDRAWAL")
        val savingsNet        = savingsDeposit - savingsWithdrawal  // positive = net sent to savings
        if (savingsNet > 0) {
            spenders.add(RankedSpender(
                merchantId    = -10L,
                name          = "MoKash Savings",
                amount        = savingsNet,
                category      = "OTHER",
                aggregateType = "SAVINGS_DEPOSIT"
            ))
        }

        return spenders.sortedByDescending { it.amount }
    }
}
