package com.chibicompanion

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Optional, on-device screen layout helper. It reads only visible UI node bounds,
 * not their text content, and asks the floating service to dock Miko in a clear corner.
 */
class MikoScreenAwarenessService : AccessibilityService() {
    private var lastCheck = 0L
    private var lastTarget: Pair<Int, Int>? = null

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastCheck < 850L) return
        if (event?.eventType !in setOf(
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
                AccessibilityEvent.TYPE_WINDOWS_CHANGED,
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            )) return
        if (event.packageName?.toString() == packageName) return
        lastCheck = now
        val root = rootInActiveWindow ?: return
        try {
            val metrics = resources.displayMetrics
            val width = metrics.widthPixels
            val height = metrics.heightPixels
            val avatarW = dp(190)
            val avatarH = dp(270)
            val margin = dp(10)
            val top = dp(72)
            val bottom = (height - avatarH - dp(64)).coerceAtLeast(top)
            val candidates = listOf(
                Pair(margin, top), Pair((width - avatarW - margin).coerceAtLeast(margin), top),
                Pair(margin, bottom), Pair((width - avatarW - margin).coerceAtLeast(margin), bottom)
            ).distinct()
            val bounds = ArrayList<Rect>()
            collectBounds(root, bounds, 0)
            fun score(point: Pair<Int, Int>): Int {
                val area = Rect(point.first, point.second, point.first + avatarW, point.second + avatarH)
                return bounds.count { Rect.intersects(area, it) }
            }
            val best = candidates.minByOrNull { score(it) } ?: return
            val bestScore = score(best)
            // If all screen areas contain lots of meaningful controls/text, leave her where the user put her.
            if (bestScore > 5) return
            val prefs = getSharedPreferences("miko_floating_position", MODE_PRIVATE)
            val current = Pair(prefs.getInt("pos_x", margin), prefs.getInt("pos_y", top))
            if (score(current) <= bestScore + 2 || (best == lastTarget && current == best)) return
            lastTarget = best
            startService(Intent(this, FloatingCompanionService::class.java)
                .setAction(FloatingCompanionService.ACTION_SMART_POSITION)
                .putExtra("smart_x", best.first)
                .putExtra("smart_y", best.second))
        } finally {
            root.recycle()
        }
    }

    private fun collectBounds(node: AccessibilityNodeInfo, output: MutableList<Rect>, depth: Int) {
        if (depth > 18 || output.size >= 260) return
        if (node.isVisibleToUser && (node.isClickable || node.isFocusable || !node.text.isNullOrBlank() || !node.contentDescription.isNullOrBlank())) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (rect.width() > 0 && rect.height() > 0) output.add(rect)
        }
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            try { collectBounds(child, output, depth + 1) } finally { child.recycle() }
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    override fun onInterrupt() = Unit
}
