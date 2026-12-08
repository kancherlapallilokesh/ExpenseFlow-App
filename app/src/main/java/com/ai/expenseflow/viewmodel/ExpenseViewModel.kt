package com.ai.expenseflow.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.switchMap
import androidx.lifecycle.viewModelScope
import com.ai.expenseflow.data.dao.CategoryTotal
import com.ai.expenseflow.data.database.ExpenseDatabase
import com.ai.expenseflow.data.model.Budget
import com.ai.expenseflow.data.model.Expense
import com.ai.expenseflow.data.repository.BudgetRepository
import com.ai.expenseflow.data.repository.ExpenseRepository
import com.ai.expenseflow.utils.DateUtils
import kotlinx.coroutines.launch
import java.util.Calendar

class ExpenseViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ExpenseRepository
    private val budgetRepository: BudgetRepository

    val allExpenses: LiveData<List<Expense>>
    val totalExpenses: LiveData<Double?>
    val todayExpenses: LiveData<Double?>
    val weeklyExpenses: LiveData<Double?>
    val monthlyExpenses: LiveData<Double?>
    val lastMonthExpenses: LiveData<Double?>
    val recentExpenses: LiveData<List<Expense>>
    val monthlyCategoryTotals: LiveData<List<CategoryTotal>>
    val currentMonthBudgets: LiveData<List<Budget>>
    val filteredExpenses: LiveData<List<Expense>>

    private val _searchQuery = MutableLiveData<String>("")
    private val _filterCategory = MutableLiveData<String>("")
    private val _dateTick = MutableLiveData(Unit)
    private var lastDayStart = DateUtils.getTodayRange().first

    /** Call from onResume: re-evaluates today/week/month ranges if the day has changed. */
    fun refreshDateRangesIfNeeded() {
        val dayStart = DateUtils.getTodayRange().first
        if (dayStart != lastDayStart) {
            lastDayStart = dayStart
            _dateTick.value = Unit
        }
    }

    init {
        val db = ExpenseDatabase.getDatabase(application)
        repository = ExpenseRepository(db.expenseDao())
        budgetRepository = BudgetRepository(db.budgetDao())

        allExpenses = repository.allExpenses
        totalExpenses = repository.totalExpenses

        // Date-based queries are re-created whenever the calendar day rolls over
        // (see refreshDateRangesIfNeeded) so a long-lived process never shows stale ranges.
        todayExpenses = _dateTick.switchMap {
            val r = DateUtils.getTodayRange(); repository.getTodayExpenses(r.first, r.second)
        }
        weeklyExpenses = _dateTick.switchMap {
            val r = DateUtils.getWeekRange(); repository.getWeeklyExpenses(r.first, r.second)
        }
        monthlyExpenses = _dateTick.switchMap {
            val r = DateUtils.getMonthRange(); repository.getMonthlyExpenses(r.first, r.second)
        }
        lastMonthExpenses = _dateTick.switchMap {
            val r = DateUtils.getLastMonthRange(); repository.getMonthlyExpenses(r.first, r.second)
        }
        recentExpenses = repository.getRecentExpenses(5)
        monthlyCategoryTotals = _dateTick.switchMap {
            val r = DateUtils.getMonthRange(); repository.getCategoryTotals(r.first, r.second)
        }
        currentMonthBudgets = _dateTick.switchMap {
            budgetRepository.getBudgetsForMonth(DateUtils.getCurrentMonthYear())
        }

        filteredExpenses = _searchQuery.switchMap { query ->
            if (query.isBlank()) repository.allExpenses
            else repository.searchExpenses(query)
        }
    }

    fun insert(expense: Expense) = viewModelScope.launch { repository.insert(expense) }
    fun update(expense: Expense) = viewModelScope.launch { repository.update(expense) }
    fun delete(expense: Expense) = viewModelScope.launch { repository.delete(expense) }

    suspend fun getById(id: Long): Expense? = repository.getById(id)
    suspend fun getAllList(): List<Expense> = repository.getAllList()

    fun setSearchQuery(query: String) { _searchQuery.value = query }

    fun getExpensesByCategory(category: String): LiveData<List<Expense>> =
        repository.getExpensesByCategory(category)

    fun getExpensesByDateRange(start: Long, end: Long): LiveData<List<Expense>> =
        repository.getExpensesByDateRange(start, end)

    fun getMonthlyExpensesList(start: Long, end: Long): LiveData<List<Expense>> =
        repository.getMonthlyExpensesList(start, end)

    fun getCategoryTotals(start: Long, end: Long): LiveData<List<CategoryTotal>> =
        repository.getCategoryTotals(start, end)

    // --- Budget ---

    fun upsertBudget(category: String, amount: Double) = viewModelScope.launch {
        budgetRepository.upsertBudget(
            Budget(category = category, monthYear = DateUtils.getCurrentMonthYear(), amount = amount)
        )
    }

    fun deleteBudget(category: String) = viewModelScope.launch {
        budgetRepository.deleteForCategory(category, DateUtils.getCurrentMonthYear())
    }

    // --- Data Management ---

    fun clearAllData() = viewModelScope.launch {
        repository.deleteAll()
        budgetRepository.deleteAll()
    }

    // --- Recurring ---

    suspend fun processDailyRecurring() {
        val db = ExpenseDatabase.getDatabase(getApplication())
        val dao = db.expenseDao()
        val templates = dao.getRecurringExpenses()
        val today = DateUtils.getTodayRange()
        val now = Calendar.getInstance()

        for (template in templates) {
            val templateCal = Calendar.getInstance().apply { timeInMillis = template.date }
            val shouldCreate = when (template.recurringInterval) {
                "Daily" -> true
                "Weekly" -> templateCal.get(Calendar.DAY_OF_WEEK) == now.get(Calendar.DAY_OF_WEEK)
                // Clamp to the last day of short months (e.g. a 31st template runs on 28/29/30).
                "Monthly" -> minOf(
                    templateCal.get(Calendar.DAY_OF_MONTH),
                    now.getActualMaximum(Calendar.DAY_OF_MONTH)
                ) == now.get(Calendar.DAY_OF_MONTH)
                else -> false
            }
            if (shouldCreate) {
                val alreadyCreated = dao.countAutoCreatedToday(
                    template.title, template.category, today.first, today.second
                )
                if (alreadyCreated == 0) {
                    repository.insert(
                        template.copy(id = 0, date = System.currentTimeMillis(), isRecurring = false)
                    )
                }
            }
        }
    }

    companion object {
        fun factory(application: Application) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ExpenseViewModel(application) as T
        }
    }
}
