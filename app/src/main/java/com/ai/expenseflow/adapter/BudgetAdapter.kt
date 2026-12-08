package com.ai.expenseflow.adapter

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ai.expenseflow.databinding.ItemBudgetCategoryBinding
import com.ai.expenseflow.utils.CategoryUtils
import com.ai.expenseflow.utils.CurrencyUtils

data class BudgetItem(
    val category: String,
    val spent: Double,
    val budget: Double?
)

class BudgetAdapter(
    private val onSetBudget: (BudgetItem) -> Unit
) : ListAdapter<BudgetItem, BudgetAdapter.ViewHolder>(DIFF) {

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<BudgetItem>() {
            override fun areItemsTheSame(a: BudgetItem, b: BudgetItem) = a.category == b.category
            override fun areContentsTheSame(a: BudgetItem, b: BudgetItem) = a == b
        }
    }

    inner class ViewHolder(private val binding: ItemBudgetCategoryBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: BudgetItem) {
            binding.apply {
                ivCategoryIcon.setImageResource(CategoryUtils.getIcon(item.category))
                ivCategoryIcon.setColorFilter(CategoryUtils.getColor(item.category))
                tvCategory.text = item.category
                tvSpent.text = "Spent: ${CurrencyUtils.format(item.spent)}"

                val catColor = CategoryUtils.getColor(item.category)
                if (item.budget != null && item.budget > 0) {
                    val pct = ((item.spent / item.budget) * 100).toInt().coerceIn(0, 100)
                    progressBudget.progress = pct
                    tvBudgetLabel.text = "${CurrencyUtils.format(item.spent)} / ${CurrencyUtils.format(item.budget)}  ($pct%)"
                    val tint = when {
                        pct >= 90 -> Color.parseColor("#FF5252")
                        pct >= 70 -> Color.parseColor("#FFD740")
                        else -> Color.parseColor("#69F0AE")
                    }
                    progressBudget.progressTintList = ColorStateList.valueOf(tint)
                } else {
                    progressBudget.progress = 0
                    tvBudgetLabel.text = "Tap pencil to set budget"
                    progressBudget.progressTintList = ColorStateList.valueOf(catColor)
                }

                btnSetBudget.setOnClickListener { onSetBudget(item) }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(
        ItemBudgetCategoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))
}
