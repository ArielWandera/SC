package com.sentecheck.v2.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "merchants",
    indices = [Index(value = ["raw_sender"])]
)
data class Merchant(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "raw_sender")
    val rawSender: String,

    @ColumnInfo(name = "display_name")
    val displayName: String,

    @ColumnInfo(name = "category")
    val category: String,

    @ColumnInfo(name = "confirmed")
    val confirmed: Boolean = false
)
