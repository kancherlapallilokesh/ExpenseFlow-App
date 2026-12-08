package com.ai.expenseflow.utils

object Constants {
    const val NOTIFICATION_CHANNEL_ID = "expense_reminder_channel"
    const val FCM_CHANNEL_ID = "fcm_push_channel"
    const val NOTIFICATION_ID = 1001
    const val FCM_NOTIFICATION_ID = 1002
    const val REMINDER_HOUR = 20
    const val REMINDER_MINUTE = 0
    const val THEME_PREFS = "theme_prefs"
    const val PREF_DARK_THEME = "pref_dark_theme"
    const val PREF_REMINDER_ENABLED = "pref_reminder_enabled"
    const val CURRENCY_SYMBOL = "₹"

    const val GOAL_PREFS = "goal_prefs"
    const val PREF_MONTHLY_GOAL = "pref_monthly_goal"

    val CATEGORIES = listOf(
        "Food", "Travel", "Shopping", "Fuel",
        "Health", "Education", "Bills", "Entertainment", "Others"
    )
}
