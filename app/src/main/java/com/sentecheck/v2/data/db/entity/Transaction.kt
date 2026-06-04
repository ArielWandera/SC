package com.sentecheck.v2.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = Merchant::class,
            parentColumns = ["id"],
            childColumns = ["merchant_id"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = Person::class,
            parentColumns = ["id"],
            childColumns = ["person_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["month_key"]),
        Index(value = ["merchant_id"]),
        Index(value = ["person_id"]),
        Index(value = ["timestamp"]),
        Index(value = ["sms_id"], unique = true),
        Index(value = ["content_hash"]),
        // Composite indices for getLatestBalanceForSlot / getEarliestTxnWithBalanceAfter /
        // getLatestTxnWithBalanceBefore — all use sim_slot + timestamp ORDER BY DESC/ASC LIMIT 1
        Index(value = ["sim_slot", "is_deleted", "timestamp"]),
        // For getLatestSavingsBalance / getLastSavingsBalanceForMonth
        Index(value = ["savings_balance", "is_deleted", "timestamp"])
    ]
)
data class Transaction(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "sms_id")
    val smsId: String,

    @ColumnInfo(name = "sim_slot")
    val simSlot: Int,

    @ColumnInfo(name = "raw_body")
    val rawBody: String?,

    @ColumnInfo(name = "amount")
    val amount: Long,

    @ColumnInfo(name = "type")
    val type: String,

    @ColumnInfo(name = "merchant_id")
    val merchantId: Long? = null,

    @ColumnInfo(name = "person_id")
    val personId: Long? = null,

    @ColumnInfo(name = "timestamp")
    val timestamp: Long,

    @ColumnInfo(name = "month_key")
    val monthKey: String,

    @ColumnInfo(name = "is_internal_transfer")
    val isInternalTransfer: Boolean = false,

    @ColumnInfo(name = "note")
    val note: String? = null,

    @ColumnInfo(name = "fee_and_tax")
    val feeAndTax: Long? = null,

    @ColumnInfo(name = "balance")
    val balance: Long? = null,

    @ColumnInfo(name = "savings_balance")
    val savingsBalance: Long? = null,

    @ColumnInfo(name = "content_hash")
    val contentHash: String,

    @ColumnInfo(name = "parser_version")
    val parserVersion: Int,

    @ColumnInfo(name = "synced_at")
    val syncedAt: Long? = null,

    @ColumnInfo(name = "device_id")
    val deviceId: String,

    @ColumnInfo(name = "server_id")
    val serverId: Long? = null,

    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
