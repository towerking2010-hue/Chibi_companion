package com.chibicompanion

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Small settings index. Detailed/rare controls stay behind Advanced settings. */
class MikoSettingsHubActivity : Activity() {
    private var voiceSummary: android.widget.TextView? = null
    private var companionSummary: android.widget.TextView? = null
    private var controlSummary: android.widget.TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CompanionUi.applySystemBars(this)
        val scroll = ScrollView(this)
        val root = CompanionUi.column(this, 20).apply {
            setPadding(CompanionUi.dp(this@MikoSettingsHubActivity, 22), CompanionUi.dp(this@MikoSettingsHubActivity, 22),
                CompanionUi.dp(this@MikoSettingsHubActivity, 22), CompanionUi.dp(this@MikoSettingsHubActivity, 30))
            setBackgroundColor(CompanionUi.bg)
        }
        root.addView(CompanionUi.eyebrow(this, "MIKO"))
        root.addView(CompanionUi.heading(this, "Settings", 28f))
        root.addView(CompanionUi.text(this, "Keep the essentials close. Everything else stays out of your way.", 13f, CompanionUi.muted))

        voiceSummary = addSetting(root, "Voice", voiceDescription()) {
            startActivity(Intent(this, MikoVoiceSettingsActivity::class.java))
        }
        companionSummary = addSetting(root, "Floating companion", companionDescription()) {
            toggleFloating()
        }
        controlSummary = addSetting(root, "Miko Control", controlDescription()) {
            startActivity(Intent(this, MikoControlActivity::class.java))
        }
        addSetting(root, "Advanced settings", "Provider keys, memory, trusted actions and technical controls") {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        scroll.addView(root)
        setContentView(MikoHubNavigation.attach(this, scroll, "settings"))
        CompanionUi.animateEntrance(root)
    }

    private fun addSetting(root: LinearLayout, title: String, summary: String, action: () -> Unit): TextView {
        val row = CompanionUi.column(this, 16).apply {
            background = CompanionUi.panel(this@MikoSettingsHubActivity, CompanionUi.surface, 18)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
            addView(CompanionUi.text(this@MikoSettingsHubActivity, title, 15f, CompanionUi.ink, true))
            addView(CompanionUi.text(this@MikoSettingsHubActivity, summary, 12f, CompanionUi.muted))
        }
        val summaryView = row.getChildAt(1) as TextView
        root.addView(row, LinearLayout.LayoutParams(-1, -2))
        return summaryView
    }

    private fun voiceDescription() = if (MikoSupertonicVoice.isDownloaded(this))
        "Natural offline voice installed" else "Set up Miko's natural voice"
    private fun companionDescription() = if (MikoPresenceStore.isVisible(this))
        "Miko is visible above your apps" else "Show Miko over other apps"
    private fun controlDescription() = if (MikoAccessibilityService.isEnabled(this))
        "Cross-app controls are enabled" else "Set up permission to operate supported apps"

    override fun onResume() {
        super.onResume()
        voiceSummary?.text = voiceDescription()
        companionSummary?.text = companionDescription()
        controlSummary?.text = controlDescription()
    }

    private fun toggleFloating() {
        if (MikoPresenceStore.isVisible(this)) {
            stopService(Intent(this, FloatingCompanionService::class.java))
            MikoPresenceStore.setVisible(this, false)
            Toast.makeText(this, "Miko hidden", Toast.LENGTH_SHORT).show()
            recreate()
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        val service = Intent(this, FloatingCompanionService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
        MikoPresenceStore.setVisible(this, true)
        Toast.makeText(this, "Miko is here", Toast.LENGTH_SHORT).show()
        recreate()
    }
}
