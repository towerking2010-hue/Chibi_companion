package com.chibicompanion
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
class MikoRoomActivity:Activity() {
 private val themes=listOf(
  intArrayOf(Color.rgb(218,211,255),Color.rgb(184,220,245)),
  intArrayOf(Color.rgb(243,216,240),Color.rgb(214,194,249)),
  intArrayOf(Color.rgb(205,237,241),Color.rgb(172,218,224)),
  intArrayOf(Color.rgb(251,225,211),Color.rgb(241,199,188))
 )
 override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState); CompanionUi.applySystemBars(this); render() }
 private fun render() {
  val content=CompanionUi.column(this,16).apply { setPadding(CompanionUi.dp(this@MikoRoomActivity,18),CompanionUi.dp(this@MikoRoomActivity,18),CompanionUi.dp(this@MikoRoomActivity,18),CompanionUi.dp(this@MikoRoomActivity,26)); setBackgroundColor(CompanionUi.bg) }
  content.addView(CompanionUi.eyebrow(this,"MIKO'S LITTLE WORLD"))
  content.addView(CompanionUi.heading(this,"Miko’s little world",25f))
  content.addView(CompanionUi.text(this,MikoRoomStore.greeting(),13f,CompanionUi.muted))
  val theme=MikoRoomStore.theme(this)
  val room=CompanionUi.column(this,12).apply { gravity=Gravity.CENTER; background=CompanionUi.gradient(this@MikoRoomActivity,themes[theme][0],themes[theme][1],28); setPadding(CompanionUi.dp(this@MikoRoomActivity,12),CompanionUi.dp(this@MikoRoomActivity,12),CompanionUi.dp(this@MikoRoomActivity,12),CompanionUi.dp(this@MikoRoomActivity,16)) }
  room.addView(CompanionUi.text(this,if(java.time.LocalTime.now().hour in 6..17) "☀  Daylight" else "☾  Night sky",12f,CompanionUi.ink,true))
  room.addView(CompanionUi.text(this,MikoRoomStore.weatherLabel(this),12f,CompanionUi.ink))
  room.addView(CompanionUi.text(this,when(MikoRoomStore.decor(this)){"heart_cushion"->"♡  Heart cushion";"moon_plush"->"✦  Moon plush";else->"✧  Star lamp"},12f,Color.WHITE))
  val avatar=MikoSpriteView(this).apply { setMood(MikoRoomStore.mood(this@MikoRoomActivity)) }
  room.addView(avatar,LinearLayout.LayoutParams(-1,CompanionUi.dp(this,300)))
  room.addView(CompanionUi.heading(this,when(MikoRoomStore.activity(this)){"sleep"->"Miko is taking a nap…";"study"->"Let's study together!";"play"->"I'm ready to play!";"read"->"Story time with Miko";else->"Just relaxing together ♡"},17f))
  content.addView(room)
  section(content,"CHANGE THE ROOM")
  listOf("Starlight","Lavender dusk","Ocean window","Cozy evening").forEachIndexed { index,label ->
   action(content,"Wallpaper ${index+1} · $label",if(theme==index) "Currently selected" else "Tap to redecorate") { MikoRoomStore.setTheme(this,index); render() }
  }
  section(content,"WEATHER OUTSIDE")
  listOf(Triple("clear","☀  Clear skies","A bright room atmosphere"),Triple("rain","☂  Rainy","A cozy rainy-day atmosphere"),Triple("cloud","☁  Cloudy","A soft cloudy-day atmosphere")).forEach { (key,title,detail) -> action(content,title,detail) { MikoRoomStore.setWeather(this,key); render() } }
  section(content,"WHAT SHOULD MIKO DO?")
  listOf(Triple("relax","♡  Relax","Breathe and enjoy the quiet"),Triple("sleep","☾  Sleep","A sleepy animation"),Triple("read","▤  Read","A calm reading mood"),Triple("study","✎  Study","A focused thinking mood"),Triple("play","✦  Play","A cheerful playful mood")).forEach { (key,title,detail) ->
   action(content,title,detail) { MikoRoomStore.setActivity(this,key); render() }
  }
  section(content,"LITTLE GIFTS")
  val level=MikoBondStore.snapshot(this).level
  action(content,"✧  Star lamp","A tiny decoration for your room") { MikoRoomStore.setDecor(this,"star_lamp"); MikoRoomStore.setActivity(this,"happy"); render() }
  action(content,"♡  Heart cushion","Unlocks at bond level 2 · current level $level") {
   if(level>=2) { MikoRoomStore.setDecor(this,"heart_cushion"); MikoRoomStore.setActivity(this,"happy"); render() }
   else MikoSheet.show(this,"ROOM GIFT","Not unlocked yet","Chat with Miko to grow your friendship to level 2.", actionLabel="Okay")
  }
  action(content,"✦  Moon plush","Unlocks at bond level 3 · current level $level") {
   if(level>=3) { MikoRoomStore.setDecor(this,"moon_plush"); MikoRoomStore.setActivity(this,"happy"); render() }
   else MikoSheet.show(this,"ROOM GIFT","Not unlocked yet","Keep sharing moments with Miko to reach level 3.", actionLabel="Okay")
  }
  val scroll=ScrollView(this).apply { isFillViewport=true; addView(content) }
  setContentView(MikoHubNavigation.attach(this,scroll,"home"))
 }
 private fun section(root:LinearLayout,title:String) { root.addView(CompanionUi.eyebrow(this,title)) }
 private fun action(root:LinearLayout,title:String,detail:String,run:()->Unit) {
  val card=CompanionUi.card(this,13,CompanionUi.surfaceRaised).apply { isClickable=true; isFocusable=true; setOnClickListener { run() } }
  card.addView(CompanionUi.text(this,title,15f,CompanionUi.ink,true)); card.addView(CompanionUi.text(this,detail,11f,CompanionUi.muted)); root.addView(card)
 }
}
