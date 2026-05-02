package com.sentecheck.v2.data.repository

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.telephony.SubscriptionManager
import android.util.Log
import com.sentecheck.v2.BuildConfig
import com.sentecheck.v2.data.db.AppDatabase
import com.sentecheck.v2.data.db.entity.Merchant
import com.sentecheck.v2.data.db.entity.Transaction
import com.sentecheck.v2.data.parser.ParsedTransaction
import com.sentecheck.v2.data.parser.SmsParser
import com.sentecheck.v2.data.parser.TransactionType
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId

private const val TAG = "SmsRepository"

data class RawSms(
    val id: String,
    val address: String,
    val body: String,
    val date: Long,
    val subscriptionId: Int
)

data class BackfillProgress(
    val found: Int,
    val inserted: Int
)

class SmsRepository(
    private val context: Context,
    private val database: AppDatabase,
    private val deviceId: String
) {

    private val EAT = ZoneId.of("Africa/Kampala")
    private val transactionDao = database.transactionDao()
    private val merchantDao    = database.merchantDao()

    // -----------------------------------------------------------------------
    // Backfill — import historical SMS in batch
    // -----------------------------------------------------------------------

    fun runBackfill(limit: Int): Flow<BackfillProgress> = channelFlow {
        val smsList = querySmsInbox(since = 0L, limit = limit)
        if (smsList == null) {
            // null = SecurityException: permission revoked — signal with found = -1
            send(BackfillProgress(found = -1, inserted = 0))
            return@channelFlow
        }

        val momoSms = smsList.filter { isMoMoSms(it.body) }
        send(BackfillProgress(found = momoSms.size, inserted = 0))
        if (momoSms.isEmpty()) return@channelFlow

        val simSlotCache = mutableMapOf<Int, Int>()
        val parsed = momoSms.map { sms ->
            val slot = simSlotCache.getOrPut(sms.subscriptionId) {
                resolveSimSlot(sms.subscriptionId)
            }
            sms to SmsParser.parse(sms.body, simSlot = slot, timestamp = sms.date)
        }

        var inserted = 0
        // One transaction per chunk: process death mid-backfill commits completed chunks
        parsed.chunked(100).forEach { chunk ->
            database.withTransaction {
                chunk.forEach { (sms, parsedTxn) ->
                    if (insertIfNew(sms, parsedTxn)) inserted++
                }
            }
            send(BackfillProgress(found = momoSms.size, inserted = inserted))
        }

        if (BuildConfig.DEBUG) Log.d(TAG, "Backfill complete: $inserted/${momoSms.size} inserted")
    }.flowOn(Dispatchers.IO)

    // -----------------------------------------------------------------------
    // Incremental sync — called on every app open
    // -----------------------------------------------------------------------

    suspend fun syncSince(since: Long): Int = withContext(Dispatchers.IO) {
        val smsList = querySmsInbox(since = since) ?: return@withContext 0
        val momoSms = smsList.filter { isMoMoSms(it.body) }
        var inserted = 0
        val simSlotCache = mutableMapOf<Int, Int>()

        database.withTransaction {
            momoSms.forEach { sms ->
                val slot = simSlotCache.getOrPut(sms.subscriptionId) {
                    resolveSimSlot(sms.subscriptionId)
                }
                val parsed = SmsParser.parse(sms.body, simSlot = slot, timestamp = sms.date)
                if (insertIfNew(sms, parsed)) inserted++
            }
        }
        inserted
    }

    // -----------------------------------------------------------------------
    // Single SMS insert (used by BroadcastReceiver)
    // -----------------------------------------------------------------------

    suspend fun insertSingle(sms: RawSms): ParsedTransaction? = withContext(Dispatchers.IO) {
        val slot = resolveSimSlot(sms.subscriptionId)
        val parsed = SmsParser.parse(sms.body, simSlot = slot, timestamp = sms.date)
        if (insertIfNew(sms, parsed)) parsed else null
    }

    // -----------------------------------------------------------------------
    // Internal: insert only if not already present
    // -----------------------------------------------------------------------

    private suspend fun insertIfNew(sms: RawSms, parsed: ParsedTransaction): Boolean {
        // Skip non-MoMo unknowns that have 0 amount
        if (parsed.type == TransactionType.UNKNOWN && parsed.amount == 0L) return false

        // Primary dedup: sms_id
        if (transactionDao.getBySmsId(sms.id) != null) return false

        // Secondary dedup: content_hash (multi-part SMS protection)
        val hash = contentHash(parsed)
        if (transactionDao.findByContentHash(hash, parsed.timestamp) != null) return false

        val merchantId = parsed.merchantRaw?.takeIf { it.isNotBlank() }
            ?.let { getOrCreateMerchant(it) }
        val entity = parsed.toEntity(
            smsId      = sms.id,
            contentHash = hash,
            deviceId   = deviceId,
            merchantId = merchantId
        )
        val rowId = transactionDao.insert(entity)
        return rowId != -1L
    }

    // -----------------------------------------------------------------------
    // Internal transfer detection — run after backfill
    // -----------------------------------------------------------------------

    suspend fun detectInternalTransfers() = withContext(Dispatchers.IO) {
        val window = 5 * 60 * 1000L
        val unmatched = transactionDao.getUnflaggedTransactions()

        unmatched.forEach { txn ->
            val counterpartType = when (txn.type) {
                "SENT" -> "RECEIVED"
                "RECEIVED" -> "SENT"
                else -> return@forEach
            }
            val otherSlot = if (txn.simSlot == 0) 1 else 0
            val counterpart = transactionDao.findCounterpart(
                amount = txn.amount,
                type = counterpartType,
                simSlot = otherSlot,
                aroundTimestamp = txn.timestamp,
                withinMs = window
            )
            if (counterpart != null) {
                transactionDao.markBothAsInternalTransfer(txn.id, counterpart.id)
            }
        }
    }

    // -----------------------------------------------------------------------
    // Re-parse stale transactions after parser upgrade
    // -----------------------------------------------------------------------

    suspend fun reParseStaleTransactions() = withContext(Dispatchers.IO) {
        val stale = transactionDao.getByParserVersion(SmsParser.VERSION)
        stale.forEach { txn ->
            if (txn.rawBody == null) return@forEach
            try {
                val reparsed = SmsParser.parse(txn.rawBody, simSlot = txn.simSlot, timestamp = txn.timestamp)
                transactionDao.update(
                    txn.copy(
                        type = reparsed.type.name,
                        amount = reparsed.amount,
                        parserVersion = SmsParser.VERSION
                    )
                )
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.e(TAG, "Re-parse failed for txn ${txn.id}", e)
            }
        }
    }

    // -----------------------------------------------------------------------
    // Debug: log and re-parse stored UNKNOWN transactions
    // -----------------------------------------------------------------------

    suspend fun reParseUnknowns() = withContext(Dispatchers.IO) {
        val unknowns = transactionDao.getUnknownTransactions()
        if (BuildConfig.DEBUG) Log.d(TAG, "reParseUnknowns: ${unknowns.size} stored unknowns")
        unknowns.forEach { txn ->
            val body = txn.rawBody ?: run {
                if (BuildConfig.DEBUG) Log.w(TAG, "UNKNOWN id=${txn.id} has no rawBody")
                return@forEach
            }
            if (BuildConfig.DEBUG) Log.w(TAG, "UNKNOWN id=${txn.id} SIM${txn.simSlot}:\n$body")
            val reparsed = SmsParser.parse(body, simSlot = txn.simSlot, timestamp = txn.timestamp)
            if (reparsed.type != TransactionType.UNKNOWN) {
                if (BuildConfig.DEBUG) Log.d(TAG, "  → re-parsed as ${reparsed.type}")
                val merchantId = reparsed.merchantRaw?.takeIf { it.isNotBlank() }
                    ?.let { getOrCreateMerchant(it) }
                transactionDao.update(
                    txn.copy(
                        type          = reparsed.type.name,
                        amount        = reparsed.amount,
                        merchantId    = merchantId,
                        parserVersion = SmsParser.VERSION
                    )
                )
            }
        }
    }

    // -----------------------------------------------------------------------
    // ContentResolver query
    // -----------------------------------------------------------------------

    private fun querySmsInbox(since: Long, limit: Int = Int.MAX_VALUE): List<RawSms>? {
        val projection = arrayOf("_id", "address", "body", "date", "sub_id")
        val selection = if (since > 0) "date > ? AND body LIKE '%UGX%'" else "body LIKE '%UGX%'"
        val selectionArgs = if (since > 0) arrayOf(since.toString()) else null
        val sortOrder = if (limit < Int.MAX_VALUE) "date DESC LIMIT $limit" else "date DESC"

        return try {
            context.contentResolver.query(
                Uri.parse("content://sms/inbox"),
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow("_id")
                val addrIdx = cursor.getColumnIndexOrThrow("address")
                val bodyIdx = cursor.getColumnIndexOrThrow("body")
                val dateIdx = cursor.getColumnIndexOrThrow("date")
                val subIdx = cursor.getColumnIndex("sub_id")
                buildList {
                    while (cursor.moveToNext()) {
                        add(
                            RawSms(
                                id = cursor.getString(idIdx),
                                address = cursor.getString(addrIdx) ?: "",
                                body = cursor.getString(bodyIdx) ?: "",
                                date = cursor.getLong(dateIdx),
                                subscriptionId = if (subIdx >= 0) cursor.getInt(subIdx) else -1
                            )
                        )
                    }
                }
            } ?: emptyList()
        } catch (e: SecurityException) {
            if (BuildConfig.DEBUG) Log.e(TAG, "SMS permission denied", e)
            null  // distinct from empty: caller must handle as permission revoked
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "ContentResolver query failed", e)
            emptyList()
        }
    }

    private fun isMoMoSms(body: String): Boolean =
        body.contains("UGX", ignoreCase = true) ||
        body.contains("MoMo", ignoreCase = true) ||
        body.contains("Mobile Money", ignoreCase = true)

    private fun resolveSimSlot(subscriptionId: Int): Int {
        if (subscriptionId < 0) return 0
        return try {
            val slot = SubscriptionManager.getSlotIndex(subscriptionId)
            if (slot == SubscriptionManager.INVALID_SIM_SLOT_INDEX) 0 else slot
        } catch (_: Exception) {
            0
        }
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private suspend fun getOrCreateMerchant(rawSender: String): Long? {
        merchantDao.findByRawSender(rawSender)?.let { return it.id }
        val newMerchant = Merchant(
            rawSender   = rawSender,
            displayName = rawSender,
            category    = "OTHER",
            confirmed   = false
        )
        val id = merchantDao.insert(newMerchant)
        return if (id != -1L) id else null
    }

    private fun contentHash(parsed: ParsedTransaction): String {
        val minuteTs = (parsed.timestamp / 60_000L) * 60_000L
        val input = "${parsed.amount}|${parsed.type.name}|$minuteTs|${parsed.merchantRaw ?: ""}"
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun computeMonthKey(epochMs: Long): String {
        val local = Instant.ofEpochMilli(epochMs).atZone(EAT)
        return "${local.year}-${local.monthValue.toString().padStart(2, '0')}"
    }

    private fun ParsedTransaction.toEntity(
        smsId: String,
        contentHash: String,
        deviceId: String,
        merchantId: Long? = null
    ) = Transaction(
        smsId = smsId,
        simSlot = simSlot,
        rawBody = rawBody,
        amount = amount,
        type = type.name,
        merchantId = merchantId,
        personId = null,
        timestamp = timestamp,
        monthKey = computeMonthKey(timestamp),
        isInternalTransfer = false,
        note = null,
        feeAndTax = feeAndTax,
        contentHash = contentHash,
        parserVersion = SmsParser.VERSION,
        syncedAt = null,
        deviceId = deviceId,
        serverId = null,
        isDeleted = false,
        createdAt = System.currentTimeMillis()
    )
}
