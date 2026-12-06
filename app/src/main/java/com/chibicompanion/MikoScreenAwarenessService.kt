package com.chibicompanion

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Optional screen-layout awareness. Reads visible UI bounds only, never node text or typed content.
 * Moves Miko only when another corner is substantially less obstructive.
 */
class MikoScreenAwarenessService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private val evaluate = Runnable { chooseLeastObstructedCorner() }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOWS_CHANGED or
                AccessibilityEvent.TYPE_VIEW_SCROLLED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 650
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!MikoPresenceStore.isVisible(this)) return
        when (event?.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOWS_CHANGED,
            AccessibilityEvent.TYPE_VIEW_SCROLLED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                handler.removeCallbacks(evaluate)
                handler.postDelayed(evaluate, 550L)
            }
        }
    }

    private fun chooseLeastObstructedCorner() {
        if (!MikoPresenceStore.isVisible(this)) return
        val root = rootInActiveWindow ?: return
        try {
            val screenW = resources.displayMetrics.widthPixels
            val screenH = resources.displayMetrics.heightPixels
            val avatarW = CompanionUi.dp(this, 190)
            val avatarH = CompanionUi.dp(this, 270)
            val margin = CompanionUi.dp(this, 20)
            val topSafe = CompanionUi.dp(this, 36)
            val bottomSafe = CompanionUi.dp(this, 48)
            val maxX = (screenW - avatarW - margin).coerceAtLeast(margin)
            val maxY = (screenH - avatarH - bottomSafe).coerceAtLeast(topSafe)
            val candidates = listOf(
                margin to topSafe, maxX to topSafe,
                margin to maxY, maxX to maxY
            )

            val occupied = ArrayList<Pair<Rect, Int>>()
            val stack = ArrayDeque<AccessibilityNodeInfo>()
            stack.add(root)
            var visited = 0
            while (stack.isNotEmpty() && visited < 360) {
                val node = stack.removeLast()
                visited++
                if (node.isVisibleToUser) {
                    val bounds = Rect()
                    node.getBoundsInScreen(bounds)
                    val area = bounds.width().toLong() * bounds.height().toLong()
                    if (!bounds.isEmpty && area <= screenW.toLong() * screenH * 0.38) {
                        val weight = when {
                            node.isEditable -> 5
                            node.isClickable || node.isFocusable -> 4
                            node.isScrollable -> 3
                            else -> 1
                        }
                        occupied.add(bounds to weight)
                    }
                    for (i in 0 until node.childCount) {
                        node.getChild(i)?.let(stack::add)
                    }
                }
                node.recycle()
            }

            fun score(x: Int, y: Int): Long {
                val avatarRect = Rect(x, y, x + avatarW, y + avatarH)
                var total = 0L
                for ((rect, weight) in occupied) {
                    val intersection = Rect()
                    if (intersection.setIntersect(avatarRect, rect)) {
                        total += intersection.width().toLong() * intersection.height() * weight
                    }
                }
                return total
            }

            val best = candidates.minByOrNull { score(it.first, it.second) } ?: return
            val prefs = getSharedPreferences("miko_floating_position", MODE_PRIVATE)
            val currentX = prefs.getInt("pos_x", margin).coerceIn(0, maxX)
            val currentY = prefs.getInt("pos_y", topSafe).coerceIn(topSafe, maxY)
            val currentScore = score(currentX, currentY)
            val bestScore = score(best.first, best.second)
            if (currentScore > 0L && bestScore * 100L < currentScore * 72L &&
                (kotlin.math.abs(currentX - best.first) > avatarW / 2 ||
                    kotlin.math.abs(currentY - best.second) > avatarH / 2)) {
                startService(Intent(this, FloatingCompanionService::class.java)
                    .setAction(FloatingCompanionService.ACTION_AUTO_POSITION)
                    .putExtra(FloatingCompanionService.EXTRA_POSITION_X, best.first)
                    .putExtra(FloatingCompanionService.EXTRA_POSITION_Y, best.second))
            }
        } finally {
            root.recycle()
        }
    }

    override fun onInterrupt() { handler.removeCallbacks(evaluate) }
    override fun onDestroy() {
        handler.removeCallbacks(evaluate)
        super.onDestroy()
    }
}
