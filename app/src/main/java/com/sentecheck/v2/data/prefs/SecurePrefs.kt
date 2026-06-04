package com.sentecheck.v2.data.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.util.UUID

class SecurePrefs(context: Context) {

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "sentecheck_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    val deviceId: String get() {
        var id = prefs.getString(KEY_DEVICE_ID, null)
        if (id == null) {
            id = UUID.randomUUID().toString()
            prefs.edit().putString(KEY_DEVICE_ID, id).apply()
        }
        return id
    }

    var consentTimestamp: Long
        get() = prefs.getLong(KEY_CONSENT_TIMESTAMP, 0L)
        set(value) { prefs.edit().putLong(KEY_CONSENT_TIMESTAMP, value).apply() }

    val hasConsented: Boolean get() = consentTimestamp > 0L

    var onboardingComplete: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_COMPLETE, false)
        set(value) { prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETE, value).commit() }

    var noLockScreenWarned: Boolean
        get() = prefs.getBoolean(KEY_NO_LOCK_SCREEN_WARNED, false)
        set(value) { prefs.edit().putBoolean(KEY_NO_LOCK_SCREEN_WARNED, value).apply() }

    var coachMarksShown: Boolean
        get() = prefs.getBoolean(KEY_COACH_MARKS_SHOWN, false)
        set(value) { prefs.edit().putBoolean(KEY_COACH_MARKS_SHOWN, value).apply() }

    var isPremium: Boolean
        get() = prefs.getBoolean(KEY_IS_PREMIUM, false)
        set(value) { prefs.edit().putBoolean(KEY_IS_PREMIUM, value).apply() }

    var dataRetentionYears: Int
        get() = prefs.getInt(KEY_DATA_RETENTION_YEARS, 2)
        set(value) { prefs.edit().putInt(KEY_DATA_RETENTION_YEARS, value).apply() }

    var storeRawSms: Boolean
        get() = prefs.getBoolean(KEY_STORE_RAW_SMS, true)
        set(value) { prefs.edit().putBoolean(KEY_STORE_RAW_SMS, value).apply() }

    var lastSyncTimestamp: Long
        get() = prefs.getLong(KEY_LAST_SYNC_TIMESTAMP, 0L)
        set(value) { prefs.edit().putLong(KEY_LAST_SYNC_TIMESTAMP, value).apply() }

    // Persisted SMSC → slot map. Stored as "smsc1:0,smsc2:1" etc.
    // Built automatically from known-network senders; survives app restarts.
    var smscSlotMap: Map<String, Int>
        get() {
            val raw = prefs.getString(KEY_SMSC_SLOT_MAP, "") ?: ""
            if (raw.isBlank()) return emptyMap()
            return raw.split(",").mapNotNull { entry ->
                val parts = entry.split(":")
                if (parts.size == 2) parts[0] to (parts[1].toIntOrNull() ?: return@mapNotNull null)
                else null
            }.toMap()
        }
        set(value) {
            val raw = value.entries.joinToString(",") { "${it.key}:${it.value}" }
            prefs.edit().putString(KEY_SMSC_SLOT_MAP, raw).apply()
        }

    // Remaining MoMo Advance credit (0 = not tracked). Only updated if the incoming SMS
    // is newer than the last stored value — prevents backfill overwriting with stale data.
    var momoAdvanceAvailable: Long
        get() = prefs.getLong(KEY_MOMO_ADVANCE_AVAILABLE, 0L)
        set(value) { prefs.edit().putLong(KEY_MOMO_ADVANCE_AVAILABLE, value).apply() }

    private var momoAdvanceAvailableTs: Long
        get() = prefs.getLong(KEY_MOMO_ADVANCE_AVAILABLE_TS, 0L)
        set(value) { prefs.edit().putLong(KEY_MOMO_ADVANCE_AVAILABLE_TS, value).apply() }

    fun updateMomoAdvanceAvailable(value: Long, smsTimestamp: Long) {
        if (smsTimestamp > momoAdvanceAvailableTs) {
            momoAdvanceAvailable  = value
            momoAdvanceAvailableTs = smsTimestamp
        }
    }

    // Airtel Virtual Card balance after last card load (0 = unknown)
    var airtelCardBalance: Long
        get() = prefs.getLong(KEY_AIRTEL_CARD_BALANCE, 0L)
        set(value) { prefs.edit().putLong(KEY_AIRTEL_CARD_BALANCE, value).apply() }

    private var airtelCardBalanceTs: Long
        get() = prefs.getLong(KEY_AIRTEL_CARD_BALANCE_TS, 0L)
        set(value) { prefs.edit().putLong(KEY_AIRTEL_CARD_BALANCE_TS, value).apply() }

    fun updateAirtelCardBalance(value: Long, smsTimestamp: Long) {
        if (smsTimestamp > airtelCardBalanceTs) {
            airtelCardBalance  = value
            airtelCardBalanceTs = smsTimestamp
        }
    }

    // MoKash full loan limit (from "Utilizing your loan limit of UGX X" SMS)
    var mokashLoanLimit: Long
        get() = prefs.getLong(KEY_MOKASH_LOAN_LIMIT, 0L)
        set(value) { prefs.edit().putLong(KEY_MOKASH_LOAN_LIMIT, value).apply() }

    // Monthly spending limit alert (0 = disabled)
    var monthlySpendingLimit: Long
        get() = prefs.getLong(KEY_MONTHLY_SPENDING_LIMIT, 0L)
        set(value) { prefs.edit().putLong(KEY_MONTHLY_SPENDING_LIMIT, value).apply() }

    var lastSpendingAlertMonth: String
        get() = prefs.getString(KEY_LAST_SPENDING_ALERT_MONTH, "") ?: ""
        set(value) { prefs.edit().putString(KEY_LAST_SPENDING_ALERT_MONTH, value).apply() }

    fun clearAll() = prefs.edit().clear().apply()

    companion object {
        private const val KEY_DEVICE_ID             = "device_id"
        private const val KEY_CONSENT_TIMESTAMP     = "consent_timestamp"
        private const val KEY_ONBOARDING_COMPLETE   = "onboarding_complete"
        private const val KEY_NO_LOCK_SCREEN_WARNED = "no_lock_screen_warned"
        private const val KEY_COACH_MARKS_SHOWN     = "coach_marks_shown"
        private const val KEY_IS_PREMIUM            = "is_premium"
        private const val KEY_DATA_RETENTION_YEARS  = "data_retention_years"
        private const val KEY_STORE_RAW_SMS         = "store_raw_sms"
        private const val KEY_LAST_SYNC_TIMESTAMP   = "last_sync_timestamp"
        private const val KEY_SMSC_SLOT_MAP          = "smsc_slot_map"
        private const val KEY_MOMO_ADVANCE_AVAILABLE    = "momo_advance_available"
        private const val KEY_MOMO_ADVANCE_AVAILABLE_TS = "momo_advance_available_ts"
        private const val KEY_AIRTEL_CARD_BALANCE        = "airtel_card_balance"
        private const val KEY_AIRTEL_CARD_BALANCE_TS     = "airtel_card_balance_ts"
        private const val KEY_MOKASH_LOAN_LIMIT           = "mokash_loan_limit"
        private const val KEY_MONTHLY_SPENDING_LIMIT      = "monthly_spending_limit"
        private const val KEY_LAST_SPENDING_ALERT_MONTH   = "last_spending_alert_month"
    }
}
