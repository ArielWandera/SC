package com.sentecheck.v2.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sentecheck.v2.data.db.entity.Category
import com.sentecheck.v2.data.db.entity.PersonCategory
import com.sentecheck.v2.data.db.entity.TransactionCategory
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {

    // ── Category CRUD ──────────────────────────────────────────────────────────

    @Query("SELECT * FROM categories ORDER BY direction, sort_order ASC")
    fun getAll(): Flow<List<Category>>

    @Query("SELECT * FROM categories WHERE direction = :direction OR direction = 'BOTH' ORDER BY sort_order ASC")
    fun getByDirection(direction: String): Flow<List<Category>>

    @Query("SELECT * FROM categories ORDER BY direction, sort_order ASC")
    suspend fun getAllList(): List<Category>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): Category?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(category: Category): Long

    @Update
    suspend fun update(category: Category)

    @Query("DELETE FROM categories WHERE id = :id AND is_system = 0")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()

    // ── Merchant category sync ─────────────────────────────────────────────────

    @Query("SELECT id FROM categories WHERE UPPER(name) = :upperName AND direction IN ('OUT', 'BOTH') LIMIT 1")
    suspend fun findIdByUpperName(upperName: String): Long?

    @Query("""
        DELETE FROM transaction_categories
        WHERE category_id = :categoryId
        AND transaction_id IN (
            SELECT id FROM transactions WHERE merchant_id = :merchantId AND is_deleted = 0
        )
    """)
    suspend fun removeSpecificCategoryForMerchantTransactions(merchantId: Long, categoryId: Long)

    @Query("""
        INSERT OR IGNORE INTO transaction_categories (transaction_id, category_id)
        SELECT t.id, :categoryId FROM transactions t
        WHERE t.merchant_id = :merchantId AND t.is_deleted = 0
          AND NOT EXISTS (
              SELECT 1 FROM transaction_categories tc WHERE tc.transaction_id = t.id
          )
    """)
    suspend fun setCategoryForUncategorizedMerchantTransactions(merchantId: Long, categoryId: Long)

    // ── Transaction ↔ Category ─────────────────────────────────────────────────

    @Query("""
        SELECT c.* FROM categories c
        INNER JOIN transaction_categories tc ON c.id = tc.category_id
        WHERE tc.transaction_id = :transactionId
        ORDER BY c.direction, c.sort_order ASC
    """)
    fun getCategoriesForTransaction(transactionId: Long): Flow<List<Category>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addCategoryToTransaction(tc: TransactionCategory)

    @Query("DELETE FROM transaction_categories WHERE transaction_id = :transactionId AND category_id = :categoryId")
    suspend fun removeCategoryFromTransaction(transactionId: Long, categoryId: Long)

    @Query("DELETE FROM transaction_categories WHERE transaction_id = :transactionId")
    suspend fun clearTransactionCategories(transactionId: Long)

    // ── Person ↔ Category ──────────────────────────────────────────────────────

    @Query("""
        SELECT c.* FROM categories c
        INNER JOIN person_categories pc ON c.id = pc.category_id
        WHERE pc.person_id = :personId
        ORDER BY c.direction, c.sort_order ASC
    """)
    fun getCategoriesForPerson(personId: Long): Flow<List<Category>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addCategoryToPerson(pc: PersonCategory)

    @Query("DELETE FROM person_categories WHERE person_id = :personId AND category_id = :categoryId")
    suspend fun removeCategoryFromPerson(personId: Long, categoryId: Long)

    @Query("DELETE FROM person_categories WHERE person_id = :personId")
    suspend fun clearPersonCategories(personId: Long)
}
