package com.sentecheck.v2.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sentecheck.v2.data.db.entity.Merchant
import kotlinx.coroutines.flow.Flow

@Dao
interface MerchantDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(merchant: Merchant): Long

    @Update
    suspend fun update(merchant: Merchant)

    @Query("SELECT * FROM merchants WHERE id = :id")
    suspend fun getById(id: Long): Merchant?

    @Query("SELECT * FROM merchants WHERE raw_sender = :rawSender LIMIT 1")
    suspend fun findByRawSender(rawSender: String): Merchant?

    @Query("SELECT * FROM merchants ORDER BY display_name ASC")
    fun getAll(): Flow<List<Merchant>>

    @Query("SELECT * FROM merchants ORDER BY display_name ASC")
    suspend fun getAllList(): List<Merchant>

    @Query("""
        DELETE FROM merchants WHERE id = :merchantId
        AND NOT EXISTS (SELECT 1 FROM transactions WHERE merchant_id = :merchantId AND is_deleted = 0)
    """)
    suspend fun deleteIfNoTransactions(merchantId: Long)

    @Query("DELETE FROM merchants")
    suspend fun deleteAll()
}
