package com.sentecheck.v2.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// type values — what the alert is watching
// MONTHLY_SPEND  : total outgoing this month exceeds threshold (UGX)
// CATEGORY_SPEND : spending in a specific category exceeds threshold (UGX)
// BALANCE_LOW    : MoMo wallet balance on a SIM drops below threshold (UGX)
// SAVINGS_LOW    : MoKash savings balance drops below threshold (UGX)
// LOAN_DUE       : a loan is due within threshold (days)

@Entity(
    tableName = "user_alerts",
    foreignKeys = [
        ForeignKey(
            entity        = Category::class,
            parentColumns = ["id"],
            childColumns  = ["category_id"],
            onDelete      = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["category_id"])]
)
data class UserAlert(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "type")
    val type: String,

    // UGX amount for MONTHLY_SPEND / CATEGORY_SPEND / BALANCE_LOW / SAVINGS_LOW
    // Number of days for LOAN_DUE
    @ColumnInfo(name = "threshold")
    val threshold: Long,

    // Non-null for CATEGORY_SPEND only
    @ColumnInfo(name = "category_id")
    val categoryId: Long? = null,

    // Non-null for BALANCE_LOW only: 0 = MTN, 1 = Airtel
    @ColumnInfo(name = "sim_slot")
    val simSlot: Int? = null,

    @ColumnInfo(name = "label")
    val label: String? = null,

    @ColumnInfo(name = "enabled")
    val enabled: Boolean = true,

    @ColumnInfo(name = "last_triggered_at")
    val lastTriggeredAt: Long? = null,

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)
