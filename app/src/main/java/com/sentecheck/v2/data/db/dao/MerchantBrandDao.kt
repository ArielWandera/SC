package com.sentecheck.v2.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sentecheck.v2.data.db.entity.MerchantBrand
import kotlinx.coroutines.flow.Flow

@Dao
interface MerchantBrandDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(brand: MerchantBrand): Long

    @Update
    suspend fun update(brand: MerchantBrand)

    @Query("SELECT * FROM merchant_brands WHERE id = :id")
    suspend fun getById(id: Long): MerchantBrand?

    @Query("SELECT * FROM merchant_brands ORDER BY name ASC")
    fun getAll(): Flow<List<MerchantBrand>>

    @Query("SELECT * FROM merchant_brands ORDER BY name ASC")
    suspend fun getAllList(): List<MerchantBrand>

    @Query("DELETE FROM merchant_brands WHERE id = :id AND NOT EXISTS (SELECT 1 FROM merchants WHERE brand_id = :id)")
    suspend fun deleteIfEmpty(id: Long)

    @Query("DELETE FROM merchant_brands")
    suspend fun deleteAll()
}
