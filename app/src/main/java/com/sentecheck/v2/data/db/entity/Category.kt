package com.sentecheck.v2.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "categories",
    indices = [Index(value = ["name"], unique = true)]
)
data class Category(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "name")
    val name: String,

    // "IN" = receiving money, "OUT" = spending money, "BOTH" = either direction
    @ColumnInfo(name = "direction")
    val direction: String,

    // "#RRGGBB" hex color
    @ColumnInfo(name = "color_hex")
    val colorHex: String,

    // true = seeded at install time — can be renamed but not deleted
    @ColumnInfo(name = "is_system")
    val isSystem: Boolean = false,

    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)
