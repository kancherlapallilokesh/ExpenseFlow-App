package com.ai.expenseflow.data.dao

import androidx.lifecycle.LiveData
import androidx.room.*
import com.ai.expenseflow.data.model.Budget

@Dao
interface BudgetDao {

    @Query("SELECT * FROM budgets WHERE monthYear = :monthYear")
    fun getBudgetsForMonth(monthYear: String): LiveData<List<Budget>>

    @Query("SELECT amount FROM budgets WHERE category = :category AND monthYear = :monthYear LIMIT 1")
    suspend fun getBudgetAmount(category: String, monthYear: String): Double?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(budget: Budget)

    @Query("DELETE FROM budgets WHERE category = :category AND monthYear = :monthYear")
    suspend fun deleteForCategory(category: String, monthYear: String)

    @Query("DELETE FROM budgets")
    suspend fun deleteAllBudgets()
}
