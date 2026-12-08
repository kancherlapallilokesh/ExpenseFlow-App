package com.ai.expenseflow.data.dao

import androidx.lifecycle.LiveData
import androidx.room.*
import com.ai.expenseflow.data.model.Expense

@Dao
interface ExpenseDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: Expense): Long

    @Update
    suspend fun updateExpense(expense: Expense)

    @Delete
    suspend fun deleteExpense(expense: Expense)

    @Query("SELECT * FROM expenses ORDER BY date DESC, timestamp DESC")
    fun getAllExpenses(): LiveData<List<Expense>>

    @Query("SELECT * FROM expenses ORDER BY date DESC, timestamp DESC")
    suspend fun getAllExpensesList(): List<Expense>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getExpenseById(id: Long): Expense?

    @Query("SELECT SUM(amount) FROM expenses")
    fun getTotalExpenses(): LiveData<Double?>

    @Query("SELECT SUM(amount) FROM expenses WHERE date >= :startOfDay AND date <= :endOfDay")
    fun getTodayExpenses(startOfDay: Long, endOfDay: Long): LiveData<Double?>

    @Query("SELECT SUM(amount) FROM expenses WHERE date >= :startOfWeek AND date <= :endOfWeek")
    fun getWeeklyExpenses(startOfWeek: Long, endOfWeek: Long): LiveData<Double?>

    @Query("SELECT SUM(amount) FROM expenses WHERE date >= :startOfMonth AND date <= :endOfMonth")
    fun getMonthlyExpenses(startOfMonth: Long, endOfMonth: Long): LiveData<Double?>

    @Query("SELECT * FROM expenses WHERE date >= :startOfMonth AND date <= :endOfMonth ORDER BY date DESC")
    fun getMonthlyExpensesList(startOfMonth: Long, endOfMonth: Long): LiveData<List<Expense>>

    @Query("SELECT * FROM expenses WHERE (title LIKE '%' || :query || '%' OR notes LIKE '%' || :query || '%') ORDER BY date DESC")
    fun searchExpenses(query: String): LiveData<List<Expense>>

    @Query("SELECT * FROM expenses WHERE category = :category ORDER BY date DESC")
    fun getExpensesByCategory(category: String): LiveData<List<Expense>>

    @Query("SELECT * FROM expenses WHERE date >= :start AND date <= :end ORDER BY date DESC")
    fun getExpensesByDateRange(start: Long, end: Long): LiveData<List<Expense>>

    @Query("SELECT category, SUM(amount) as total FROM expenses WHERE date >= :start AND date <= :end GROUP BY category ORDER BY total DESC")
    fun getCategoryTotals(start: Long, end: Long): LiveData<List<CategoryTotal>>

    @Query("SELECT * FROM expenses ORDER BY date DESC LIMIT :limit")
    fun getRecentExpenses(limit: Int): LiveData<List<Expense>>

    @Query("SELECT * FROM expenses WHERE isRecurring = 1")
    suspend fun getRecurringExpenses(): List<Expense>

    @Query("SELECT COUNT(*) FROM expenses WHERE title = :title AND category = :category AND date BETWEEN :start AND :end AND isRecurring = 0")
    suspend fun countAutoCreatedToday(title: String, category: String, start: Long, end: Long): Int

    @Query("DELETE FROM expenses")
    suspend fun deleteAllExpenses()
}

data class CategoryTotal(
    val category: String,
    val total: Double
)
