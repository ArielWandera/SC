package com.sentecheck.v2.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.sentecheck.v2.data.bundle.BundleOffer
import com.sentecheck.v2.data.bundle.BundleType
import com.sentecheck.v2.data.bundle.TimeRestriction

@Entity(tableName = "user_bundles")
data class UserBundle(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "network") val network: String,
    @ColumnInfo(name = "type") val type: String,
    @ColumnInfo(name = "series") val series: String,
    @ColumnInfo(name = "size_mb") val sizeMb: Int? = null,
    @ColumnInfo(name = "minutes") val minutes: Int? = null,
    @ColumnInfo(name = "price") val price: Long,
    @ColumnInfo(name = "validity_days") val validityDays: Int,
    @ColumnInfo(name = "time_restriction") val timeRestriction: String = "NONE",
    @ColumnInfo(name = "active_window_start") val activeWindowStart: Int? = null,
    @ColumnInfo(name = "active_window_end") val activeWindowEnd: Int? = null,
    @ColumnInfo(name = "is_on_net") val isOnNet: Boolean = false,
    @ColumnInfo(name = "app_restriction") val appRestriction: String? = null,
    @ColumnInfo(name = "dial_code") val dialCode: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

fun UserBundle.toBundleOffer() = BundleOffer(
    id = "user_$id",
    network = network,
    type = BundleType.valueOf(type),
    series = series,
    sizeMb = sizeMb,
    minutes = minutes,
    price = price,
    validityDays = validityDays,
    timeRestriction = runCatching { TimeRestriction.valueOf(timeRestriction) }.getOrDefault(TimeRestriction.NONE),
    activeWindowStart = activeWindowStart,
    activeWindowEnd = activeWindowEnd,
    isOnNet = isOnNet,
    appRestriction = appRestriction,
    dialCode = dialCode,
    isUserAdded = true,
    needsVerification = false
)
