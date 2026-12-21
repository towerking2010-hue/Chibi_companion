package com.chibicompanion
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.random.Random
class MikoChallengeActivity:Activity() {
 private lateinit var root:LinearLayout
 private lateinit var status:TextView
 private lateinit var action:TextView
 private val handler=Handler(Looper.getMainLooper())
 private var stage=0
 private var started=0L
 private var reactionTask:Runnable?=null
 private var sequence=listOf<Int>()
 private var entered=0
 private var mode="reaction"
 private var rhythmStartAt=0L
 private var rhythmLastBeat=-1
 private var rhythmHits=0
 private var rhythmStartTask:Runnable?=null
 private var rhythmEndTask:Runnable?=null
 private var rhythmPulseTask:Runnable?=null
 private val symbols=listOf("✦","♡","☾","❀")
 override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState); CompanionUi.applySystemBars(this); mode=intent.getStringExtra("mode") ?: "reaction"; render() }
 private fun render() {
  root=CompanionUi.column(this,16).apply { setPadding(CompanionUi.dp(this@MikoChallengeActivity,18),CompanionUi.dp(this@MikoChallengeActivity,18),CompanionUi.dp(this@MikoChallengeActivity,18),CompanionUi.dp(this@MikoChallengeActivity,24)); setBackgroundColor(CompanionUi.bg) }
  root.addView(CompanionUi.heading(this,when(mode) { "puzzle"->"Puzzle room ♡"; "rhythm"->"Rhythm game ♫"; else->"Reaction test ✦" },25f))
  val avatar=MikoSpriteView(this).apply { setMood("excited") }
  root.addView(avatar,LinearLayout.LayoutParams(-1,CompanionUi.dp(this,150)))
  status=CompanionUi.text(this,"Ready when you are!",16f,CompanionUi.ink,true).apply { gravity=Gravity.CENTER }
  root.addView(status)
  action=CompanionUi.button(this,when(mode) { "puzzle"->"Show me the pattern"; "rhythm"->"Start the beat"; else->"Start reaction test" },true) { when(mode) { "puzzle"->startPuzzle(); "rhythm"->startRhythm(); else->startReaction() } }
  root.addView(action)
  if(mode=="puzzle") buildPuzzleButtons()
  root.addView(CompanionUi.button(this,"Back to Arcade") { finish() })
  setContentView(MikoHubNavigation.attach(this,root,"arcade"))
 }
 private fun startReaction() {
  reactionTask?.let { handler.removeCallbacks(it) }
  stage=1; status.text="Wait for the signal…"; action.text="Wait…"
  action.setOnClickListener {
   if(stage==1) { reactionTask?.let { handler.removeCallbacks(it) }; stage=0; status.text="Too soon! Miko caught you."; action.text="Try again"; action.setOnClickListener { startReaction() } }
   else if(stage==2) {
    val ms=(System.currentTimeMillis()-started).coerceAtLeast(0)
    stage=3
    val best=getSharedPreferences("miko_arcade_extras",0).getInt("best_reaction",0)
    if(best==0||ms<best) getSharedPreferences("miko_arcade_extras",0).edit().putInt("best_reaction",ms.toInt()).apply()
    status.text="Your time: $ms ms · Best: ${if(best==0||ms<best) ms else best} ms"
    rewardDailyChallenge()
    action.text="Try again"; action.setOnClickListener { startReaction() }
    MikoGameAudio.effect("win")
   }
  }
  val task=Runnable { if(stage==1) { stage=2; started=System.currentTimeMillis(); status.text="TAP NOW!"; action.text="TAP!"; action.setTextColor(Color.WHITE); action.background=CompanionUi.gradient(this,Color.rgb(91,165,137),Color.rgb(130,207,180),16) } }
  reactionTask=task
  handler.postDelayed(task,Random.nextLong(1300L,3600L))
 }
 private fun startRhythm() {
  rhythmStartTask?.let { handler.removeCallbacks(it) }; rhythmEndTask?.let { handler.removeCallbacks(it) }
  stage=1; rhythmStartAt=0L; rhythmLastBeat=-1; rhythmHits=0
  rhythmPulseTask?.let { handler.removeCallbacks(it) }
  status.text="Get ready… the beat starts in a moment."
  action.text="Listen for the pulse"
  action.setOnClickListener {
   if(stage!=2 || rhythmStartAt==0L) return@setOnClickListener
   val elapsed=(System.currentTimeMillis()-rhythmStartAt).coerceAtLeast(0L)
   val beat=((elapsed+300L)/600L).toInt().coerceIn(0,7)
   if(beat==rhythmLastBeat) return@setOnClickListener
   rhythmLastBeat=beat
   val expected=rhythmStartAt+beat*600L
   if(kotlin.math.abs(System.currentTimeMillis()-expected)<=190L) rhythmHits++
   status.text="Beat ${beat+1}/8 · ${rhythmHits} on-time taps"
   MikoGameAudio.effect("tap")
  }
  val start=Runnable {
   if(stage!=1) return@Runnable
   stage=2; rhythmStartAt=System.currentTimeMillis(); status.text="GO! Tap once on each beat."; action.text="Tap to the beat"
   val pulse=object:Runnable {
    override fun run() {
     if(stage!=2) return
     MikoGameAudio.effect("match")
     handler.postDelayed(this,600L)
    }
   }
   rhythmPulseTask=pulse
   handler.post(pulse)
  }
  rhythmStartTask=start
  handler.postDelayed(start,1200L)
  val end=Runnable { if(stage==2) finishRhythm() }
  rhythmEndTask=end
  handler.postDelayed(end,1200L+600L*8+250L)
 }
 private fun finishRhythm() {
  stage=3
  rhythmPulseTask?.let { handler.removeCallbacks(it) }
  val prefs=getSharedPreferences("miko_arcade_extras",0)
  val best=prefs.getInt("rhythm_best",0)
  if(rhythmHits>best) prefs.edit().putInt("rhythm_best",rhythmHits).apply()
  status.text="Rhythm score: $rhythmHits/8 · Best: ${maxOf(best,rhythmHits)}/8"
  rewardDailyChallenge()
  action.text="Play again"; action.setOnClickListener { startRhythm() }
  MikoGameAudio.effect(if(rhythmHits>=6) "win" else "match")
 }
 private fun rewardDailyChallenge() {
  if(intent.getBooleanExtra("daily_challenge",false) && MikoBondStore.recordArcadeReward(this)) status.append(" · +10 bond XP ♡")
 }
 private fun buildPuzzleButtons() {
  val grid=android.widget.GridLayout(this).apply { columnCount=2 }
  symbols.forEachIndexed { index,symbol ->
   val button=CompanionUi.button(this,symbol) { if(stage==2) checkPuzzle(index) }
   grid.addView(button,android.widget.GridLayout.LayoutParams().apply { width=0; height=CompanionUi.dp(this@MikoChallengeActivity,62); columnSpec=android.widget.GridLayout.spec(index%2,1f); rowSpec=android.widget.GridLayout.spec(index/2,1f); setMargins(CompanionUi.dp(this@MikoChallengeActivity,4),CompanionUi.dp(this@MikoChallengeActivity,4),CompanionUi.dp(this@MikoChallengeActivity,4),CompanionUi.dp(this@MikoChallengeActivity,4)) })
  }
  root.addView(grid)
 }
 private fun startPuzzle() {
  sequence=List(4) { Random.nextInt(0,4) }; entered=0; stage=1
  status.text="Memorize: "+sequence.joinToString("  ") { symbols[it] }
  action.text="Remembering…"; action.isEnabled=false
  handler.postDelayed({
   if(isFinishing) return@postDelayed
   stage=2; status.text="Now repeat the four symbols in order."; action.text="Your turn"; action.isEnabled=true
  },2300L)
 }
 private fun checkPuzzle(value:Int) {
  if(value!=sequence.getOrNull(entered)) {
   stage=0; status.text="Not quite! The pattern was "+sequence.joinToString(" ") { symbols[it] }
   action.text="Try a new pattern"; action.setOnClickListener { startPuzzle() }; MikoGameAudio.effect("loss"); return
  }
  entered++; MikoGameAudio.effect("tap")
  if(entered==sequence.size) {
   stage=3
   val prefs=getSharedPreferences("miko_arcade_extras",0)
   val wins=prefs.getInt("puzzle_wins",0)+1
   prefs.edit().putInt("puzzle_wins",wins).apply()
   status.text="Perfect pattern! Puzzle wins: $wins ♡"
   rewardDailyChallenge()
   action.text="Play again"; action.setOnClickListener { startPuzzle() }; MikoGameAudio.effect("win")
  } else status.text="Correct! ${entered} of 4"
 }
 override fun onDestroy() { reactionTask?.let { handler.removeCallbacks(it) }; rhythmStartTask?.let { handler.removeCallbacks(it) }; rhythmEndTask?.let { handler.removeCallbacks(it) }; rhythmPulseTask?.let { handler.removeCallbacks(it) }; handler.removeCallbacksAndMessages(null); super.onDestroy() }
}
