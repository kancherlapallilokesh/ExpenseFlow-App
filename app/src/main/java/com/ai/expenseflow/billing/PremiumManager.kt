package com.ai.expenseflow.billing

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.ai.expenseflow.utils.FirebaseHelper
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.TimeUnit

/** Everything the UI needs to describe the subscription offer. All values come from Google Play. */
data class ProPlan(
    /** Localised price string from Play, e.g. "₹299.00". */
    val price: String,
    /** Human readable billing period, e.g. "month" or "year". */
    val period: String,
    /** Free-trial description, e.g. "7 days", or null when no trial is offered. */
    val trial: String?
)

/** Connection / catalogue state of the billing layer. */
enum class BillingStatus {
    /** Connecting to Play or loading the product. */
    LOADING,
    /** Product loaded; purchase can be started. */
    READY,
    /** Play Store / Billing is not available on this device or account. */
    UNAVAILABLE,
    /** Billing works but the subscription product could not be found (not configured / not published). */
    PRODUCT_MISSING
}

/**
 * Single source of truth for the ExpenseFlow Pro subscription (ad-free + Pro access)
 * using Google Play Billing.
 *
 * The price and billing period are configured in Play Console, never in code:
 * create a subscription with id [PRODUCT_ID] and one base plan priced at ₹299.
 *
 * Entitlement is derived from the purchases Play reports. It is cached locally so ads stay
 * hidden while offline, but the cache expires after [CACHE_GRACE_MS] without a successful
 * verification with Play.
 */
object PremiumManager {

    /** Subscription product id — must match the one created in Play Console. */
    const val PRODUCT_ID = "expenseflow_pro"

    private const val TAG = "PremiumManager"
    private const val PREFS = "premium_prefs"
    private const val KEY_PREMIUM = "is_premium"
    private const val KEY_VERIFIED_AT = "verified_at"
    private val CACHE_GRACE_MS = TimeUnit.DAYS.toMillis(7)
    private const val MAX_RECONNECT_ATTEMPTS = 5

    private lateinit var appContext: Context
    private var billingClient: BillingClient? = null
    private var productDetails: ProductDetails? = null
    private var isConnecting = false
    private var reconnectAttempt = 0
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _isPremium = MutableStateFlow(false)
    val isPremium: StateFlow<Boolean> = _isPremium.asStateFlow()

    private val _status = MutableStateFlow(BillingStatus.LOADING)
    val status: StateFlow<BillingStatus> = _status.asStateFlow()

    private val _plan = MutableStateFlow<ProPlan?>(null)
    val plan: StateFlow<ProPlan?> = _plan.asStateFlow()

    private val _events = MutableSharedFlow<String>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    /** One-shot, user-facing messages (purchase result, errors). */
    val events: SharedFlow<String> = _events.asSharedFlow()

    fun isPremiumNow(): Boolean = _isPremium.value

    private val purchasesListener = PurchasesUpdatedListener { result, purchases ->
        when (result.responseCode) {
            BillingResponseCode.OK -> purchases?.forEach(::handlePurchase)
            BillingResponseCode.USER_CANCELED -> _events.tryEmit("Purchase cancelled")
            BillingResponseCode.ITEM_ALREADY_OWNED -> {
                _events.tryEmit("You already have ExpenseFlow Pro. Restoring…")
                refreshPurchases()
            }
            BillingResponseCode.NETWORK_ERROR, BillingResponseCode.SERVICE_UNAVAILABLE ->
                _events.tryEmit("Can't reach Google Play. Check your connection and try again.")
            else -> {
                Log.w(TAG, "Purchase failed: ${result.responseCode} ${result.debugMessage}")
                FirebaseHelper.recordNonFatalError(TAG, "purchase failed ${result.responseCode}")
                _events.tryEmit("Purchase failed. You have not been charged. Please try again.")
            }
        }
    }

    // ─────────────────────────────── Setup ───────────────────────────────

    /** Call once from [android.app.Application.onCreate]. */
    fun init(context: Context) {
        if (billingClient != null) return
        appContext = context.applicationContext

        // Show the cached entitlement immediately so Pro users never see ads flash on launch,
        // but only if it was verified with Play recently.
        val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val verifiedAt = prefs.getLong(KEY_VERIFIED_AT, 0L)
        val cacheValid = System.currentTimeMillis() - verifiedAt in 0..CACHE_GRACE_MS
        _isPremium.value = prefs.getBoolean(KEY_PREMIUM, false) && cacheValid

        billingClient = BillingClient.newBuilder(appContext)
            .setListener(purchasesListener)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .build()
        connect()
    }

    private fun connect() {
        val client = billingClient ?: return
        if (client.isReady || isConnecting) return
        isConnecting = true
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                isConnecting = false
                if (result.responseCode == BillingResponseCode.OK) {
                    reconnectAttempt = 0
                    queryProductDetails()
                    refreshPurchases()
                } else {
                    Log.w(TAG, "Billing setup failed: ${result.responseCode} ${result.debugMessage}")
                    val retryable = result.responseCode == BillingResponseCode.SERVICE_UNAVAILABLE ||
                        result.responseCode == BillingResponseCode.SERVICE_DISCONNECTED ||
                        result.responseCode == BillingResponseCode.ERROR
                    if (retryable && scheduleReconnect()) return
                    _status.value = BillingStatus.UNAVAILABLE
                }
            }

