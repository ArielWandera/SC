package com.sentecheck.v2.domain.model

data class MonthSummary(
    val monthKey: String,
    val monthLabel: String,
    val totalIn: Long,
    val totalOut: Long,
    val net: Long
)

data class RankedSpender(
    val merchantId: Long,
    val name: String,
    val amount: Long,
    val category: String,
    val aggregateType: String? = null,
    val personId: Long? = null         // non-null for person-to-person sends
)

data class RankedReceiver(
    val personId: Long?,               // null for merchant/business receivers
    val name: String,
    val amount: Long,
    val merchantId: Long? = null,      // non-null for business deposits
    val aggregateType: String? = null  // non-null for aggregate entries like savings
)

data class SimBalance(
    val simLabel: String,
    val balance: Long,
    val advanceAvailable: Long? = null,  // MoMo Advance credit remaining (MTN only)
    val cardBalance: Long? = null        // Airtel Virtual Card balance (Airtel only)
)

data class LocalUser(
    val deviceId: String,
    val displayName: String = "You",
    val isRemoteAccount: Boolean = false
)

data class BalanceGap(
    val simSlot: Int,
    val simLabel: String,
    val afterTimestamp: Long,
    val beforeTimestamp: Long,
    val delta: Long   // actual balance minus expected; negative = unrecorded expense, positive = unrecorded income
)
