package com.chibicompanion

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.app.Activity
import android.app.UiModeManager
import android.content.res.Configuration

/** Shared Aurora design tokens. Palette is refreshed from the user's persistent appearance choice. */
object CompanionUi {
    var ink = Color.rgb(43, 37, 66); private set
    var muted = Color.rgb(126, 117, 151); private set
    val pink = Color.rgb(244, 169, 203)
    val lavender = Color.rgb(185, 169, 246)
    val cyan = Color.rgb(130, 207, 226)
    var accent = Color.rgb(108, 91, 214); private set
    var bg = Color.rgb(249, 247, 253); private set
    var white = Color.WHITE; private set
    var surface = Color.WHITE; private set
    var surfaceRaised = Color.rgb(242, 238, 250); private set
    var stroke = Color.rgb(231, 224, 243); private set
    val success = Color.rgb(91, 165, 137)

    const val PREFS = "miko_appearance"
    const val KEY_MODE = "theme_mode"
    const val MODE_SYSTEM = "system"
    const val MODE_LIGHT = "light"
    const val MODE_DARK = "dark"

    fun selectedMode(c: Context): String =
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_MODE, MODE_SYSTEM) ?: MODE_SYSTEM

    fun isDark(c: Context): Boolean {
        val mode = selectedMode(c)
        return when (mode) {
            MODE_DARK -> true
            MODE_LIGHT -> false
            else -> (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
    }

    fun refreshPalette(c: Context) {
        if (isDark(c)) {
            ink = Color.rgb(245, 240, 255)
            muted = Color.rgb(183, 174, 207)
            accent = Color.rgb(190, 174, 255)
            bg = Color.rgb(19, 17, 34)
            white = Color.rgb(35, 31, 55)
            surface = Color.rgb(35, 31, 55)
            surfaceRaised = Color.rgb(49, 43, 73)
            stroke = Color.rgb(70, 61, 96)
        } else {
            ink = Color.rgb(43, 37, 66)
            muted = Color.rgb(126, 117, 151)
            accent = Color.rgb(108, 91, 214)
            bg = Color.rgb(249, 247, 253)
            white = Color.WHITE
            surface = Color.WHITE
            surfaceRaised = Color.rgb(242, 238, 250)
            stroke = Color.rgb(231, 224, 243)
        }
    }

    fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    fun panel(c: Context, color: Int = white, radius: Int = 22): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(c, radius).toFloat()
            setStroke(dp(c, 1), stroke)
        }

    fun gradient(c: Context, a: Int, b: Int, radius: Int = 24): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(a, b)).apply {
            cornerRadius = dp(c, radius).toFloat()
            setStroke(dp(c, 1), stroke)
        }

    fun text(c: Context, value: String, size: Float, color: Int = ink, bold: Boolean = false): TextView =
        TextView(c).apply {
            text = value
            textSize = size
            setTextColor(color)
            includeFontPadding = false
            typeface = if (bold) Typeface.create("sans-serif-medium", Typeface.NORMAL)
                else Typeface.create("sans-serif", Typeface.NORMAL)
        }

    fun eyebrow(c: Context, value: String): TextView =
        text(c, value.uppercase(), 9f, accent, true).apply { letterSpacing = .14f }

    fun heading(c: Context, value: String, size: Float = 25f): TextView =
        text(c, value, size, ink, true)

    fun button(c: Context, value: String, primary: Boolean = false, onClick: () -> Unit): TextView =
        text(c, value, 14f, if (primary) Color.WHITE else ink, true).apply {
            gravity = Gravity.CENTER
            minHeight = dp(c, 52)
            background = if (primary) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(111, 94, 221), Color.rgb(153, 129, 235))).apply {
                    cornerRadius = dp(c, 18).toFloat()
                } else panel(c, surfaceRaised, 18)
            setPadding(dp(c, 18), dp(c, 14), dp(c, 18), dp(c, 14))
            letterSpacing = .01f
            isClickable = true
            isFocusable = true
            setOnTouchListener { view, event ->
                when (event.action) {
                    android.view.MotionEvent.ACTION_DOWN -> view.animate().alpha(.88f).scaleX(.985f).scaleY(.985f).setDuration(80).start()
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL ->
                        view.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(120).start()
                }
                false
            }
            setOnClickListener { onClick() }
        }

    fun card(c: Context, padding: Int = 16, color: Int = surface): LinearLayout =
        column(c, padding).apply {
            background = panel(c, color, 24)
            elevation = dp(c, 2).toFloat()
            setPadding(dp(c, padding + 2), dp(c, padding + 2), dp(c, padding + 2), dp(c, padding + 2))
        }

    fun spacer(c: Context, h: Int): View =
        View(c).apply { layoutParams = LinearLayout.LayoutParams(1, dp(c, h)) }

    fun column(c: Context, padding: Int = 0) = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(c, padding), dp(c, padding), dp(c, padding), dp(c, padding))
    }

    fun row(c: Context) = LinearLayout(c).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    fun animateEntrance(root: View) {
        root.alpha = 0f
        root.translationY = dp(root.context, 8).toFloat()
        root.animate().alpha(1f).translationY(0f).setDuration(260L)
            .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        if (root is ViewGroup) {
            for (index in 0 until root.childCount) {
                val child = root.getChildAt(index)
                child.alpha = 0f
                child.translationY = dp(root.context, 12).toFloat()
                child.animate().alpha(1f).translationY(0f)
                    .setStartDelay((index * 36L).coerceAtMost(240L))
                    .setDuration(260L)
                    .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
            }
        }
    }

    fun applyPlatformNightMode(context: Context) {
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            val manager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
            val mode = when (selectedMode(context)) {
                MODE_DARK -> UiModeManager.MODE_NIGHT_YES
                MODE_LIGHT -> UiModeManager.MODE_NIGHT_NO
                else -> UiModeManager.MODE_NIGHT_AUTO
            }
            if (manager?.nightMode != mode) manager?.setApplicationNightMode(mode)
        }
    }

    fun applySystemBars(activity: Activity) {
        applyPlatformNightMode(activity)
        refreshPalette(activity)
        activity.window.statusBarColor = bg
        activity.window.navigationBarColor = bg
        activity.window.decorView.systemUiVisibility = if (isDark(activity)) 0 else
            (View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR)
    }
}