package com.chibicompanion

import android.content.Context
import java.time.LocalDate
import java.time.ZoneId

data class MikoBond(val xp: Int, val level: Int, val todayXp: Int)

object MikoBondStore {
    private const val PREFS = "miko_bond_v1"
    private const val DAILY_LIMIT = 25
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun snapshot(context: Context): MikoBond {
        val p = prefs(context)
        val today = LocalDate.now(ZoneId.systemDefault()).toString()
        val storedDay = p.getString("day", "")
        val todayXp = if (storedDay == today) p.getInt("today_xp", 0) else 0
        val xp = p.getInt("xp", 0).coerceAtLeast(0)
        return MikoBond(xp, levelFor(xp), todayXp)
    }

    @Synchronized fun recordConversation(context: Context): MikoBond {
        val p = prefs(context)
        val today = LocalDate.now(ZoneId.systemDefault()).toString()
        val todayXp = if (p.getString("day", "") == today) p.getInt("today_xp", 0) else 0
        if (todayXp < DAILY_LIMIT) {
            p.edit().putString("day", today).putInt("today_xp", todayXp + 5)
                .putInt("xp", (p.getInt("xp", 0) + 5).coerceAtMost(100000)).apply()
        }
        return snapshot(context)
    }


    /** One local daily arcade completion reward; no cloud account or purchase is involved. */
    @Synchronized fun recordArcadeReward(context: Context): Boolean {
        val p = prefs(context)
        val today = LocalDate.now(ZoneId.systemDefault()).toString()
        if (p.getString("arcade_bonus_day", "") == today) return false
        p.edit().putString("arcade_bonus_day", today)
            .putInt("xp", (p.getInt("xp", 0) + 10).coerceAtMost(100000)).apply()
        return true
    }

    fun progressToNextLevel(context: Context): Int {
        val xp = snapshot(context).xp
        return xp % 100
    }

    private fun levelFor(xp: Int) = 1 + xp / 100
}
