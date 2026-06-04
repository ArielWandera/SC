package com.sentecheck.v2.domain.fee

enum class SimNetwork { MTN, AIRTEL }

object FeeTable {

    private data class Bracket(val max: Long, val fee: Long)

    private val WITHDRAWAL_BRACKETS_MTN = listOf(
        Bracket(2_500,       350),
        Bracket(5_000,       550),
        Bracket(15_000,      750),
        Bracket(30_000,      880),
        Bracket(45_000,    1_100),
        Bracket(60_000,    1_400),
        Bracket(125_000,   1_650),
        Bracket(250_000,   2_200),
        Bracket(500_000,   3_300),
        Bracket(1_000_000, 4_950),
        Bracket(2_000_000, 8_250),
        Bracket(4_000_000, 16_500),
    )

    // Airtel tops out at 1M — same structure, fewer brackets
    private val WITHDRAWAL_BRACKETS_AIRTEL = WITHDRAWAL_BRACKETS_MTN.dropLast(2)

    private val SEND_BRACKETS = listOf(
        Bracket(2_500,       350),
        Bracket(5_000,       550),
        Bracket(15_000,      750),
        Bracket(45_000,      880),
        Bracket(125_000,   1_100),
        Bracket(250_000,   1_650),
        Bracket(500_000,   2_750),
        Bracket(1_000_000, 4_400),
        Bracket(4_000_000, 8_250),
    )

    const val TAX_RATE = 0.15  // EFRIS levy applied on top of withdrawal fee

    private fun withdrawalBracket(amount: Long, network: SimNetwork): Bracket {
        val list = if (network == SimNetwork.AIRTEL) WITHDRAWAL_BRACKETS_AIRTEL else WITHDRAWAL_BRACKETS_MTN
        return list.firstOrNull { amount <= it.max } ?: list.last()
    }

    fun withdrawalFee(amount: Long, network: SimNetwork = SimNetwork.MTN): Long =
        withdrawalBracket(amount, network).fee

    fun withdrawalFeeWithTax(amount: Long, network: SimNetwork = SimNetwork.MTN): Long {
        val fee = withdrawalFee(amount, network)
        return fee + (fee * TAX_RATE).toLong()
    }

    fun sendFee(amount: Long): Long =
        SEND_BRACKETS.firstOrNull { amount <= it.max }?.fee ?: SEND_BRACKETS.last().fee

    fun withdrawalBracketTop(amount: Long, network: SimNetwork = SimNetwork.MTN): Long =
        withdrawalBracket(amount, network).max
}
