package com.ai.expenseflow.ui.dashboard

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.widget.EditText
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.ai.expenseflow.billing.PremiumManager
import kotlinx.coroutines.launch
import com.ai.expenseflow.R
import com.ai.expenseflow.adapter.RecentExpenseAdapter
import com.ai.expenseflow.ads.AdConstants
import com.ai.expenseflow.databinding.FragmentDashboardBinding
import com.ai.expenseflow.utils.Constants
import com.ai.expenseflow.utils.CurrencyUtils
import com.ai.expenseflow.utils.DateUtils
import com.ai.expenseflow.utils.FirebaseHelper
import com.ai.expenseflow.viewmodel.ExpenseViewModel
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class DashboardFragment : Fragment() {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ExpenseViewModel by activityViewModels(
        factoryProducer = { ExpenseViewModel.factory(requireActivity().application) }
    )
    private lateinit var recentAdapter: RecentExpenseAdapter
    private var adView: AdView? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        observeData()
        setupClickListeners()
        animateCards()
        loadBannerAd()
        binding.tvMonthYear.text = DateUtils.formatMonthYear(System.currentTimeMillis())
        binding.cardGoal.visibility = View.VISIBLE
        binding.btnEditGoal.setOnClickListener { showGoalDialog() }
    }

    private fun getGoal(): Double =
        requireContext().getSharedPreferences(Constants.GOAL_PREFS, Context.MODE_PRIVATE)
            .getFloat(Constants.PREF_MONTHLY_GOAL, 0f).toDouble()

    private fun saveGoal(amount: Double) {
        requireContext().getSharedPreferences(Constants.GOAL_PREFS, Context.MODE_PRIVATE)
            .edit().putFloat(Constants.PREF_MONTHLY_GOAL, amount.toFloat()).apply()
    }

    private fun refreshGoalCard(spent: Double) {
        val goal = getGoal()
        if (goal <= 0.0) {
            binding.progressGoal.progress = 0
            binding.tvGoalSpent.text = "Tap ✏ to set a monthly spending goal"
            binding.tvGoalLimit.visibility = View.GONE
        } else {
            val pct = ((spent / goal) * 100.0).coerceIn(0.0, 100.0).toInt()
            binding.progressGoal.progress = pct
            binding.tvGoalSpent.text = "${Constants.CURRENCY_SYMBOL}${CurrencyUtils.formatCompact(spent)} spent"
            binding.tvGoalLimit.text = "of ${Constants.CURRENCY_SYMBOL}${CurrencyUtils.formatCompact(goal)}"
            binding.tvGoalLimit.visibility = View.VISIBLE
            val tint = when {
                pct >= 100 -> Color.parseColor("#FF5252")
                pct >= 80  -> Color.parseColor("#FFA726")
                else       -> requireContext().getColor(R.color.primary)
            }
            binding.progressGoal.progressTintList = ColorStateList.valueOf(tint)
        }
    }

    private fun showGoalDialog() {
        val currentGoal = getGoal()
        val input = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            hint = "e.g. 20000"
            setPadding(64, 48, 64, 48)
            textSize = 16f
            if (currentGoal > 0) setText(currentGoal.toLong().toString())
        }
        val builder = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Set Monthly Spending Goal")
            .setMessage("You'll see a live progress bar on your dashboard.")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val amount = input.text?.toString()?.toDoubleOrNull()
                if (amount != null && amount > 0) {
                    saveGoal(amount)
                    refreshGoalCard(viewModel.monthlyExpenses.value ?: 0.0)
                }
            }
            .setNegativeButton("Cancel", null)
        if (currentGoal > 0) {
            builder.setNeutralButton("Remove") { _, _ ->
                saveGoal(0.0)
                refreshGoalCard(viewModel.monthlyExpenses.value ?: 0.0)
            }
        }
        builder.show()
    }

    private fun loadBannerAd() {
        // Tear the banner down immediately if the user upgrades to Pro while this screen is alive.
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                PremiumManager.isPremium.collect { premium ->
                    if (premium) {
                        adView?.destroy()
                        adView = null
                        binding.bannerAdContainer.removeAllViews()
                        binding.bannerAdContainer.visibility = View.GONE
                    }
                }
            }
        }
        if (PremiumManager.isPremiumNow()) return
        adView = AdView(requireContext()).apply {
            adUnitId = AdConstants.BANNER_ID
            setAdSize(AdSize.BANNER)
            adListener = object : com.google.android.gms.ads.AdListener() {
                override fun onAdLoaded() {
                    binding.bannerAdContainer.visibility = View.VISIBLE
                }
            }
        }
        binding.bannerAdContainer.addView(adView)
        adView?.loadAd(AdRequest.Builder().build())
    }

    private fun setupRecyclerView() {
        recentAdapter = RecentExpenseAdapter { expense ->
            val bundle = Bundle().apply { putLong("expenseId", expense.id) }
            findNavController().navigate(R.id.action_dashboard_to_addExpense, bundle)
        }
        binding.rvRecentExpenses.apply {
            adapter = recentAdapter
            layoutManager = androidx.recyclerview.widget.LinearLayoutManager(requireContext())
        }
    }

    private fun observeData() {
        viewModel.totalExpenses.observe(viewLifecycleOwner) {
            binding.tvTotalAmount.text = CurrencyUtils.format(it ?: 0.0)
        }
        viewModel.todayExpenses.observe(viewLifecycleOwner) {
            binding.tvTodayAmount.text = CurrencyUtils.format(it ?: 0.0)
        }
        viewModel.weeklyExpenses.observe(viewLifecycleOwner) {
            binding.tvWeeklyAmount.text = CurrencyUtils.format(it ?: 0.0)
        }
        viewModel.monthlyExpenses.observe(viewLifecycleOwner) {
            binding.tvMonthlyAmount.text = CurrencyUtils.format(it ?: 0.0)
            refreshGoalCard(it ?: 0.0)
        }
        viewModel.recentExpenses.observe(viewLifecycleOwner) { expenses ->
            recentAdapter.submitList(expenses)
            binding.emptyRecentState.visibility = if (expenses.isEmpty()) View.VISIBLE else View.GONE
            binding.rvRecentExpenses.visibility = if (expenses.isEmpty()) View.GONE else View.VISIBLE
        }
        viewModel.monthlyCategoryTotals.observe(viewLifecycleOwner) { totals ->
            if (totals.isNotEmpty()) {
                binding.tvTopCategory.text = totals.first().category
                binding.tvTopCategoryAmount.text = CurrencyUtils.format(totals.first().total)
                FirebaseHelper.setUserProperties(
                    monthlySpend = viewModel.monthlyExpenses.value ?: 0.0,
                    primaryCategory = totals.first().category,
                    expenseCount = viewModel.allExpenses.value?.size ?: 0
                )
                val total = totals.sumOf { it.total }
                if (total > 0) {
                    val pct = (totals.first().total / total * 100).toInt()
                    binding.tvTopCategoryPct.text = "${totals.first().category} $pct%"
                }
            }
            updateInsights(
                viewModel.monthlyExpenses.value ?: 0.0,
                viewModel.lastMonthExpenses.value ?: 0.0
            )
        }
        viewModel.monthlyExpenses.observe(viewLifecycleOwner) { monthly ->
            updateInsights(monthly ?: 0.0, viewModel.lastMonthExpenses.value ?: 0.0)
        }
        viewModel.lastMonthExpenses.observe(viewLifecycleOwner) { last ->
            updateInsights(viewModel.monthlyExpenses.value ?: 0.0, last ?: 0.0)
        }
    }

    private fun updateInsights(monthly: Double, lastMonth: Double) {
        val days = DateUtils.getDaysElapsedInMonth().coerceAtLeast(1)
        binding.tvDailyAvg.text = CurrencyUtils.formatCompact(monthly / days)
        if (lastMonth > 0) {
            val delta = ((monthly - lastMonth) / lastMonth * 100).toInt()
            binding.tvVsLastMonth.text = if (delta >= 0) "+$delta%" else "$delta%"
            binding.tvVsLastMonth.setTextColor(
                if (delta > 10) Color.parseColor("#FF5252")
                else if (delta < 0) Color.parseColor("#69F0AE")
                else Color.WHITE
            )
        } else {
            binding.tvVsLastMonth.text = "New"
        }
    }

    private fun setupClickListeners() {
        binding.fabAddExpense.setOnClickListener {
            findNavController().navigate(R.id.action_dashboard_to_addExpense)
        }
        binding.btnViewAll.setOnClickListener {
            findNavController().navigate(R.id.action_dashboard_to_history)
        }
    }

    private fun animateCards() {
        val slideIn = AnimationUtils.loadAnimation(requireContext(), R.anim.slide_in_bottom)
        binding.cardTotal.startAnimation(slideIn)
        binding.cardToday.startAnimation(AnimationUtils.loadAnimation(requireContext(), R.anim.slide_in_bottom))
        binding.cardWeekly.startAnimation(AnimationUtils.loadAnimation(requireContext(), R.anim.slide_in_bottom))
        binding.cardMonthly.startAnimation(AnimationUtils.loadAnimation(requireContext(), R.anim.slide_in_bottom))
    }

    override fun onResume() {
        super.onResume()
        adView?.resume()
        FirebaseHelper.logScreenView("Dashboard")
    }

    override fun onPause() {
        adView?.pause()
        super.onPause()
    }

    override fun onDestroyView() {
        adView?.destroy()
        adView = null
        super.onDestroyView()
        _binding = null
    }
}
