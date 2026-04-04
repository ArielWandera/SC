package com.sentecheck.v2.ui.common

import androidx.compose.runtime.Immutable

@Immutable
data class TransactionUiModel(
    val id: Long,
    val amount: String,          // "UGX 10,000"
    val amountPositive: Boolean, // true = green (IN), false = red (OUT)
    val counterparty: String,    // merchant name, person name, or type label
    val dateLabel: String,       // "Today, 11:32 PM"
    val typeLabel: String,
    val simSlot: Int,
    val isInternalTransfer: Boolean,
    val category: String?
)

@Immutable
data class RankedSpenderUiModel(
    val merchantId: Long,
    val name: String,
    val amount: String,   // "UGX 45,000"
    val rank: Int,
    val category: String
)

@Immutable
data class PersonUiModel(
    val id: Long,
    val name: String,
    val phoneNumber: String?,
    val groupName: String,
    val totalSent: String,
    val totalReceived: String
)
