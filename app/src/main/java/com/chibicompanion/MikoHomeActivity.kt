package com.chibicompanion

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Miko 5.0: a living companion space, not a dashboard. */
class MikoHomeActivity : Activity() {
    private lateinit var presenceAction: TextView
    private var voiceSetupHint: TextView? = null
    private var waitingForOverlay = false
    private var homeAvatar: MikoSpriteView? = null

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
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val page = CompanionUi.column(this).apply {
            setPadding(CompanionUi.dp(this@MikoHomeActivity, 22), CompanionUi.dp(this@MikoHomeActivity, 18),
                CompanionUi.dp(this@MikoHomeActivity, 22), CompanionUi.dp(this@MikoHomeActivity, 22))
        }

        val top = CompanionUi.row(this)
        val brandMark = TextView(this).apply {
            text = "✦"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(android.graphics.Color.WHITE)
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF7461DB.toInt(), 0xFFB6A2F2.toInt())).apply {
                cornerRadius = CompanionUi.dp(this@MikoHomeActivity, 16).toFloat()
            }
        }
        top.addView(brandMark, LinearLayout.LayoutParams(CompanionUi.dp(this, 46), CompanionUi.dp(this, 46)))
        val brand = CompanionUi.column(this, 0).apply {
            setPadding(CompanionUi.dp(this@MikoHomeActivity, 11), 0, 0, 0)
            addView(CompanionUi.heading(this@MikoHomeActivity, "miko", 25f))
            addView(CompanionUi.eyebrow(this@MikoHomeActivity, "YOUR LITTLE UNIVERSE"))
        }
        top.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val profile = TextView(this).apply {
            text = "⋯"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(CompanionUi.ink)
            background = CompanionUi.panel(this@MikoHomeActivity, CompanionUi.surfaceRaised, 16)
            isClickable = true
            setOnClickListener { startActivity(Intent(this@MikoHomeActivity, MikoSettingsHubActivity::class.java)) }
        }
        top.addView(profile, LinearLayout.LayoutParams(CompanionUi.dp(this, 44), CompanionUi.dp(this, 44)))
        page.addView(top)

        val date = SimpleDateFormat("EEEE  ·  d MMMM", Locale.getDefault()).format(Date())
        page.addView(CompanionUi.text(this, date, 12f, CompanionUi.muted).apply {
            setPadding(CompanionUi.dp(this@MikoHomeActivity, 2), CompanionUi.dp(this@MikoHomeActivity, 18), 0,
                CompanionUi.dp(this@MikoHomeActivity, 12))
        })

        val stage = CompanionUi.column(this, 0).apply {
            gravity = Gravity.CENTER
            background = CompanionUi.gradient(this@MikoHomeActivity, 0xFF242947.toInt(), 0xFF111B30.toInt(), 32)
            setPadding(CompanionUi.dp(this@MikoHomeActivity, 12), CompanionUi.dp(this@MikoHomeActivity, 10),
                CompanionUi.dp(this@MikoHomeActivity, 12), CompanionUi.dp(this@MikoHomeActivity, 20))
        }
        val status = CompanionUi.row(this).apply {
            gravity = Gravity.CENTER
            addView(TextView(this@MikoHomeActivity).apply {
                text = "●  "
                textSize = 9f
                setTextColor(CompanionUi.success)
            })
            addView(CompanionUi.eyebrow(this@MikoHomeActivity, "MIKO IS HERE"))
        }
        stage.addView(status)
        val avatar = MikoSpriteView(this)
        homeAvatar = avatar
        avatar.setMood(MikoCharacterPreferences.homeMood(this))
        avatar.contentDescription = "Miko. Tap to choose her greeting expression."
        avatar.setOnClickListener { startActivity(Intent(this, MikoCharacterActivity::class.java)) }
        stage.addView(avatar, LinearLayout.LayoutParams(-1, CompanionUi.dp(this, 250)))
        stage.addView(CompanionUi.heading(this, MikoRoomStore.greeting(), 20f).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            setPadding(CompanionUi.dp(this@MikoHomeActivity, 8), 0, CompanionUi.dp(this@MikoHomeActivity, 8), 0)
        })
        stage.addView(CompanionUi.text(this, "Your tiny co-pilot for thoughts, plans and little wins.", 12f, CompanionUi.muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, CompanionUi.dp(this@MikoHomeActivity, 8), 0, 0)
        })
        page.addView(stage)

        val bond = MikoBondStore.snapshot(this)
        val bondCard = CompanionUi.card(this, 14, CompanionUi.surfaceRaised)
        bondCard.addView(CompanionUi.eyebrow(this, "YOUR BOND WITH MIKO"))
        bondCard.addView(CompanionUi.heading(this, "Level " + bond.level + "  ·  " + bond.xp + " friendship XP", 16f))
        val bondProgress = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = MikoBondStore.progressToNextLevel(this@MikoHomeActivity)
        }
        bondCard.addView(bondProgress, LinearLayout.LayoutParams(-1, CompanionUi.dp(this, 7)))
        bondCard.addView(CompanionUi.text(this,
            if (bond.todayXp >= 25) "You two have shared plenty of moments today ♡"
            else "Every little conversation helps your bond grow.", 10f, CompanionUi.muted))
        page.addView(bondCard)

        page.addView(CompanionUi.button(this, "✧   Spend a moment with Miko", true) {
            startActivity(Intent(this, ChatActivity::class.java))
        }, LinearLayout.LayoutParams(-1, CompanionUi.dp(this, 58)).apply {
            topMargin = CompanionUi.dp(this@MikoHomeActivity, 16)
        })

        page.addView(CompanionUi.button(this, "✧   Visit your Space") {
            startActivity(Intent(this, MikoRoomActivity::class.java))
        }, LinearLayout.LayoutParams(-1, CompanionUi.dp(this, 48)).apply {
            topMargin = CompanionUi.dp(this@MikoHomeActivity, 8)
        })

        presenceAction = CompanionUi.button(this, "", false) { toggleFloating() }
        page.addView(presenceAction, LinearLayout.LayoutParams(-1, CompanionUi.dp(this, 48)).apply {
            topMargin = CompanionUi.dp(this@MikoHomeActivity, 8)
        })
        if (!MikoSupertonicVoice.isDownloaded(this)) {
            voiceSetupHint = CompanionUi.text(this, "Give Miko her natural voice  →", 12f, CompanionUi.accent, true).apply {
                gravity = Gravity.CENTER
                setPadding(0, CompanionUi.dp(this@MikoHomeActivity, 12), 0, 0)
                isClickable = true
                setOnClickListener { startActivity(Intent(this@MikoHomeActivity, MikoVoiceSettingsActivity::class.java)) }
            }
            page.addView(voiceSetupHint)
        }

        page.addView(CompanionUi.row(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(CompanionUi.dp(this@MikoHomeActivity, 2), CompanionUi.dp(this@MikoHomeActivity, 24), 0,
                CompanionUi.dp(this@MikoHomeActivity, 10))
            addView(CompanionUi.heading(this@MikoHomeActivity, "A little something", 18f),
                LinearLayout.LayoutParams(0, -2, 1f))
            addView(CompanionUi.eyebrow(this@MikoHomeActivity, "YOUR SPACE"))
        })
        val shortcuts = CompanionUi.row(this)
        shortcuts.addView(featureTile("☼", "Plans", "Tasks & reminders") {
            startActivity(Intent(this, TasksActivity::class.java))
        }, LinearLayout.LayoutParams(0, CompanionUi.dp(this, 112), 1f).apply {
            marginEnd = CompanionUi.dp(this@MikoHomeActivity, 7)
        })
        shortcuts.addView(featureTile("✎", "Keepsakes", "Notes & ideas") {
            startActivity(Intent(this, NotesActivity::class.java))
        }, LinearLayout.LayoutParams(0, CompanionUi.dp(this, 112), 1f).apply {
            marginStart = CompanionUi.dp(this@MikoHomeActivity, 7)
        })
        page.addView(shortcuts)

        val privacy = CompanionUi.text(this,
            "Your space stays yours. Conversations are stored locally; cloud AI is used only through the provider you configure.",
            11f, CompanionUi.muted).apply {
            gravity = Gravity.CENTER
            setPadding(CompanionUi.dp(this@MikoHomeActivity, 8), CompanionUi.dp(this@MikoHomeActivity, 20),
                CompanionUi.dp(this@MikoHomeActivity, 8), CompanionUi.dp(this@MikoHomeActivity, 4))
        }
        page.addView(privacy)
        scroll.addView(page)
        setContentView(MikoHubNavigation.attach(this, scroll, "home"))
        CompanionUi.animateEntrance(page)
        refreshPresence()
        if (intent?.action == "com.chibicompanion.action.SUMMON_MIKO") {
            window.decorView.post { if (!MikoPresenceStore.isVisible(this)) toggleFloating() }
        }
    }

    private fun featureTile(glyph: String, title: String, subtitle: String, action: () -> Unit) =
        CompanionUi.column(this, 13).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = CompanionUi.panel(this@MikoHomeActivity, CompanionUi.surfaceRaised, 22)
            elevation = CompanionUi.dp(this@MikoHomeActivity, 2).toFloat()
            setPadding(CompanionUi.dp(this@MikoHomeActivity, 15), CompanionUi.dp(this@MikoHomeActivity, 14),
                CompanionUi.dp(this@MikoHomeActivity, 15), CompanionUi.dp(this@MikoHomeActivity, 14))
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
            addView(CompanionUi.text(this@MikoHomeActivity, glyph, 22f, CompanionUi.accent, true))
            addView(CompanionUi.text(this@MikoHomeActivity, title, 14f, CompanionUi.ink, true))
            addView(CompanionUi.text(this@MikoHomeActivity, subtitle, 10f, CompanionUi.muted))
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
            presenceAction.text = if (MikoPresenceStore.isVisible(this)) "Hide floating Miko" else "Keep Miko close  ·  floating mode"
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPresence()
        homeAvatar?.setMood(MikoCharacterPreferences.homeMood(this))
        voiceSetupHint?.visibility = if (MikoSupertonicVoice.isDownloaded(this)) View.GONE else View.VISIBLE
        if (waitingForOverlay) {
            waitingForOverlay = false
            if (Settings.canDrawOverlays(this)) toggleFloating()
        }
    }
}