package com.sentecheck.v2

import android.app.Application
import androidx.room.Room
import androidx.room.RoomDatabase
import com.sentecheck.v2.data.db.AppDatabase
import com.sentecheck.v2.data.db.migrations.MIGRATION_1_2
import com.sentecheck.v2.data.db.migrations.MIGRATION_2_3
import com.sentecheck.v2.data.prefs.SecurePrefs
import com.sentecheck.v2.data.repository.SmsRepository
import com.sentecheck.v2.notification.DigestNotifier
import com.sentecheck.v2.notification.TransactionNotifier
import com.sentecheck.v2.worker.DigestWorker
import com.sentecheck.v2.security.DatabaseKeyManager
import net.sqlcipher.database.SupportFactory
import java.io.File
import java.util.Date

class SenteCheckApp : Application() {

    val securePrefs: SecurePrefs by lazy { SecurePrefs(this) }

    val smsRepository: SmsRepository by lazy {
        SmsRepository(
            context     = this,
            database    = database,
            deviceId    = securePrefs.deviceId,
            securePrefs = securePrefs
        )
    }

    val database: AppDatabase by lazy {
        val dbFile = getDatabasePath(AppDatabase.DATABASE_NAME)
        // If the key was wiped (in-app reset/clearAll) but the DB file survived,
        // the file is encrypted with an old key we no longer have. Delete it so
        // Room creates a fresh encrypted DB with the new key.
        val hadExistingKey = DatabaseKeyManager.hasDatabaseKey(this)
        val key = DatabaseKeyManager.getOrCreateDatabaseKey(this)
        if (!hadExistingKey && dbFile.exists()) {
            dbFile.delete()
            File("${dbFile.path}-wal").delete()
            File("${dbFile.path}-shm").delete()
        }
        Room.databaseBuilder(this, AppDatabase::class.java, AppDatabase.DATABASE_NAME)
            .openHelperFactory(SupportFactory(key))
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .addCallback(AppDatabase.callback)
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        TransactionNotifier.createChannels(this)
        DigestNotifier.createEngagementChannel(this)
        DigestWorker.schedule(this)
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
