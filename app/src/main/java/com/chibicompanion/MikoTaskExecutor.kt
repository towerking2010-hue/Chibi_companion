package com.chibicompanion

import android.content.Context
import android.os.SystemClock

/**
 * Bounded, explicit phone commands. The accessibility bridge is only used after
 * the owner enables it in Android settings. No background screen scraping.
 */
object MikoTaskExecutor {
    private val sensitive = listOf(
        "send", "delete", "remove", "erase", "pay", "purchase", "buy", "transfer",
        "call", "share", "publish", "post", "confirm", "allow", "permission"
    )

    fun tryRun(context: Context, raw: String): String? {
        val request = raw.trim()
        val lower = request.lowercase()

        // App launching is an ordinary Android launcher intent. It must not be
        // gated behind Accessibility; reserve system-shade commands for the
        // opt-in control bridge below.
        val plainLaunch = Regex("""^(?:open|launch)\s+(?:app\s+)?[a-z0-9][a-z0-9 ._-]{0,50}$""", RegexOption.IGNORE_CASE)
            .matches(request)
        if (plainLaunch && lower !in setOf("open notifications", "open quick settings")) {
            return PhoneActions.tryHandle(context, request)
        }

        if (!BuildConfig.PHONE_CONTROL_ENABLED) {
            val wantsPhoneControl = Regex(
                """(?is)^(?:what'?s on my screen|describe my screen|read this screen|scroll (?:up|down)|go back|go home|open notifications|open quick settings|tap .+|click .+|type .+)$"""
            ).matches(request) || (
                request.contains("youtube", true) && request.contains("search", true) && request.contains("play", true)
            )
            if (wantsPhoneControl) {
                return "Cross-app phone control isn't included in this Miko Core build. You can still open installed apps by name and use Miko's other features."
            }
            return null
        }

        if (!MikoAccessibilityService.isEnabled(context)) {
            val wantsPhoneControl = Regex(
                """(?is)^(?:what'?s on my screen|describe my screen|read this screen|scroll (?:up|down)|go back|go home|open notifications|open quick settings|tap .+|click .+|type .+)$"""
            ).matches(request)
            if (wantsPhoneControl) return "I can help with that, but Miko Control is off. Open Settings → Phone control & screen awareness and enable it in Android Accessibility settings. ♡"
            return null
        }

        when {
            Regex("""^(?:what'?s on my screen|describe my screen|read this screen)$""", RegexOption.IGNORE_CASE).matches(request) ->
                return MikoAccessibilityService.screenSummary()

            Regex("""^(?:scroll down|scroll up)$""", RegexOption.IGNORE_CASE).matches(request) -> {
                val direction = if (lower.endsWith("down")) "down" else "up"
                return if (MikoAccessibilityService.scroll(direction)) "Okay, I scrolled $direction. ♡"
                    else "I couldn't scroll this screen. It may not expose a scrollable area."
            }

            Regex("""^go back$""", RegexOption.IGNORE_CASE).matches(request) ->
                return if (MikoAccessibilityService.back()) "Going back. ♡" else "Android didn't accept the Back action."

            Regex("""^go home$""", RegexOption.IGNORE_CASE).matches(request) ->
                return if (MikoAccessibilityService.home()) "Back to your Home screen. ♡" else "Android didn't accept the Home action."

            Regex("""^open notifications$""", RegexOption.IGNORE_CASE).matches(request) ->
                return if (MikoAccessibilityService.notifications()) "Opening notifications. ♡" else "I couldn't open notifications."

            Regex("""^open quick settings$""", RegexOption.IGNORE_CASE).matches(request) ->
                return if (MikoAccessibilityService.quickSettings()) "Opening Quick Settings. ♡" else "I couldn't open Quick Settings."

            Regex("""^(?:tap|click)\s+(.+)$""", RegexOption.IGNORE_CASE).matches(request) -> {
                val target = Regex("""^(?:tap|click)\s+(.+)$""", RegexOption.IGNORE_CASE)
                    .matchEntire(request)?.groupValues?.get(1)?.trim().orEmpty()
                if (sensitive.any { target.contains(it, true) }) {
                    return "I won't tap '$target' automatically. Please review and perform that sensitive action yourself."
                }
                if (!AssistantPreferences.trustedActionsEnabled(context)) {
                    return "Tapping controls is paused. Enable Trusted Actions in Miko's settings first."
                }
                return if (MikoAccessibilityService.tap(target)) "Tapped '$target'. ♡"
                    else "I couldn't find a visible, tappable control labelled '$target'. I didn't guess."
            }

            Regex("""^type\s+.+$""", RegexOption.IGNORE_CASE).matches(request) -> {
                if (!AssistantPreferences.trustedActionsEnabled(context)) {
                    return "Typing into other apps is paused. Enable Trusted Actions in Miko's settings first."
                }
                val value = request.replace(Regex("""^type\s+""", RegexOption.IGNORE_CASE), "")
                return if (MikoAccessibilityService.type(value)) "I entered the text in the focused field. I haven't submitted it."
                    else "I couldn't type there. Make sure a non-password text field is focused."
            }
        }

        return runYouTubeWorkflow(context, request)
    }

