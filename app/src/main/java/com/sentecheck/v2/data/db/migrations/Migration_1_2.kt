package com.sentecheck.v2.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Composite index for getLatestBalanceForSlot, getLatestTxnWithBalanceBefore,
        // getEarliestTxnWithBalanceAfter — all query by sim_slot + timestamp ORDER BY ... LIMIT 1
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_transactions_sim_slot_is_deleted_timestamp` " +
            "ON `transactions` (`sim_slot`, `is_deleted`, `timestamp`)"
        )
        // Composite index for getLatestSavingsBalance / getLastSavingsBalanceForMonth
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_transactions_savings_balance_is_deleted_timestamp` " +
            "ON `transactions` (`savings_balance`, `is_deleted`, `timestamp`)"
        )
        // Rename "Airtel Money Card" merchant → "Airtel Virtual Card" so existing transactions
        // keep their merchant link and new parser output ("Airtel Virtual Card") hits the same row.
        db.execSQL(
            "UPDATE merchants SET raw_sender = 'Airtel Virtual Card', display_name = 'Airtel Virtual Card' " +
            "WHERE raw_sender = 'Airtel Money Card'"
        )
    }
}
