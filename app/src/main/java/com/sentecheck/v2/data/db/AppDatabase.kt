package com.sentecheck.v2.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.sentecheck.v2.BuildConfig
import com.sentecheck.v2.data.db.dao.AppSettingDao
import com.sentecheck.v2.data.db.dao.LoanDao
import com.sentecheck.v2.data.db.dao.MerchantDao
import com.sentecheck.v2.data.db.dao.PersonDao
import com.sentecheck.v2.data.db.dao.SimProfileDao
import com.sentecheck.v2.data.db.dao.TransactionDao
import com.sentecheck.v2.data.db.dao.UserBundleDao
import com.sentecheck.v2.data.db.entity.AppSetting
import com.sentecheck.v2.data.db.entity.Loan
import com.sentecheck.v2.data.db.entity.LoanPayment
import com.sentecheck.v2.data.db.entity.Merchant
import com.sentecheck.v2.data.db.entity.Person
import com.sentecheck.v2.data.db.entity.SimProfile
import com.sentecheck.v2.data.db.entity.Transaction
import com.sentecheck.v2.data.db.entity.UserBundle
import com.sentecheck.v2.data.db.migrations.MIGRATION_2_3
import android.util.Log

@Database(
    entities = [
        Transaction::class,
        Merchant::class,
        Person::class,
        Loan::class,
        LoanPayment::class,
        SimProfile::class,
        AppSetting::class,
        UserBundle::class
    ],
    version = 3,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao
    abstract fun merchantDao(): MerchantDao
    abstract fun personDao(): PersonDao
    abstract fun loanDao(): LoanDao
    abstract fun simProfileDao(): SimProfileDao
    abstract fun appSettingDao(): AppSettingDao
    abstract fun userBundleDao(): UserBundleDao

    companion object {
        const val DATABASE_NAME = "sentecheck.db"

        val callback = object : Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                db.execSQL("PRAGMA foreign_keys = ON")
                if (BuildConfig.DEBUG) {
                    val cursor = db.query("PRAGMA integrity_check")
                    cursor.use {
                        if (it.moveToFirst() && it.getString(0) != "ok") {
                            Log.e("AppDatabase", "Integrity check failed: ${it.getString(0)}")
                        }
                    }
                }
            }
        }
    }
}
