package com.chibicompanion

import android.app.Activity
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView

/** Explains the intentional absence of Accessibility-based cross-app control in this edition. */
class MikoControlActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CompanionUi.applySystemBars(this)
        val scroll = ScrollView(this)
        val root = CompanionUi.column(this, 18).apply {
            setPadding(CompanionUi.dp(this@MikoControlActivity, 22), CompanionUi.dp(this@MikoControlActivity, 24),
                CompanionUi.dp(this@MikoControlActivity, 22), CompanionUi.dp(this@MikoControlActivity, 28))
            setBackgroundColor(CompanionUi.bg)
        }
        root.addView(CompanionUi.eyebrow(this, "MIKO"))
        root.addView(CompanionUi.heading(this, "Phone control", 26f))
        root.addView(CompanionUi.text(this,
            "This lightweight sideload edition does not request Android Accessibility access. That means Miko cannot read or tap controls inside other apps, type into other apps, or automate YouTube.",
            14f, CompanionUi.muted))
        root.addView(CompanionUi.column(this, 10).apply {
            background = CompanionUi.panel(this@MikoControlActivity, CompanionUi.surface, 18)
            addView(CompanionUi.text(this@MikoControlActivity, "What remains available", 15f, CompanionUi.ink, true))
            addView(CompanionUi.text(this@MikoControlActivity,
                "Miko's chat, companion avatar, floating window, voice features, notes, tasks, games, files and other in-app tools remain part of this edition. Android's normal app-launch and permission screens continue to work where supported.",
                13f, CompanionUi.muted))
        })
        root.addView(CompanionUi.text(this,
            "This is a deliberate permission reduction, not a hidden or renamed accessibility service. A separate build would be needed to restore cross-app control.",
            13f, CompanionUi.muted))
        root.addView(CompanionUi.button(this, "Back to Miko", true) { finish() },
            LinearLayout.LayoutParams(-1, CompanionUi.dp(this, 54)))
        scroll.addView(root)
        setContentView(MikoHubNavigation.attach(this, scroll, "settings"))
    }
}