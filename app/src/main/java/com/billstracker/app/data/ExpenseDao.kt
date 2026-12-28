package com.billstracker.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** The parts of an already categorised entry needed to recognise similar ones. */
data class FiledSpend(val merchant: String, val smsBody: String?, val category: String)

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE ignored = 0 ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<Expense>>

    @Query("SELECT * FROM expenses WHERE ignored = 0 AND pending = 1 ORDER BY timestamp DESC")
    fun observePending(): Flow<List<Expense>>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun get(id: Long): Expense?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(expense: Expense): Long

    @Update
    suspend fun update(expense: Expense)

    @Delete
    suspend fun delete(expense: Expense)

    @Query("SELECT merchant, smsBody, category FROM expenses WHERE isIncome = :income AND pending = 0 AND ignored = 0 ORDER BY timestamp DESC LIMIT 1000")
    suspend fun recentlyFiled(income: Boolean): List<FiledSpend>

    @Query("SELECT * FROM expenses WHERE pending = 1 AND ignored = 0 AND isIncome = :income ORDER BY timestamp DESC")
    suspend fun pendingOnce(income: Boolean): List<Expense>

    /** Files a spend that is still waiting for review. Returns 0 if it was reviewed or removed meanwhile. */
    @Query("UPDATE expenses SET category = :category, pending = 0 WHERE id = :id AND pending = 1 AND ignored = 0")
    suspend fun fileIfPending(id: Long, category: String): Int

    /** Reverses [fileIfPending], unless the entry has been changed since. */
    @Query("UPDATE expenses SET category = :previous, pending = 1 WHERE id = :id AND category = :applied AND pending = 0 AND ignored = 0")
    suspend fun unfile(id: Long, applied: String, previous: String)

    @Query("UPDATE expenses SET category = :to WHERE category = :from")
    suspend fun moveCategory(from: String, to: String)

    @Query("SELECT * FROM custom_categories ORDER BY name COLLATE NOCASE")
    fun observeCustomCategories(): Flow<List<CustomCategory>>

    @Query("SELECT * FROM custom_categories ORDER BY name COLLATE NOCASE")
    suspend fun customCategoriesOnce(): List<CustomCategory>

    @Query("SELECT COUNT(*) FROM expenses WHERE smsHash = :hash")
    suspend fun countBySms(hash: String): Int

    /** An entry with no SMS attached (restored or typed in) for the same amount in the same minute. */
    @Query("SELECT * FROM expenses WHERE smsHash IS NULL AND ignored = 0 AND isIncome = :income AND ABS(amount - :amount) < 0.005 AND timestamp BETWEEN :from AND :to LIMIT 1")
    suspend fun findWithoutSms(amount: Double, income: Boolean, from: Long, to: Long): Expense?

    @Insert
    suspend fun insertCategory(c: CustomCategory): Long

    @Update
    suspend fun updateCategory(c: CustomCategory)

    @Delete
    suspend fun deleteCategory(c: CustomCategory)

    @Query("SELECT * FROM expenses WHERE ignored = 0 ORDER BY timestamp DESC")
    suspend fun allOnce(): List<Expense>
}
