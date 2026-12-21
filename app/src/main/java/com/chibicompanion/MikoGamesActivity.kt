package com.chibicompanion

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.*
import kotlin.random.Random

class MikoGamesActivity : Activity() {
    private lateinit var root: LinearLayout
    private var game = "menu"
    private var board = MutableList(9) { "" }
    private var tttGrid: GridLayout? = null
    private var tttStatusView: TextView? = null
    private val tttCells = mutableListOf<Button>()
    private var memoryCards = mutableListOf<Int>()
    private var memoryOpen = mutableListOf<Int>()
    private var memoryMatched = mutableSetOf<Int>()
    private var memoryTurns = 0
    private var memoryGrid: GridLayout? = null
    private var memoryStatusView: TextView? = null
    private val memoryCells = mutableListOf<Button>()
    private var target = 0
    private var guesses = 0
    private var guessFinished = false
    private var scoreYou = 0
    private var scoreMiko = 0
    private var rpsRound = 0
    private var currentMiko: MikoSpriteView? = null

    private fun animateIn(view: View, delay: Long = 0L) {
        view.alpha = 0f
        view.translationY = CompanionUi.dp(this, 12).toFloat()
        view.animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(230)
            .setInterpolator(DecelerateInterpolator()).start()
    }

    private fun animateChildren(container: android.view.ViewGroup) {
        for (i in 0 until container.childCount) animateIn(container.getChildAt(i), i * 35L)
    }

    private fun animateReaction(view: View, reaction: String) {
        when (reaction) {
            "win" -> view.animate().scaleX(1.08f).scaleY(1.08f).translationY(-CompanionUi.dp(this, 10).toFloat())
                .setDuration(260).setInterpolator(OvershootInterpolator()).withEndAction {
                    view.animate().scaleX(1f).scaleY(1f).translationY(0f).setDuration(220).start()
                }.start()
            "lose" -> view.animate().translationX(CompanionUi.dp(this, 7).toFloat()).setDuration(65)
                .withEndAction { view.animate().translationX(-CompanionUi.dp(this, 7).toFloat()).setDuration(65)
                    .withEndAction { view.animate().translationX(0f).setDuration(65).start() }.start() }.start()
            else -> view.animate().alpha(1f).setDuration(180).start()
        }
    }

    private fun addGameResult(message: String) {
        val lower = message.lowercase()
        val isWin = listOf("you win", "you won", "got it", "found every pair", "proud of you").any { it in lower }
        val isLoss = listOf("miko wins", "out of tries").any { it in lower }
        if (isWin || isLoss) {
            val celebration = TextView(this).apply {
                text = if (isWin) "✦  ✨  ♡  ✨  ✦" else "♡  …  ♡"
                textSize = 25f
                gravity = Gravity.CENTER
                setTextColor(if (isWin) Color.rgb(108, 91, 214) else CompanionUi.muted)
                alpha = 0f
                scaleX = .65f; scaleY = .65f
            }
            root.addView(celebration, 0, LinearLayout.LayoutParams(-1, CompanionUi.dp(this, 48)))
            celebration.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(420)
                .setInterpolator(OvershootInterpolator()).start()
        }
    }

    override fun onResume() {
        super.onResume()
        if (MikoGameAudio.isEnabled(this)) MikoGameAudio.start()
    }

