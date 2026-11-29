package com.chibicompanion

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import kotlin.random.Random

class MikoGamesActivity : Activity() {
    private lateinit var root: LinearLayout
    private var game = "menu"
    private var board = MutableList(9) { "" }
    private var memoryCards = mutableListOf<Int>()
    private var memoryOpen = mutableListOf<Int>()
    private var memoryMatched = mutableSetOf<Int>()
    private var target = 0
    private var guesses = 0
    private var scoreYou = 0
    private var scoreMiko = 0
    private var rpsRound = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CompanionUi.applySystemBars(this)
        showMenu()
    }

    private fun base(title: String, subtitle: String) {
        root = CompanionUi.column(this, 14).apply {
            setPadding(CompanionUi.dp(this@MikoGamesActivity, 20), CompanionUi.dp(this@MikoGamesActivity, 18),
                CompanionUi.dp(this@MikoGamesActivity, 20), CompanionUi.dp(this@MikoGamesActivity, 28))
            setBackgroundColor(CompanionUi.bg)
        }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(root) }
        setContentView(scroll)
        root.addView(CompanionUi.button(this, "←  Back to games") { showMenu() })
        root.addView(CompanionUi.heading(this, title, 25f))
        root.addView(CompanionUi.text(this, subtitle, 13f, CompanionUi.muted))
        val mood = when {
            subtitle.contains("win", ignoreCase = true) || subtitle.contains("proud", ignoreCase = true) ||
                subtitle.contains("impressed", ignoreCase = true) -> "happy"
            subtitle.contains("thinking", ignoreCase = true) || subtitle.contains("guess", ignoreCase = true) -> "thinking"
            subtitle.contains("try", ignoreCase = true) || subtitle.contains("not a match", ignoreCase = true) -> "annoyed"
            else -> "idle"
        }
        val miko = MikoSpriteView(this).apply { setMood(mood) }
        root.addView(miko, LinearLayout.LayoutParams(-1, CompanionUi.dp(this, 150)))
    }

    private fun showMenu() {
        game = "menu"
        base("Play with Miko ♡", "A little break together. All games work offline.")
        gameCard("✦", "Tic-Tac-Toe", "Can you beat Miko?") { startTicTacToe() }
        gameCard("♡", "Memory Match", "Find all matching pairs.") { startMemory() }
        gameCard("✊", "Rock-Paper-Scissors", "Best of five against Miko.") { startRps() }
        gameCard("❔", "Number Guess", "Guess Miko's secret number from 1 to 50.") { startGuess() }
    }

    private fun gameCard(icon: String, title: String, detail: String, action: () -> Unit) {
        val card = CompanionUi.card(this, 14, CompanionUi.surfaceRaised).apply {
            isClickable = true; isFocusable = true; setOnClickListener { action() }
            addView(CompanionUi.heading(this@MikoGamesActivity, icon, 25f))
            addView(CompanionUi.text(this@MikoGamesActivity, title, 16f, CompanionUi.ink, true))
            addView(CompanionUi.text(this@MikoGamesActivity, detail, 12f, CompanionUi.muted))
        }
        root.addView(card)
    }

    private fun startTicTacToe() {
        game = "ttt"; board = MutableList(9) { "" }
        renderTicTacToe("You are X. Miko is O. Your turn!")
    }

    private fun renderTicTacToe(status: String) {
        base("Tic-Tac-Toe", status)
        val grid = GridLayout(this).apply { columnCount = 3; rowCount = 3 }
        board.forEachIndexed { index, mark ->
            val cell = Button(this).apply {
                text = mark.ifBlank { " " }; textSize = 25f
                setTextColor(CompanionUi.ink)
                setBackgroundColor(if (mark == "X") Color.rgb(39, 87, 158) else if (mark == "O") Color.rgb(95, 61, 145) else CompanionUi.surfaceRaised)
                isAllCaps = false
                setOnClickListener { playTicTacToe(index) }
            }
            grid.addView(cell, GridLayout.LayoutParams().apply {
                width = 0; height = CompanionUi.dp(this@MikoGamesActivity, 76)
                columnSpec = GridLayout.spec(index % 3, 1f)
                rowSpec = GridLayout.spec(index / 3, 1f)
                setMargins(CompanionUi.dp(this@MikoGamesActivity, 3), CompanionUi.dp(this@MikoGamesActivity, 3),
                    CompanionUi.dp(this@MikoGamesActivity, 3), CompanionUi.dp(this@MikoGamesActivity, 3))
            })
        }
        root.addView(grid)
        root.addView(CompanionUi.button(this, "New round") { startTicTacToe() })
    }

    private fun winner(): String? {
        val lines = listOf(listOf(0,1,2),listOf(3,4,5),listOf(6,7,8),listOf(0,3,6),
            listOf(1,4,7),listOf(2,5,8),listOf(0,4,8),listOf(2,4,6))
        return lines.firstNotNullOfOrNull { line ->
            val v = board[line[0]]
            if (v.isNotEmpty() && line.all { board[it] == v }) v else null
        }
    }

    private fun playTicTacToe(index: Int) {
        if (board[index].isNotEmpty() || winner() != null || board.all { it.isNotEmpty() }) return
        board[index] = "X"
        var result = winner()
        if (result == null && board.any { it.isEmpty() }) {
            val move = bestMikoMove()
            if (move >= 0) board[move] = "O"
            result = winner()
        }
        val message = when (result) {
            "X" -> "You win?! Hmph, lucky move! ♡"
            "O" -> "Miko wins! Ehehe, nice try!"
            else -> if (board.all { it.isNotEmpty() }) "It's a draw. Rematch?" else "Your turn, clever one!"
        }
        renderTicTacToe(message)
    }

    private fun bestMikoMove(): Int {
        val empty = board.indices.filter { board[it].isEmpty() }
        fun findMove(mark: String): Int? {
            for (i in empty) {
                board[i] = mark
                val wins = winner() == mark
                board[i] = ""
                if (wins) return i
            }
            return null
        }
        return findMove("O") ?: findMove("X") ?: (if (4 in empty) 4 else empty.randomOrNull() ?: -1)
    }

    private fun startMemory() {
        game = "memory"
        memoryCards = (1..6).flatMap { listOf(it, it) }.shuffled().toMutableList()
        memoryOpen.clear(); memoryMatched.clear()
        renderMemory("Tap two cards and find the matching pairs.")
    }

    private fun renderMemory(status: String) {
        base("Memory Match", status)
        val grid = GridLayout(this).apply { columnCount = 3; rowCount = 4 }
        memoryCards.forEachIndexed { index, value ->
            val visible = index in memoryOpen || index in memoryMatched
            val cell = Button(this).apply {
                text = if (visible) listOf("","✦","♡","☾","❀","★","♬")[value] else "?"
                textSize = 22f; isAllCaps = false
                setTextColor(CompanionUi.ink)
                setBackgroundColor(if (index in memoryMatched) Color.rgb(42, 105, 91) else CompanionUi.surfaceRaised)
                isEnabled = !visible && memoryOpen.size < 2
                setOnClickListener { flipMemory(index) }
            }
            grid.addView(cell, GridLayout.LayoutParams().apply {
                width = 0; height = CompanionUi.dp(this@MikoGamesActivity, 68)
                columnSpec = GridLayout.spec(index % 3, 1f); rowSpec = GridLayout.spec(index / 3, 1f)
                setMargins(CompanionUi.dp(this@MikoGamesActivity, 3), CompanionUi.dp(this@MikoGamesActivity, 3),
                    CompanionUi.dp(this@MikoGamesActivity, 3), CompanionUi.dp(this@MikoGamesActivity, 3))
            })
        }
        root.addView(grid)
        root.addView(CompanionUi.button(this, "Shuffle and restart") { startMemory() })
    }

    private fun flipMemory(index: Int) {
        if (memoryOpen.size >= 2 || index in memoryOpen || index in memoryMatched) return
        memoryOpen.add(index)
        if (memoryOpen.size == 2) {
            if (memoryCards[memoryOpen[0]] == memoryCards[memoryOpen[1]]) {
                memoryMatched.addAll(memoryOpen); memoryOpen.clear()
                renderMemory(if (memoryMatched.size == memoryCards.size) "You found every pair! Miko is impressed! ♡" else "A match! You're good at this!")
            } else {
                renderMemory("Not a match—remember their places!")
                android.os.Handler(mainLooper).postDelayed({
                    if (game == "memory" && memoryOpen.size == 2) { memoryOpen.clear(); renderMemory("Try another pair!") }
                }, 850)
            }
        } else renderMemory("Find the matching symbol.")
    }

    private fun startRps() {
        game = "rps"; scoreYou = 0; scoreMiko = 0; rpsRound = 0
        renderRps("Choose your move!")
    }

    private fun renderRps(status: String) {
        base("Rock-Paper-Scissors", "You $scoreYou  —  Miko $scoreMiko  ·  Round $rpsRound of 5")
        root.addView(CompanionUi.text(this, status, 17f, CompanionUi.ink, true))
        listOf("Rock" to "✊", "Paper" to "✋", "Scissors" to "✌").forEach { (name, icon) ->
            root.addView(CompanionUi.button(this, "$icon  $name") { playRps(name) })
        }
        root.addView(CompanionUi.button(this, "Restart match") { startRps() })
    }

    private fun playRps(choice: String) {
        if (rpsRound >= 5) return
        val miko = listOf("Rock", "Paper", "Scissors").random()
        val result = when {
            choice == miko -> "Draw!"
            (choice == "Rock" && miko == "Scissors") || (choice == "Paper" && miko == "Rock") || (choice == "Scissors" && miko == "Paper") -> { scoreYou++; "You win this round!" }
            else -> { scoreMiko++; "Miko wins this round!" }
        }
        rpsRound++
        val end = if (rpsRound == 5) when {
            scoreYou > scoreMiko -> "You won the match! Fine, you're pretty good. ♡"
            scoreMiko > scoreYou -> "Miko wins the match! Ehehe!"
            else -> "A perfect tie! Rematch?"
        } else result
        renderRps("$choice vs $miko — $end")
    }

    private fun startGuess() {
        game = "guess"; target = Random.nextInt(1, 51); guesses = 0
        renderGuess("I'm thinking of a number from 1 to 50. Can you guess it?")
    }

    private fun renderGuess(status: String) {
        base("Number Guess", status)
        val entry = EditText(this).apply {
            hint = "Your guess (1–50)"; inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setTextColor(CompanionUi.ink); setHintTextColor(CompanionUi.muted)
            background = CompanionUi.panel(this@MikoGamesActivity, CompanionUi.surfaceRaised, 14)
            setPadding(CompanionUi.dp(this@MikoGamesActivity, 14), CompanionUi.dp(this@MikoGamesActivity, 12),
                CompanionUi.dp(this@MikoGamesActivity, 14), CompanionUi.dp(this@MikoGamesActivity, 12))
        }
        root.addView(entry)
        root.addView(CompanionUi.button(this, "Guess!") {
            val guess = entry.text.toString().toIntOrNull()
            if (guess == null || guess !in 1..50) { Toast.makeText(this, "Choose a number from 1 to 50.", Toast.LENGTH_SHORT).show(); return@button }
            guesses++
            when {
                guess == target -> renderGuess("You got it in $guesses guesses! Miko is proud of you! ♡")
                guesses >= 8 -> renderGuess("Aww, out of tries! My number was $target. Play again?")
                guess < target -> renderGuess("$guess is too low. Try a little higher!")
                else -> renderGuess("$guess is too high. Try a little lower!")
            }
        })
        root.addView(CompanionUi.button(this, "New number") { startGuess() })
    }
}
