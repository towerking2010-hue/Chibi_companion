package com.chibicompanion

import android.content.Context

data class MikoChatMessage(val role: String, val content: String)

object ChatHistory {
    private const val PREF = "chat_history"

    @Synchronized fun add(ctx: Context, role: String, message: String) {
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val old = p.getString("lines", "") ?: ""
        val next = (old + "\n\n" + role + ": " + message).trim()
        p.edit().putString("lines", next.takeLast(14000)).apply()
    }

    @Synchronized fun clear(ctx: Context) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().remove("lines").apply()
    }

    @Synchronized fun read(ctx: Context): String =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("lines", "")
            ?.takeIf { it.isNotBlank() } ?: ""

    /**
     * Converts the legacy transcript into real chat turns. Existing on-device
     * history remains readable; no migration or data deletion is required.
     */
    @Synchronized fun messages(ctx: Context): List<MikoChatMessage> {
        return read(ctx).split("\n\n")
            .mapNotNull { entry ->
                val separator = entry.indexOf(": ")
                if (separator <= 0) return@mapNotNull null
                val label = entry.substring(0, separator).trim()
                val content = entry.substring(separator + 2).trim()
                if (content.isBlank()) return@mapNotNull null
                val role = when (label.lowercase()) {
                    "you", "user" -> "user"
                    "miko", "assistant" -> "assistant"
                    else -> return@mapNotNull null
                }
                MikoChatMessage(role, content)
            }
    }

    /** Returns a bounded recent window to protect memory and provider token budgets. */
    @Synchronized fun recentMessages(
        ctx: Context,
        maxMessages: Int = 16,
        maxCharacters: Int = 10000
    ): List<MikoChatMessage> {
        if (maxMessages <= 0 || maxCharacters <= 0) return emptyList()
        val selected = ArrayList<MikoChatMessage>()
        var characters = 0
        for (message in messages(ctx).asReversed()) {
            if (selected.size >= maxMessages) break
            val remaining = maxCharacters - characters
            if (remaining <= 0) break
            val bounded = if (message.content.length > remaining) {
                if (selected.isNotEmpty()) break
                message.copy(content = message.content.takeLast(remaining))
            } else message
            selected.add(bounded)
            characters += bounded.content.length
        }
        return selected.asReversed()
    }
}
