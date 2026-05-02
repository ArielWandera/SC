package com.sentecheck.v2.data.db.dao

import androidx.paging.PagingSource
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sentecheck.v2.data.db.entity.Transaction
import kotlinx.coroutines.flow.Flow

data class TransactionWithName(
    @Embedded val transaction: Transaction,
    @ColumnInfo(name = "merchant_display_name") val merchantDisplayName: String?,
    @ColumnInfo(name = "merchant_category") val merchantCategory: String?,
    @ColumnInfo(name = "person_name") val personName: String?
)

@Dao
interface TransactionDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(transaction: Transaction): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(transactions: List<Transaction>)

    @Update
    suspend fun update(transaction: Transaction)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): Transaction?

    @Query("""
        SELECT t.*, m.display_name as merchant_display_name, m.category as merchant_category, p.name as person_name
        FROM transactions t
        LEFT JOIN merchants m ON t.merchant_id = m.id
        LEFT JOIN people p ON t.person_id = p.id
        WHERE t.is_deleted = 0
        ORDER BY t.timestamp DESC
    """)
    fun getTransactionsPaged(): PagingSource<Int, TransactionWithName>

    @Query("""
        SELECT t.*, m.display_name as merchant_display_name, m.category as merchant_category, p.name as person_name
        FROM transactions t
        LEFT JOIN merchants m ON t.merchant_id = m.id
        LEFT JOIN people p ON t.person_id = p.id
        WHERE t.month_key = :monthKey AND t.is_deleted = 0
        ORDER BY t.timestamp DESC
    """)
    fun getByMonthPaged(monthKey: String): PagingSource<Int, TransactionWithName>

    @Query("SELECT * FROM transactions WHERE month_key = :monthKey AND is_deleted = 0")
    fun getByMonth(monthKey: String): Flow<List<Transaction>>

    @Query("""
        SELECT t.*, m.display_name as merchant_display_name, m.category as merchant_category, p.name as person_name
        FROM transactions t
        LEFT JOIN merchants m ON t.merchant_id = m.id
        LEFT JOIN people p ON t.person_id = p.id
        WHERE t.is_deleted = 0
          AND (t.raw_body LIKE '%' || :query || '%'
               OR t.note LIKE '%' || :query || '%'
               OR m.display_name LIKE '%' || :query || '%'
               OR p.name LIKE '%' || :query || '%')
        ORDER BY t.timestamp DESC
    """)
    fun search(query: String): PagingSource<Int, TransactionWithName>

    @Query("""
        SELECT t.*, m.display_name as merchant_display_name, m.category as merchant_category, p.name as person_name
        FROM transactions t
        LEFT JOIN merchants m ON t.merchant_id = m.id
        LEFT JOIN people p ON t.person_id = p.id
        WHERE t.merchant_id = :merchantId AND t.is_deleted = 0
        ORDER BY t.timestamp DESC
    """)
    fun getByMerchantPaged(merchantId: Long): PagingSource<Int, TransactionWithName>

    @Query("""
        SELECT t.*, m.display_name as merchant_display_name, m.category as merchant_category, p.name as person_name
        FROM transactions t
        LEFT JOIN merchants m ON t.merchant_id = m.id
        LEFT JOIN people p ON t.person_id = p.id
        WHERE t.person_id = :personId AND t.is_deleted = 0
        ORDER BY t.timestamp DESC
    """)
    fun getByPersonPaged(personId: Long): PagingSource<Int, TransactionWithName>

    @Query("""
        SELECT SUM(amount) FROM transactions
        WHERE merchant_id = :merchantId
          AND type IN ('SENT','MERCHANT_PAYMENT','AIRTIME','WITHDRAWAL')
          AND is_internal_transfer = 0
          AND is_deleted = 0
    """)
    suspend fun sumOutForMerchant(merchantId: Long): Long?

    @Query("""
        SELECT month_key, SUM(amount) as total
        FROM transactions
        WHERE merchant_id = :merchantId
          AND type IN ('SENT','MERCHANT_PAYMENT','AIRTIME','WITHDRAWAL')
          AND is_internal_transfer = 0
          AND is_deleted = 0
        GROUP BY month_key
        ORDER BY month_key ASC
    """)
    suspend fun monthlyTotalsForMerchant(merchantId: Long): List<MonthlyMerchantTotal>

    @Query("""
        SELECT SUM(amount) FROM transactions
        WHERE person_id = :personId
          AND type IN ('SENT','MERCHANT_PAYMENT')
          AND is_internal_transfer = 0
          AND is_deleted = 0
    """)
    suspend fun sumSentToPerson(personId: Long): Long?

    @Query("""
        SELECT SUM(amount) FROM transactions
        WHERE person_id = :personId
          AND type IN ('RECEIVED')
          AND is_internal_transfer = 0
          AND is_deleted = 0
    """)
    suspend fun sumReceivedFromPerson(personId: Long): Long?

    @Query("SELECT * FROM transactions WHERE sms_id = :smsId LIMIT 1")
    suspend fun getBySmsId(smsId: String): Transaction?

    @Query("""
        SELECT * FROM transactions
        WHERE content_hash = :hash
          AND ABS(timestamp - :timestamp) <= 60000
        LIMIT 1
    """)
    suspend fun findByContentHash(hash: String, timestamp: Long): Transaction?

    @Query("""
        SELECT * FROM transactions
        WHERE amount = :amount
          AND type = :type
          AND sim_slot = :simSlot
          AND ABS(timestamp - :aroundTimestamp) <= :withinMs
          AND is_internal_transfer = 0
        LIMIT 1
    """)
    suspend fun findCounterpart(
        amount: Long,
        type: String,
        simSlot: Int,
        aroundTimestamp: Long,
        withinMs: Long
    ): Transaction?

    @Query("""
        UPDATE transactions
        SET is_internal_transfer = 1
        WHERE id = :id1 OR id = :id2
    """)
    suspend fun markBothAsInternalTransfer(id1: Long, id2: Long)

    @Query("""
        SELECT * FROM transactions
        WHERE (type = 'SENT' OR type = 'RECEIVED')
          AND is_internal_transfer = 0
          AND is_deleted = 0
    """)
    suspend fun getUnflaggedTransactions(): List<Transaction>

    @Query("SELECT * FROM transactions WHERE parser_version < :version AND is_deleted = 0")
    suspend fun getByParserVersion(version: Int): List<Transaction>

    @Query("""
        UPDATE transactions
        SET person_id = :personId
        WHERE person_id IS NULL
          AND raw_body LIKE '%' || :phoneDigits || '%'
          AND is_deleted = 0
    """)
    suspend fun linkPersonByPhone(personId: Long, phoneDigits: String)

    @Query("""
        SELECT SUM(amount) FROM transactions
        WHERE month_key = :monthKey
          AND type IN ('RECEIVED', 'LOAN_RECEIVED')
          AND is_internal_transfer = 0
          AND is_deleted = 0
    """)
    suspend fun sumInForMonth(monthKey: String): Long?

    @Query("""
        SELECT SUM(amount) FROM transactions
        WHERE month_key = :monthKey
          AND type IN ('SENT', 'MERCHANT_PAYMENT', 'AIRTIME', 'DATA_BUNDLE', 'VOICE_BUNDLE', 'WITHDRAWAL', 'LOAN_REPAYMENT')
          AND is_internal_transfer = 0
          AND is_deleted = 0
    """)
    suspend fun sumOutForMonth(monthKey: String): Long?

    @Query("""
        SELECT SUM(amount) FROM transactions
        WHERE month_key = :monthKey AND type = :type
          AND is_internal_transfer = 0 AND is_deleted = 0
    """)
    suspend fun sumByTypeForMonth(monthKey: String, type: String): Long?

    @Query("""
        SELECT SUM(amount) FROM transactions
        WHERE month_key = :monthKey AND type = 'WITHDRAWAL'
          AND is_internal_transfer = 0 AND is_deleted = 0
    """)
    suspend fun sumWithdrawalsForMonth(monthKey: String): Long?

    @Query("""
        SELECT SUM(amount) FROM transactions
        WHERE month_key = :monthKey AND type = 'AIRTIME'
          AND is_internal_transfer = 0 AND is_deleted = 0
    """)
    suspend fun sumAirtimeForMonth(monthKey: String): Long?

    @Query("""
        SELECT SUM(amount) FROM transactions
        WHERE month_key = :monthKey AND type = 'DATA_BUNDLE'
          AND is_internal_transfer = 0 AND is_deleted = 0
    """)
    suspend fun sumDataBundlesForMonth(monthKey: String): Long?

    @Query("""
        SELECT SUM(amount) FROM transactions
        WHERE month_key = :monthKey AND type = 'VOICE_BUNDLE'
          AND is_internal_transfer = 0 AND is_deleted = 0
    """)
    suspend fun sumVoiceBundlesForMonth(monthKey: String): Long?

    @Query("""
        SELECT merchant_id, SUM(amount) as total
        FROM transactions
        WHERE month_key = :monthKey
          AND type IN ('SENT', 'MERCHANT_PAYMENT', 'AIRTIME', 'WITHDRAWAL')
          AND is_internal_transfer = 0
          AND is_deleted = 0
          AND merchant_id IS NOT NULL
        GROUP BY merchant_id
        ORDER BY total DESC
        LIMIT :limit
    """)
    suspend fun topMerchantsForMonth(monthKey: String, limit: Int = 10): List<MerchantTotal>

    @Query("SELECT DISTINCT month_key FROM transactions WHERE is_deleted = 0 ORDER BY month_key ASC")
    suspend fun getAllMonthKeys(): List<String>

    @Query("SELECT COUNT(*) FROM transactions WHERE type = 'UNKNOWN' AND is_deleted = 0")
    fun getUnknownCount(): Flow<Int>

    @Query("SELECT * FROM transactions WHERE type = 'UNKNOWN' AND is_deleted = 0")
    suspend fun getUnknownTransactions(): List<Transaction>

    @Query("UPDATE transactions SET is_deleted = 1 WHERE id = :id")
    suspend fun softDelete(id: Long)

    @Query("UPDATE transactions SET type = :type, merchant_id = :merchantId WHERE id = :id")
    suspend fun updateTypeAndMerchant(id: Long, type: String, merchantId: Long?)

    @Query("""
        SELECT t.*, m.display_name as merchant_display_name, m.category as merchant_category, p.name as person_name
        FROM transactions t
        LEFT JOIN merchants m ON t.merchant_id = m.id
        LEFT JOIN people p ON t.person_id = p.id
        WHERE t.month_key = :monthKey
          AND t.type IN (:types)
          AND t.is_internal_transfer = 0
          AND t.is_deleted = 0
        ORDER BY t.timestamp DESC
    """)
    fun getByMonthAndTypesPaged(monthKey: String, types: List<String>): PagingSource<Int, TransactionWithName>

    @Query("SELECT * FROM transactions WHERE is_deleted = 0 ORDER BY timestamp DESC")
    suspend fun getAllForExport(): List<Transaction>

    @Query("DELETE FROM transactions WHERE timestamp < :cutoffMs AND is_deleted = 0")
    suspend fun deleteOlderThan(cutoffMs: Long)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    @Query("""
        SELECT amount, fee_and_tax FROM transactions
        WHERE month_key = :monthKey AND type = 'WITHDRAWAL' AND is_deleted = 0
        ORDER BY timestamp DESC
    """)
    suspend fun withdrawalsForMonth(monthKey: String): List<WithdrawalRow>
}

data class WithdrawalRow(
    val amount: Long,
    @ColumnInfo(name = "fee_and_tax") val feeAndTax: Long?
)

data class MerchantTotal(
    val merchant_id: Long,
    val total: Long
)

data class MonthlyMerchantTotal(
    val month_key: String,
    val total: Long
)
