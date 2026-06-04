package com.sentecheck.v2.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sentecheck.v2.data.db.entity.UserBundle
import kotlinx.coroutines.flow.Flow

@Dao
interface UserBundleDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bundle: UserBundle): Long

    @Query("SELECT * FROM user_bundles ORDER BY created_at DESC")
    fun getAll(): Flow<List<UserBundle>>

    @Query("SELECT * FROM user_bundles WHERE network = :network ORDER BY created_at DESC")
    fun getByNetwork(network: String): Flow<List<UserBundle>>

    @Query("DELETE FROM user_bundles WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM user_bundles ORDER BY price ASC")
    suspend fun getAllList(): List<UserBundle>

    @Query("DELETE FROM user_bundles")
    suspend fun deleteAll()
}
