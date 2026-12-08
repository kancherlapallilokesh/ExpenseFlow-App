package com.ai.expenseflow.ui.budget

import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.ai.expenseflow.adapter.BudgetAdapter
import com.ai.expenseflow.adapter.BudgetItem
import com.ai.expenseflow.data.dao.CategoryTotal
import com.ai.expenseflow.data.model.Budget
import com.ai.expenseflow.databinding.FragmentBudgetBinding
import com.ai.expenseflow.utils.Constants
import com.ai.expenseflow.utils.DateUtils
import com.ai.expenseflow.utils.FirebaseHelper
import com.ai.expenseflow.viewmodel.ExpenseViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class BudgetFragment : Fragment() {

    private var _binding: FragmentBudgetBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ExpenseViewModel by activityViewModels(
        factoryProducer = { ExpenseViewModel.factory(requireActivity().application) }
    )
    private lateinit var adapter: BudgetAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentBudgetBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.tvMonthLabel.text = DateUtils.formatMonthYear(System.currentTimeMillis())

        adapter = BudgetAdapter { item -> showSetBudgetDialog(item) }
        binding.rvBudget.adapter = adapter
        binding.rvBudget.layoutManager = LinearLayoutManager(requireContext())

        observeData()
    }

    private fun observeData() {
        viewModel.monthlyCategoryTotals.observe(viewLifecycleOwner) { totals ->
            rebuildList(totals, viewModel.currentMonthBudgets.value ?: emptyList())
        }
        viewModel.currentMonthBudgets.observe(viewLifecycleOwner) { budgets ->
            rebuildList(viewModel.monthlyCategoryTotals.value ?: emptyList(), budgets)
        }
    }

    private fun rebuildList(totals: List<CategoryTotal>, budgets: List<Budget>) {
        val budgetMap = budgets.associate { it.category to it.amount }
        val spentMap = totals.associate { it.category to it.total }

        val items = Constants.CATEGORIES.map { cat ->
            BudgetItem(
                category = cat,
                spent = spentMap[cat] ?: 0.0,
                budget = budgetMap[cat]
            )
        }
        adapter.submitList(items)

        val totalBudget = budgets.sumOf { it.amount }
        val totalSpent = totals.sumOf { it.total }
        binding.tvBudgetSummary.text = if (totalBudget > 0) {
            val pct = ((totalSpent / totalBudget) * 100).toInt()
            "₹%.0f  spent of  ₹%.0f  total budget  ($pct%%)".format(totalSpent, totalBudget)
        } else {
            "Tap the pencil icon to set a budget per category"
        }
    }

    private fun showSetBudgetDialog(item: BudgetItem) {
        val inputLayout = TextInputLayout(requireContext()).apply {
            hint = "Budget amount (₹)"
            setPadding(48, 24, 48, 8)
        }
        val editText = TextInputEditText(inputLayout.context).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            if (item.budget != null && item.budget > 0) setText(item.budget.toInt().toString())
        }
        inputLayout.addView(editText)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(item.category)
            .setMessage("Set monthly spending limit")
            .setView(inputLayout)
            .setPositiveButton("Save") { _, _ ->
                val amount = editText.text.toString().toDoubleOrNull()
                if (amount != null && amount > 0) {
                    viewModel.upsertBudget(item.category, amount)
                    FirebaseHelper.logBudgetSet(item.category, amount)
                }
            }
            .setNegativeButton("Cancel", null)
            .apply {
                if (item.budget != null && item.budget > 0) {
                    setNeutralButton("Remove") { _, _ ->
                        viewModel.deleteBudget(item.category)
                        FirebaseHelper.logBudgetRemoved(item.category)
                    }
                }
            }
            .show()
    }

    override fun onResume() {
        super.onResume()
        FirebaseHelper.logScreenView("Budget")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
