package com.ai.expenseflow.ui.addexpense

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.core.widget.addTextChangedListener
import com.ai.expenseflow.R
import com.ai.expenseflow.ads.InterstitialAdManager
import com.ai.expenseflow.data.model.Expense
import com.ai.expenseflow.databinding.FragmentAddExpenseBinding
import com.ai.expenseflow.utils.CategorySuggester
import com.ai.expenseflow.utils.Constants
import com.ai.expenseflow.utils.DateUtils
import com.ai.expenseflow.utils.FirebaseHelper
import com.ai.expenseflow.viewmodel.ExpenseViewModel
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch
import java.util.Calendar

class AddExpenseFragment : Fragment() {

    private var _binding: FragmentAddExpenseBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ExpenseViewModel by activityViewModels(
        factoryProducer = { ExpenseViewModel.factory(requireActivity().application) }
    )
    private var selectedDateMillis: Long = System.currentTimeMillis()
    private var editingExpenseId: Long = -1L
    private val intervals = listOf("Daily", "Weekly", "Monthly")
    private lateinit var interstitialAdManager: InterstitialAdManager

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAddExpenseBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        interstitialAdManager = InterstitialAdManager(requireContext())
        setupCategoryDropdown()
        setupIntervalDropdown()
        setupDatePicker()
        updateDateDisplay()
        binding.switchRecurring.setOnCheckedChangeListener { _, checked ->
            binding.tilRecurringInterval.visibility = if (checked) View.VISIBLE else View.GONE
        }

        editingExpenseId = arguments?.getLong("expenseId", -1L) ?: -1L
        if (editingExpenseId != -1L) {
            binding.tvTitle.text = getString(R.string.edit_expense)
            loadExpenseForEdit(editingExpenseId)
        }

        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        binding.btnSave.setOnClickListener { saveExpense() }
        setupCategorySuggestion()
    }

    private fun setupCategorySuggestion() {
        binding.etTitle.addTextChangedListener { text ->
            if (editingExpenseId != -1L) return@addTextChangedListener
            val suggestion = CategorySuggester.suggest(text?.toString() ?: "")
            val categoryEmpty = binding.actvCategory.text.isNullOrBlank()
            if (suggestion != null && categoryEmpty) {
                binding.chipCategorySuggestion.text = "Suggested: $suggestion  →"
                binding.chipCategorySuggestion.visibility = View.VISIBLE
                binding.chipCategorySuggestion.setOnClickListener {
                    binding.actvCategory.setText(suggestion, false)
                    binding.tilCategory.error = null
                    binding.chipCategorySuggestion.visibility = View.GONE
                }
            } else {
                binding.chipCategorySuggestion.visibility = View.GONE
            }
        }
    }

    private fun setupCategoryDropdown() {
        val adapter = ArrayAdapter(
            requireContext(), R.layout.item_dropdown, Constants.CATEGORIES
        )
        binding.actvCategory.setAdapter(adapter)
    }

    private fun setupIntervalDropdown() {
        val adapter = ArrayAdapter(requireContext(), R.layout.item_dropdown, intervals)
        binding.actvInterval.setAdapter(adapter)
        binding.actvInterval.setText(intervals[0], false)
    }

    private fun setupDatePicker() {
        binding.etDate.setOnClickListener { showDatePicker() }
        binding.tilDate.setEndIconOnClickListener { showDatePicker() }
    }

    private fun showDatePicker() {
        val cal = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
        DatePickerDialog(requireContext(), { _, year, month, day ->
            val picked = Calendar.getInstance().apply { set(year, month, day) }
            selectedDateMillis = picked.timeInMillis
            updateDateDisplay()
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun updateDateDisplay() {
        binding.etDate.setText(DateUtils.format(selectedDateMillis))
    }

    private fun loadExpenseForEdit(id: Long) {
        lifecycleScope.launch {
            viewModel.getById(id)?.let { expense ->
                binding.etTitle.setText(expense.title)
                binding.etAmount.setText(expense.amount.toString())
                binding.actvCategory.setText(expense.category, false)
                binding.etNotes.setText(expense.notes)
                selectedDateMillis = expense.date
                updateDateDisplay()
                if (expense.isRecurring) {
                    binding.switchRecurring.isChecked = true
                    binding.tilRecurringInterval.visibility = View.VISIBLE
                    binding.actvInterval.setText(expense.recurringInterval.ifBlank { "Daily" }, false)
                }
            }
        }
    }

    private fun saveExpense() {
        val title = binding.etTitle.text.toString().trim()
        val amountStr = binding.etAmount.text.toString().trim()
        val category = binding.actvCategory.text.toString().trim()
        val notes = binding.etNotes.text.toString().trim()

        var valid = true
        if (title.isEmpty()) {
            binding.tilTitle.error = "Title is required"
            valid = false
        } else binding.tilTitle.error = null

        if (amountStr.isEmpty()) {
            binding.tilAmount.error = "Amount is required"
            valid = false
        } else binding.tilAmount.error = null

        if (category.isEmpty() || !Constants.CATEGORIES.contains(category)) {
            binding.tilCategory.error = "Select a valid category"
            valid = false
        } else binding.tilCategory.error = null

        if (!valid) return

        val amount = amountStr.toDoubleOrNull()
        if (amount == null || amount <= 0) {
            binding.tilAmount.error = "Enter a valid amount"
            return
        }

        val isRecurring = binding.switchRecurring.isChecked
        val recurringInterval = if (isRecurring)
            binding.actvInterval.text.toString().ifBlank { "Daily" } else ""

        val expense = Expense(
            id = if (editingExpenseId != -1L) editingExpenseId else 0L,
            title = title, amount = amount, category = category,
            date = selectedDateMillis, notes = notes,
            isRecurring = isRecurring, recurringInterval = recurringInterval
        )

        if (editingExpenseId != -1L) {
            viewModel.update(expense)
            FirebaseHelper.logExpenseUpdated(category)
        } else {
            viewModel.insert(expense)
            FirebaseHelper.logExpenseAdded(category, amount)
            if (isRecurring) FirebaseHelper.logRecurringExpenseCreated(recurringInterval)
            interstitialAdManager.onExpenseSaved(requireActivity())
        }

        // Anchor to the activity's content view: this fragment's view is destroyed by navigateUp()
        // below, so a Snackbar attached to binding.root would never be seen.
        Snackbar.make(requireActivity().findViewById(android.R.id.content),
            if (editingExpenseId != -1L) "Expense updated" else "Expense added",
            Snackbar.LENGTH_SHORT).show()

        findNavController().navigateUp()
    }

    override fun onResume() {
        super.onResume()
        FirebaseHelper.logScreenView("AddExpense")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
