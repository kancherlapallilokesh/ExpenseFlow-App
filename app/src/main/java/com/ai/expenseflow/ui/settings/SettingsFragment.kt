package com.ai.expenseflow.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ScrollView
import android.widget.TextView
import androidx.datastore.preferences.preferencesDataStore
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import kotlinx.coroutines.flow.combine
import com.ai.expenseflow.billing.PremiumManager
import com.ai.expenseflow.databinding.FragmentSettingsBinding
import com.ai.expenseflow.utils.Constants
import com.ai.expenseflow.utils.CurrencyUtils
import com.ai.expenseflow.utils.FirebaseHelper
import com.ai.expenseflow.viewmodel.ExpenseViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

val Context.settingsDataStore by preferencesDataStore(name = "settings")

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ExpenseViewModel by activityViewModels(
        factoryProducer = { ExpenseViewModel.factory(requireActivity().application) }
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        refreshGoalSubtitle()
        setupPro()
        binding.btnSetGoal.setOnClickListener { showGoalDialog() }
        binding.btnNotificationSettings.setOnClickListener { openNotificationSettings() }
        binding.btnRateApp.setOnClickListener { rateApp() }
        binding.btnShareApp.setOnClickListener { shareApp() }
        binding.btnContactUs.setOnClickListener { contactUs() }
        binding.btnClearData.setOnClickListener { confirmClearData() }
        binding.btnAbout.setOnClickListener { showAboutDialog() }
        binding.btnPrivacyPolicy.setOnClickListener { showPrivacyPolicyDialog() }
    }

    private fun setupPro() {
        val openPro = View.OnClickListener {
            findNavController().navigate(com.ai.expenseflow.R.id.action_settings_to_premium)
        }
        binding.btnUpgradePro.setOnClickListener(openPro)
        binding.cardPro.setOnClickListener(openPro)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(PremiumManager.isPremium, PremiumManager.plan) { premium, plan -> premium to plan }
                    .collect { (premium, plan) ->
                        binding.tvProSubtitle.text =
                            if (premium) "You're a Pro member — ads are removed. Thank you!"
                            else "Remove all ads and get Pro access"
                        binding.btnUpgradePro.text = when {
                            premium -> "Manage Pro"
                            plan != null -> "Upgrade to Pro · ${plan.price}/${plan.period}"
                            else -> "Upgrade to Pro"
                        }
                    }
            }
        }
    }

    private fun getGoal(): Double =
        requireContext().getSharedPreferences(Constants.GOAL_PREFS, Context.MODE_PRIVATE)
            .getFloat(Constants.PREF_MONTHLY_GOAL, 0f).toDouble()

    private fun saveGoal(amount: Double) {
        requireContext().getSharedPreferences(Constants.GOAL_PREFS, Context.MODE_PRIVATE)
            .edit().putFloat(Constants.PREF_MONTHLY_GOAL, amount.toFloat()).apply()
    }

    private fun refreshGoalSubtitle() {
        val goal = getGoal()
        binding.tvCurrentGoal.text = if (goal > 0)
            "Current limit: ${Constants.CURRENCY_SYMBOL}${CurrencyUtils.formatCompact(goal)}"
        else "Not set — tap to add a monthly limit"
    }

    private fun showGoalDialog() {
        val currentGoal = getGoal()
        val input = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            hint = "e.g. 20000"
            setPadding(64, 48, 64, 48)
            textSize = 16f
            if (currentGoal > 0) setText(currentGoal.toLong().toString())
        }
        val builder = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Monthly Spending Goal")
            .setMessage("Set the maximum amount you want to spend this month.")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val amount = input.text?.toString()?.toDoubleOrNull()
                if (amount != null && amount > 0) {
                    saveGoal(amount)
                    refreshGoalSubtitle()
                    Snackbar.make(binding.root, "Goal set to ${Constants.CURRENCY_SYMBOL}${CurrencyUtils.formatCompact(amount)}", Snackbar.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
        if (currentGoal > 0) {
            builder.setNeutralButton("Remove") { _, _ ->
                saveGoal(0.0)
                refreshGoalSubtitle()
                Snackbar.make(binding.root, "Monthly goal removed", Snackbar.LENGTH_SHORT).show()
            }
        }
        builder.show()
    }

    private fun openNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().packageName)
        }
        startActivity(intent)
    }

    private fun rateApp() {
        val pkg = requireContext().packageName
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$pkg")))
        }
    }

    private fun shareApp() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "ExpenseFlow — Smart Expense Tracker")
            putExtra(Intent.EXTRA_TEXT,
                "Track your daily expenses effortlessly with ExpenseFlow!\n\n" +
                "• Real-time spending overview\n" +
                "• Budget tracking per category\n" +
                "• Smart monthly insights\n\n" +
                "Download now: https://play.google.com/store/apps/details?id=${requireContext().packageName}")
        }
        startActivity(Intent.createChooser(intent, "Share ExpenseFlow via"))
    }

    private fun contactUs() {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:kancharlapallilokesh71@gmail.com")).apply {
            putExtra(Intent.EXTRA_SUBJECT, "ExpenseFlow — Feedback / Support")
        }
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Snackbar.make(binding.root, "No email app found", Snackbar.LENGTH_SHORT).show()
        }
    }

    private fun confirmClearData() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Clear All Data")
            .setMessage("This will permanently delete ALL your expenses and budgets. This action cannot be undone.")
            .setPositiveButton("Clear Everything") { _, _ ->
                lifecycleScope.launch {
                    viewModel.clearAllData()
                    Snackbar.make(binding.root, "All data cleared", Snackbar.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAboutDialog() {
        val message = """
            ExpenseFlow v1.0

            ExpenseFlow is a smart personal finance tracker built to help you take control of your daily spending with ease and clarity.

            ✦ Features
            • Dashboard with real-time spending overview
            • Monthly budget tracking per category
            • Smart spending insights vs last month
            • Recurring expense automation
            • Analytics with charts & trends
            • Firebase-powered crash reporting

            ✦ Categories
            Food · Travel · Shopping · Fuel · Health · Education · Bills · Entertainment · Others

            ✦ Developer
            Built with ❤ using Kotlin, Room, MVVM architecture, Material Design 3, and Firebase.

            ✦ Contact
            For feedback or support:
            kancharlapallilokesh71@gmail.com

            © 2026 ExpenseFlow. All rights reserved.
        """.trimIndent()

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("About ExpenseFlow")
            .setMessage(message)
            .setPositiveButton("Close", null)
            .show()
    }

    private fun showPrivacyPolicyDialog() {
        val message = """
            Privacy Policy
            Effective Date: June 15, 2026

            1. Information We Collect
            ExpenseFlow stores all expense data locally on your device using a secure local database. We do not collect or transmit your personal financial data to any external server.

            We collect the following anonymised data via Firebase:
            • App usage analytics (screens visited, features used)
            • Crash reports to help us fix bugs
            • Push notification engagement (open/receive rates)

            2. How We Use Your Information
            • To improve app performance and stability
            • To understand which features are most useful
            • To send you relevant push notifications (budget alerts, tips)

            3. Data Storage
            All your expense records, budgets, and settings are stored exclusively on your device. Uninstalling the app permanently deletes all your data.

            4. Third-Party Services
            We use Google Firebase for analytics and crash reporting. Firebase may collect device identifiers and usage patterns as per Google's Privacy Policy.
            We use Google AdMob to display ads. AdMob may collect device identifiers and usage data as per Google's Privacy Policy.

            Subscriptions: ExpenseFlow Pro is purchased and billed through Google Play. We do not receive or store your card or payment details; Google Play handles all payments and only informs the app whether your subscription is active.

            5. Push Notifications
            We may send push notifications for budget alerts or app updates. You can disable these at any time in your device settings.

            6. Children's Privacy
            ExpenseFlow is not intended for children under 13 years of age. We do not knowingly collect data from children.

            7. Changes to This Policy
            We may update this Privacy Policy from time to time. Changes will be reflected in the app's next update.

            8. Contact Us
            If you have any questions about this Privacy Policy, contact us at:
            kancharlapallilokesh71@gmail.com
        """.trimIndent()

        val scrollView = ScrollView(requireContext()).apply {
            val tv = TextView(requireContext()).apply {
                text = message
                setPadding(48, 32, 48, 32)
                textSize = 13f
                setTextColor(resources.getColor(com.ai.expenseflow.R.color.text_primary, requireContext().theme))
                setLineSpacing(0f, 1.4f)
            }
            addView(tv)
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Privacy Policy")
            .setView(scrollView)
            .setPositiveButton("I Understand", null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        FirebaseHelper.logScreenView("Settings")
        refreshGoalSubtitle()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
