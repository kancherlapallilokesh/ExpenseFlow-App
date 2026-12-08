package com.ai.expenseflow.ads

import android.content.Context
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.RatingBar
import android.widget.TextView
import com.ai.expenseflow.R
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView

class NativeAdManager(private val context: Context) {

    private var nativeAd: NativeAd? = null

    fun loadAd(onLoaded: (NativeAdView) -> Unit) {
        if (com.ai.expenseflow.billing.PremiumManager.isPremiumNow()) return
        val adLoader = AdLoader.Builder(context, AdConstants.NATIVE_ID)
            .forNativeAd { ad ->
                nativeAd = ad
                val adView = LayoutInflater.from(context)
                    .inflate(R.layout.layout_native_ad, null) as NativeAdView
                populateNativeAdView(ad, adView)
                onLoaded(adView)
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w("NativeAd", "Failed to load: ${error.message}")
                }
            })
            .build()

        adLoader.loadAd(AdRequest.Builder().build())
    }

    private fun populateNativeAdView(ad: NativeAd, adView: NativeAdView) {
        adView.headlineView = adView.findViewById(R.id.ad_headline)
        adView.bodyView = adView.findViewById(R.id.ad_body)
        adView.callToActionView = adView.findViewById(R.id.ad_call_to_action)
        adView.iconView = adView.findViewById(R.id.ad_app_icon)
        adView.mediaView = adView.findViewById(R.id.ad_media)
        adView.advertiserView = adView.findViewById(R.id.ad_advertiser)
        adView.starRatingView = adView.findViewById(R.id.ad_stars)

        (adView.headlineView as TextView).text = ad.headline
        adView.mediaView?.mediaContent = ad.mediaContent

        ad.body?.let { (adView.bodyView as TextView).text = it }
            ?: run { adView.bodyView?.visibility = View.GONE }

        ad.callToAction?.let { (adView.callToActionView as TextView).text = it }
            ?: run { adView.callToActionView?.visibility = View.GONE }

        ad.icon?.let { (adView.iconView as ImageView).setImageDrawable(it.drawable) }
            ?: run { adView.iconView?.visibility = View.GONE }

        ad.advertiser?.let { (adView.advertiserView as TextView).text = it }
            ?: run { adView.advertiserView?.visibility = View.GONE }

        ad.starRating?.let { (adView.starRatingView as RatingBar).rating = it.toFloat() }
            ?: run { adView.starRatingView?.visibility = View.GONE }

        adView.setNativeAd(ad)
    }

    fun destroy() {
        nativeAd?.destroy()
        nativeAd = null
    }
}
