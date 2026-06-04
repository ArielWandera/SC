package com.sentecheck.v2.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "merchants",
    foreignKeys = [
        ForeignKey(
            entity        = Category::class,
            parentColumns = ["id"],
            childColumns  = ["category_id"],
            onDelete      = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity        = MerchantBrand::class,
            parentColumns = ["id"],
            childColumns  = ["brand_id"],
            onDelete      = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["raw_sender"]),
        Index(value = ["category_id"]),
        Index(value = ["brand_id"])
    ]
)
data class Merchant(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "raw_sender")
    val rawSender: String,

    @ColumnInfo(name = "display_name")
    val displayName: String,

    // Legacy string category — kept for backwards compat; category_id is authoritative
    @ColumnInfo(name = "category")
    val category: String,

    @ColumnInfo(name = "confirmed")
    val confirmed: Boolean = false,

    // FK to categories table — populated from category string on migration 8→9
    @ColumnInfo(name = "category_id")
    val categoryId: Long? = null,

    // FK to merchant_brands — set when user groups this merchant under a brand
    @ColumnInfo(name = "brand_id")
    val brandId: Long? = null
)
