package com.chibicompanion

import android.content.Context

/** Cross-app automation is deliberately unavailable in the permission-minimized sideload edition. */
object MikoTaskExecutor {
    fun tryRun(context: Context, raw: String): String? {
        val request = raw.trim()
        val isCrossAppAutomation = Regex(
            """(?is)^(?:miko[, ]*)?(?:please )?(?:open|launch)\s+youtube\s+(?:and\s+)?search\s+(?:for\s+)?.+\s+(?:and\s+)?play\s+(?:the\s+)?(?:first|second).*"""
        ).matches(request)
        return if (isCrossAppAutomation) {
            "Cross-app phone control isn't included in this Miko sideload edition. You can still open YouTube yourself and ask me for help with what to search. ♡"
        } else null
    }
}