    private fun runYouTubeWorkflow(context: Context, request: String): String? {
        val match = Regex(
            """(?is)^(?:miko[, ]*)?(?:please )?(?:open|launch)\s+youtube\s+(?:and\s+)?search\s+(?:for\s+)?(.+?)\s+(?:and\s+)?play\s+(?:the\s+)?(?:first|second)(?:\s+or\s+(?:the\s+)?(?:first|second))?\s+result[.! ]*$"""
        ).matchEntire(request) ?: return null
        val query = match.groupValues[1].replace(Regex("""(?i)\s+(?:song|video)$"""), "").trim().trim('"', '\'')
        if (query.isBlank()) return "What should I search for on YouTube?"
        if (!AssistantPreferences.trustedActionsEnabled(context)) {
            return "YouTube automation is paused. Enable Trusted Actions first; you can still open YouTube yourself."
        }
        fun waitForUi(ms: Long) = SystemClock.sleep(ms)
        fun screen() = MikoAccessibilityService.screenSummary()
        fun tap(label: String, retries: Int = 2): Boolean {
            repeat(retries) { if (MikoAccessibilityService.tap(label)) return true else waitForUi(500) }
            return false
        }
        return try {
            if (!MikoAccessibilityService.launchApp("YouTube")) return "I couldn't find YouTube among installed apps."
            waitForUi(1500)
            var current = screen()
            if (!current.contains("YouTube", true)) { waitForUi(1000); current = screen() }
            if (!current.contains("YouTube", true)) return "YouTube opened, but I couldn't verify its screen. I stopped safely."
            if (!tap("Search", 3) && !tap("Search YouTube", 2)) return "I couldn't find YouTube Search. I stopped safely."
            waitForUi(650)
            if (!MikoAccessibilityService.type(query)) return "I opened Search, but couldn't enter the query."
            waitForUi(350)
            if (!MikoAccessibilityService.submit()) return "I entered the query but couldn't verify a Search action. It wasn't submitted."
            waitForUi(1800)
            current = screen()
            if (!current.contains(query, true)) { waitForUi(900); current = screen() }
            if (!current.contains(query, true)) return "I couldn't verify results for '$query'. I left YouTube open."
            if (!MikoAccessibilityService.tapResultTitle(query)) return "I couldn't identify a matching result. I left the results open."
            waitForUi(1200)
            "I selected the first visible matching result for '$query'. Please check the title; I can't verify what you hear. ♡"
        } catch (_: Exception) {
            "I hit a problem in YouTube and stopped. You can continue manually from the current screen."
        }
    }
}
