package com.chibicompanion

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/** Miko 5.0's compact floating dock. Four destinations, icon-led and thumb friendly. */
object MikoHubNavigation {
    fun attach(activity: Activity, content: View, selected: String): View {
        val shell = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(CompanionUi.bg)
        }
        shell.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        val dockWrap = LinearLayout(activity).apply {
            gravity = Gravity.CENTER
            setPadding(CompanionUi.dp(activity, 22), CompanionUi.dp(activity, 5),
                CompanionUi.dp(activity, 22), CompanionUi.dp(activity, 10))
            setBackgroundColor(Color.TRANSPARENT)
        }
        val dock = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(CompanionUi.white)
                cornerRadius = CompanionUi.dp(activity, 25).toFloat()
                setStroke(CompanionUi.dp(activity, 1), CompanionUi.stroke)
            }
            elevation = CompanionUi.dp(activity, 9).toFloat()
            setPadding(CompanionUi.dp(activity, 7), CompanionUi.dp(activity, 6),
                CompanionUi.dp(activity, 7), CompanionUi.dp(activity, 6))
        }
        val destinations = listOf(
            Triple("home", "⌂", "Home"),
            Triple("chat", "✧", "Talk"),
            Triple("space", "✧", "Space"),
            Triple("studio", "▦", "Studio"),
            Triple("settings", "⚙", "You")
        )
        destinations.forEach { (key, glyph, label) ->
            val active = key == selected || (key == "chat" && selected == "talk") || (key == "space" && selected == "room") || (key == "studio" && selected in setOf("library", "tools", "arcade", "explore")) || (key == "settings" && selected == "you")
            val item = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(CompanionUi.dp(activity, 4), CompanionUi.dp(activity, 4),
                    CompanionUi.dp(activity, 4), CompanionUi.dp(activity, 4))
                isClickable = true
                isFocusable = true
                contentDescription = label
                background = if (active) GradientDrawable().apply {
                    setColor(CompanionUi.surfaceRaised)
                    cornerRadius = CompanionUi.dp(activity, 18).toFloat()
                } else null
                setOnClickListener {
                    if (active) return@setOnClickListener
                    val target = when (key) {
                        "home" -> MikoHomeActivity::class.java
                        "chat" -> ChatActivity::class.java
                        "space" -> MikoRoomActivity::class.java
                        "studio" -> MikoToolsActivity::class.java
                        else -> MikoSettingsHubActivity::class.java
                    }
                    activity.startActivity(Intent(activity, target).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
                    activity.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                }
            }
            item.addView(TextView(activity).apply {
                text = glyph
                textSize = 21f
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(if (active) CompanionUi.accent else CompanionUi.muted)
            }, LinearLayout.LayoutParams(CompanionUi.dp(activity, 43), CompanionUi.dp(activity, 27)))
            item.addView(TextView(activity).apply {
                text = label
                textSize = 9f
                gravity = Gravity.CENTER
                setTextColor(if (active) CompanionUi.accent else CompanionUi.muted)
                typeface = Typeface.create("sans-serif-medium", if (active) Typeface.BOLD else Typeface.NORMAL)
            })
            dock.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
        }
        dockWrap.addView(dock, LinearLayout.LayoutParams(-1, -2))
        shell.addView(dockWrap, LinearLayout.LayoutParams(-1, -2))
        return shell
    }
}