            override fun onBillingServiceDisconnected() {
                isConnecting = false
                scheduleReconnect()
            }
        })
    }

    /** Exponential back-off reconnect. Returns false once attempts are exhausted. */
    private fun scheduleReconnect(): Boolean {
        if (reconnectAttempt >= MAX_RECONNECT_ATTEMPTS) return false
        val delayMs = 1_000L shl reconnectAttempt++
        mainHandler.postDelayed({ connect() }, delayMs)
        return true
    }

    /** Re-establishes billing after a failure; safe to call from a "Retry" button. */
    fun retry() {
        reconnectAttempt = 0
        _status.value = BillingStatus.LOADING
        val client = billingClient
        if (client != null && client.isReady) {
            queryProductDetails()
            refreshPurchases()
        } else {
            connect()
        }
    }

    // ───────────────────────── Product catalogue ─────────────────────────

    private fun queryProductDetails() {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                )
            ).build()

        billingClient?.queryProductDetailsAsync(params) { result, details ->
            if (result.responseCode != BillingResponseCode.OK) {
                Log.w(TAG, "queryProductDetails failed: ${result.responseCode} ${result.debugMessage}")
                _status.value = BillingStatus.UNAVAILABLE
                return@queryProductDetailsAsync
            }
            val product = details.firstOrNull()
            val offer = product?.subscriptionOfferDetails?.firstOrNull()
            if (product == null || offer == null) {
                productDetails = null
                _plan.value = null
                _status.value = BillingStatus.PRODUCT_MISSING
                return@queryProductDetailsAsync
            }
            productDetails = product
            val phases = offer.pricingPhases.pricingPhaseList
            val recurring = phases.last()
            val trialPhase = phases.firstOrNull { it.priceAmountMicros == 0L }
            _plan.value = ProPlan(
                price = recurring.formattedPrice,
                period = periodLabel(recurring.billingPeriod),
                trial = trialPhase?.let { durationLabel(it.billingPeriod) }
            )
            _status.value = BillingStatus.READY
        }
    }

    // ───────────────────────────── Entitlement ─────────────────────────────

    /** Re-checks active purchases with Play. Also serves as "Restore purchase". */
    fun refreshPurchases() {
        val client = billingClient ?: return
        if (!client.isReady) { connect(); return }
        client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        ) { result, purchases ->
            // Never revoke entitlement because of a failed query.
            if (result.responseCode != BillingResponseCode.OK) return@queryPurchasesAsync
            val active = purchases.filter {
                it.products.contains(PRODUCT_ID) && it.purchaseState == Purchase.PurchaseState.PURCHASED
            }
            active.forEach(::handlePurchase)
            if (active.isEmpty()) setPremium(false)
            else markVerified()
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        if (!purchase.products.contains(PRODUCT_ID)) return
        when (purchase.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> {
                val wasPremium = _isPremium.value
                setPremium(true)
                if (!purchase.isAcknowledged) {
                    // Unacknowledged purchases are refunded by Google after 3 days.
                    val ack = AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken).build()
                    billingClient?.acknowledgePurchase(ack) { r ->
                        if (r.responseCode == BillingResponseCode.OK) {
                            FirebaseHelper.logSubscriptionStarted()
                            _events.tryEmit("Welcome to ExpenseFlow Pro! 🎉")
                        } else {
                            Log.w(TAG, "Acknowledge failed: ${r.responseCode} ${r.debugMessage}")
                            FirebaseHelper.recordNonFatalError(TAG, "acknowledge failed ${r.responseCode}")
                        }
                    }
                } else if (!wasPremium) {
                    _events.tryEmit("ExpenseFlow Pro restored 🎉")
                }
            }
            Purchase.PurchaseState.PENDING ->
                _events.tryEmit("Payment pending. Pro will unlock automatically once it completes.")
            else -> Unit
        }
    }

    private fun setPremium(value: Boolean) {
        _isPremium.value = value
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_PREMIUM, value)
            .putLong(KEY_VERIFIED_AT, System.currentTimeMillis())
            .apply()
    }

    private fun markVerified() {
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong(KEY_VERIFIED_AT, System.currentTimeMillis()).apply()
    }

    // ─────────────────────────────── Purchase ───────────────────────────────

    fun launchPurchase(activity: Activity) {
        val client = billingClient
        val details = productDetails
        val offerToken = details?.subscriptionOfferDetails?.firstOrNull()?.offerToken
        if (client == null || !client.isReady || details == null || offerToken == null) {
            _events.tryEmit("Google Play isn't ready yet. Please try again in a moment.")
            retry()
            return
        }
        val flow = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .setOfferToken(offerToken)
                        .build()
                )
            ).build()
        FirebaseHelper.logSubscriptionFlowOpened()
        val result = client.launchBillingFlow(activity, flow)
        if (result.responseCode != BillingResponseCode.OK) {
            Log.w(TAG, "launchBillingFlow failed: ${result.responseCode} ${result.debugMessage}")
            _events.tryEmit("Couldn't open Google Play checkout. Please try again.")
        }
    }

    // ─────────────────────────────── Formatting ───────────────────────────────

    /** "P1M" → "month", "P1Y" → "year", "P3M" → "3 months", "P1W" → "week". */
    private fun periodLabel(iso: String): String {
        val m = Regex("P(?:(\\d+)Y)?(?:(\\d+)M)?(?:(\\d+)W)?(?:(\\d+)D)?").matchEntire(iso)
            ?: return "period"
        val (y, mo, w, d) = m.destructured
        return when {
            y.isNotEmpty() -> if (y == "1") "year" else "$y years"
            mo.isNotEmpty() -> if (mo == "1") "month" else "$mo months"
            w.isNotEmpty() -> if (w == "1") "week" else "$w weeks"
            d.isNotEmpty() -> if (d == "1") "day" else "$d days"
            else -> "period"
        }
    }

    /** "P7D" → "7 days", "P1M" → "1 month". */
    private fun durationLabel(iso: String): String {
        val label = periodLabel(iso)
        return if (label.first().isDigit()) label else "1 $label"
    }
}
