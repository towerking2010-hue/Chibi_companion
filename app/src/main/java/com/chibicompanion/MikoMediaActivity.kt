package com.chibicompanion
import android.app.Activity
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
class MikoMediaActivity:Activity() {
 private var player:MediaPlayer?=null
 private var selected:Uri?=null
 private lateinit var title:TextView
 private lateinit var playButton:TextView
 override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState); CompanionUi.applySystemBars(this); render() }
 private fun render() {
  val root=CompanionUi.column(this,18).apply { setPadding(CompanionUi.dp(this@MikoMediaActivity,20),CompanionUi.dp(this@MikoMediaActivity,22),CompanionUi.dp(this@MikoMediaActivity,20),CompanionUi.dp(this@MikoMediaActivity,24)); setBackgroundColor(CompanionUi.bg) }
  root.addView(CompanionUi.eyebrow(this,"MIKO SPACE · AUDIO"))
  root.addView(CompanionUi.heading(this,"Listen together ♡",25f))
  title=CompanionUi.text(this,"Choose an audio file from your device.",13f,CompanionUi.muted); root.addView(title)
  root.addView(CompanionUi.button(this,"Choose audio",true) { chooseAudio() })
  playButton=CompanionUi.button(this,"▶  Play") { togglePlayback() }; root.addView(playButton)
  root.addView(CompanionUi.button(this,"■  Stop") { releasePlayer(); playButton.text="▶  Play" })
  root.addView(CompanionUi.text(this,"Miko plays local audio you select. Playback stops when you leave this screen.",11f,CompanionUi.muted))
  root.addView(CompanionUi.button(this,"Back to Miko") { finish() })
  setContentView(MikoHubNavigation.attach(this,root,"tools"))
 }
 private fun chooseAudio() {
  val i=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="audio/*"; addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
  startActivityForResult(i,411)
 }
 @Deprecated("Android document picker callback")
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
  super.onActivityResult(requestCode,resultCode,data)
  if(requestCode!=411||resultCode!=RESULT_OK||data?.data==null) return
  selected=data.data
  releasePlayer()
  title.text=selected?.lastPathSegment?.substringAfterLast('/') ?: "Selected audio"
  playButton.text="▶  Play"
 }
 private fun togglePlayback() {
  val existing=player
  if(existing!=null) {
   if(existing.isPlaying) { existing.pause(); playButton.text="▶  Resume" }
   else { existing.start(); playButton.text="Ⅱ  Pause" }
   return
  }
  val uri=selected ?: run { chooseAudio(); return }
  runCatching {
   player=MediaPlayer().apply {
    setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
    setDataSource(this@MikoMediaActivity,uri)
    setOnCompletionListener { playButton.text="▶  Play"; releasePlayer() }
    setOnPreparedListener { it.start(); playButton.text="Ⅱ  Pause" }
    prepareAsync()
   }
   playButton.text="Loading…"
  }.onFailure { releasePlayer(); Toast.makeText(this,"This audio format could not be played.",Toast.LENGTH_SHORT).show() }
 }
 private fun releasePlayer() { runCatching { player?.release() }; player=null }
 override fun onPause() { player?.let { if(it.isPlaying) it.pause() }; playButtonOrNull("▶  Resume"); super.onPause() }
 private fun playButtonOrNull(value:String) { if(::playButton.isInitialized) playButton.text=value }
 override fun onDestroy() { releasePlayer(); super.onDestroy() }
}
