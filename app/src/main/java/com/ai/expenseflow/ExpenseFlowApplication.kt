package com.ai.expenseflow

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import com.ai.expenseflow.billing.PremiumManager
import com.ai.expenseflow.utils.Constants
import com.ai.expenseflow.utils.FirebaseHelper
import com.ai.expenseflow.utils.NotificationHelper
import com.google.android.gms.ads.MobileAds
import com.google.firebase.messaging.FirebaseMessaging

class ExpenseFlowApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        applyThemeFromPreference()
        NotificationHelper.createNotificationChannel(this)
        NotificationHelper.createFcmChannel(this)
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            FirebaseHelper.updateFcmToken(token)
        }
        // The daily reminder was only scheduled after a reboot; (re)schedule it on every launch.
        // Re-scheduling with the same PendingIntent replaces the existing alarm, so this is idempotent.
        NotificationHelper.scheduleDailyReminder(this)
        PremiumManager.init(this)
        Thread { MobileAds.initialize(this) }.start()
    }

    private fun applyThemeFromPreference() {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
    }
}
