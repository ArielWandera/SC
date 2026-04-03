package com.sentecheck.v2.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sim_profiles")
data class SimProfile(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "slot")
    val slot: Int,

    @ColumnInfo(name = "label")
    val label: String,

    @ColumnInfo(name = "phone_number")
    val phoneNumber: String
)
