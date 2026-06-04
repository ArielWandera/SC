package com.sentecheck.v2.data.db.dao

import androidx.room.ColumnInfo
import androidx.room.Embedded
import com.sentecheck.v2.data.db.entity.Merchant
import com.sentecheck.v2.data.db.entity.Transaction

data class TransactionWithName(
    @Embedded val transaction: Transaction,
    @ColumnInfo(name = "merchant_display_name") val merchantDisplayName: String?,
    @ColumnInfo(name = "merchant_category")     val merchantCategory: String?,
    @ColumnInfo(name = "person_name")           val personName: String?
)

data class PersonReceiveTotal(
    @ColumnInfo(name = "person_id")   val personId: Long,
    @ColumnInfo(name = "person_name") val personName: String,
    val total: Long
)

data class WithdrawalRow(
    val amount: Long,
    @ColumnInfo(name = "fee_and_tax") val feeAndTax: Long?,
    @ColumnInfo(name = "sim_slot")    val simSlot: Int,
    val timestamp: Long
)

data class MerchantTotal(
    val merchant_id: Long,
    val total: Long
)

data class TypeTotal(
    val type: String,
    val total: Long
)

data class MonthlyMerchantTotal(
    val month_key: String,
    val total: Long
)

data class CategoryTotal(
    val category: String,
    val total: Long
)

data class MonthSummaryRow(
    @ColumnInfo(name = "month_key") val monthKey: String,
    @ColumnInfo(name = "total_in")  val totalIn: Long,
    @ColumnInfo(name = "total_out") val totalOut: Long
)

data class MerchantTotalNamed(
    @ColumnInfo(name = "merchant_id")  val merchantId: Long,
    @ColumnInfo(name = "display_name") val displayName: String,
    val total: Long
)

data class BalanceCheckRow(
    val id: Long,
    @ColumnInfo(name = "sim_slot")    val simSlot: Int,
    val timestamp: Long,
    val amount: Long,
    val type: String,
    @ColumnInfo(name = "fee_and_tax") val feeAndTax: Long?,
    val balance: Long
)
