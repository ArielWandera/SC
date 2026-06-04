package com.sentecheck.v2.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sentecheck.v2.data.db.entity.Person
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(person: Person): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(person: Person): Long

    @Update
    suspend fun update(person: Person)

    @Query("SELECT * FROM people WHERE id = :id")
    suspend fun getById(id: Long): Person?

    @Query("SELECT * FROM people WHERE phone_number = :phoneNumber LIMIT 1")
    suspend fun findByPhone(phoneNumber: String): Person?

    @Query("SELECT * FROM people WHERE name = :name AND group_name = :groupName LIMIT 1")
    suspend fun findByNameAndGroup(name: String, groupName: String): Person?

    @Query("SELECT * FROM people ORDER BY name ASC")
    fun getAll(): Flow<List<Person>>

    @Query("SELECT * FROM people ORDER BY name ASC")
    suspend fun getAllList(): List<Person>

    @Query("SELECT COUNT(*) FROM people")
    suspend fun count(): Int

    @Query("DELETE FROM people WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM people")
    suspend fun deleteAll()
}
