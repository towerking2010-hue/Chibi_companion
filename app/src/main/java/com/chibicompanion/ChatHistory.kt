package com.chibicompanion

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class MikoChatMessage(val role: String, val content: String)

object ChatHistory {
    private const val PREF = "chat_history"
    private const val LEGACY_KEY = "lines"
    private const val STRUCTURED_KEY = "turns_v2"
    private const val MAX_TURNS = 300

    @Synchronized fun add(ctx: Context, role: String, message: String) {
        val normalizedRole = when (role.lowercase()) {
            "you", "user" -> "user"
            "miko", "assistant" -> "assistant"
            else -> return
        }
        val clean = message.trim()
        if (clean.isBlank()) return
        val turns = readStructured(ctx).toMutableList()
        turns.add(MikoChatMessage(normalizedRole, clean))
        save(ctx, turns.takeLast(MAX_TURNS))
    }

    @Synchronized fun clear(ctx: Context) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .remove(LEGACY_KEY).remove(STRUCTURED_KEY).apply()
    }

    @Synchronized fun read(ctx: Context): String =
        messages(ctx).joinToString("\n\n") {
            (if (it.role == "user") "You" else "Miko") + ": " + it.content
        }

    /** Structured turns preserve multiline messages and explicit speaker roles. */
    @Synchronized fun messages(ctx: Context): List<MikoChatMessage> = readStructured(ctx)

    private fun readStructured(ctx: Context): List<MikoChatMessage> {
        val prefs = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val encoded = prefs.getString(STRUCTURED_KEY, null)
        if (!encoded.isNullOrBlank()) {
            return runCatching {
                val array = JSONArray(encoded)
                (0 until array.length()).mapNotNull { index ->
                    val item = array.optJSONObject(index) ?: return@mapNotNull null
                    val role = item.optString("role")
                    val content = item.optString("content").trim()
                    if (role !in setOf("user", "assistant") || content.isBlank()) null
                    else MikoChatMessage(role, content)
                }.takeLast(MAX_TURNS)
            }.getOrDefault(emptyList())
        }
        // Backward-compatible read of the previous plain-text transcript.
        val legacy = prefs.getString(LEGACY_KEY, "").orEmpty()
        return legacy.split("\n\n").mapNotNull { entry ->
            val separator = entry.indexOf(": ")
            if (separator <= 0) return@mapNotNull null
            val label = entry.substring(0, separator).trim().lowercase()
            val content = entry.substring(separator + 2).trim()
            val role = when (label) {
                "you", "user" -> "user"
                "miko", "assistant" -> "assistant"
                else -> return@mapNotNull null
            }
            if (content.isBlank()) null else MikoChatMessage(role, content)
        }.takeLast(MAX_TURNS)
    }

    private fun save(ctx: Context, turns: List<MikoChatMessage>) {
        val array = JSONArray()
        turns.forEach { turn ->
            array.put(JSONObject().put("role", turn.role).put("content", turn.content))
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString(STRUCTURED_KEY, array.toString()).apply()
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
