package com.chibicompanion

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/** User-enabled bridge for operating visible UI in other apps. Screen contents stay local. */
class MikoAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() { super.onServiceConnected(); active = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
    override fun onDestroy() { if (active === this) active = null; super.onDestroy() }

    private fun targetRoot(): android.view.accessibility.AccessibilityNodeInfo? {
        // Prefer the foreground app over Miko's own floating overlay window.
        val external = windows.asSequence()
            .filter { it.isActive || it.isFocused }
            .sortedByDescending { it.layer }
            .mapNotNull { runCatching { it.root }.getOrNull() }
            .firstOrNull { it.packageName?.toString() != packageName }
        return external ?: rootInActiveWindow
    }

    fun tapVisibleText(query: String): Boolean {
        val root = targetRoot() ?: return false
        val target = findMatchingNode(root, query) ?: return false
        var clickable: AccessibilityNodeInfo? = target
        while (clickable != null && !clickable.isClickable) clickable = clickable.parent
        return (clickable ?: target).performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    fun tapFirstResultTitle(query: String): Boolean {
        val root = targetRoot() ?: return false
        val target = findResultNode(root, query) ?: return false
        var clickable: AccessibilityNodeInfo? = target
        while (clickable != null && !clickable.isClickable) clickable = clickable.parent
        return (clickable ?: target).performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    fun submitFocusedText(): Boolean {
        val root = rootInActiveWindow ?: return false
        val target = findKeyboardActionNode(root) ?: return false
        var clickable: AccessibilityNodeInfo? = target
        while (clickable != null && !clickable.isClickable) clickable = clickable.parent
        return (clickable ?: target).performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    fun enterText(value: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val field = findFocusedEditable(root) ?: return false
        val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value) }
        return field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun scroll(direction: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val forward = direction.equals("down", true) || direction.equals("forward", true)
        val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        val scrollable = findScrollable(root)
        if (scrollable != null && scrollable.performAction(action)) return true
        val width = resources.displayMetrics.widthPixels.toFloat()
        val height = resources.displayMetrics.heightPixels.toFloat()
        val x = width * 0.5f
        val fromY = if (forward) height * 0.78f else height * 0.28f
        val toY = if (forward) height * 0.28f else height * 0.78f
        val path = Path().apply { moveTo(x, fromY); lineTo(x, toY) }
        val gesture = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 360)).build()
        return dispatchGesture(gesture, null, null)
    }

    fun goBack() = performGlobalAction(GLOBAL_ACTION_BACK)
    fun goHome() = performGlobalAction(GLOBAL_ACTION_HOME)
    fun showNotifications() = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
    fun showQuickSettings() = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)

    fun describeCurrentScreen(): String {
        val root = rootInActiveWindow ?: return "I can't read the current app screen. Open the app you want me to inspect, then ask again."
        val appName = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(root.packageName?.toString().orEmpty(), 0)).toString()
        }.getOrDefault("the current app")
        val labels = ArrayList<String>()
        collectVisibleLabels(root, labels, 0)
        val unique = labels.distinct().take(35)
        return if (unique.isEmpty()) "You're in $appName. This screen doesn't expose readable labels."
        else "You're in $appName. I can see: " + unique.joinToString("; ")
    }

    fun launchAppByName(name: String): Boolean {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val app = packageManager.queryIntentActivities(launcher, 0).firstOrNull { info ->
            info.loadLabel(packageManager).toString().let { it.equals(name.trim(), true) || it.contains(name.trim(), true) }
        } ?: return false
        val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setClassName(app.activityInfo.packageName, app.activityInfo.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launch)
        return true
    }

    private fun findKeyboardActionNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val label = listOfNotNull(node.text?.toString(), node.contentDescription?.toString()).joinToString(" ").trim()
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        val lowerScreen = bounds.centerY() >= resources.displayMetrics.heightPixels * 0.52f
        if (node.isVisibleToUser && lowerScreen && !node.isPassword &&
            (label.equals("Search", true) || label.equals("Go", true) || label.equals("Enter", true)) &&
            (node.isClickable || node.parent?.isClickable == true)) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findKeyboardActionNode(child)
            if (found != null) return found
        }
        return null
    }

    private fun findResultNode(node: AccessibilityNodeInfo, query: String): AccessibilityNodeInfo? {
        val label = listOfNotNull(node.text?.toString(), node.contentDescription?.toString()).joinToString(" ").trim()
        if (node.isVisibleToUser && !node.isEditable && !node.isPassword && label.contains(query, true) &&
            (node.isClickable || node.parent?.isClickable == true)) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findResultNode(child, query)
            if (found != null) return found
        }
        return null
    }

    private fun findMatchingNode(node: AccessibilityNodeInfo, query: String): AccessibilityNodeInfo? {
        val label = listOfNotNull(node.text?.toString(), node.contentDescription?.toString()).joinToString(" ").trim()
        if (node.isVisibleToUser && label.contains(query, true) && (node.isClickable || node.isFocusable || node.parent?.isClickable == true)) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findMatchingNode(child, query)
            if (found != null) return found
        }
        return null
    }

    private fun findFocusedEditable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isFocused && node.isEditable && !node.isPassword) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findFocusedEditable(child)
            if (found != null) return found
        }
        return null
    }

    private fun findScrollable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findScrollable(child)
            if (found != null) return found
        }
        return null
    }

    private fun collectVisibleLabels(node: AccessibilityNodeInfo, output: MutableList<String>, depth: Int) {
        if (depth > 18 || output.size >= 45) return
        if (node.isVisibleToUser && !node.isPassword) {
            listOfNotNull(node.text?.toString()?.trim(), node.contentDescription?.toString()?.trim())
                .filter { it.isNotBlank() }.forEach { output.add(it) }
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectVisibleLabels(child, output, depth + 1)
        }
    }

    companion object {
        @Volatile private var active: MikoAccessibilityService? = null
        fun isEnabled(context: Context): Boolean {
            val expected = context.packageName + "/" + MikoAccessibilityService::class.java.name
            val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            return TextUtils.SimpleStringSplitter(':').run { setString(enabled); any { it.equals(expected, true) } }
        }
        private fun <T> onServiceThread(fallback: T, block: (MikoAccessibilityService) -> T): T {
            val service = active ?: return fallback
            if (Looper.myLooper() == Looper.getMainLooper()) return runCatching { block(service) }.getOrDefault(fallback)
            val result = AtomicReference<T>(fallback)
            val latch = CountDownLatch(1)
            Handler(Looper.getMainLooper()).post {
                result.set(runCatching { block(service) }.getOrDefault(fallback))
                latch.countDown()
            }
            latch.await(2, TimeUnit.SECONDS)
            return result.get()
        }
        fun tap(query: String) = onServiceThread(false) { it.tapVisibleText(query) }
        fun type(value: String) = onServiceThread(false) { it.enterText(value) }
        fun submit() = onServiceThread(false) { it.submitFocusedText() }
        fun tapResultTitle(query: String) = onServiceThread(false) { it.tapFirstResultTitle(query) }
        fun scroll(direction: String) = onServiceThread(false) { it.scroll(direction) }
        fun back() = onServiceThread(false) { it.goBack() }
        fun home() = onServiceThread(false) { it.goHome() }
        fun notifications() = onServiceThread(false) { it.showNotifications() }
        fun quickSettings() = onServiceThread(false) { it.showQuickSettings() }
        fun screenSummary() = onServiceThread("Enable Miko Control in Android Accessibility settings first.") { it.describeCurrentScreen() }
        fun launchApp(name: String) = onServiceThread(false) { it.launchAppByName(name) }
    }
}
