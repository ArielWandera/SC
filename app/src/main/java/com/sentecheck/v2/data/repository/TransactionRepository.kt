package com.sentecheck.v2.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.sentecheck.v2.data.db.dao.MerchantTotal
import com.sentecheck.v2.data.db.dao.MonthlyMerchantTotal
import com.sentecheck.v2.data.db.dao.TransactionDao
import com.sentecheck.v2.data.db.dao.TransactionWithName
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

    // --- Insights ---

    suspend fun withdrawalsForMonth(monthKey: String): List<WithdrawalRow> =
        transactionDao.withdrawalsForMonth(monthKey)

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

    // --- Direction-filtered paged list ---

    fun getByMonthAndDirectionPaged(monthKey: String, direction: String): Flow<PagingData<TransactionWithName>> =
        Pager(PAGE_CONFIG) { transactionDao.getByMonthAndTypesPaged(monthKey, directionTypes(direction)) }.flow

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

private fun directionTypes(direction: String): List<String> = when (direction) {
    "IN"  -> listOf("RECEIVED", "LOAN_RECEIVED")
    "OUT" -> listOf("SENT", "MERCHANT_PAYMENT", "AIRTIME", "DATA_BUNDLE", "VOICE_BUNDLE", "WITHDRAWAL", "LOAN_REPAYMENT", "FEE")
    else  -> emptyList()
}
