package com.sentecheck.v2.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.sqlite.db.SimpleSQLiteQuery
import com.sentecheck.v2.data.db.TransactionTypes
import com.sentecheck.v2.data.db.dao.BalanceCheckRow
import com.sentecheck.v2.data.db.dao.CategoryTotal
import com.sentecheck.v2.data.db.dao.MerchantTotal
import com.sentecheck.v2.data.db.dao.MerchantTotalNamed
import com.sentecheck.v2.data.db.dao.MonthlyMerchantTotal
import com.sentecheck.v2.data.db.dao.MonthSummaryRow
import com.sentecheck.v2.data.db.dao.PersonReceiveTotal
import com.sentecheck.v2.data.db.dao.TransactionDao
import com.sentecheck.v2.data.db.dao.TransactionWithName
import com.sentecheck.v2.data.db.dao.TypeTotal
import com.sentecheck.v2.data.db.dao.WithdrawalRow
import com.sentecheck.v2.data.db.dao.MerchantDao
import com.sentecheck.v2.data.db.entity.Merchant
import com.sentecheck.v2.data.db.entity.Transaction
import com.sentecheck.v2.domain.remote.NoOpTransactionRemoteDataSource
import com.sentecheck.v2.domain.remote.TransactionRemoteDataSource
import kotlinx.coroutines.flow.Flow

private val PAGE_CONFIG = PagingConfig(pageSize = 30, prefetchDistance = 10)

