package com.ai.expenseflow.ads

import com.ai.expenseflow.BuildConfig

object AdConstants {

    val BANNER_ID: String
        get() = if (BuildConfig.DEBUG)
            "ca-app-pub-3940256099942544/6300978111"   // Google test banner
        else
            "ca-app-pub-1401821775026805/8855664371"

    val INTERSTITIAL_ID: String
        get() = if (BuildConfig.DEBUG)
            "ca-app-pub-3940256099942544/1033173712"   // Google test interstitial
        else
            "ca-app-pub-1401821775026805/1304477415"

    val NATIVE_ID: String
        get() = if (BuildConfig.DEBUG)
            "ca-app-pub-3940256099942544/2247696110"   // Google test native
        else
            "ca-app-pub-1401821775026805/7131814316"

    const val INTERSTITIAL_FREQUENCY = 3  // Show interstitial every N expense saves
}
