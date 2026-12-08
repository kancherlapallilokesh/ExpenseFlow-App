package com.ai.expenseflow.ui.history

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.widget.SearchView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.ai.expenseflow.R
import com.ai.expenseflow.adapter.ExpenseAdapter
import com.ai.expenseflow.ads.NativeAdManager
import com.ai.expenseflow.data.model.Expense
import com.ai.expenseflow.databinding.FragmentHistoryBinding
import com.ai.expenseflow.utils.FirebaseHelper
import com.ai.expenseflow.viewmodel.ExpenseViewModel
import com.google.android.material.datepicker.MaterialDatePicker
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.ai.expenseflow.billing.PremiumManager
import kotlinx.coroutines.launch
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

class HistoryFragment : Fragment() {

    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ExpenseViewModel by activityViewModels(
        factoryProducer = { ExpenseViewModel.factory(requireActivity().application) }
    )
    private lateinit var adapter: ExpenseAdapter
    private var lastDeleted: Expense? = null
    private lateinit var nativeAdManager: NativeAdManager
    private var dateFilterActive = false
    private var activeSource: LiveData<List<Expense>>? = null
    private val listObserver = Observer<List<Expense>> { updateList(it) }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupAdapter()
        setupSearch()
        setupCategoryFilter()
        setupDateFilter()
        observeExpenses()
        loadNativeAd()
    }

    private fun setupDateFilter() {
        binding.chipDateFilter.setOnClickListener { showDateRangePicker() }
        binding.chipActiveFilter.setOnCloseIconClickListener { clearDateFilter() }
    }

    private fun showDateRangePicker() {
        val picker = MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText("Filter Expenses by Date")
            .build()
        picker.show(parentFragmentManager, "date_range_picker")
        picker.addOnPositiveButtonClickListener { selection ->
            val first = selection.first ?: return@addOnPositiveButtonClickListener
            val second = selection.second ?: return@addOnPositiveButtonClickListener
            // The picker returns UTC-midnight timestamps; convert to the user's local day bounds
            // so expenses early in the day (e.g. before 05:30 in IST) are not dropped.
            val start = utcDayToLocalStart(first)
            val end = utcDayToLocalStart(second).let {
                Calendar.getInstance().apply { timeInMillis = it; add(Calendar.DAY_OF_MONTH, 1); add(Calendar.MILLISECOND, -1) }.timeInMillis
            }
            applyDateFilter(start, end)
        }
    }

    private fun utcDayToLocalStart(utcMillis: Long): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
        return Calendar.getInstance().apply {
            clear()
            set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    private fun applyDateFilter(start: Long, end: Long) {
        dateFilterActive = true
        val fmt = SimpleDateFormat("dd MMM", Locale.getDefault())
        binding.chipActiveFilter.text = "${fmt.format(Date(start))} – ${fmt.format(Date(end))}"
        binding.chipActiveFilter.visibility = android.view.View.VISIBLE
        showSource(viewModel.getExpensesByDateRange(start, end))
    }

    /**
     * Shows exactly one data source at a time. Previously every filter change added another
     * observer, so stale category/date results kept overwriting the list.
     */
    private fun showSource(source: LiveData<List<Expense>>) {
        activeSource?.removeObserver(listObserver)
        activeSource = source
        source.observe(viewLifecycleOwner, listObserver)
    }

    private fun clearDateFilter() {
        dateFilterActive = false
        binding.chipActiveFilter.visibility = android.view.View.GONE
        observeExpenses()
    }

    private fun loadNativeAd() {
        nativeAdManager = NativeAdManager(requireContext())
        // Remove the ad immediately if the user upgrades to Pro while this screen is alive.
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                PremiumManager.isPremium.collect { premium ->
                    if (premium) {
                        binding.nativeAdContainer.removeAllViews()
                        binding.nativeAdContainer.visibility = View.GONE
                    }
                }
            }
        }
        nativeAdManager.loadAd { adView ->
            if (_binding != null && !PremiumManager.isPremiumNow()) {
                binding.nativeAdContainer.removeAllViews()
                binding.nativeAdContainer.addView(adView)
                binding.nativeAdContainer.visibility = android.view.View.VISIBLE
            }
        }
    }

    private fun setupAdapter() {
        adapter = ExpenseAdapter(
            onEdit = { expense ->
                val bundle = Bundle().apply { putLong("expenseId", expense.id) }
                findNavController().navigate(R.id.action_history_to_addExpense, bundle)
            },
            onDelete = { expense -> confirmDelete(expense) }
        )
        binding.rvExpenses.apply {
            adapter = this@HistoryFragment.adapter
            layoutManager = androidx.recyclerview.widget.LinearLayoutManager(requireContext())
        }
        adapter.attachSwipeToDelete(binding.rvExpenses)
    }

    private fun confirmDelete(expense: Expense) {
        lastDeleted = expense
        viewModel.delete(expense)
        Snackbar.make(binding.root, "Expense deleted", Snackbar.LENGTH_LONG)
            .setAction("UNDO") {
                lastDeleted?.let { viewModel.insert(it) }
            }
            .setAnchorView(binding.root)
            .show()
    }

    private fun setupSearch() {
        binding.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?) = false
            override fun onQueryTextChange(newText: String?): Boolean {
                viewModel.setSearchQuery(newText ?: "")
                return true
            }
        })
    }

    private fun setupCategoryFilter() {
        binding.chipAll.isChecked = true
        binding.chipGroupFilter.setOnCheckedStateChangeListener { group, checkedIds ->
            when {
                checkedIds.isEmpty() || checkedIds.contains(R.id.chipAll) -> viewModel.setSearchQuery("")
                else -> {
                    val chip = group.findViewById<com.google.android.material.chip.Chip>(checkedIds.first())
                    showSource(viewModel.getExpensesByCategory(chip.text.toString()))
                }
            }
        }
    }

    private fun observeExpenses() {
        showSource(viewModel.filteredExpenses)
    }

    private fun updateList(expenses: List<Expense>) {
        adapter.submitList(expenses)
        binding.emptyState.visibility = if (expenses.isEmpty()) View.VISIBLE else View.GONE
        binding.rvExpenses.visibility = if (expenses.isEmpty()) View.GONE else View.VISIBLE
    }

    override fun onResume() {
        super.onResume()
        FirebaseHelper.logScreenView("History")
    }

    override fun onDestroyView() {
        activeSource?.removeObserver(listObserver)
        activeSource = null
        nativeAdManager.destroy()
        super.onDestroyView()
        _binding = null
    }
}
