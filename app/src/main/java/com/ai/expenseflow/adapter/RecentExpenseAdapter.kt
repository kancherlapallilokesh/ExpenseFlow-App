package com.ai.expenseflow.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ai.expenseflow.data.model.Expense
import com.ai.expenseflow.databinding.ItemRecentExpenseBinding
import com.ai.expenseflow.utils.CategoryUtils
import com.ai.expenseflow.utils.CurrencyUtils
import com.ai.expenseflow.utils.DateUtils

class RecentExpenseAdapter(
    private val onClick: (Expense) -> Unit
) : ListAdapter<Expense, RecentExpenseAdapter.ViewHolder>(DIFF) {

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<Expense>() {
            override fun areItemsTheSame(old: Expense, new: Expense) = old.id == new.id
            override fun areContentsTheSame(old: Expense, new: Expense) = old == new
        }
    }

    inner class ViewHolder(private val b: ItemRecentExpenseBinding) :
        RecyclerView.ViewHolder(b.root) {
        fun bind(expense: Expense) {
            b.tvTitle.text = expense.title
            b.tvAmount.text = CurrencyUtils.format(expense.amount)
            b.tvDate.text = DateUtils.formatShort(expense.date)
            b.tvCategory.text = expense.category
            b.ivIcon.setImageResource(CategoryUtils.getIcon(expense.category))
            b.ivIcon.setColorFilter(CategoryUtils.getColor(expense.category))
            b.root.setOnClickListener { onClick(expense) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemRecentExpenseBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))
}
