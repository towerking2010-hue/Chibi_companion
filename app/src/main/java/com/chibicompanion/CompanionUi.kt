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

/** Miko 3.0 visual tokens: quiet midnight, soft silver and restrained blue accents. */
object CompanionUi {
    val ink = Color.rgb(238, 243, 251)
    val muted = Color.rgb(157, 172, 194)
    val pink = Color.rgb(203, 164, 190)
    val lavender = Color.rgb(151, 170, 210)
    val cyan = Color.rgb(157, 190, 224)
    val accent = Color.rgb(177, 204, 239)
    val bg = Color.rgb(11, 17, 29)
    val white = Color.rgb(23, 33, 49)
    val surface = Color.rgb(19, 29, 44)
    val surfaceRaised = Color.rgb(29, 42, 61)
    val stroke = Color.rgb(45, 62, 84)
    val success = Color.rgb(145, 198, 174)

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
        text(c, value.uppercase(), 10f, cyan, true).apply { letterSpacing = .08f }

    fun heading(c: Context, value: String, size: Float = 25f): TextView =
        text(c, value, size, ink, true)

    fun button(c: Context, value: String, primary: Boolean = false, onClick: () -> Unit): TextView =
        text(c, value, 14f, if (primary) Color.rgb(12, 22, 36) else ink, true).apply {
            gravity = Gravity.CENTER
            minHeight = dp(c, 52)
            background = if (primary) panel(c, accent, 16) else panel(c, surfaceRaised, 16)
            setPadding(dp(c, 18), dp(c, 14), dp(c, 18), dp(c, 14))
            letterSpacing = .005f
            isClickable = true
            isFocusable = true
            elevation = 0f
            setOnTouchListener { view, event ->
                when (event.action) {
                    android.view.MotionEvent.ACTION_DOWN -> view.animate().alpha(.88f).setDuration(80).start()
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL ->
                        view.animate().alpha(1f).setDuration(120).start()
                }
                false
            }
            setOnClickListener { onClick() }
        }

    fun card(c: Context, padding: Int = 16, color: Int = surface): LinearLayout =
        column(c, padding).apply {
            background = panel(c, color, 22)
            elevation = 0f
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
        root.animate().alpha(1f).translationY(0f).setDuration(240L)
            .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        if (root is ViewGroup) {
            for (index in 0 until root.childCount) {
                val child = root.getChildAt(index)
                child.alpha = 0f
                child.translationY = dp(root.context, 10).toFloat()
                child.animate().alpha(1f).translationY(0f)
                    .setStartDelay((index * 28L).coerceAtMost(180L))
                    .setDuration(220L)
                    .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
            }
        }
    }

    fun applySystemBars(activity: android.app.Activity) {
        activity.window.statusBarColor = bg
        activity.window.navigationBarColor = bg
        activity.window.decorView.systemUiVisibility = 0
    }
}
