package com.sentecheck.v2.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sentecheck.v2.data.db.entity.SimProfile
import kotlinx.coroutines.flow.Flow

@Dao
interface SimProfileDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(simProfile: SimProfile): Long

    @Update
    suspend fun update(simProfile: SimProfile)

    @Query("SELECT * FROM sim_profiles ORDER BY slot ASC")
    fun getAll(): Flow<List<SimProfile>>

    @Query("SELECT * FROM sim_profiles ORDER BY slot ASC")
    suspend fun getAllList(): List<SimProfile>

    @Query("SELECT * FROM sim_profiles WHERE slot = :slot LIMIT 1")
    suspend fun getBySlot(slot: Int): SimProfile?

    @Query("DELETE FROM sim_profiles")
    suspend fun deleteAll()
}
