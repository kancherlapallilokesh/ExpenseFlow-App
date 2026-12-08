package com.ai.expenseflow.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ai.expenseflow.R
import com.ai.expenseflow.data.model.Expense
import com.ai.expenseflow.databinding.ItemExpenseBinding
import com.ai.expenseflow.utils.CategoryUtils
import com.ai.expenseflow.utils.CurrencyUtils
import com.ai.expenseflow.utils.DateUtils

class ExpenseAdapter(
    private val onEdit: (Expense) -> Unit,
    private val onDelete: (Expense) -> Unit
) : ListAdapter<Expense, ExpenseAdapter.ExpenseViewHolder>(DIFF_CALLBACK) {

    companion object {
        val DIFF_CALLBACK = object : DiffUtil.ItemCallback<Expense>() {
            override fun areItemsTheSame(old: Expense, new: Expense) = old.id == new.id
            override fun areContentsTheSame(old: Expense, new: Expense) = old == new
        }
    }

    inner class ExpenseViewHolder(private val binding: ItemExpenseBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(expense: Expense) {
            binding.apply {
                tvTitle.text = expense.title
                tvAmount.text = CurrencyUtils.format(expense.amount)
                tvCategory.text = expense.category
                tvDate.text = DateUtils.format(expense.date)
                ivCategoryIcon.setImageResource(CategoryUtils.getIcon(expense.category))
                ivCategoryIcon.setColorFilter(CategoryUtils.getColor(expense.category))
                cardCategory.setCardBackgroundColor(
                    CategoryUtils.getColor(expense.category) and 0x33FFFFFF or 0x1A000000
                )
                root.setOnClickListener { onEdit(expense) }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ExpenseViewHolder {
        val binding = ItemExpenseBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ExpenseViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ExpenseViewHolder, position: Int) =
        holder.bind(getItem(position))

    fun getItemAt(position: Int): Expense = getItem(position)

    fun attachSwipeToDelete(recyclerView: RecyclerView) {
        val swipe = object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT) {
            override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder) = false
            override fun onSwiped(vh: RecyclerView.ViewHolder, direction: Int) {
                onDelete(getItem(vh.bindingAdapterPosition))
            }
        }
        ItemTouchHelper(swipe).attachToRecyclerView(recyclerView)
    }
}
