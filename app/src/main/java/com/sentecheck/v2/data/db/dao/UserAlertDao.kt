package com.sentecheck.v2.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sentecheck.v2.data.db.entity.UserAlert
import kotlinx.coroutines.flow.Flow

@Dao
interface UserAlertDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(alert: UserAlert): Long

    @Update
    suspend fun update(alert: UserAlert)

    @Query("SELECT * FROM user_alerts WHERE id = :id")
    suspend fun getById(id: Long): UserAlert?

    @Query("SELECT * FROM user_alerts ORDER BY created_at DESC")
    fun getAll(): Flow<List<UserAlert>>

    @Query("SELECT * FROM user_alerts WHERE enabled = 1 ORDER BY type ASC")
    suspend fun getEnabled(): List<UserAlert>

    @Query("SELECT * FROM user_alerts WHERE type = :type AND enabled = 1")
    suspend fun getEnabledByType(type: String): List<UserAlert>

    @Query("UPDATE user_alerts SET last_triggered_at = :timestamp WHERE id = :id")
    suspend fun markTriggered(id: Long, timestamp: Long)

    @Query("DELETE FROM user_alerts WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM user_alerts")
    suspend fun deleteAll()
}
