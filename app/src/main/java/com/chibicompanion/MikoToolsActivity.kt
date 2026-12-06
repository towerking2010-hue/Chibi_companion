package com.chibicompanion
import android.app.Activity
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.content.Intent
import android.os.Bundle
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.net.Uri
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
class MikoToolsActivity: Activity() {
 private var pendingTorchCommand:String?=null
 private val torchPermissionRequest=731
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState); CompanionUi.applySystemBars(this)
  val content=CompanionUi.column(this,16).apply { setPadding(CompanionUi.dp(this@MikoToolsActivity,18),CompanionUi.dp(this@MikoToolsActivity,18),CompanionUi.dp(this@MikoToolsActivity,18),CompanionUi.dp(this@MikoToolsActivity,28)); setBackgroundColor(CompanionUi.bg) }
  content.addView(CompanionUi.eyebrow(this,"MIKO SPACE")); content.addView(CompanionUi.heading(this,"Your tools ♡",27f))
  content.addView(CompanionUi.text(this,"A practical control shelf. Android shows its own permission and confirmation screens when needed.",13f,CompanionUi.muted))
  val battery=registerReceiver(null,IntentFilter(Intent.ACTION_BATTERY_CHANGED))
  val level=battery?.getIntExtra(BatteryManager.EXTRA_LEVEL,-1) ?: -1
  val scale=battery?.getIntExtra(BatteryManager.EXTRA_SCALE,-1) ?: -1
  val percent=if(level>=0&&scale>0) (level*100/scale).toString()+"%" else "Unavailable"
  val connectivity=getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
  val capabilities=connectivity.getNetworkCapabilities(connectivity.activeNetwork)
  val network=when {
   capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true -> "Wi-Fi"
   capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)==true -> "Mobile data"
   capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)==true -> "Ethernet"
   else -> "Offline / unknown"
  }
  content.addView(CompanionUi.text(this,"Battery $percent  ·  Connection: $network",12f,CompanionUi.success,true))
  section(content,"PHONE & DEVICE")
  action(content,"☼  Flashlight on","Turn on the camera flash") { runCommand("turn on flashlight") }
  action(content,"◐  Flashlight off","Turn the camera flash off") { runCommand("turn off flashlight") }
  action(content,"＋  Volume up","Raise media volume") { runCommand("volume up") }
  action(content,"－  Volume down","Lower media volume") { runCommand("volume down") }
  action(content,"◉  Wi-Fi settings","View supported network controls") { openSettings(Settings.ACTION_WIFI_SETTINGS) }
  action(content,"ᛒ  Bluetooth settings","Manage paired devices") { openSettings(Settings.ACTION_BLUETOOTH_SETTINGS) }
  action(content,"▣  Battery","View battery and power options") { openSettings(Settings.ACTION_BATTERY_SAVER_SETTINGS) }
  action(content,"☎  Contacts / call", "Find a contact, then review the call in Android",) { runCatching { startActivity(Intent(Intent.ACTION_VIEW, android.provider.ContactsContract.Contacts.CONTENT_URI)) } }
  action(content,"✉  New message","Open a message draft and review before sending") { runCatching { startActivity(Intent(Intent.ACTION_SENDTO,Uri.parse("smsto:"))) } }
  action(content,"⏰  Set an alarm","Open Clock with a reviewable alarm draft") { runCommand("set alarm for 7:00 AM") }
  section(content,"YOUR CONTENT")
  action(content,"▤  Notes","Write and find private notes") { startActivity(Intent(this,NotesActivity::class.java)) }
  action(content,"☑  Tasks & reminders","Manage tasks and scheduled reminders") { startActivity(Intent(this,TasksActivity::class.java)) }
  action(content,"▣  Files","Browse a folder you explicitly choose") { startActivity(Intent(this,MikoFilesActivity::class.java)) }
  action(content,"↓  Downloads","Open and manage browser downloads") { startActivity(Intent(this,MikoDownloadsActivity::class.java)) }
  action(content,"▧  Gallery","View pictures you choose inside Miko") { startActivity(Intent(this,MikoGalleryActivity::class.java)) }
  action(content,"⌕  Browser","Search and read websites inside Miko") { startActivity(Intent(this,ExploreActivity::class.java)) }
  action(content,"▧  PDF reader","Read a selected PDF inside Miko") { startActivity(Intent(this,MikoReaderActivity::class.java)) }
  action(content,"♫  Local media player","Play an audio file selected from your device") { startActivity(Intent(this,MikoMediaActivity::class.java)) }
  action(content,"♫  Music app","Open an installed music app") {
   runCatching { val i=packageManager.getLaunchIntentForPackage("com.google.android.music") ?: packageManager.getLaunchIntentForPackage("com.spotify.music") ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC); startActivity(i) }
    .onFailure { Toast.makeText(this,"Choose a music app from your app drawer.",Toast.LENGTH_SHORT).show() }
  }
  content.addView(CompanionUi.text(this,"Calls and messages use Android's dialer or message composer so you can review before acting. Wi-Fi and Bluetooth controls are restricted by newer Android versions, so Miko opens system settings.",11f,CompanionUi.muted))
  val scroll=ScrollView(this).apply { isFillViewport=true; addView(content) }
  setContentView(MikoHubNavigation.attach(this,scroll,"tools"))
 }
 private fun section(root:LinearLayout,title:String) { root.addView(CompanionUi.eyebrow(this,title)) }
 private fun action(root:LinearLayout,title:String,detail:String,run:()->Unit) {
  val card=CompanionUi.card(this,14,CompanionUi.surfaceRaised).apply { isClickable=true; isFocusable=true; setOnClickListener { run() } }
  card.addView(CompanionUi.text(this,title,15f,CompanionUi.ink,true)); card.addView(CompanionUi.text(this,detail,11f,CompanionUi.muted)); root.addView(card)
 }
 private fun runCommand(command:String) {
  if(command.contains("flashlight") && Build.VERSION.SDK_INT>=23 && checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) {
   pendingTorchCommand=command
   requestPermissions(arrayOf(Manifest.permission.CAMERA),torchPermissionRequest)
   return
  }
  PhoneActions.tryHandle(this,command)?.let { Toast.makeText(this,it,Toast.LENGTH_SHORT).show() }
 }
 override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray) {
  super.onRequestPermissionsResult(requestCode,permissions,grantResults)
  if(requestCode==torchPermissionRequest) {
   val command=pendingTorchCommand; pendingTorchCommand=null
   if(grantResults.firstOrNull()==PackageManager.PERMISSION_GRANTED && command!=null) runCommand(command)
   else Toast.makeText(this,"Camera permission is needed to control the flashlight.",Toast.LENGTH_LONG).show()
  }
 }
 private fun openSettings(action:String) { runCatching { startActivity(Intent(action)) }.onFailure { Toast.makeText(this,"Android settings are unavailable.",Toast.LENGTH_SHORT).show() } }
}
