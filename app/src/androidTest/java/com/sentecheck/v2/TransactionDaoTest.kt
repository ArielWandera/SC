package com.sentecheck.v2

import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sentecheck.v2.data.db.AppDatabase
import com.sentecheck.v2.data.db.entity.Transaction
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TransactionDaoTest {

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

    private fun txn(
        smsId: String,
        type: String = "SENT",
        amount: Long = 1000L,
        monthKey: String = "2026-05",
        simSlot: Int = 0,
        isInternalTransfer: Boolean = false,
        isDeleted: Boolean = false
    ) = Transaction(
        smsId = smsId,
        simSlot = simSlot,
        rawBody = null,
        amount = amount,
        type = type,
        timestamp = System.currentTimeMillis(),
        monthKey = monthKey,
        isInternalTransfer = isInternalTransfer,
        contentHash = smsId,
        parserVersion = 12,
        deviceId = "test",
        isDeleted = isDeleted,
        createdAt = System.currentTimeMillis()
    )

    @Test
    fun softDeletedTransactions_excludedFromCount() = runBlocking {
        db.transactionDao().insertAll(listOf(
            txn("active"),
            txn("deleted", isDeleted = true)
        ))
        assertEquals(1, db.transactionDao().countAll())
    }

    // Helper: load all items from a PagingSource in one shot.
    private suspend fun <V : Any> PagingSource<Int, V>.loadAll(): List<V> {
        val result = load(PagingSource.LoadParams.Refresh(key = null, loadSize = 200, placeholdersEnabled = false))
        return (result as PagingSource.LoadResult.Page).data
    }

    @Test
    fun internalTransferReceived_excludedFromGetTransactionsPaged() = runBlocking {
        db.transactionDao().insertAll(listOf(
            txn("sent_leg",     type = "SENT",     isInternalTransfer = true),
            txn("received_leg", type = "RECEIVED", isInternalTransfer = true),
            txn("old_type",     type = "INTERNAL_TRANSFER", isInternalTransfer = true),
            txn("normal",       type = "SENT",     isInternalTransfer = false)
        ))
        val items = db.transactionDao().getTransactionsPaged().loadAll()
        // Only the SENT leg + the normal txn should appear (2 rows)
        assertEquals(2, items.size)
        assertTrue(items.all { it.transaction.type != "RECEIVED" && it.transaction.type != "INTERNAL_TRANSFER" })
    }

    @Test
    fun internalTransferReceived_excludedFromGetByMonthPaged() = runBlocking {
        db.transactionDao().insertAll(listOf(
            txn("sent_leg",     type = "SENT",     isInternalTransfer = true),
            txn("received_leg", type = "RECEIVED", isInternalTransfer = true),
            txn("normal",       type = "RECEIVED", isInternalTransfer = false)
        ))
        val items = db.transactionDao().getByMonthPaged("2026-05").loadAll()
        // Only the SENT internal leg + normal RECEIVED should appear (2 rows)
        assertEquals(2, items.size)
    }

    @Test
    fun internalTransferReceived_excludedFromSearch() = runBlocking {
        db.transactionDao().insertAll(listOf(
            txn("sent_leg",     type = "SENT",     isInternalTransfer = true),
            txn("received_leg", type = "RECEIVED", isInternalTransfer = true),
            txn("normal",       type = "SENT",     isInternalTransfer = false)
        ))
        val items = db.transactionDao().search("").loadAll()
        assertEquals(2, items.size)
        assertTrue(items.none { it.transaction.type == "RECEIVED" && it.transaction.isInternalTransfer })
    }

    @Test
    fun sumInForMonth_excludesInternalTransfers() = runBlocking {
        db.transactionDao().insertAll(listOf(
            txn("real_recv",     type = "RECEIVED", amount = 5000L, isInternalTransfer = false),
            txn("internal_recv", type = "RECEIVED", amount = 3000L, isInternalTransfer = true)
        ))
        val sum = db.transactionDao().sumInForMonth("2026-05")
        assertEquals(5000L, sum)
    }

    @Test
    fun sumOutForMonth_excludesInternalTransfers() = runBlocking {
        db.transactionDao().insertAll(listOf(
            txn("real_sent",     type = "SENT", amount = 4000L, isInternalTransfer = false),
            txn("internal_sent", type = "SENT", amount = 2000L, isInternalTransfer = true)
        ))
        val sum = db.transactionDao().sumOutForMonth("2026-05")
        assertEquals(4000L, sum)
    }

    @Test
    fun getBalanceCheckRows_returnsFlow() = runBlocking {
        db.transactionDao().insertAll(listOf(
            txn("b1").copy(balance = 10000L),
            txn("b2").copy(balance = 8000L)
        ))
        val rows = db.transactionDao().getBalanceCheckRows().first()
        assertEquals(2, rows.size)
    }

    @Test
    fun unknownCount_onlyCountsUnknownType() = runBlocking {
        db.transactionDao().insertAll(listOf(
            txn("u1", type = "UNKNOWN"),
            txn("u2", type = "UNKNOWN"),
            txn("s1", type = "SENT")
        ))
        val count = db.transactionDao().getUnknownCount().first()
        assertEquals(2, count)
    }
}
