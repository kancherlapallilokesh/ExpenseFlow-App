package com.ai.expenseflow.utils

import com.ai.expenseflow.R

object CategoryUtils {

    fun getIcon(category: String): Int = when (category) {
        "Food" -> R.drawable.ic_category_food
        "Travel" -> R.drawable.ic_category_travel
        "Shopping" -> R.drawable.ic_category_shopping
        "Fuel" -> R.drawable.ic_category_fuel
        "Health" -> R.drawable.ic_category_health
        "Education" -> R.drawable.ic_category_education
        "Bills" -> R.drawable.ic_category_bills
        "Entertainment" -> R.drawable.ic_category_entertainment
        else -> R.drawable.ic_category_others
    }

    fun getColor(category: String): Int = when (category) {
        "Food" -> 0xFFFF6B6B.toInt()
        "Travel" -> 0xFF4ECDC4.toInt()
        "Shopping" -> 0xFFFFE66D.toInt()
        "Fuel" -> 0xFFFF8B94.toInt()
        "Health" -> 0xFF6BCB77.toInt()
        "Education" -> 0xFF4D96FF.toInt()
        "Bills" -> 0xFFFF9F43.toInt()
        "Entertainment" -> 0xFFA29BFE.toInt()
        else -> 0xFF636E72.toInt()
    }

    fun getColorRes(category: String): Int = when (category) {
        "Food" -> R.color.cat_food
        "Travel" -> R.color.cat_travel
        "Shopping" -> R.color.cat_shopping
        "Fuel" -> R.color.cat_fuel
        "Health" -> R.color.cat_health
        "Education" -> R.color.cat_education
        "Bills" -> R.color.cat_bills
        "Entertainment" -> R.color.cat_entertainment
        else -> R.color.cat_others
    }
}
