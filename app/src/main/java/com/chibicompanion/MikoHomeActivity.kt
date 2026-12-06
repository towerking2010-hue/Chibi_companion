package com.chibicompanion

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Miko 3.0 home: one clear focal point and a small set of everyday actions.
 * Existing feature activities remain available through the Library destination.
 */
class MikoHomeActivity : Activity() {
    private lateinit var presenceAction: TextView
    private var voiceSetupHint: TextView? = null
    private var waitingForOverlay = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MikoAssetInstaller.install(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 903)
        }
        CompanionUi.applySystemBars(this)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
        }
        val page = CompanionUi.column(this).apply {
            setPadding(CompanionUi.dp(this@MikoHomeActivity, 22), CompanionUi.dp(this@MikoHomeActivity, 18),
                CompanionUi.dp(this@MikoHomeActivity, 22), CompanionUi.dp(this@MikoHomeActivity, 24))
        }

        val top = CompanionUi.row(this)
        val brand = CompanionUi.column(this, 0)
        brand.addView(CompanionUi.eyebrow(this, "YOUR COMPANION"))
        brand.addView(CompanionUi.heading(this, "Miko", 27f))
        top.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(top)

        val date = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())
        page.addView(CompanionUi.text(this, date, 12f, CompanionUi.muted).apply {
            setPadding(0, CompanionUi.dp(this@MikoHomeActivity, 4), 0, CompanionUi.dp(this@MikoHomeActivity, 12))
        })

        val hero = CompanionUi.column(this, 12).apply {
            gravity = Gravity.CENTER
            background = CompanionUi.panel(this@MikoHomeActivity, CompanionUi.surface, 28)
            setPadding(CompanionUi.dp(this@MikoHomeActivity, 12), CompanionUi.dp(this@MikoHomeActivity, 12),
                CompanionUi.dp(this@MikoHomeActivity, 12), CompanionUi.dp(this@MikoHomeActivity, 20))
        }
        val avatar = MikoSpriteView(this)
        hero.addView(avatar, LinearLayout.LayoutParams(-1, CompanionUi.dp(this, 300)))
        hero.addView(CompanionUi.heading(this, MikoRoomStore.greeting(), 21f).apply { gravity = Gravity.CENTER })
        hero.addView(CompanionUi.text(this, "A little space to talk, think and spend time together.", 13f, CompanionUi.muted).apply {
            gravity = Gravity.CENTER
        })
        page.addView(hero)

        val chat = CompanionUi.button(this, "Talk to Miko", true) {
            startActivity(Intent(this, ChatActivity::class.java))
        }
        page.addView(chat, LinearLayout.LayoutParams(-1, CompanionUi.dp(this, 56)).apply {
            topMargin = CompanionUi.dp(this@MikoHomeActivity, 16)
        })

        presenceAction = CompanionUi.button(this, "", false) { toggleFloating() }
        page.addView(presenceAction, LinearLayout.LayoutParams(-1, CompanionUi.dp(this, 52)).apply {
            topMargin = CompanionUi.dp(this@MikoHomeActivity, 8)
        })
        if (!MikoSupertonicVoice.isDownloaded(this)) {
            voiceSetupHint = CompanionUi.text(this, "Miko's natural voice isn't installed yet · Set it up", 12f, CompanionUi.accent).apply {
                gravity = Gravity.CENTER
                setPadding(0, CompanionUi.dp(this@MikoHomeActivity, 10), 0, 0)
                isClickable = true
                isFocusable = true
                setOnClickListener { startActivity(Intent(this@MikoHomeActivity, MikoVoiceSettingsActivity::class.java)) }
            }
            page.addView(voiceSetupHint)
        }

        page.addView(CompanionUi.eyebrow(this, "QUICK ACCESS").apply {
            setPadding(2, CompanionUi.dp(this@MikoHomeActivity, 22), 0, CompanionUi.dp(this@MikoHomeActivity, 8))
        })
        val quick = CompanionUi.row(this)
        quick.addView(actionTile("Tasks", "Your plans") { startActivity(Intent(this, TasksActivity::class.java)) },
            LinearLayout.LayoutParams(0, CompanionUi.dp(this, 92), 1f).apply { marginEnd = CompanionUi.dp(this@MikoHomeActivity, 6) })
        quick.addView(actionTile("Notes", "Things to remember") { startActivity(Intent(this, NotesActivity::class.java)) },
            LinearLayout.LayoutParams(0, CompanionUi.dp(this, 92), 1f).apply { marginStart = CompanionUi.dp(this@MikoHomeActivity, 6) })
        page.addView(quick)

        page.addView(CompanionUi.text(this, "Your conversations and personal data stay on this device unless you choose a cloud provider.",
            11f, CompanionUi.muted).apply {
            gravity = Gravity.CENTER
            setPadding(CompanionUi.dp(this@MikoHomeActivity, 8), CompanionUi.dp(this@MikoHomeActivity, 16),
                CompanionUi.dp(this@MikoHomeActivity, 8), 0)
        })

        scroll.addView(page)
        setContentView(MikoHubNavigation.attach(this, scroll, "home"))

        CompanionUi.animateEntrance(page)
        refreshPresence()
        if (intent?.action == "com.chibicompanion.action.SUMMON_MIKO") {
            window.decorView.post { if (!MikoPresenceStore.isVisible(this)) toggleFloating() }
        }
    }

    private fun actionTile(title: String, subtitle: String, action: () -> Unit) =
        CompanionUi.column(this, 13).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = CompanionUi.panel(this@MikoHomeActivity, CompanionUi.surface, 18)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
            addView(CompanionUi.text(this@MikoHomeActivity, title, 15f, CompanionUi.ink, true))
            addView(CompanionUi.text(this@MikoHomeActivity, subtitle, 11f, CompanionUi.muted))
        }

    private fun toggleFloating() {
        if (MikoPresenceStore.isVisible(this)) {
            stopService(Intent(this, FloatingCompanionService::class.java))
            MikoPresenceStore.setVisible(this, false)
            refreshPresence()
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            waitingForOverlay = true
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        val service = Intent(this, FloatingCompanionService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
        MikoPresenceStore.setVisible(this, true)
        refreshPresence()
    }

    private fun refreshPresence() {
        if (::presenceAction.isInitialized) {
            presenceAction.text = if (MikoPresenceStore.isVisible(this)) "Hide floating Miko" else "Keep Miko above other apps"
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPresence()
        voiceSetupHint?.visibility = if (MikoSupertonicVoice.isDownloaded(this)) View.GONE else View.VISIBLE
        if (waitingForOverlay) {
            waitingForOverlay = false
            if (Settings.canDrawOverlays(this)) toggleFloating()
        }
    }
}
