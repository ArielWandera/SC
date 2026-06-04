package com.sentecheck.v2.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "transaction_categories",
    primaryKeys = ["transaction_id", "category_id"],
    foreignKeys = [
        ForeignKey(
            entity        = Transaction::class,
            parentColumns = ["id"],
            childColumns  = ["transaction_id"],
            onDelete      = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity        = Category::class,
            parentColumns = ["id"],
            childColumns  = ["category_id"],
            onDelete      = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["transaction_id"]),
        Index(value = ["category_id"])
    ]
)
data class TransactionCategory(
    @ColumnInfo(name = "transaction_id") val transactionId: Long,
    @ColumnInfo(name = "category_id")    val categoryId: Long
)
