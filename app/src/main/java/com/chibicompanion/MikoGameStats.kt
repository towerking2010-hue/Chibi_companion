package com.chibicompanion

import android.content.Context

data class MikoGameScore(
    val wins: Int,
    val losses: Int,
    val draws: Int,
    val bestMemoryMoves: Int,
    val bestGuess: Int
)

object MikoGameStats {
    private const val PREFS = "miko_arcade_scoreboard"
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun snapshot(context: Context) = MikoGameScore(
        prefs(context).getInt("wins", 0),
        prefs(context).getInt("losses", 0),
        prefs(context).getInt("draws", 0),
        prefs(context).getInt("best_memory_moves", 0),
        prefs(context).getInt("best_guess", 0)
    )

    fun record(context: Context, game: String, result: String) {
        val p = prefs(context)
        val key = when (result) { "win" -> "wins"; "loss" -> "losses"; else -> "draws" }
        p.edit().putInt(key, p.getInt(key, 0) + 1)
            .putInt("${game}_${key}", p.getInt("${game}_${key}", 0) + 1).apply()
    }

    fun recordMemoryWin(context: Context, moves: Int) {
        if (moves <= 0) return
        val p = prefs(context)
        val old = p.getInt("best_memory_moves", 0)
        if (old == 0 || moves < old) p.edit().putInt("best_memory_moves", moves).apply()
    }

    fun recordGuessWin(context: Context, guesses: Int) {
        if (guesses <= 0) return
        val p = prefs(context)
        val old = p.getInt("best_guess", 0)
        if (old == 0 || guesses < old) p.edit().putInt("best_guess", guesses).apply()
    }

    fun reset(context: Context) { prefs(context).edit().clear().apply() }
}
