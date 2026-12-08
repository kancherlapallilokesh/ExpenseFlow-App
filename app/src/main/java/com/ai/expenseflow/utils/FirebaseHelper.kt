package com.ai.expenseflow.utils

import com.google.firebase.Firebase
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.analytics
import com.google.firebase.analytics.logEvent
import com.google.firebase.crashlytics.crashlytics
import com.google.firebase.messaging.FirebaseMessaging

object FirebaseHelper {

    private val analytics by lazy { Firebase.analytics }
    private val crashlytics by lazy { Firebase.crashlytics }

    // --- FCM token ---

    fun updateFcmToken(token: String) {
        crashlytics.setCustomKey("fcm_token", token)
        analytics.setUserProperty("fcm_registered", "true")
    }

    fun subscribeToTopic(topic: String) {
        FirebaseMessaging.getInstance().subscribeToTopic(topic)
    }

    fun unsubscribeFromTopic(topic: String) {
        FirebaseMessaging.getInstance().unsubscribeFromTopic(topic)
    }

    // --- Screen tracking ---

    fun logScreenView(screenName: String) {
        analytics.logEvent(FirebaseAnalytics.Event.SCREEN_VIEW) {
            param(FirebaseAnalytics.Param.SCREEN_NAME, screenName)
            param(FirebaseAnalytics.Param.SCREEN_CLASS, screenName)
        }
    }

    // --- Expense events ---

    fun logExpenseAdded(category: String, amount: Double) {
        analytics.logEvent("expense_added") {
            param("category", category)
            param(FirebaseAnalytics.Param.VALUE, amount)
            param(FirebaseAnalytics.Param.CURRENCY, "INR")
        }
    }

    fun logExpenseUpdated(category: String) {
        analytics.logEvent("expense_updated") {
            param("category", category)
        }
    }

    fun logExpenseDeleted(category: String) {
        analytics.logEvent("expense_deleted") {
            param("category", category)
        }
    }

    // --- Budget events ---

    fun logBudgetSet(category: String, amount: Double) {
        analytics.logEvent("budget_set") {
            param("category", category)
            param("budget_amount", amount)
        }
    }

    fun logBudgetRemoved(category: String) {
        analytics.logEvent("budget_removed") {
            param("category", category)
        }
    }

    fun logBudgetExceeded(category: String, budgetAmount: Double, spentAmount: Double) {
        analytics.logEvent("budget_exceeded") {
            param("category", category)
            param("budget_amount", budgetAmount)
            param("spent_amount", spentAmount)
        }
    }

    // --- Feature usage events ---

    fun logCsvExported(expenseCount: Int) {
        analytics.logEvent("csv_exported") {
            param("expense_count", expenseCount.toLong())
        }
    }

    fun logRecurringExpenseCreated(interval: String) {
        analytics.logEvent("recurring_expense_set") {
            param("interval", interval)
        }
    }

    fun logSearchUsed(query: String) {
        analytics.logEvent("search_used") {
            param(FirebaseAnalytics.Param.SEARCH_TERM, query)
        }
    }

    // --- Subscription events ---

    fun logPaywallViewed() {
        analytics.logEvent("paywall_viewed") {}
    }

    fun logSubscriptionFlowOpened() {
        analytics.logEvent(FirebaseAnalytics.Event.BEGIN_CHECKOUT) {
            param(FirebaseAnalytics.Param.ITEM_ID, "expenseflow_pro")
        }
    }

    fun logSubscriptionStarted() {
        analytics.logEvent("subscription_started") {
            param(FirebaseAnalytics.Param.ITEM_ID, "expenseflow_pro")
        }
        analytics.setUserProperty("is_pro", "true")
    }

    // --- Push notification events ---

    fun logPushNotificationReceived(type: String) {
        analytics.logEvent("push_notification_received") {
            param("notification_type", type)
        }
    }

    // --- User properties (visible in Analytics audiences) ---

    fun setUserProperties(monthlySpend: Double, primaryCategory: String, expenseCount: Int) {
        analytics.setUserProperty("monthly_spend_range", spendRange(monthlySpend))
        analytics.setUserProperty("primary_category", primaryCategory)
        analytics.setUserProperty("total_expenses_range", countRange(expenseCount))
        crashlytics.setCustomKey("monthly_spend", monthlySpend)
        crashlytics.setCustomKey("primary_category", primaryCategory)
        crashlytics.setCustomKey("expense_count", expenseCount)
    }

    // --- Crashlytics helpers ---

    fun recordNonFatalError(tag: String, message: String) {
        crashlytics.recordException(Exception("[$tag] $message"))
    }

    private fun spendRange(amount: Double) = when {
        amount < 5_000 -> "0-5k"
        amount < 15_000 -> "5k-15k"
        amount < 30_000 -> "15k-30k"
        amount < 60_000 -> "30k-60k"
        else -> "60k+"
    }

    private fun countRange(count: Int) = when {
        count < 10 -> "0-10"
        count < 50 -> "10-50"
        count < 100 -> "50-100"
        else -> "100+"
    }
}
