package com.sentecheck.v2

import android.app.Application
import androidx.room.Room
import androidx.room.RoomDatabase
import com.sentecheck.v2.data.db.AppDatabase
import com.sentecheck.v2.data.prefs.SecurePrefs
import com.sentecheck.v2.security.DatabaseKeyManager
import net.sqlcipher.database.SupportFactory
import java.io.File
import java.util.Date

class SenteCheckApp : Application() {

    val securePrefs: SecurePrefs by lazy { SecurePrefs(this) }

    // Lazy — SQLCipher key derivation runs on first access (off main thread via ViewModel)
    val database: AppDatabase by lazy {
        val key = DatabaseKeyManager.getOrCreateDatabaseKey(this)
        Room.databaseBuilder(this, AppDatabase::class.java, AppDatabase.DATABASE_NAME)
            .openHelperFactory(SupportFactory(key))
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .addCallback(AppDatabase.callback)
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        Thread.setDefaultUncaughtExceptionHandler(LocalCrashHandler(this))
    }
}

private class LocalCrashHandler(
    private val app: Application
) : Thread.UncaughtExceptionHandler {

    private val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        try {
            val logFile = File(app.filesDir, "crash_log.txt")
            if (logFile.exists() && logFile.length() > 50 * 1024) logFile.delete()
            logFile.appendText("\n---\n${Date()}\n${throwable.stackTraceToString()}\n")
        } catch (_: Exception) { }
        defaultHandler?.uncaughtException(thread, throwable)
    }
}
