package com.sentecheck.v2.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Merge "AM Global Pay" into "Airtel Virtual Card" — same Airtel virtual card service.
        // Case A: both rows exist → re-point transactions, delete AM Global Pay row.
        // Case B: only AM Global Pay exists (no card loads ever stored) → rename it in place.
        db.execSQL("""
            UPDATE transactions
            SET merchant_id = (SELECT id FROM merchants WHERE raw_sender = 'Airtel Virtual Card' LIMIT 1)
            WHERE merchant_id = (SELECT id FROM merchants WHERE raw_sender = 'AM Global Pay' LIMIT 1)
              AND EXISTS (SELECT 1 FROM merchants WHERE raw_sender = 'Airtel Virtual Card')
        """.trimIndent())
        db.execSQL("""
            DELETE FROM merchants WHERE raw_sender = 'AM Global Pay'
              AND EXISTS (SELECT 1 FROM merchants WHERE raw_sender = 'Airtel Virtual Card')
        """.trimIndent())
        db.execSQL("""
            UPDATE merchants
            SET raw_sender = 'Airtel Virtual Card', display_name = 'Airtel Virtual Card'
            WHERE raw_sender = 'AM Global Pay'
              AND NOT EXISTS (SELECT 1 FROM merchants WHERE raw_sender = 'Airtel Virtual Card')
        """.trimIndent())
    }
}
