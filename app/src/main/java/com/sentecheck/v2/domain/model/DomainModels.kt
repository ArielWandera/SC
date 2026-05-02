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
    val aggregateType: String? = null  // non-null for synthetic aggregate rows (WITHDRAWAL, AIRTIME, etc.)
)

data class LocalUser(
    val deviceId: String,
    val displayName: String = "You",
    val isRemoteAccount: Boolean = false
)
