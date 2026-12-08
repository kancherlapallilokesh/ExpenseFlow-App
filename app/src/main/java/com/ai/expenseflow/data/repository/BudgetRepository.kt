package com.ai.expenseflow.data.repository

import com.ai.expenseflow.data.dao.BudgetDao
import com.ai.expenseflow.data.model.Budget

class BudgetRepository(private val budgetDao: BudgetDao) {

    fun getBudgetsForMonth(monthYear: String) = budgetDao.getBudgetsForMonth(monthYear)

    suspend fun upsertBudget(budget: Budget) = budgetDao.upsertBudget(budget)

    suspend fun getBudgetAmount(category: String, monthYear: String) =
        budgetDao.getBudgetAmount(category, monthYear)

    suspend fun deleteForCategory(category: String, monthYear: String) =
        budgetDao.deleteForCategory(category, monthYear)

    suspend fun deleteAll() = budgetDao.deleteAllBudgets()
}
