package com.chibicompanion

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Explains and links to Android's explicit, user-controlled Accessibility permission. */
class MikoControlActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CompanionUi.applySystemBars(this)

        val scroll = ScrollView(this)
        val root = CompanionUi.column(this, 18).apply {
            setPadding(
                CompanionUi.dp(this@MikoControlActivity, 22),
                CompanionUi.dp(this@MikoControlActivity, 24),
                CompanionUi.dp(this@MikoControlActivity, 22),
                CompanionUi.dp(this@MikoControlActivity, 28)
            )
            setBackgroundColor(CompanionUi.bg)
        }

        root.addView(CompanionUi.eyebrow(this, "MIKO CONTROL"))
        root.addView(CompanionUi.heading(this, "Use Miko across your phone", 26f))
        root.addView(
            CompanionUi.text(
                this,
                "Miko Control is optional. When you explicitly ask Miko to inspect or operate another app, Android makes that app's visible interface available to Miko for that request.",
                14f,
                CompanionUi.muted
            )
        )

        status = CompanionUi.text(this, "", 13f, CompanionUi.accent, true)
        root.addView(status)

        root.addView(CompanionUi.column(this, 10).apply {
            background = CompanionUi.panel(this@MikoControlActivity, CompanionUi.surface, 18)
            addView(CompanionUi.text(this@MikoControlActivity, "What Miko can do", 15f, CompanionUi.ink, true))
            addView(
                CompanionUi.text(
                    this@MikoControlActivity,
                    "• Read visible labels on the active screen for a request\n" +
                        "• Tap visible controls you name\n" +
                        "• Type into a focused, non-password field\n" +
                        "• Scroll, use Back or Home, and open notifications\n" +
                        "• Launch an installed app by name",
                    13f,
                    CompanionUi.muted
                )
            )
        })

        root.addView(CompanionUi.column(this, 10).apply {
            background = CompanionUi.panel(this@MikoControlActivity, CompanionUi.surface, 18)
            addView(CompanionUi.text(this@MikoControlActivity, "Your control and privacy", 15f, CompanionUi.ink, true))
            addView(
                CompanionUi.text(
                    this@MikoControlActivity,
                    "You enable this service yourself in Android Settings and can turn it off there at any time. Miko accesses the active screen only while carrying out a screen-inspection or control request. Password fields are excluded. Screen text is processed on this device and this service does not automatically upload it or keep a screen-history log. Other private information may still be visible to Android's accessibility system. Avoid using this feature on banking, payment, authentication or other sensitive screens. Some protected apps may block access.",
                    13f,
                    CompanionUi.muted
                )
            )
        })

        root.addView(
            CompanionUi.button(this, "Review disclosure & enable Miko Control", true) {
                showAccessibilityDisclosure()
            },
            LinearLayout.LayoutParams(-1, CompanionUi.dp(this, 54))
        )
        root.addView(
            CompanionUi.button(this, "Back to Miko", false) { finish() },
            LinearLayout.LayoutParams(-1, CompanionUi.dp(this, 50))
        )

        scroll.addView(root)
        setContentView(MikoHubNavigation.attach(this, scroll, "settings"))
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshStatus()
    }

    private fun showAccessibilityDisclosure() {
        AlertDialog.Builder(this)
            .setTitle("Miko Control: screen access")
            .setMessage(
                "Miko Control is an optional feature. When you give Miko a command that requires inspecting or operating another app, Android provides the active app's visible text, labels and control structure to this device's Miko service. Miko uses that information locally to carry out the specific request. The service does not automatically upload screen information to an AI provider and does not keep a screen-history log.\n\n" +
                    "Password fields are excluded from Miko's text reading and text entry. However, other private or sensitive information may still be exposed by the Android accessibility interface. Do not use Miko Control on banking, payment, authentication or other screens containing information you do not want processed.\n\n" +
                    "You must enable the service yourself in Android Settings. You can turn it off at any time in Android Accessibility settings."
            )
            .setPositiveButton("Agree & continue") { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNegativeButton("Not now", null)
            .show()
    }

    private fun refreshStatus() {
        status.text = if (MikoAccessibilityService.isEnabled(this)) {
            "Control is enabled · Miko can interact with supported screens"
        } else {
            "Control is off · Enable Miko in the Accessibility services list"
        }
    }
}
