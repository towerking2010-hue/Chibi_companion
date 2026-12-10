package com.chibicompanion

import android.content.Context
import android.os.SystemClock

/**
 * Bounded, observe-act-verify task runner for supported cross-app workflows.
 * Runs on Miko's existing background reply worker; screen data remains on-device.
 */
object MikoTaskExecutor {
    fun tryRun(context: Context, raw: String): String? {
        val request = raw.trim()
        val match = Regex(
            """(?is)^(?:miko[, ]*)?(?:please )?(?:open|launch)\s+youtube\s+(?:and\s+)?search\s+(?:for\s+)?(.+?)\s+(?:and\s+)?play\s+(?:the\s+)?(?:first|second)(?:\s+or\s+(?:the\s+)?(?:first|second))?\s+result[.! ]*$"""
        ).matchEntire(request) ?: return null
        val query = match.groupValues[1]
            .replace(Regex("(?i)\\s+(?:song|video)$"), "")
            .trim().trim('"', '\'')
        if (query.isBlank()) return "What should I search for on YouTube?"

        if (!MikoAccessibilityService.isEnabled(context)) {
            return "I can do that, but first enable Miko Control in Settings → Miko Control → Android Accessibility settings."
        }

        fun waitForUi(ms: Long) {
            SystemClock.sleep(ms)
        }
        fun screen(): String = MikoAccessibilityService.screenSummary()
        fun tap(label: String, retries: Int = 2): Boolean {
            repeat(retries) {
                if (MikoAccessibilityService.tap(label)) return true
                waitForUi(500)
            }
            return false
        }

        return try {
            if (!MikoAccessibilityService.launchApp("YouTube")) {
                return "I couldn't find YouTube among the installed apps."
            }
            waitForUi(1500)
            var current = screen()
            if (!current.contains("YouTube", true)) {
                waitForUi(1000)
                current = screen()
            }
            if (!current.contains("YouTube", true)) {
                return "YouTube opened, but I couldn't verify that its screen is ready. I stopped instead of guessing."
            }

            if (!tap("Search", 3) && !tap("Search YouTube", 2)) {
                return "YouTube is open, but I couldn't find its Search control. I stopped safely."
            }
            waitForUi(650)
            if (!MikoAccessibilityService.type(query)) {
                return "I opened YouTube Search, but couldn't enter the search text. Tap the search field and try again."
            }
            waitForUi(350)
            if (!MikoAccessibilityService.submit()) {
                return "I entered '$query', but Android did not expose a Search action for the focused field. The search has not been submitted."
            }
            waitForUi(1800)
            current = screen()
            if (!current.contains("YouTube", true) || !current.contains(query, true)) {
                waitForUi(900)
                current = screen()
            }
            if (!current.contains(query, true)) {
                return "I submitted the YouTube search, but couldn't verify the results for '$query'. I left the results screen open."
            }
            if (!MikoAccessibilityService.tapResultTitle(query)) {
                return "I found the search results, but couldn't identify a tappable '$query' result. I left the results open for you."
            }
            waitForUi(1700)
            current = screen()
            if (!current.contains("YouTube", true)) {
                return "I selected a matching result, but couldn't verify YouTube's playback screen. Please check the phone."
            }
            "I searched YouTube for '$query' and selected the first visible matching result. Check the video title to make sure it's the one you wanted. ♡"
        } catch (_: Exception) {
            "I hit a problem while working in YouTube, so I stopped. You can continue manually from the current screen."
        }
    }
}
