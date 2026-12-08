package com.ai.expenseflow.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.ai.expenseflow.billing.PremiumManager
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

class InterstitialAdManager(private val context: Context) {

    private var interstitialAd: InterstitialAd? = null
    private var isLoading = false
    private var saveCounter = 0

    init {
        loadAd()
    }

    private fun loadAd() {
        if (PremiumManager.isPremiumNow() || isLoading || interstitialAd != null) return
        isLoading = true
        InterstitialAd.load(
            context,
            AdConstants.INTERSTITIAL_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    isLoading = false
                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdDismissedFullScreenContent() {
                            interstitialAd = null
                            loadAd()
                        }
                        override fun onAdFailedToShowFullScreenContent(error: AdError) {
                            interstitialAd = null
                            loadAd()
                        }
                    }
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    isLoading = false
                    Log.w("InterstitialAd", "Failed to load: ${error.message}")
                }
            }
        )
    }

    fun onExpenseSaved(activity: Activity) {
        if (PremiumManager.isPremiumNow()) return
        saveCounter++
        if (saveCounter >= AdConstants.INTERSTITIAL_FREQUENCY) {
            if (interstitialAd != null) {
                interstitialAd?.show(activity)
                saveCounter = 0
            } else {
                saveCounter = 0
                loadAd()
            }
        }
    }
}
