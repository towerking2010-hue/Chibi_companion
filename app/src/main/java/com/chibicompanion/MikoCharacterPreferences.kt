package com.chibicompanion
import android.content.Context
object MikoCharacterPreferences {
    private const val FILE = "miko_character"
    private const val KEY = "home_greeting_mood"
    private val allowed = setOf("idle","happy","thinking","wave","annoyed","blush","sleepy","astonished")
    fun homeMood(context: Context): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY,"idle")?.takeIf { it in allowed } ?: "idle"
    fun setHomeMood(context: Context, mood: String) {
        if (mood in allowed) context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY,mood).apply()
    }
}