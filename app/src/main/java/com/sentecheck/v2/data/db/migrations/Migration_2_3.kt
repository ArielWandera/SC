package com.sentecheck.v2.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE transactions ADD COLUMN balance INTEGER")
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS user_bundles (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                network TEXT NOT NULL,
                type TEXT NOT NULL,
                series TEXT NOT NULL,
                size_mb INTEGER,
                minutes INTEGER,
                price INTEGER NOT NULL,
                validity_days INTEGER NOT NULL,
                time_restriction TEXT NOT NULL DEFAULT 'NONE',
                active_window_start INTEGER,
                active_window_end INTEGER,
                is_on_net INTEGER NOT NULL DEFAULT 0,
                app_restriction TEXT,
                dial_code TEXT,
                created_at INTEGER NOT NULL
            )
        """.trimIndent())
    }
}
