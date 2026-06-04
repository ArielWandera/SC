package com.sentecheck.v2.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "loans")
data class Loan(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "label")
    val label: String,

    @ColumnInfo(name = "principal")
    val principal: Long,

    @ColumnInfo(name = "rate")
    val rate: Double,

    @ColumnInfo(name = "rate_type")
    val rateType: String,  // FLAT or REDUCING

    @ColumnInfo(name = "term_months")
    val termMonths: Int,

    @ColumnInfo(name = "start_date")
    val startDate: Long,

    @ColumnInfo(name = "due_date")
    val dueDate: Long? = null,

    @ColumnInfo(name = "source_transaction_id")
    val sourceTransactionId: Long? = null,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
