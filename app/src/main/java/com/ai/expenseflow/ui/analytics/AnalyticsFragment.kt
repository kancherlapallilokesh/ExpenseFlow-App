package com.ai.expenseflow.ui.analytics

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.ai.expenseflow.databinding.FragmentAnalyticsBinding
import com.ai.expenseflow.utils.CategoryUtils
import com.ai.expenseflow.utils.DateUtils
import com.ai.expenseflow.utils.FirebaseHelper
import com.ai.expenseflow.viewmodel.ExpenseViewModel
import com.github.mikephil.charting.animation.Easing
import com.github.mikephil.charting.components.Legend
import com.github.mikephil.charting.data.*
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.PercentFormatter
import kotlinx.coroutines.launch

class AnalyticsFragment : Fragment() {

    private var _binding: FragmentAnalyticsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ExpenseViewModel by activityViewModels(
        factoryProducer = { ExpenseViewModel.factory(requireActivity().application) }
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAnalyticsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupPieChart()
        setupBarChart()
        observeData()
    }

    private fun setupPieChart() {
        binding.pieChart.apply {
            setUsePercentValues(true)
            description.isEnabled = false
            isDrawHoleEnabled = true
            setHoleColor(Color.TRANSPARENT)
            holeRadius = 58f
            transparentCircleRadius = 61f
            setDrawCenterText(true)
            centerText = "Categories"
            setCenterTextColor(Color.WHITE)
            setCenterTextSize(14f)
            setEntryLabelColor(Color.WHITE)
            legend.apply {
                isEnabled = true
                textColor = Color.WHITE
                verticalAlignment = Legend.LegendVerticalAlignment.BOTTOM
                horizontalAlignment = Legend.LegendHorizontalAlignment.CENTER
                orientation = Legend.LegendOrientation.HORIZONTAL
                setDrawInside(false)
            }
        }
    }

    private fun setupBarChart() {
        binding.barChart.apply {
            description.isEnabled = false
            setDrawGridBackground(false)
            axisRight.isEnabled = false
            xAxis.apply {
                textColor = Color.WHITE
                position = com.github.mikephil.charting.components.XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
            }
            axisLeft.apply {
                textColor = Color.WHITE
                setDrawGridLines(true)
                gridColor = Color.argb(50, 255, 255, 255)
            }
            legend.textColor = Color.WHITE
        }
    }

    private fun observeData() {
        viewModel.monthlyCategoryTotals.observe(viewLifecycleOwner) { totals ->
            if (totals.isNotEmpty()) {
                val entries = totals.map { PieEntry(it.total.toFloat(), it.category) }
                val colors = totals.map { CategoryUtils.getColor(it.category) }
                val dataSet = PieDataSet(entries, "").apply {
                    this.colors = colors
                    valueTextColor = Color.WHITE
                    valueTextSize = 11f
                    valueFormatter = PercentFormatter(binding.pieChart)
                }
                binding.pieChart.data = PieData(dataSet)
                binding.pieChart.animateY(1000, Easing.EaseInOutQuad)
                binding.pieChart.invalidate()
            } else {
                // e.g. after "Clear All Data" — don't leave the previous month's chart on screen
                binding.pieChart.clear()
            }
        }

        loadMonthlyTrend()
    }

    private fun loadMonthlyTrend() {
        val labels = DateUtils.getLast6MonthsLabels()
        val ranges = DateUtils.getLast6MonthsRanges()
        val monthlyAmounts = FloatArray(6)
        val loadedMonths = BooleanArray(6)

        ranges.forEachIndexed { index, range ->
            viewModel.getMonthlyExpensesList(range.first, range.second)
                .observe(viewLifecycleOwner) { expenses ->
                    monthlyAmounts[index] = expenses.sumOf { it.amount }.toFloat()
                    loadedMonths[index] = true
                    // Redraw on every change once all six months have reported at least once
                    // (previously `loaded == 6` made the chart update only a single time).
                    if (loadedMonths.all { it }) updateBarChart(labels, monthlyAmounts)
                }
        }
    }

    private fun updateBarChart(labels: List<String>, amounts: FloatArray) {
        val entries = amounts.mapIndexed { i, v -> BarEntry(i.toFloat(), v) }
        val dataSet = BarDataSet(entries, "Monthly Expenses").apply {
            colors = listOf(0xFF7C4DFF.toInt(), 0xFF9C6FFF.toInt(), 0xFF03DAC5.toInt(),
                0xFF5C6BC0.toInt(), 0xFFEF9A9A.toInt(), 0xFF80CBC4.toInt())
            valueTextColor = Color.WHITE
            valueTextSize = 10f
        }
        binding.barChart.xAxis.valueFormatter = IndexAxisValueFormatter(labels)
        binding.barChart.data = BarData(dataSet).apply { barWidth = 0.6f }
        binding.barChart.animateY(1000)
        binding.barChart.invalidate()
    }

    override fun onResume() {
        super.onResume()
        FirebaseHelper.logScreenView("Analytics")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
