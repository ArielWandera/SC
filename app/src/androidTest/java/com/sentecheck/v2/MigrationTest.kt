package com.sentecheck.v2

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sentecheck.v2.data.db.AppDatabase
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// Schema is now v1 — no migrations. These tests verify the v1 schema is complete and correct.
@RunWith(AndroidJUnit4::class)
class SchemaTest {

    private lateinit var db: AppDatabase

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun teardown() = db.close()

    @Test
    fun allTablesExist() {
        val expected = listOf(
            "transactions", "merchants", "merchant_brands", "people",
            "loans", "loan_payments", "sim_profiles", "app_settings",
            "user_bundles", "categories", "transaction_categories",
            "person_categories", "user_alerts"
        )
        val cursor = db.openHelper.readableDatabase.query(
            "SELECT name FROM sqlite_master WHERE type='table'"
        )
        val actual = buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
        cursor.close()

        expected.forEach { table ->
            assertTrue("Table '$table' missing from schema", actual.contains(table))
        }
    }

    @Test
    fun merchantsHasCategoryIdAndBrandId() {
        val cursor = db.openHelper.readableDatabase.query("PRAGMA table_info(merchants)")
        val cols = buildList { while (cursor.moveToNext()) add(cursor.getString(1)) }
        cursor.close()
        assertTrue("category_id missing from merchants", cols.contains("category_id"))
        assertTrue("brand_id missing from merchants", cols.contains("brand_id"))
    }

    @Test
    fun userAlertsHasRequiredColumns() {
        val cursor = db.openHelper.readableDatabase.query("PRAGMA table_info(user_alerts)")
        val cols = buildList { while (cursor.moveToNext()) add(cursor.getString(1)) }
        cursor.close()
        listOf("id", "type", "threshold", "category_id", "sim_slot", "enabled", "last_triggered_at")
            .forEach { col -> assertTrue("$col missing from user_alerts", cols.contains(col)) }
    }

    @Test
    fun foreignKeysEnabled() {
        val cursor = db.openHelper.readableDatabase.query("PRAGMA foreign_keys")
        cursor.moveToFirst()
        val enabled = cursor.getInt(0)
        cursor.close()
        assertTrue("Foreign keys not enabled", enabled == 1)
    }
}