class TransactionRepository(
    private val transactionDao: TransactionDao,
    private val merchantDao: MerchantDao,
    private val remote: TransactionRemoteDataSource = NoOpTransactionRemoteDataSource()
) {

    // --- Paged lists ---

    fun getTransactionsPaged(): Flow<PagingData<TransactionWithName>> =
        Pager(PAGE_CONFIG) { transactionDao.getTransactionsPaged() }.flow

    fun getByMonthPaged(monthKey: String): Flow<PagingData<TransactionWithName>> =
        Pager(PAGE_CONFIG) { transactionDao.getByMonthPaged(monthKey) }.flow

    fun getByMerchantPaged(merchantId: Long): Flow<PagingData<TransactionWithName>> =
        Pager(PAGE_CONFIG) { transactionDao.getByMerchantPaged(merchantId) }.flow

    fun getByPersonPaged(personId: Long): Flow<PagingData<TransactionWithName>> =
        Pager(PAGE_CONFIG) { transactionDao.getByPersonPaged(personId) }.flow

    fun search(query: String): Flow<PagingData<TransactionWithName>> =
        Pager(PAGE_CONFIG) { transactionDao.search(query) }.flow

    // --- Aggregates ---

    suspend fun sumInForMonth(monthKey: String): Long =
        transactionDao.sumInForMonth(monthKey) ?: 0L

    suspend fun sumOutForMonth(monthKey: String): Long =
        transactionDao.sumOutForMonth(monthKey) ?: 0L

    suspend fun topMerchantsForMonth(monthKey: String, limit: Int = 10): List<MerchantTotal> =
        transactionDao.topMerchantsForMonth(monthKey, limit)

    suspend fun sumOutForMerchant(merchantId: Long): Long =
        transactionDao.sumOutForMerchant(merchantId) ?: 0L

    suspend fun monthlyTotalsForMerchant(merchantId: Long): List<MonthlyMerchantTotal> =
        transactionDao.monthlyTotalsForMerchant(merchantId)

    suspend fun sumSentToPerson(personId: Long): Long =
        transactionDao.sumSentToPerson(personId) ?: 0L

    suspend fun sumReceivedFromPerson(personId: Long): Long =
        transactionDao.sumReceivedFromPerson(personId) ?: 0L

    suspend fun getLastBalanceForMonthAndSlot(monthKey: String, simSlot: Int): Long? =
        transactionDao.getLastBalanceForMonthAndSlot(monthKey, simSlot)

    // --- Month navigation ---

    suspend fun getAllMonthKeys(): List<String> = transactionDao.getAllMonthKeys()

    // --- Merchant lookup ---

    suspend fun getMerchantById(id: Long): Merchant? = merchantDao.getById(id)

    fun getAllMerchants(): Flow<List<Merchant>> = merchantDao.getAll()

    suspend fun updateMerchant(merchant: Merchant) = merchantDao.update(merchant)

    // --- Unknown count badge ---

    fun getUnknownCount(): Flow<Int> = transactionDao.getUnknownCount()

    // --- Person linking ---

    suspend fun retroLinkTransactions(personId: Long, phone: String) =
        transactionDao.linkPersonByPhone(personId, phone)

    fun getInternalTransfersByPerson(personId: Long): Flow<List<Transaction>> =
        transactionDao.getInternalTransfersByPerson(personId)

    // --- Insights ---

    suspend fun withdrawalsForMonth(monthKey: String): List<WithdrawalRow> =
        transactionDao.withdrawalsForMonth(monthKey)

    suspend fun spendingByTypeForMonth(monthKey: String): List<TypeTotal> =
        transactionDao.spendingByTypeForMonth(monthKey)

    suspend fun sumByTypeForMonth(monthKey: String, type: String): Long =
        transactionDao.sumByTypeForMonth(monthKey, type) ?: 0L

    suspend fun sumWithdrawalsForMonth(monthKey: String): Long =
        transactionDao.sumWithdrawalsForMonth(monthKey) ?: 0L

    suspend fun sumAirtimeForMonth(monthKey: String): Long =
        transactionDao.sumAirtimeForMonth(monthKey) ?: 0L

    suspend fun sumDataBundlesForMonth(monthKey: String): Long =
        transactionDao.sumDataBundlesForMonth(monthKey) ?: 0L

    suspend fun sumVoiceBundlesForMonth(monthKey: String): Long =
        transactionDao.sumVoiceBundlesForMonth(monthKey) ?: 0L

    suspend fun sumComboBundlesForMonth(monthKey: String): Long =
        transactionDao.sumComboBundlesForMonth(monthKey) ?: 0L

    // --- Direction-filtered paged list ---

    fun getByMonthAndDirectionPaged(monthKey: String, direction: String): Flow<PagingData<TransactionWithName>> =
        Pager(PAGE_CONFIG) { transactionDao.getByMonthAndTypesPaged(monthKey, directionTypes(direction)) }.flow

    fun getByDirectionPaged(direction: String): Flow<PagingData<TransactionWithName>> =
        Pager(PAGE_CONFIG) { transactionDao.getByTypesPaged(directionTypes(direction)) }.flow

    fun getByMonthAndTypePaged(monthKey: String, type: String): Flow<PagingData<TransactionWithName>> =
        Pager(PAGE_CONFIG) { transactionDao.getByMonthAndTypesPaged(monthKey, listOf(type)) }.flow

    fun getByTypePaged(type: String): Flow<PagingData<TransactionWithName>> =
        Pager(PAGE_CONFIG) { transactionDao.getByTypesPaged(listOf(type)) }.flow

    suspend fun topReceiversForMonth(monthKey: String, limit: Int = 5): List<PersonReceiveTotal> =
        transactionDao.topReceiversForMonth(monthKey, limit)

    suspend fun topPeopleSentForMonth(monthKey: String, limit: Int = 10): List<PersonReceiveTotal> =
        transactionDao.topPeopleSentForMonth(monthKey, limit)

    suspend fun topMerchantsReceivedForMonth(monthKey: String, limit: Int = 5): List<MerchantTotalNamed> =
        transactionDao.topMerchantsReceivedForMonth(monthKey, limit)

    fun getLatestBalanceForSlot(simSlot: Int): Flow<Long?> =
        transactionDao.getLatestBalanceForSlot(simSlot)

    fun getLatestSavingsBalance(): Flow<Long?> =
        transactionDao.getLatestSavingsBalance()

    suspend fun getLastSavingsBalanceForMonth(monthKey: String): Long? =
        transactionDao.getLastSavingsBalanceForMonth(monthKey)

    // --- Filtered paged list ---

    fun getFilteredPaged(params: FilterParams): Flow<PagingData<TransactionWithName>> {
        val query = buildFilterQuery(params)
        return Pager(PAGE_CONFIG) { transactionDao.getFilteredPaged(query) }.flow
    }

    private fun buildFilterQuery(p: FilterParams): SimpleSQLiteQuery {
        val sb = StringBuilder("""
            SELECT t.*, m.display_name as merchant_display_name, m.category as merchant_category, p.name as person_name
            FROM transactions t
            LEFT JOIN merchants m ON t.merchant_id = m.id
            LEFT JOIN people p ON t.person_id = p.id
            WHERE t.is_deleted = 0
        """.trimIndent())
        if (p.internalTransfersOnly) {
            sb.append(" AND t.is_internal_transfer = 1")
            sb.append(" AND t.type NOT IN ('RECEIVED', 'INTERNAL_TRANSFER')")
        } else {
            sb.append(" AND NOT (t.is_internal_transfer = 1 AND t.type IN ('RECEIVED', 'INTERNAL_TRANSFER'))")
        }
        val args = mutableListOf<Any>()

        if (p.query.isNotBlank()) {
            sb.append(" AND (t.raw_body LIKE ? OR t.note LIKE ? OR m.display_name LIKE ? OR p.name LIKE ?)")
            val q = "%${p.query}%"
            repeat(4) { args.add(q) }
        }
        if (p.monthKey != null) {
            sb.append(" AND t.month_key = ?")
            args.add(p.monthKey)
        }
        if (p.type != null) {
            sb.append(" AND t.type = ?")
            args.add(p.type)
        } else if (p.direction != null) {
            val types = directionTypes(p.direction)
            if (types.isNotEmpty()) {
                sb.append(" AND t.type IN (${types.joinToString(",") { "?" }})")
                args.addAll(types)
            }
        }
        if (p.categories.isNotEmpty()) {
            sb.append(" AND m.category IN (${p.categories.joinToString(",") { "?" }})")
            args.addAll(p.categories)
        }
        if (p.personId != null) {
            sb.append(" AND t.person_id = ?")
            args.add(p.personId)
        }
        if (p.merchantId != null) {
            sb.append(" AND t.merchant_id = ?")
            args.add(p.merchantId)
        }
        if (p.amountExact != null) {
            val lo = (p.amountExact * 0.95).toLong()
            val hi = (p.amountExact * 1.05).toLong()
            sb.append(" AND t.amount BETWEEN ? AND ?")
            args.add(lo); args.add(hi)
        }
        if (p.simSlot != null) {
            sb.append(" AND t.sim_slot = ?")
            args.add(p.simSlot)
        }
        val order = when (p.sortOrder) {
            SortOrder.NEWEST      -> "t.timestamp DESC"
            SortOrder.OLDEST      -> "t.timestamp ASC"
            SortOrder.AMOUNT_ASC  -> "t.amount ASC, t.timestamp DESC"
            SortOrder.AMOUNT_DESC -> "t.amount DESC, t.timestamp DESC"
        }
        sb.append(" ORDER BY $order")
        return SimpleSQLiteQuery(sb.toString(), args.toTypedArray())
    }

    // --- Bundle + category ---

    suspend fun bundleTransactionsForMonth(monthKey: String) =
        transactionDao.bundleTransactionsForMonth(monthKey)

    suspend fun spendingByCategoryForMonth(monthKey: String): List<CategoryTotal> =
        transactionDao.spendingByCategoryForMonth(monthKey)

    suspend fun incomeByTypeForMonth(monthKey: String) =
        transactionDao.incomeByTypeForMonth(monthKey)

    suspend fun activeDaysForMonth(monthKey: String): Int =
        transactionDao.activeDaysForMonth(monthKey)

    suspend fun biggestOutgoingForMonth(monthKey: String): Transaction? =
        transactionDao.biggestOutgoingForMonth(monthKey)

    suspend fun biggestIncomingForMonth(monthKey: String): Transaction? =
        transactionDao.biggestIncomingForMonth(monthKey)

    // --- All-time aggregates ---

    suspend fun sumInAllTime(): Long  = transactionDao.sumInAllTime()  ?: 0L
    suspend fun sumOutAllTime(): Long = transactionDao.sumOutAllTime() ?: 0L

    suspend fun topMerchantsAllTimeNamed(limit: Int = 5): List<MerchantTotalNamed> =
        transactionDao.topMerchantsAllTimeNamed(limit)

    suspend fun topPeopleAllTime(limit: Int = 5): List<PersonReceiveTotal> =
        transactionDao.topPeopleAllTime(limit)

    suspend fun monthSummaries(): List<MonthSummaryRow> = transactionDao.monthSummaries()

    suspend fun countAllTransactions(): Int = transactionDao.countAll()

    fun getBalanceCheckRows(): Flow<List<BalanceCheckRow>> = transactionDao.getBalanceCheckRows()

    // --- Classify / undo ---

    suspend fun classifyTransaction(
        txnId: Long,
        displayName: String,
        category: String,
        newType: String,
        existingMerchantId: Long?
    ): ClassifyResult {
        return if (existingMerchantId != null) {
            val prev = merchantDao.getById(existingMerchantId) ?: return ClassifyResult(null, null)
            merchantDao.update(prev.copy(displayName = displayName, category = category, confirmed = true))
            ClassifyResult(newMerchantId = null, prevMerchantSnapshot = prev)
        } else {
            val newId = merchantDao.insert(
                Merchant(rawSender = displayName, displayName = displayName, category = category, confirmed = true)
            )
            transactionDao.updateTypeAndMerchant(txnId, newType, newId)
            ClassifyResult(newMerchantId = newId, prevMerchantSnapshot = null)
        }
    }

    suspend fun undoClassify(
        txnId: Long,
        prevType: String,
        prevMerchantId: Long?,
        newMerchantId: Long?,
        prevMerchantSnapshot: Merchant?
    ) {
        val txn = transactionDao.getById(txnId) ?: return
        transactionDao.update(txn.copy(type = prevType, merchantId = prevMerchantId))
        if (newMerchantId != null) merchantDao.deleteIfNoTransactions(newMerchantId)
        if (prevMerchantSnapshot != null) merchantDao.update(prevMerchantSnapshot)
    }

    // --- Soft delete ---

    suspend fun softDelete(id: Long) = transactionDao.softDelete(id)
}

data class ClassifyResult(val newMerchantId: Long?, val prevMerchantSnapshot: Merchant?)

enum class SortOrder { NEWEST, OLDEST, AMOUNT_ASC, AMOUNT_DESC }

data class FilterParams(
    val query: String = "",
    val monthKey: String? = null,
    val direction: String? = null,
    val type: String? = null,
    val categories: Set<String> = emptySet(),
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val internalTransfersOnly: Boolean = false,
    val personId: Long? = null,
    val merchantId: Long? = null,
    val amountExact: Long? = null,  // search by exact amount (±5% fuzzy)
    val simSlot: Int? = null        // null = all SIMs
)

private fun directionTypes(direction: String): List<String> = when (direction) {
    "IN"  -> TransactionTypes.IN
    "OUT" -> TransactionTypes.OUT
    else  -> emptyList()
}
