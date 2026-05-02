package com.sentecheck.v2.domain.fee

data class WithdrawalTip(
    val actualAmount: Long,
    val suggestedAmount: Long,
    val freeExtra: Long,        // extra cash at zero additional cost
    val feeEither: Long         // fee+tax for both amounts (same bracket)
)

object FeeOptimizer {

    // Don't suggest more than 5,000 UGX extra — feels aggressive beyond that
    private const val MAX_USEFUL_EXTRA = 5_000L

    /**
     * Given a withdrawal amount and network, returns a tip if the user could have
     * withdrawn more for the same fee. Returns null if already at bracket top or
     * the gap is too large to be useful.
     */
    fun withdrawalTip(amount: Long, network: SimNetwork = SimNetwork.MTN): WithdrawalTip? {
        val bracketTop = FeeTable.withdrawalBracketTop(amount, network)
        val extra = bracketTop - amount
        if (extra <= 0 || extra > MAX_USEFUL_EXTRA) return null

        val feeWithTax = FeeTable.withdrawalFeeWithTax(amount, network)
        return WithdrawalTip(
            actualAmount    = amount,
            suggestedAmount = bracketTop,
            freeExtra       = extra,
            feeEither       = feeWithTax
        )
    }
}
