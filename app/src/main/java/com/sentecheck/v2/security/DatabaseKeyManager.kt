package com.sentecheck.v2.security

import android.content.Context
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.SecureRandom

object DatabaseKeyManager {

    private const val PREFS_NAME = "sentecheck_secure_prefs"
    private const val KEY_DB_IV = "db_key_iv"
    private const val KEY_DB_CIPHERTEXT = "db_key_ciphertext"
    private const val DB_KEY_LENGTH = 32  // 256-bit SQLCipher key

    fun getOrCreateDatabaseKey(context: Context): ByteArray {
        val prefs = getEncryptedPrefs(context)
        val ivBase64 = prefs.getString(KEY_DB_IV, null)
        val ctBase64 = prefs.getString(KEY_DB_CIPHERTEXT, null)

        if (ivBase64 != null && ctBase64 != null) {
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
            val ciphertext = Base64.decode(ctBase64, Base64.NO_WRAP)
            return KeystoreManager.decrypt(iv, ciphertext)
        }

        // First launch — generate a new random DB key and wrap it
        val rawKey = ByteArray(DB_KEY_LENGTH).also { SecureRandom().nextBytes(it) }
        val (iv, ciphertext) = KeystoreManager.encrypt(rawKey)
        prefs.edit()
            .putString(KEY_DB_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
            .putString(KEY_DB_CIPHERTEXT, Base64.encodeToString(ciphertext, Base64.NO_WRAP))
            .apply()
        return rawKey
    }

    fun deleteDatabaseKey(context: Context) {
        getEncryptedPrefs(context).edit()
            .remove(KEY_DB_IV)
            .remove(KEY_DB_CIPHERTEXT)
            .apply()
        KeystoreManager.deleteKey()
    }

    fun hasDatabaseKey(context: Context): Boolean {
        val prefs = getEncryptedPrefs(context)
        return prefs.contains(KEY_DB_IV) && prefs.contains(KEY_DB_CIPHERTEXT)
    }

    fun getEncryptedPrefs(context: Context): android.content.SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }
}
