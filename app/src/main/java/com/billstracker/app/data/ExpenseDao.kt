package com.billstracker.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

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

    @Query("SELECT category FROM expenses WHERE merchant = :merchant AND merchant != '' AND pending = 0 AND ignored = 0 ORDER BY timestamp DESC LIMIT 1")
    suspend fun lastCategoryFor(merchant: String): String?

    @Query("SELECT * FROM expenses WHERE ignored = 0 ORDER BY timestamp DESC")
    suspend fun allOnce(): List<Expense>
}
