package com.sentecheck.v2.domain.bundle

import com.sentecheck.v2.data.bundle.BundleCatalog
import com.sentecheck.v2.data.bundle.BundleOffer
import com.sentecheck.v2.data.db.entity.SimProfile
import com.sentecheck.v2.data.repository.TransactionRepository

enum class PaymentMethod { MOMO, AIRTIME }

data class BundleInsightItem(
    val transactionType: String,
    val amount: Long,
    val paymentMethod: PaymentMethod,
    val matchedBundle: BundleOffer?,
    val needsVerification: Boolean,
    val timestamp: Long
)

data class BundleInsights(
    val totalMoMoSpend: Long,
    val purchaseCount: Int,
    val airtimeFundedCount: Int,
    val items: List<BundleInsightItem>,
    val disclaimer: String
)

class BundleInsightsUseCase(private val repository: TransactionRepository) {

    suspend operator fun invoke(
        monthKey: String,
        simProfiles: List<SimProfile>,
        extraBundles: List<BundleOffer> = emptyList()
    ): BundleInsights {
        val transactions = repository.bundleTransactionsForMonth(monthKey)
        // User-added bundles take priority over catalog for price matching
        val allBundles = extraBundles + BundleCatalog.all

        val slotToNetwork = simProfiles.associate { p ->
            p.slot to when {
                p.label.contains("airtel", ignoreCase = true) -> "AIRTEL"
                else -> "MTN"
            }
        }

        val items = transactions.map { txn ->
            val payMethod = if (txn.amount == 0L) PaymentMethod.AIRTIME else PaymentMethod.MOMO
            val network   = slotToNetwork[txn.simSlot] ?: "MTN"
            val matched   = if (txn.amount > 0L) {
                allBundles.firstOrNull { it.network == network && it.price == txn.amount }
            } else null

            BundleInsightItem(
                transactionType   = txn.type,
                amount            = txn.amount,
                paymentMethod     = payMethod,
                matchedBundle     = matched,
                needsVerification = matched?.needsVerification == true,
                timestamp         = txn.timestamp
            )
        }

        return BundleInsights(
            totalMoMoSpend     = items.filter { it.paymentMethod == PaymentMethod.MOMO }.sumOf { it.amount },
            purchaseCount      = items.size,
            airtimeFundedCount = items.count { it.paymentMethod == PaymentMethod.AIRTIME },
            items              = items,
            disclaimer         = BundleCatalog.DISCLAIMER
        )
    }
}
