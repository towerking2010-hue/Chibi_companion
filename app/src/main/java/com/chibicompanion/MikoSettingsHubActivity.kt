package com.chibicompanion

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.app.AlertDialog

/** Miko 5.0 settings: human language, clear controls, no technical clutter up front. */
class MikoSettingsHubActivity : Activity() {
    private var voiceSummary: TextView? = null
    private var companionSummary: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CompanionUi.applySystemBars(this)
        val scroll = ScrollView(this).apply { isFillViewport = true; overScrollMode = android.view.View.OVER_SCROLL_NEVER }
        val root = CompanionUi.column(this).apply {
            setPadding(CompanionUi.dp(this@MikoSettingsHubActivity, 22), CompanionUi.dp(this@MikoSettingsHubActivity, 22),
                CompanionUi.dp(this@MikoSettingsHubActivity, 22), CompanionUi.dp(this@MikoSettingsHubActivity, 26))
        }
        root.addView(CompanionUi.eyebrow(this, "MAKE HER YOURS"))
        root.addView(CompanionUi.heading(this, "Your Miko", 30f))
        root.addView(CompanionUi.text(this, "A few little switches to make your space feel right.", 13f, CompanionUi.muted))
        val identity = CompanionUi.card(this, 16, CompanionUi.surfaceRaised).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(this@MikoSettingsHubActivity).apply {
                text = "♡"; textSize = 34f; gravity = Gravity.CENTER
                setTextColor(CompanionUi.accent)
            }, LinearLayout.LayoutParams(CompanionUi.dp(this@MikoSettingsHubActivity, 56), CompanionUi.dp(this@MikoSettingsHubActivity, 56)))
            val copy = CompanionUi.column(this@MikoSettingsHubActivity, 0).apply {
                setPadding(CompanionUi.dp(this@MikoSettingsHubActivity, 12), 0, 0, 0)
                addView(CompanionUi.heading(this@MikoSettingsHubActivity, "Miko 5.0", 17f))
                addView(CompanionUi.text(this@MikoSettingsHubActivity, "The little universe edition", 11f, CompanionUi.muted))
            }
            addView(copy)
        }
        root.addView(identity, LinearLayout.LayoutParams(-1, -2).apply { topMargin = CompanionUi.dp(this@MikoSettingsHubActivity, 18) })

        section(root, "APPEARANCE")
        setting(root, "App theme", themeDescription(), "☾") { chooseTheme() }

        section(root, "PRESENCE")
        voiceSummary = setting(root, "Her voice", voiceDescription(), "♫") {
            startActivity(Intent(this, MikoVoiceSettingsActivity::class.java))
        }
        companionSummary = setting(root, "Keep her nearby", companionDescription(), "♡") { toggleFloating() }

        section(root, "YOUR SPACE")
        setting(root, "Miko's expressions", "Choose her greeting and preview her moods", "❀") {
            startActivity(Intent(this, MikoCharacterActivity::class.java))
        }
        setting(root, "Conversations & memory", "Manage your chat history and what Miko remembers", "✧") {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        section(root, "MORE TO EXPLORE")
        setting(root, "Tools & experiments", "Your extra features, collected in one place", "▦") {
            startActivity(Intent(this, MikoToolsActivity::class.java))
        }
        setting(root, "Phone control & screen awareness",
            if (BuildConfig.PHONE_CONTROL_ENABLED) "Let Miko understand visible screens and help operate your phone"
            else "Not included in this Core build · app launching still works", "⌕") {
            startActivity(Intent(this, MikoControlActivity::class.java))
        }
        setting(root, "Voice & language", "Speech input, output and offline voice setup", "◖") {
            startActivity(Intent(this, MikoVoiceSettingsActivity::class.java))
        }
        root.addView(CompanionUi.text(this,
            if (BuildConfig.PHONE_CONTROL_ENABLED)
                "Phone control is optional. Android asks you to enable it manually, and you can switch it off any time."
            else "This Core build does not declare an Accessibility Service. The separate Phone Control build adds that optional capability.",
            11f, CompanionUi.muted).apply {
            gravity = Gravity.CENTER
            setPadding(CompanionUi.dp(this@MikoSettingsHubActivity, 8), CompanionUi.dp(this@MikoSettingsHubActivity, 22),
                CompanionUi.dp(this@MikoSettingsHubActivity, 8), 0)
        })
        scroll.addView(root)
        setContentView(MikoHubNavigation.attach(this, scroll, "settings"))
        CompanionUi.animateEntrance(root)
    }

    private fun section(root: LinearLayout, label: String) {
        root.addView(CompanionUi.eyebrow(this, label).apply {
            setPadding(CompanionUi.dp(this@MikoSettingsHubActivity, 2), CompanionUi.dp(this@MikoSettingsHubActivity, 24),
                0, CompanionUi.dp(this@MikoSettingsHubActivity, 9))
        })
    }

    private fun setting(root: LinearLayout, title: String, summary: String, glyph: String, action: () -> Unit): TextView {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = CompanionUi.panel(this@MikoSettingsHubActivity, CompanionUi.white, 20)
            elevation = CompanionUi.dp(this@MikoSettingsHubActivity, 1).toFloat()
            setPadding(CompanionUi.dp(this@MikoSettingsHubActivity, 14), CompanionUi.dp(this@MikoSettingsHubActivity, 13),
                CompanionUi.dp(this@MikoSettingsHubActivity, 14), CompanionUi.dp(this@MikoSettingsHubActivity, 13))
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        row.addView(TextView(this).apply {
            text = glyph; textSize = 22f; gravity = Gravity.CENTER; setTextColor(CompanionUi.accent)
            background = GradientDrawable().apply { setColor(Color.rgb(244, 240, 252)); cornerRadius = CompanionUi.dp(this@MikoSettingsHubActivity, 14).toFloat() }
        }, LinearLayout.LayoutParams(CompanionUi.dp(this, 44), CompanionUi.dp(this, 44)))
        val copy = CompanionUi.column(this, 0).apply {
            setPadding(CompanionUi.dp(this@MikoSettingsHubActivity, 12), 0, 0, 0)
            addView(CompanionUi.text(this@MikoSettingsHubActivity, title, 14f, CompanionUi.ink, true))
            addView(CompanionUi.text(this@MikoSettingsHubActivity, summary, 11f, CompanionUi.muted))
        }
        row.addView(copy, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(CompanionUi.text(this, "›", 25f, CompanionUi.muted))
        root.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = CompanionUi.dp(this@MikoSettingsHubActivity, 8) })
        return copy.getChildAt(1) as TextView
    }

    private fun themeDescription(): String = when (CompanionUi.selectedMode(this)) {
        CompanionUi.MODE_LIGHT -> "Light · soft aurora paper"
        CompanionUi.MODE_DARK -> "Dark · midnight lavender"
        else -> "System default · follows your phone"
    }

    private fun chooseTheme() {
        val modes = arrayOf("System default", "Light", "Dark")
        val values = arrayOf(CompanionUi.MODE_SYSTEM, CompanionUi.MODE_LIGHT, CompanionUi.MODE_DARK)
        val current = CompanionUi.selectedMode(this)
        val selected = values.indexOf(current).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("Choose Miko's atmosphere")
            .setSingleChoiceItems(modes, selected) { dialog, which ->
                getSharedPreferences(CompanionUi.PREFS, MODE_PRIVATE).edit()
                    .putString(CompanionUi.KEY_MODE, values[which]).apply()
                dialog.dismiss()
                CompanionUi.applyPlatformNightMode(this)
                recreate()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun voiceDescription() = if (MikoSupertonicVoice.isDownloaded(this))
        "Her natural offline voice is ready" else "Choose how Miko speaks"
    private fun companionDescription() = if (MikoPresenceStore.isVisible(this))
        "Miko is floating above your apps" else "Let Miko float beside you"

    override fun onResume() {
        super.onResume()
        voiceSummary?.text = voiceDescription()
        companionSummary?.text = companionDescription()
    }

    private fun toggleFloating() {
        if (MikoPresenceStore.isVisible(this)) {
            stopService(Intent(this, FloatingCompanionService::class.java))
            MikoPresenceStore.setVisible(this, false)
            Toast.makeText(this, "Miko tucked away", Toast.LENGTH_SHORT).show()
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
        Toast.makeText(this, "Miko is here ♡", Toast.LENGTH_SHORT).show()
        recreate()
    }
}