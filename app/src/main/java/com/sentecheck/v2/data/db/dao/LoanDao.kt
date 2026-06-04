package com.sentecheck.v2.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sentecheck.v2.data.db.entity.Loan
import com.sentecheck.v2.data.db.entity.LoanPayment
import kotlinx.coroutines.flow.Flow

@Dao
interface LoanDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLoan(loan: Loan): Long

    @Update
    suspend fun updateLoan(loan: Loan)

    @Query("SELECT * FROM loans WHERE id = :id")
    suspend fun getLoanById(id: Long): Loan?

    @Query("SELECT * FROM loans ORDER BY start_date DESC")
    fun getAllLoans(): Flow<List<Loan>>

    @Query("DELETE FROM loans WHERE id = :id")
    suspend fun deleteLoan(id: Long)

    // Payments
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: LoanPayment): Long

    @Query("SELECT * FROM loan_payments WHERE loan_id = :loanId ORDER BY payment_date ASC")
    fun getPaymentsForLoan(loanId: Long): Flow<List<LoanPayment>>

    @Query("SELECT SUM(amount_paid) FROM loan_payments WHERE loan_id = :loanId")
    suspend fun totalPaidForLoan(loanId: Long): Long?

    @Query("SELECT * FROM loans WHERE source_transaction_id = :txnId LIMIT 1")
    suspend fun findBySourceTransaction(txnId: Long): Loan?

    @Query("UPDATE loans SET due_date = :dueDate, rate = :rate WHERE source_transaction_id = :txnId AND due_date IS NULL")
    suspend fun patchDueDateAndRate(txnId: Long, dueDate: Long, rate: Double)

    @Query("SELECT * FROM loans WHERE due_date IS NOT NULL AND due_date BETWEEN :fromMs AND :toMs")
    suspend fun getLoansDueBetween(fromMs: Long, toMs: Long): List<Loan>

    @Query("DELETE FROM loans")
    suspend fun deleteAll()

    @Query("DELETE FROM loan_payments")
    suspend fun deleteAllPayments()
}
