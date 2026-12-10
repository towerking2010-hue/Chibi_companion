package com.chibicompanion

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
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
            setPadding(CompanionUi.dp(this@MikoControlActivity, 22), CompanionUi.dp(this@MikoControlActivity, 24),
                CompanionUi.dp(this@MikoControlActivity, 22), CompanionUi.dp(this@MikoControlActivity, 28))
            setBackgroundColor(CompanionUi.bg)
        }
        root.addView(CompanionUi.eyebrow(this, "MIKO CONTROL"))
        root.addView(CompanionUi.heading(this, "Use Miko across your phone", 26f))
        root.addView(CompanionUi.text(this,
            "With your permission, Miko can read visible interface labels and operate controls in other apps—even apps installed later.",
            14f, CompanionUi.muted))
        status = CompanionUi.text(this, "", 13f, CompanionUi.accent, true)
        root.addView(status)
        root.addView(CompanionUi.column(this, 10).apply {
            background = CompanionUi.panel(this@MikoControlActivity, CompanionUi.surface, 18)
            addView(CompanionUi.text(this@MikoControlActivity, "What Miko can do", 15f, CompanionUi.ink, true))
            addView(CompanionUi.text(this@MikoControlActivity,
                "• Understand readable labels on the current screen\n• Tap visible buttons and menu items\n• Type into the focused text field\n• Scroll, go Back or Home, and open notifications\n• Launch installed apps by name",
                13f, CompanionUi.muted))
        })
        root.addView(CompanionUi.column(this, 10).apply {
            background = CompanionUi.panel(this@MikoControlActivity, CompanionUi.surface, 18)
            addView(CompanionUi.text(this@MikoControlActivity, "Your control and privacy", 15f, CompanionUi.ink, true))
            addView(CompanionUi.text(this@MikoControlActivity,
                "You must enable the service yourself in Android Settings. Miko reads screen content only when asked; this feature does not upload screen contents by itself. Banking, password, protected and some system screens may block access. Review sensitive actions before confirming them.",
                13f, CompanionUi.muted))
        })
        root.addView(CompanionUi.button(this, "Review disclosure & enable Miko Control", true) {
            showAccessibilityDisclosure()
        }, LinearLayout.LayoutParams(-1, CompanionUi.dp(this, 54)))
        root.addView(CompanionUi.button(this, "Back to Miko", false) { finish() },
            LinearLayout.LayoutParams(-1, CompanionUi.dp(this, 50)))
        scroll.addView(root)
        setContentView(MikoHubNavigation.attach(this, scroll, "settings"))
        refreshStatus()
    }
    override fun onResume() { super.onResume(); if (::status.isInitialized) refreshStatus() }
    private fun showAccessibilityDisclosure() {
        AlertDialog.Builder(this)
            .setTitle("Miko Control: screen access")
            .setMessage(
                "When you ask Miko to inspect or control another app, Android makes visible screen text, labels and control structure available to Miko. Miko uses this information on your device to find the control or information needed for the specific command you gave. The accessibility service and supported task runner do not upload this screen information to an AI provider or keep a screen-history log.\n\n" +
                "Miko skips password fields, but other private or sensitive information may still be visible to Android's accessibility system. Do not use Miko Control on banking, payment, authentication or other screens containing information you do not want processed.\n\n" +
                "If you agree, Android Settings will open so you can enable Miko Control yourself. You can decline now and enable it later from this screen."
            )
            .setPositiveButton("Agree & continue") { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNegativeButton("Not now", null)
            .show()
    }

    private fun refreshStatus() {
        status.text = if (MikoAccessibilityService.isEnabled(this))
            "Control is enabled · Miko can interact with supported screens"
        else "Control is off · Enable Miko in the Accessibility services list"
    }
}
