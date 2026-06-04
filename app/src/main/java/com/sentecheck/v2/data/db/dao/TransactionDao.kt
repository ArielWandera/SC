package com.sentecheck.v2.data.db.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import com.sentecheck.v2.data.db.entity.Merchant
import com.sentecheck.v2.data.db.entity.Transaction
import kotlinx.coroutines.flow.Flow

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
          AND NOT (t.is_internal_transfer = 1 AND t.type IN ('RECEIVED', 'INTERNAL_TRANSFER'))
        ORDER BY t.timestamp DESC
    """)
    fun getTransactionsPaged(): PagingSource<Int, TransactionWithName>

    @Query("""
        SELECT t.*, m.display_name as merchant_display_name, m.category as merchant_category, p.name as person_name
        FROM transactions t
        LEFT JOIN merchants m ON t.merchant_id = m.id
        LEFT JOIN people p ON t.person_id = p.id
        WHERE t.month_key = :monthKey AND t.is_deleted = 0
          AND NOT (t.is_internal_transfer = 1 AND t.type IN ('RECEIVED', 'INTERNAL_TRANSFER'))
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
          AND NOT (t.is_internal_transfer = 1 AND t.type IN ('RECEIVED', 'INTERNAL_TRANSFER'))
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
          AND type IN ('SENT','MERCHANT_PAYMENT','AIRTIME','DATA_BUNDLE','VOICE_BUNDLE','COMBO_BUNDLE','WITHDRAWAL')
          AND is_internal_transfer = 0
          AND is_deleted = 0
    """)
    suspend fun sumOutForMerchant(merchantId: Long): Long?

    @Query("""
        SELECT month_key, SUM(amount) as total
        FROM transactions
        WHERE merchant_id = :merchantId
          AND type IN ('SENT','MERCHANT_PAYMENT','AIRTIME','DATA_BUNDLE','VOICE_BUNDLE','COMBO_BUNDLE','WITHDRAWAL')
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

    @Query("SELECT COUNT(id) FROM transactions WHERE sms_id = :smsId")
    suspend fun existsBySmsId(smsId: String): Int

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
        SET is_internal_transfer = 1, person_id = :personId
        WHERE id = :id1 OR id = :id2
    """)
    suspend fun markBothAsInternalTransferFull(id1: Long, id2: Long, personId: Long)

    @Query("""
        SELECT * FROM transactions
        WHERE amount = :amount AND sim_slot = :simSlot
          AND ABS(timestamp - :aroundTimestamp) <= :withinMs
          AND is_internal_transfer = 1 AND is_deleted = 0
        LIMIT 1
    """)
    suspend fun findAlreadyPairedOnSameSlot(amount: Long, simSlot: Int, aroundTimestamp: Long, withinMs: Long): Transaction?

    // Finds an already-marked internal-transfer counterpart — used when the other leg arrived in a
    // previous session and was marked before this leg existed in the DB.
    @Query("""
        SELECT * FROM transactions
        WHERE amount = :amount
          AND type = :type
          AND sim_slot = :simSlot
          AND ABS(timestamp - :aroundTimestamp) <= :withinMs
          AND is_internal_transfer = 1
          AND is_deleted = 0
        LIMIT 1
    """)
    suspend fun findAlreadyMarkedCounterpart(amount: Long, type: String, simSlot: Int, aroundTimestamp: Long, withinMs: Long): Transaction?

    @Query("""
        SELECT * FROM transactions
        WHERE person_id = :personId AND is_internal_transfer = 1 AND is_deleted = 0
        ORDER BY timestamp DESC
    """)
    fun getInternalTransfersByPerson(personId: Long): Flow<List<Transaction>>

    @Query("""
        SELECT * FROM transactions
        WHERE is_internal_transfer = 1 AND type IN ('SENT', 'RECEIVED') AND is_deleted = 0
    """)
    suspend fun getInternalTransfersNotYetTyped(): List<Transaction>

    @Query("""
        SELECT * FROM transactions
        WHERE type IN ('SENT', 'RECEIVED', 'MERCHANT_PAYMENT')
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
          AND type IN ('RECEIVED', 'LOAN_RECEIVED', 'SAVINGS_WITHDRAWAL')
          AND is_internal_transfer = 0
          AND is_deleted = 0
    """)
    suspend fun sumInForMonth(monthKey: String): Long?

    @Query("""
        SELECT SUM(amount) FROM transactions
        WHERE month_key = :monthKey
          AND type IN ('SENT','MERCHANT_PAYMENT','AIRTIME','DATA_BUNDLE','VOICE_BUNDLE','COMBO_BUNDLE','WITHDRAWAL','LOAN_REPAYMENT','FEE','SAVINGS_DEPOSIT')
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
          AND type IN ('SENT','MERCHANT_PAYMENT','AIRTIME','DATA_BUNDLE','VOICE_BUNDLE','COMBO_BUNDLE','WITHDRAWAL')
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

    @Query("UPDATE transactions SET person_id = :meId WHERE type = 'WITHDRAWAL' AND person_id IS NULL AND is_deleted = 0")
    suspend fun linkWithdrawalsToSelf(meId: Long)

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

    @Query("SELECT COUNT(*) FROM transactions WHERE is_deleted = 0")
    suspend fun countAll(): Int

    // --- Bundle amount patching ---

    @Query("""
        SELECT * FROM transactions
        WHERE sim_slot = :simSlot AND balance IS NOT NULL AND balance > 0
          AND timestamp < :timestamp AND is_deleted = 0
        ORDER BY timestamp DESC LIMIT 1
    """)
    suspend fun getLatestTxnWithBalanceBefore(timestamp: Long, simSlot: Int): Transaction?

    @Query("""
        SELECT * FROM transactions
        WHERE sim_slot = :simSlot AND balance IS NOT NULL AND balance > 0
          AND timestamp > :timestamp AND is_deleted = 0
        ORDER BY timestamp ASC LIMIT 1
    """)
    suspend fun getEarliestTxnWithBalanceAfter(timestamp: Long, simSlot: Int): Transaction?

    @Query("""
        SELECT COUNT(*) FROM transactions
        WHERE sim_slot = :simSlot
          AND type IN ('DATA_BUNDLE', 'VOICE_BUNDLE', 'COMBO_BUNDLE')
          AND amount = 0
          AND timestamp > :afterTimestamp AND timestamp < :beforeTimestamp
          AND is_deleted = 0
    """)
    suspend fun countZeroBundlesInWindow(simSlot: Int, afterTimestamp: Long, beforeTimestamp: Long): Int

    @Query("""
        SELECT * FROM transactions
        WHERE sim_slot = :simSlot
          AND type IN ('DATA_BUNDLE', 'VOICE_BUNDLE', 'COMBO_BUNDLE')
          AND amount = 0
          AND timestamp > :afterTimestamp AND timestamp < :beforeTimestamp
          AND is_deleted = 0
        ORDER BY timestamp ASC
    """)
    suspend fun getZeroBundlesInWindow(simSlot: Int, afterTimestamp: Long, beforeTimestamp: Long): List<Transaction>

    @Query("""
        SELECT * FROM transactions
        WHERE type IN ('DATA_BUNDLE', 'VOICE_BUNDLE', 'COMBO_BUNDLE') AND amount = 0 AND is_deleted = 0
        ORDER BY timestamp ASC
    """)
    suspend fun getZeroAmountBundles(): List<Transaction>

    // Net balance drop caused by non-bundle transactions between two anchor timestamps.
    // OUT types add to the drop; IN types reduce it. Subtract from the raw anchor-to-anchor
    // drop to isolate the portion attributable to bundles only.
    @Query("""
        SELECT
            SUM(CASE WHEN type IN ('RECEIVED','LOAN_RECEIVED','SAVINGS_WITHDRAWAL')
                     THEN -amount
                     ELSE amount + COALESCE(fee_and_tax, 0) END)
        FROM transactions
        WHERE sim_slot = :simSlot
          AND timestamp > :afterTimestamp AND timestamp < :beforeTimestamp
          AND type NOT IN ('DATA_BUNDLE','VOICE_BUNDLE','COMBO_BUNDLE')
          AND is_deleted = 0
    """)
    suspend fun getNonBundleNetDropInWindow(simSlot: Int, afterTimestamp: Long, beforeTimestamp: Long): Long?

    @Query("""
        SELECT * FROM transactions
        WHERE type IN ('DATA_BUNDLE', 'VOICE_BUNDLE', 'COMBO_BUNDLE')
          AND amount > 0 AND (amount < 100 OR amount > 150000)
          AND is_deleted = 0
        ORDER BY timestamp ASC
    """)
    suspend fun getBundlesWithImplausibleAmount(): List<Transaction>

    @Query("UPDATE transactions SET amount = :amount WHERE id = :id")
    suspend fun patchAmount(id: Long, amount: Long)

    @Query("""
        SELECT amount, fee_and_tax, sim_slot, timestamp FROM transactions
        WHERE month_key = :monthKey AND type = 'WITHDRAWAL'
          AND is_internal_transfer = 0 AND is_deleted = 0
        ORDER BY timestamp DESC
    """)
    suspend fun withdrawalsForMonth(monthKey: String): List<WithdrawalRow>

    @Query("""
        SELECT type, SUM(amount) AS total
        FROM transactions
        WHERE month_key = :monthKey
          AND type IN ('MERCHANT_PAYMENT','SENT','WITHDRAWAL','AIRTIME','DATA_BUNDLE','VOICE_BUNDLE','COMBO_BUNDLE')
          AND is_internal_transfer = 0 AND is_deleted = 0
        GROUP BY type
    """)
    suspend fun spendingByTypeForMonth(monthKey: String): List<TypeTotal>

    @Query("""
        SELECT SUM(amount) FROM transactions
        WHERE month_key = :monthKey AND type = 'COMBO_BUNDLE'
          AND is_internal_transfer = 0 AND is_deleted = 0
    """)
    suspend fun sumComboBundlesForMonth(monthKey: String): Long?

    @Query("""
        SELECT t.person_id, p.name as person_name, SUM(t.amount) as total
        FROM transactions t
        JOIN people p ON t.person_id = p.id
        WHERE t.month_key = :monthKey
          AND t.type = 'RECEIVED'
          AND t.person_id IS NOT NULL
          AND t.is_internal_transfer = 0
          AND t.is_deleted = 0
        GROUP BY t.person_id
        ORDER BY total DESC
        LIMIT :limit
    """)
    suspend fun topReceiversForMonth(monthKey: String, limit: Int = 5): List<PersonReceiveTotal>

    @Query("""
        SELECT balance FROM transactions
        WHERE sim_slot = :simSlot AND balance IS NOT NULL AND is_deleted = 0
        ORDER BY timestamp DESC LIMIT 1
    """)
    fun getLatestBalanceForSlot(simSlot: Int): Flow<Long?>

    @Query("""
        SELECT balance FROM transactions
        WHERE month_key = :monthKey AND sim_slot = :simSlot AND balance IS NOT NULL AND is_deleted = 0
        ORDER BY timestamp DESC LIMIT 1
    """)
    suspend fun getLastBalanceForMonthAndSlot(monthKey: String, simSlot: Int): Long?

    @Query("""
        SELECT savings_balance FROM transactions
        WHERE savings_balance IS NOT NULL AND is_deleted = 0
        ORDER BY timestamp DESC LIMIT 1
    """)
    fun getLatestSavingsBalance(): Flow<Long?>

    @Query("""
        SELECT savings_balance FROM transactions
        WHERE month_key = :monthKey AND savings_balance IS NOT NULL AND is_deleted = 0
        ORDER BY timestamp DESC LIMIT 1
    """)
    suspend fun getLastSavingsBalanceForMonth(monthKey: String): Long?

    @Query("""
        SELECT t.*, m.display_name as merchant_display_name, m.category as merchant_category, p.name as person_name
        FROM transactions t
        LEFT JOIN merchants m ON t.merchant_id = m.id
        LEFT JOIN people p ON t.person_id = p.id
        WHERE t.type IN (:types)
          AND t.is_internal_transfer = 0
          AND t.is_deleted = 0
        ORDER BY t.timestamp DESC
    """)
    fun getByTypesPaged(types: List<String>): PagingSource<Int, TransactionWithName>

    // --- People you sent money to this month ---

    @Query("""
        SELECT t.person_id, p.name as person_name, SUM(t.amount) as total
        FROM transactions t JOIN people p ON t.person_id = p.id
        WHERE t.month_key = :monthKey AND t.type = 'SENT'
          AND t.person_id IS NOT NULL AND t.is_internal_transfer = 0 AND t.is_deleted = 0
        GROUP BY t.person_id ORDER BY total DESC LIMIT :limit
    """)
    suspend fun topPeopleSentForMonth(monthKey: String, limit: Int = 10): List<PersonReceiveTotal>

    // --- Merchants/businesses that deposited to your account this month ---

    @Query("""
        SELECT t.merchant_id, m.display_name, SUM(t.amount) as total
        FROM transactions t JOIN merchants m ON t.merchant_id = m.id
        WHERE t.month_key = :monthKey
          AND t.type IN ('RECEIVED', 'LOAN_RECEIVED')
          AND t.merchant_id IS NOT NULL AND t.is_internal_transfer = 0 AND t.is_deleted = 0
        GROUP BY t.merchant_id ORDER BY total DESC LIMIT :limit
    """)
    suspend fun topMerchantsReceivedForMonth(monthKey: String, limit: Int = 5): List<MerchantTotalNamed>

    // --- Bundle transactions for month ---

    @Query("""
        SELECT * FROM transactions
        WHERE month_key = :monthKey
          AND type IN ('DATA_BUNDLE', 'VOICE_BUNDLE', 'COMBO_BUNDLE', 'AIRTIME')
          AND is_internal_transfer = 0 AND is_deleted = 0
        ORDER BY timestamp DESC
    """)
    suspend fun bundleTransactionsForMonth(monthKey: String): List<Transaction>

    // --- Spending by merchant category for month ---

    @Query("""
        SELECT COALESCE(UPPER(c.name), COALESCE(m.category, 'OTHER')) AS category,
               SUM(t.amount) AS total
        FROM transactions t
        LEFT JOIN merchants m ON t.merchant_id = m.id
        LEFT JOIN transaction_categories tc ON tc.transaction_id = t.id
        LEFT JOIN categories c ON c.id = tc.category_id
        WHERE t.month_key = :monthKey
          AND t.type IN ('MERCHANT_PAYMENT','SENT','WITHDRAWAL','AIRTIME','DATA_BUNDLE','VOICE_BUNDLE','COMBO_BUNDLE')
          AND t.is_internal_transfer = 0 AND t.is_deleted = 0
        GROUP BY COALESCE(UPPER(c.name), COALESCE(m.category, 'OTHER'))
        ORDER BY total DESC
    """)
    suspend fun spendingByCategoryForMonth(monthKey: String): List<CategoryTotal>

    // --- All-time aggregates ---

    @Query("""
        SELECT SUM(amount) FROM transactions
        WHERE type IN ('RECEIVED','LOAN_RECEIVED','SAVINGS_WITHDRAWAL')
          AND is_internal_transfer = 0 AND is_deleted = 0
    """)
    suspend fun sumInAllTime(): Long?

    @Query("""
        SELECT SUM(amount) FROM transactions
        WHERE type IN ('SENT','MERCHANT_PAYMENT','AIRTIME','DATA_BUNDLE','VOICE_BUNDLE','COMBO_BUNDLE','WITHDRAWAL','LOAN_REPAYMENT','FEE','SAVINGS_DEPOSIT')
          AND is_internal_transfer = 0 AND is_deleted = 0
    """)
    suspend fun sumOutAllTime(): Long?

    @Query("""
        SELECT t.merchant_id, m.display_name, SUM(t.amount) AS total
        FROM transactions t JOIN merchants m ON t.merchant_id = m.id
        WHERE t.type IN ('SENT','MERCHANT_PAYMENT','AIRTIME','DATA_BUNDLE','VOICE_BUNDLE','COMBO_BUNDLE','WITHDRAWAL')
          AND t.is_internal_transfer = 0 AND t.is_deleted = 0
        GROUP BY t.merchant_id ORDER BY total DESC LIMIT :limit
    """)
    suspend fun topMerchantsAllTimeNamed(limit: Int = 5): List<MerchantTotalNamed>

    @Query("""
        SELECT t.person_id, p.name AS person_name, SUM(t.amount) AS total
        FROM transactions t JOIN people p ON t.person_id = p.id
        WHERE t.type = 'RECEIVED' AND t.person_id IS NOT NULL
          AND t.is_internal_transfer = 0 AND t.is_deleted = 0
        GROUP BY t.person_id ORDER BY total DESC LIMIT :limit
    """)
    suspend fun topPeopleAllTime(limit: Int = 5): List<PersonReceiveTotal>

    @Query("""
        SELECT month_key,
          SUM(CASE WHEN type IN ('RECEIVED','LOAN_RECEIVED','SAVINGS_WITHDRAWAL') AND is_internal_transfer = 0 THEN amount ELSE 0 END) AS total_in,
          SUM(CASE WHEN type IN ('SENT','MERCHANT_PAYMENT','AIRTIME','DATA_BUNDLE','VOICE_BUNDLE','COMBO_BUNDLE','WITHDRAWAL','LOAN_REPAYMENT','FEE','SAVINGS_DEPOSIT') AND is_internal_transfer = 0 THEN amount ELSE 0 END) AS total_out
        FROM transactions WHERE is_deleted = 0
        GROUP BY month_key ORDER BY month_key DESC
    """)
    suspend fun monthSummaries(): List<MonthSummaryRow>

    // --- Consistency checker ---

    @Query("""
        SELECT id, sim_slot, timestamp, amount, type, fee_and_tax, balance
        FROM transactions
        WHERE balance IS NOT NULL AND is_deleted = 0
        ORDER BY sim_slot ASC, timestamp ASC
    """)
    fun getBalanceCheckRows(): Flow<List<BalanceCheckRow>>

    // --- MoKash savings / Wewole loan merge ---
    // MoKash sends 2–3 SMS per savings operation (savings-side, MoMo-side, CBA merchant).
    // Wewole sends 2 SMS per loan (disbursement + terms/confirmation), up to 30 minutes apart.
    // 30-minute window covers both cases.

    @Query("""
        SELECT * FROM transactions
        WHERE amount = :amount AND type = :type AND sim_slot = :simSlot
          AND ABS(timestamp - :ts) <= 1800000
          AND is_deleted = 0
        LIMIT 1
    """)
    suspend fun findSavingsCounterpart(amount: Long, type: String, simSlot: Int, ts: Long): Transaction?

    @Query("UPDATE transactions SET balance = :balance WHERE id = :id AND balance IS NULL")
    suspend fun patchBalanceIfNull(id: Long, balance: Long)

    @Query("UPDATE transactions SET savings_balance = :savingsBalance WHERE id = :id AND savings_balance IS NULL")
    suspend fun patchSavingsBalanceIfNull(id: Long, savingsBalance: Long)

    @Query("UPDATE transactions SET fee_and_tax = :feeAndTax WHERE id = :id AND fee_and_tax IS NULL")
    suspend fun patchFeeAndTaxIfNull(id: Long, feeAndTax: Long)

    // --- Dedup ---

    @Query("SELECT * FROM transactions WHERE raw_body = :rawBody AND is_deleted = 0 LIMIT 1")
    suspend fun findByRawBody(rawBody: String): Transaction?

    @Query("SELECT * FROM transactions WHERE raw_body LIKE :pattern AND is_deleted = 0 LIMIT 1")
    suspend fun findByRawBodyLike(pattern: String): Transaction?

    @Query("SELECT * FROM transactions WHERE raw_body IS NOT NULL AND is_deleted = 0")
    suspend fun getAllWithRawBody(): List<Transaction>

    // Card load pair dedup: AirtelWeb "card loaded" + AirtelMoney "PAID to AM Global Pay"
    // represent the same event. 2-hour window covers delivery delays between the two SMS.
    @Query("""
        SELECT * FROM transactions
        WHERE type = 'MERCHANT_PAYMENT' AND amount = :amount AND sim_slot = :simSlot
          AND ABS(timestamp - :ts) <= 7200000
          AND is_deleted = 0
        LIMIT 1
    """)
    suspend fun findCardLoadCounterpart(amount: Long, simSlot: Int, ts: Long): Transaction?

    @Query("SELECT * FROM transactions WHERE type = 'LOAN_RECEIVED' AND is_deleted = 0")
    suspend fun getAllLoanReceived(): List<Transaction>

    @Query("""
        SELECT type, SUM(amount) AS total
        FROM transactions
        WHERE month_key = :monthKey
          AND type IN ('RECEIVED', 'LOAN_RECEIVED')
          AND is_deleted = 0
        GROUP BY type
    """)
    suspend fun incomeByTypeForMonth(monthKey: String): List<TypeTotal>

    @Query("""
        SELECT COUNT(DISTINCT strftime('%d', datetime(timestamp / 1000, 'unixepoch', 'localtime')))
        FROM transactions
        WHERE month_key = :monthKey
          AND type NOT IN ('RECEIVED', 'LOAN_RECEIVED')
          AND is_internal_transfer = 0
          AND is_deleted = 0
    """)
    suspend fun activeDaysForMonth(monthKey: String): Int

    @Query("""
        SELECT * FROM transactions
        WHERE month_key = :monthKey
          AND type NOT IN ('RECEIVED', 'LOAN_RECEIVED')
          AND is_internal_transfer = 0
          AND is_deleted = 0
        ORDER BY amount DESC
        LIMIT 1
    """)
    suspend fun biggestOutgoingForMonth(monthKey: String): Transaction?

    @Query("""
        SELECT * FROM transactions
        WHERE month_key = :monthKey
          AND type IN ('RECEIVED', 'LOAN_RECEIVED')
          AND is_deleted = 0
        ORDER BY amount DESC
        LIMIT 1
    """)
    suspend fun biggestIncomingForMonth(monthKey: String): Transaction?

    @RawQuery(observedEntities = [Transaction::class, Merchant::class])
    fun getFilteredPaged(query: SupportSQLiteQuery): PagingSource<Int, TransactionWithName>
}