    override fun onPause() {
        MikoGameAudio.stop()
        super.onPause()
    }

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
        setContentView(MikoHubNavigation.attach(this, scroll, "arcade"))
        root.addView(CompanionUi.button(this, "←  Back to games") { showMenu() })
        root.addView(CompanionUi.heading(this, title, 25f))
        root.addView(CompanionUi.text(this, subtitle, 13f, CompanionUi.muted))
        // Animate the screen shell once; avoid stacking parent and child animations.
        root.alpha = 0f
        root.translationY = CompanionUi.dp(this, 8).toFloat()
        root.animate().alpha(1f).translationY(0f).setDuration(200)
            .setInterpolator(DecelerateInterpolator()).start()
        val mood = when {
            subtitle.contains("you win", ignoreCase = true) || subtitle.contains("you won", ignoreCase = true) ||
                subtitle.contains("proud", ignoreCase = true) || subtitle.contains("impressed", ignoreCase = true) ||
                subtitle.contains("found every pair", ignoreCase = true) || subtitle.contains("got it", ignoreCase = true) -> "happy"
            subtitle.contains("thinking", ignoreCase = true) || subtitle.contains("guess", ignoreCase = true) -> "thinking"
            subtitle.contains("miko wins", ignoreCase = true) || subtitle.contains("out of tries", ignoreCase = true) ||
                subtitle.contains("try", ignoreCase = true) || subtitle.contains("not a match", ignoreCase = true) -> "annoyed"
            else -> "idle"
        }
        val miko = MikoSpriteView(this).apply { setMood(mood) }
        currentMiko = miko
        root.addView(miko, LinearLayout.LayoutParams(-1, CompanionUi.dp(this, 150)))
        animateIn(miko, 70L)
        animateReaction(miko, if (mood == "happy") "win" else if (mood == "annoyed") "lose" else "idle")
        addGameResult(subtitle)
    }

    private fun showMenu() {
        game = "menu"
        base("Play with Miko ♡", "A little break together. All games work offline.")
        val score = MikoGameStats.snapshot(this)
        val scoreCard = CompanionUi.card(this, 16, CompanionUi.surfaceRaised)
        scoreCard.addView(CompanionUi.eyebrow(this, "MIKO ARCADE · YOUR RECORD"))
        scoreCard.addView(CompanionUi.heading(this, "Your scoreboard", 20f))
        scoreCard.addView(CompanionUi.text(this, "Wins ${score.wins}   ·   Losses ${score.losses}   ·   Draws ${score.draws}", 14f, CompanionUi.ink, true))
        scoreCard.addView(CompanionUi.text(this, "Best Memory Match: ${if (score.bestMemoryMoves > 0) score.bestMemoryMoves.toString() + " turns" else "—"}   ·   Best Number Guess: ${if (score.bestGuess > 0) score.bestGuess.toString() + " guesses" else "—"}", 12f, CompanionUi.muted))
        val extras = getSharedPreferences("miko_arcade_extras", 0)
        scoreCard.addView(CompanionUi.text(this, "Reaction best: ${extras.getInt("best_reaction", 0)} ms  ·  Puzzle wins: ${extras.getInt("puzzle_wins", 0)}  ·  Rhythm best: ${extras.getInt("rhythm_best", 0)}/8", 11f, CompanionUi.muted))
        scoreCard.addView(CompanionUi.button(this, if (MikoGameAudio.isEnabled(this)) "♫  Music: On" else "♫  Music: Off") { MikoGameAudio.setEnabled(this, !MikoGameAudio.isEnabled(this)); showMenu() })
        scoreCard.addView(CompanionUi.button(this, "Reset scoreboard") { MikoGameStats.reset(this); showMenu() })
        root.addView(scoreCard)
        animateIn(scoreCard, 50L)
        gameCard("✦", "Tic-Tac-Toe", "Can you beat Miko?") { startTicTacToe() }
        gameCard("♡", "Memory Match", "Find all matching pairs.") { startMemory() }
        gameCard("✊", "Rock-Paper-Scissors", "Best of five against Miko.") { startRps() }
        gameCard("❔", "Number Guess", "Guess Miko's secret number from 1 to 50.") { startGuess() }
        gameCard("⚡", "Reaction Test", "Wait for Miko's signal, then tap as fast as you can.") {
            startActivity(android.content.Intent(this, MikoChallengeActivity::class.java).putExtra("mode", "reaction"))
        }
        gameCard("✧", "Puzzle Room", "Memorize a pattern and repeat it with Miko.") {
            startActivity(android.content.Intent(this, MikoChallengeActivity::class.java).putExtra("mode", "puzzle"))
        }
        gameCard("♫", "Rhythm Game", "Tap once on each beat and build a streak.") {
            startActivity(android.content.Intent(this, MikoChallengeActivity::class.java).putExtra("mode", "rhythm"))
        }
        val dailyMode = when (java.time.LocalDate.now().dayOfYear % 3) { 0 -> "reaction"; 1 -> "puzzle"; else -> "rhythm" }
        gameCard("☀", "Daily Challenge", "A fresh little challenge every day · bonus practice!") {
            startActivity(android.content.Intent(this, MikoChallengeActivity::class.java).putExtra("mode", dailyMode).putExtra("daily_challenge", true))
        }
    }

    private fun gameCard(icon: String, title: String, detail: String, action: () -> Unit) {
        val card = CompanionUi.card(this, 14, CompanionUi.surfaceRaised).apply {
            isClickable = true; isFocusable = true; setOnClickListener { action() }
            addView(CompanionUi.heading(this@MikoGamesActivity, icon, 25f))
            addView(CompanionUi.text(this@MikoGamesActivity, title, 16f, CompanionUi.ink, true))
            addView(CompanionUi.text(this@MikoGamesActivity, detail, 12f, CompanionUi.muted))
        }
        root.addView(card)
        animateIn(card, root.childCount * 35L)
    }

    private fun startTicTacToe() {
        game = "ttt"; board = MutableList(9) { "" }
        tttGrid = null; tttStatusView = null; tttCells.clear()
        renderTicTacToe("You are X. Miko is O. Your turn!")
    }

    private fun renderTicTacToe(status: String) {
        val existingGrid = tttGrid
        if (existingGrid != null && existingGrid.parent != null && tttCells.size == board.size) {
            tttStatusView?.text = status
            board.forEachIndexed { index, mark ->
                val cell = tttCells[index]
                cell.text = mark.ifBlank { " " }
                cell.setBackgroundColor(if (mark == "X") Color.rgb(108, 91, 214) else if (mark == "O") Color.rgb(185, 169, 246) else CompanionUi.surfaceRaised)
                cell.isEnabled = mark.isEmpty() && winner() == null && board.any { it.isEmpty() }
                if (mark.isNotEmpty()) { cell.scaleX = .82f; cell.scaleY = .82f; cell.animate().scaleX(1f).scaleY(1f).setDuration(160).setInterpolator(OvershootInterpolator()).start() }
            }
            return
        }
        base("Tic-Tac-Toe", "You are X · Miko is O")
        tttStatusView = CompanionUi.text(this, status, 15f, CompanionUi.ink, true).also { root.addView(it) }
        val grid = GridLayout(this).apply { columnCount = 3; rowCount = 3 }
        board.forEachIndexed { index, mark ->
            val cell = Button(this).apply {
                text = mark.ifBlank { " " }; textSize = 25f
                setTextColor(CompanionUi.ink)
                setBackgroundColor(if (mark == "X") Color.rgb(39, 87, 158) else if (mark == "O") Color.rgb(95, 61, 145) else CompanionUi.surfaceRaised)
                isAllCaps = false
                setOnClickListener {
                    animate().scaleX(.88f).scaleY(.88f).setDuration(70).withEndAction {
                        animate().scaleX(1f).scaleY(1f).setDuration(90).start()
                        playTicTacToe(index)
                    }.start()
                }
            }
            tttCells.add(cell)
            grid.addView(cell, GridLayout.LayoutParams().apply {
                width = 0; height = CompanionUi.dp(this@MikoGamesActivity, 76)
                columnSpec = GridLayout.spec(index % 3, 1f)
                rowSpec = GridLayout.spec(index / 3, 1f)
                setMargins(CompanionUi.dp(this@MikoGamesActivity, 3), CompanionUi.dp(this@MikoGamesActivity, 3),
                    CompanionUi.dp(this@MikoGamesActivity, 3), CompanionUi.dp(this@MikoGamesActivity, 3))
            })
        }
        root.addView(grid)
        tttGrid = grid
        for (i in 0 until grid.childCount) {
            val cell = grid.getChildAt(i)
            cell.alpha = 0f
            cell.scaleX = .97f; cell.scaleY = .97f
            cell.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setStartDelay(i * 14L).setDuration(150)
                .setInterpolator(DecelerateInterpolator()).start()
        }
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
        MikoGameAudio.effect("tap")
        board[index] = "X"
        var result = winner()
        if (result == null && board.any { it.isEmpty() }) {
            val move = bestMikoMove()
            if (move >= 0) board[move] = "O"
            result = winner()
        }
        if (result == "X") { MikoGameStats.record(this, "ttt", "win"); MikoGameAudio.effect("win") }
        else if (result == "O") { MikoGameStats.record(this, "ttt", "loss"); MikoGameAudio.effect("loss") }
        else if (result == null && board.all { it.isNotEmpty() }) { MikoGameStats.record(this, "ttt", "draw"); MikoGameAudio.effect("match") }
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
        memoryOpen.clear(); memoryMatched.clear(); memoryTurns = 0
        memoryGrid = null; memoryStatusView = null; memoryCells.clear()
        renderMemory("Tap two cards and find the matching pairs.")
    }

    private fun renderMemory(status: String) {
        val existingGrid = memoryGrid
        if (existingGrid != null && existingGrid.parent != null && memoryCells.size == memoryCards.size) {
            memoryStatusView?.text = status
            memoryCards.forEachIndexed { index, value ->
                val visible = index in memoryOpen || index in memoryMatched
                memoryCells[index].text = if (visible) listOf("", "✦", "♡", "☾", "❀", "★", "♬")[value] else "?"
                memoryCells[index].setBackgroundColor(if (index in memoryMatched) Color.rgb(91, 165, 137) else CompanionUi.surfaceRaised)
                memoryCells[index].isEnabled = !visible && memoryOpen.size < 2
            }
            return
        }
        base("Memory Match", "Find all six pairs before Miko does!")
        memoryStatusView = CompanionUi.text(this, status, 15f, CompanionUi.ink, true).also { root.addView(it) }
        val grid = GridLayout(this).apply { columnCount = 3; rowCount = 4 }
        memoryCards.forEachIndexed { index, value ->
            val visible = index in memoryOpen || index in memoryMatched
            val cell = Button(this).apply {
                text = if (visible) listOf("","✦","♡","☾","❀","★","♬")[value] else "?"
                textSize = 22f; isAllCaps = false
                setTextColor(CompanionUi.ink)
                setBackgroundColor(if (index in memoryMatched) Color.rgb(42, 105, 91) else CompanionUi.surfaceRaised)
                isEnabled = !visible && memoryOpen.size < 2
                if (index in memoryMatched) {
                    scaleX = .86f; scaleY = .86f
                    animate().scaleX(1f).scaleY(1f).setDuration(220)
                        .setInterpolator(OvershootInterpolator()).start()
                }
                cameraDistance = CompanionUi.dp(this@MikoGamesActivity, 900).toFloat()
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                setOnClickListener {
                    isEnabled = false
                    animate().rotationY(90f).setDuration(115)
                        .setInterpolator(DecelerateInterpolator()).withEndAction {
                            rotationY = -90f
                            flipMemory(index)
                            animate().rotationY(0f).setDuration(115)
                                .setInterpolator(DecelerateInterpolator())
                                .withEndAction { isEnabled = index !in memoryMatched && index !in memoryOpen }.start()
                        }.start()
                }
            }
            memoryCells.add(cell)
            grid.addView(cell, GridLayout.LayoutParams().apply {
                width = 0; height = CompanionUi.dp(this@MikoGamesActivity, 68)
                columnSpec = GridLayout.spec(index % 3, 1f); rowSpec = GridLayout.spec(index / 3, 1f)
                setMargins(CompanionUi.dp(this@MikoGamesActivity, 3), CompanionUi.dp(this@MikoGamesActivity, 3),
                    CompanionUi.dp(this@MikoGamesActivity, 3), CompanionUi.dp(this@MikoGamesActivity, 3))
            })
        }
        root.addView(grid)
        for (i in 0 until grid.childCount) {
            val card = grid.getChildAt(i)
            card.alpha = 0f
            card.scaleX = .98f; card.scaleY = .98f
            card.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setStartDelay(i * 9L).setDuration(140)
                .setInterpolator(DecelerateInterpolator()).start()
        }
        memoryGrid = grid
        if (status.contains("not a match", ignoreCase = true)) {
            grid.translationX = CompanionUi.dp(this, 8).toFloat()
            grid.animate().translationX(0f).setDuration(260).start()
        }
        root.addView(CompanionUi.button(this, "Shuffle and restart") { startMemory() })
    }

    private fun flipMemory(index: Int) {
        if (memoryOpen.size >= 2 || index in memoryOpen || index in memoryMatched) return
        MikoGameAudio.effect("tap")
        memoryOpen.add(index)
        if (memoryOpen.size == 2) {
            memoryTurns++
            if (memoryCards[memoryOpen[0]] == memoryCards[memoryOpen[1]]) {
                memoryMatched.addAll(memoryOpen); memoryOpen.clear()
                if (memoryMatched.size == memoryCards.size) { MikoGameStats.record(this, "memory", "win"); MikoGameStats.recordMemoryWin(this, memoryTurns); MikoGameAudio.effect("win") } else MikoGameAudio.effect("match")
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
        val statusView = CompanionUi.text(this, status, 17f, CompanionUi.ink, true)
        root.addView(statusView)
        animateIn(statusView, 80L)
        val lowerStatus = status.lowercase()
        when {
            listOf("you won the match", "you win this round").any { it in lowerStatus } ->
                currentMiko?.let { animateReaction(it, "win") }
            listOf("miko wins the match", "miko wins this round").any { it in lowerStatus } ->
                currentMiko?.let { animateReaction(it, "lose") }
        }
        addGameResult(status)
        listOf("Rock" to "✊", "Paper" to "✋", "Scissors" to "✌").forEach { (name, icon) ->
            val moveButton = CompanionUi.button(this, "$icon  $name") { playRps(name) }
            root.addView(moveButton)
            animateIn(moveButton, root.childCount * 35L)
        }
        root.addView(CompanionUi.button(this, "Restart match") { startRps() })
    }

    private fun playRps(choice: String) {
        if (rpsRound >= 5) return
        MikoGameAudio.effect("tap")
        val miko = listOf("Rock", "Paper", "Scissors").random()
        val result = when {
            choice == miko -> "Draw!"
            (choice == "Rock" && miko == "Scissors") || (choice == "Paper" && miko == "Rock") || (choice == "Scissors" && miko == "Paper") -> { scoreYou++; "You win this round!" }
            else -> { scoreMiko++; "Miko wins this round!" }
        }
        rpsRound++
        if (rpsRound == 5) {
            when {
                scoreYou > scoreMiko -> { MikoGameStats.record(this, "rps", "win"); MikoGameAudio.effect("win") }
                scoreMiko > scoreYou -> { MikoGameStats.record(this, "rps", "loss"); MikoGameAudio.effect("loss") }
                else -> { MikoGameStats.record(this, "rps", "draw"); MikoGameAudio.effect("match") }
            }
        }
        val end = if (rpsRound == 5) when {
            scoreYou > scoreMiko -> "You won the match! Fine, you're pretty good. ♡"
            scoreMiko > scoreYou -> "Miko wins the match! Ehehe!"
            else -> "A perfect tie! Rematch?"
        } else result
        renderRps("$choice vs $miko — $end")
    }

    private fun startGuess() {
        game = "guess"; target = Random.nextInt(1, 51); guesses = 0; guessFinished = false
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
        animateIn(entry, 90L)
        val guessButton = CompanionUi.button(this, "Guess!") {
            if (guessFinished) return@button
            val guess = entry.text.toString().toIntOrNull()
            if (guess == null || guess !in 1..50) { Toast.makeText(this, "Choose a number from 1 to 50.", Toast.LENGTH_SHORT).show(); return@button }
            guesses++
            when {
                guess == target -> { guessFinished = true; MikoGameStats.record(this, "guess", "win"); MikoGameStats.recordGuessWin(this, guesses); MikoGameAudio.effect("win"); renderGuess("You got it in $guesses guesses! Miko is proud of you! ♡") }
                guesses >= 8 -> { guessFinished = true; MikoGameStats.record(this, "guess", "loss"); MikoGameAudio.effect("loss"); renderGuess("Aww, out of tries! My number was $target. Play again?") }
                guess < target -> renderGuess("$guess is too low. Try a little higher!")
                else -> renderGuess("$guess is too high. Try a little lower!")
            }
        }
        root.addView(guessButton)
        animateIn(guessButton, 130L)
        root.addView(CompanionUi.button(this, "New number") { startGuess() })
    }
}
