package com.chibicompanion
import android.content.Context
import java.time.LocalTime
object MikoRoomStore {
 private const val PREFS="miko_room_v1"
 private fun prefs(c:Context)=c.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
 fun theme(c:Context)=prefs(c).getInt("theme",0).coerceIn(0,3)
 fun setTheme(c:Context,value:Int)=prefs(c).edit().putInt("theme",value.coerceIn(0,3)).apply()
 fun activity(c:Context)=prefs(c).getString("activity","relax") ?: "relax"
 fun setActivity(c:Context,value:String)=prefs(c).edit().putString("activity",value).apply()
 fun decor(c:Context)=prefs(c).getString("decor","star_lamp") ?: "star_lamp"
 fun weather(c:Context)=prefs(c).getString("weather","clear") ?: "clear"
 fun setWeather(c:Context,value:String)=prefs(c).edit().putString("weather",value).apply()
 fun weatherLabel(c:Context)=when(weather(c)) { "rain"->"☂  Rainy outside"; "cloud"->"☁  Cloudy outside"; else->"☀  Clear skies" }
 fun setDecor(c:Context,value:String)=prefs(c).edit().putString("decor",value).apply()
 fun greeting():String=when(LocalTime.now().hour) { in 5..10->"Good morning! I saved you a sunny spot ♡"; in 11..16->"Good afternoon! Wanna hang out?"; in 17..21->"Evening already? Stay a little, okay?"; else->"It's late… let's wind down together. ♡" }
 fun mood(c:Context):String=when(activity(c)) { "sleep"->"sleepy"; "study"->"thinking"; "play"->"excited"; "read"->"happy"; "happy"->"happy"; else->"idle" }
}
