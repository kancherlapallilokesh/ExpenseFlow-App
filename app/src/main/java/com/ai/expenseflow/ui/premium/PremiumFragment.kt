package com.ai.expenseflow.ui.premium

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.ai.expenseflow.billing.BillingStatus
import com.ai.expenseflow.billing.PremiumManager
import com.ai.expenseflow.databinding.FragmentPremiumBinding
import com.ai.expenseflow.utils.FirebaseHelper
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Paywall / subscription management screen for ExpenseFlow Pro (Google Play Billing). */
class PremiumFragment : Fragment() {

    private var _binding: FragmentPremiumBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPremiumBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        binding.btnSubscribe.setOnClickListener { PremiumManager.launchPurchase(requireActivity()) }
        binding.btnRetry.setOnClickListener { PremiumManager.retry() }
        binding.btnRestore.setOnClickListener {
            PremiumManager.refreshPurchases()
            Snackbar.make(binding.root, "Checking your purchases…", Snackbar.LENGTH_SHORT).show()
        }
        binding.btnManage.setOnClickListener { openManageSubscription() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    combine(
                        PremiumManager.isPremium,
                        PremiumManager.status,
                        PremiumManager.plan
                    ) { premium, status, plan -> Triple(premium, status, plan) }
                        .collect { (premium, status, plan) -> render(premium, status, plan) }
                }
                launch {
                    PremiumManager.events.collect { msg ->
                        Snackbar.make(binding.root, msg, Snackbar.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun render(
        premium: Boolean,
        status: BillingStatus,
        plan: com.ai.expenseflow.billing.ProPlan?
    ) = with(binding) {
        // Pro member view
        activeCard.visibility = if (premium) View.VISIBLE else View.GONE
        btnManage.visibility = if (premium) View.VISIBLE else View.GONE
        btnSubscribe.visibility = if (premium) View.GONE else View.VISIBLE
        btnRestore.visibility = if (premium) View.GONE else View.VISIBLE
        tvLegal.visibility = if (premium) View.GONE else View.VISIBLE
        tvHeroTitle.text = if (premium) "ExpenseFlow Pro" else "Go ad-free with Pro"
        tvHeroSubtitle.text =
            if (premium) "Thanks for being part of the Pro community."
            else "Track your money without interruptions."

        if (premium) {
            progress.visibility = View.GONE
            errorGroup.visibility = View.GONE
            planCard.visibility = View.GONE
            return@with
        }

        progress.visibility = if (status == BillingStatus.LOADING) View.VISIBLE else View.GONE
        errorGroup.visibility =
            if (status == BillingStatus.UNAVAILABLE || status == BillingStatus.PRODUCT_MISSING) View.VISIBLE
            else View.GONE
        tvError.text = when (status) {
            BillingStatus.UNAVAILABLE ->
                "Google Play Billing isn't available right now. Make sure you're signed in to the Play Store and online."
            BillingStatus.PRODUCT_MISSING ->
                "This subscription isn't available at the moment. Please try again later."
            else -> ""
        }

        val ready = status == BillingStatus.READY && plan != null
        planCard.visibility = if (ready) View.VISIBLE else View.GONE
        btnSubscribe.isEnabled = ready
        if (plan != null && ready) {
            tvPlanPrice.text = plan.price
            tvPlanPeriod.text = "per ${plan.period} · cancel anytime"
            if (plan.trial != null) {
                tvTrialBadge.text = "${plan.trial.uppercase()} FREE TRIAL"
                tvTrialBadge.visibility = View.VISIBLE
                btnSubscribe.text = "Start free trial"
            } else {
                tvTrialBadge.visibility = View.GONE
                btnSubscribe.text = "Subscribe · ${plan.price} / ${plan.period}"
            }
        } else {
            btnSubscribe.text = "Subscribe"
        }
    }

    private fun openManageSubscription() {
        val uri = Uri.parse(
            "https://play.google.com/store/account/subscriptions" +
                "?sku=${PremiumManager.PRODUCT_ID}&package=${requireContext().packageName}"
        )
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (e: ActivityNotFoundException) {
            Snackbar.make(binding.root, "Open Google Play → Subscriptions to manage it.", Snackbar.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        FirebaseHelper.logScreenView("Premium")
        FirebaseHelper.logPaywallViewed()
        // Pick up changes made in Play (e.g. after cancelling/subscribing from the Play Store).
        PremiumManager.refreshPurchases()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
