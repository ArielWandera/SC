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
        set(value) { prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETE, value).apply() }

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
    }
}
