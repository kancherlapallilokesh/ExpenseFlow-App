package com.ai.expenseflow.data.repository

import androidx.lifecycle.LiveData
import com.ai.expenseflow.data.dao.CategoryTotal
import com.ai.expenseflow.data.dao.ExpenseDao
import com.ai.expenseflow.data.model.Expense

class ExpenseRepository(private val expenseDao: ExpenseDao) {

    val allExpenses: LiveData<List<Expense>> = expenseDao.getAllExpenses()
    val totalExpenses: LiveData<Double?> = expenseDao.getTotalExpenses()

    suspend fun insert(expense: Expense): Long = expenseDao.insertExpense(expense)
    suspend fun update(expense: Expense) = expenseDao.updateExpense(expense)
    suspend fun delete(expense: Expense) = expenseDao.deleteExpense(expense)
    suspend fun getById(id: Long): Expense? = expenseDao.getExpenseById(id)
    suspend fun getAllList(): List<Expense> = expenseDao.getAllExpensesList()

    fun getTodayExpenses(start: Long, end: Long): LiveData<Double?> =
        expenseDao.getTodayExpenses(start, end)

    fun getWeeklyExpenses(start: Long, end: Long): LiveData<Double?> =
        expenseDao.getWeeklyExpenses(start, end)

    fun getMonthlyExpenses(start: Long, end: Long): LiveData<Double?> =
        expenseDao.getMonthlyExpenses(start, end)

    fun getMonthlyExpensesList(start: Long, end: Long): LiveData<List<Expense>> =
        expenseDao.getMonthlyExpensesList(start, end)

    fun searchExpenses(query: String): LiveData<List<Expense>> =
        expenseDao.searchExpenses(query)

    fun getExpensesByCategory(category: String): LiveData<List<Expense>> =
        expenseDao.getExpensesByCategory(category)

    fun getExpensesByDateRange(start: Long, end: Long): LiveData<List<Expense>> =
        expenseDao.getExpensesByDateRange(start, end)

    fun getCategoryTotals(start: Long, end: Long): LiveData<List<CategoryTotal>> =
        expenseDao.getCategoryTotals(start, end)

    fun getRecentExpenses(limit: Int): LiveData<List<Expense>> =
        expenseDao.getRecentExpenses(limit)

    suspend fun deleteAll() = expenseDao.deleteAllExpenses()
}
