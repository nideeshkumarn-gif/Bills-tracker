package com.billstracker.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** The parts of an already categorised entry needed to recognise similar ones. */
data class FiledSpend(val merchant: String, val smsBody: String?, val category: String, val amount: Double, val sourceName: String)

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

    @Query("SELECT merchant, smsBody, category, amount, sourceName FROM expenses WHERE isIncome = :income AND pending = 0 AND ignored = 0 ORDER BY timestamp DESC LIMIT 1000")
    suspend fun recentlyFiled(income: Boolean): List<FiledSpend>

    /** Changes category and review state, unless the entry was changed meanwhile. Returns how many rows changed. */
    @Query("UPDATE expenses SET category = :category, pending = :pending WHERE id = :id AND category = :oldCategory AND pending = :oldPending AND ignored = 0")
    suspend fun refile(id: Long, oldCategory: String, oldPending: Boolean, category: String, pending: Boolean): Int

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

    @Query("DELETE FROM custom_categories WHERE id = :id")
    suspend fun deleteCategory(id: Long)

    @Query("SELECT COUNT(*) FROM expenses WHERE category = :category AND ignored = 0")
    suspend fun countInCategory(category: String): Int

    @Query("SELECT * FROM built_in_edits")
    fun observeBuiltInEdits(): Flow<List<BuiltInEdit>>

    @Query("SELECT * FROM built_in_edits")
    suspend fun builtInEditsOnce(): List<BuiltInEdit>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveBuiltInEdit(e: BuiltInEdit)

    /** Built-ins that were removed in favour of [from] now lead to [to]. */
    @Query("UPDATE built_in_edits SET movedTo = :to WHERE movedTo = :from")
    suspend fun redirectRemoved(from: String, to: String)

    @Query("UPDATE built_in_edits SET movedTo = NULL WHERE `key` = :key")
    suspend fun bringBack(key: String)

    @Query("SELECT * FROM expenses WHERE ignored = 0 ORDER BY timestamp DESC")
    suspend fun allOnce(): List<Expense>

    /** SMS entries for the same amount going the other way, which may be the other side of a transfer. */
    @Query("SELECT * FROM expenses WHERE smsBody IS NOT NULL AND ignored = 0 AND isIncome = :income AND ABS(amount - :amount) < 0.005 AND timestamp BETWEEN :from AND :to")
    suspend fun withAmount(amount: Double, income: Boolean, from: Long, to: Long): List<Expense>
}
