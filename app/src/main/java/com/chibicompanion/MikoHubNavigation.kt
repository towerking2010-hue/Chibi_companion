package com.chibicompanion

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/** Four destinations only: Home, Chat, Library and Settings. */
object MikoHubNavigation {
    fun attach(activity: Activity, content: View, selected: String): View {
        val shell = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(CompanionUi.bg)
        }
        shell.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        val bar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(CompanionUi.surface)
            setPadding(CompanionUi.dp(activity, 8), CompanionUi.dp(activity, 5),
                CompanionUi.dp(activity, 8), CompanionUi.dp(activity, 5))
        }
        listOf(
            Triple("home", "Home"),
            Triple("chat", "Chat"),
            Triple("library", "Library"),
            Triple("settings", "Settings")
        ).forEach { (key, label) ->
            val active = key == selected || (key == "library" && selected in setOf("tools", "arcade", "explore"))
            val item = TextView(activity).apply {
                text = label
                gravity = Gravity.CENTER
                textSize = 11f
                setTypeface(android.graphics.Typeface.DEFAULT, if (active) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
                setTextColor(if (active) CompanionUi.accent else CompanionUi.muted)
                minHeight = CompanionUi.dp(activity, 48)
                setPadding(CompanionUi.dp(activity, 6), CompanionUi.dp(activity, 8), CompanionUi.dp(activity, 6), CompanionUi.dp(activity, 8))
                background = if (active) CompanionUi.panel(activity, CompanionUi.surfaceRaised, 14) else null
                isClickable = true
                isFocusable = true
                contentDescription = label
                setOnClickListener {
                    if (active) return@setOnClickListener
                    val target = when (key) {
                        "home" -> MikoHomeActivity::class.java
                        "chat" -> ChatActivity::class.java
                        "library" -> MikoToolsActivity::class.java
                        else -> MikoSettingsHubActivity::class.java
                    }
                    activity.startActivity(Intent(activity, target).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
                    activity.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                }
            }
            bar.addView(item, LinearLayout.LayoutParams(0, -1, 1f))
        }
        shell.addView(bar, LinearLayout.LayoutParams(-1, CompanionUi.dp(activity, 58)))
        return shell
    }
}
