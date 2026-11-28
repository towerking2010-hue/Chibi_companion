package com.chibicompanion

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlin.math.max
import kotlin.math.min

/**
 * Optional screen-layout awareness. It reads only visible UI element bounds (never node text,
 * passwords, or typed content) and moves the floating avatar only when another corner is clearly
 * less obstructive. If the screen is uniformly occupied, it leaves the user's saved position alone.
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
        val dm = resources.displayMetrics
        val screenW = dm.widthPixels
        val screenH = dm.heightPixels
        val avatarW = CompanionUi.dp(this, 190)
        val avatarH = CompanionUi.dp(this, 270)
        val margin = CompanionUi.dp(this, 20)
        val topSafe = CompanionUi.dp(this, 36)
        val bottomSafe = CompanionUi.dp(this, 48)
        val maxX = (screenW - avatarW - margin).coerceAtLeast(margin)
        val maxY = (screenH - avatarH - bottomSafe).coerceAtLeast(topSafe)
        val candidates = listOf(
            Pair(margin, topSafe),
            Pair(maxX, topSafe),
            Pair(margin, maxY),
            Pair(maxX, maxY)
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
                val isHugeContainer = area > screenW.toLong() * screenH * 0.38
                if (!bounds.isEmpty && !isHugeContainer) {
                    val weight = when {
                        node.isClickable || node.isFocusable -> 4
                        node.isEditable -> 5
                        node.isScrollable -> 3
                        else -> 1
                    }
                    occupied.add(Pair(bounds, weight))
                }
                for (i in 0 until node.childCount) node.getChild(i)?.let(stack::add)
            }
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
        val current = getSharedPreferences("miko_floating_position", MODE_PRIVATE)
        val currentX = current.getInt("pos_x", margin).coerceIn(0, maxX)
        val currentY = current.getInt("pos_y", topSafe).coerceIn(topSafe, maxY)
        val currentScore = score(currentX, currentY)
        val bestScore = score(best.first, best.second)
        val meaningfulImprovement = currentScore > 0L && bestScore * 100L < currentScore * 72L
        if (meaningfulImprovement && (kotlin.math.abs(currentX - best.first) > avatarW / 2 ||
                kotlin.math.abs(currentY - best.second) > avatarH / 2)) {
            startService(Intent(this, FloatingCompanionService::class.java)
                .setAction(FloatingCompanionService.ACTION_AUTO_POSITION)
                .putExtra(FloatingCompanionService.EXTRA_POSITION_X, best.first)
                .putExtra(FloatingCompanionService.EXTRA_POSITION_Y, best.second))
        }
        root.recycle()
    }

    override fun onInterrupt() {
        handler.removeCallbacks(evaluate)
    }

    override fun onDestroy() {
        handler.removeCallbacks(evaluate)
        super.onDestroy()
    }
}
