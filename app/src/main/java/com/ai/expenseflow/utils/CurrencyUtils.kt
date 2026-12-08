package com.ai.expenseflow.utils

import java.text.NumberFormat
import java.util.Locale

object CurrencyUtils {
    @Suppress("DEPRECATION")
    private val format = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }

    fun format(amount: Double): String = "${Constants.CURRENCY_SYMBOL}${format.format(amount)}"
    fun formatCompact(amount: Double): String {
        return when {
            amount >= 100_000 -> "${Constants.CURRENCY_SYMBOL}${String.format("%.1f", amount / 100_000)}L"
            amount >= 1_000 -> "${Constants.CURRENCY_SYMBOL}${String.format("%.1f", amount / 1_000)}K"
            else -> format(amount)
        }
    }
}
