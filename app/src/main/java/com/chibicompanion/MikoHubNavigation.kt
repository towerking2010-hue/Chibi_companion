package com.chibicompanion
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
object MikoHubNavigation {
 fun attach(activity: Activity, content: View, selected: String): View {
  val shell=LinearLayout(activity).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(CompanionUi.bg) }
  shell.addView(content,LinearLayout.LayoutParams(-1,0,1f))
  val bar=LinearLayout(activity).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER; setBackgroundColor(Color.rgb(13,19,43)); setPadding(CompanionUi.dp(activity,4),CompanionUi.dp(activity,5),CompanionUi.dp(activity,4),CompanionUi.dp(activity,5)) }
  listOf(Triple("home","⌂","Home"),Triple("chat","♡","Chat"),Triple("arcade","✦","Arcade"),Triple("explore","⌕","Explore"),Triple("tools","⚙","Tools")).forEach { (key,glyph,label) ->
   val active=key==selected
   val item=TextView(activity).apply {
    text="$glyph\n$label"; gravity=Gravity.CENTER; textSize=10f
    setTextColor(if(active) Color.rgb(126,190,255) else CompanionUi.muted)
    minHeight=CompanionUi.dp(activity,52); isClickable=true; isFocusable=true; contentDescription=label
    if(active) background=CompanionUi.panel(activity,Color.rgb(27,43,82),14)
    setOnClickListener {
     if(active) { if(key=="home" && activity is MikoRoomActivity) activity.finish(); return@setOnClickListener }
     val target=when(key) { "home"->MainActivity::class.java; "chat"->ChatActivity::class.java; "arcade"->MikoGamesActivity::class.java; "explore"->ExploreActivity::class.java; else->MikoToolsActivity::class.java }
     activity.startActivity(Intent(activity,target).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
     activity.overridePendingTransition(android.R.anim.fade_in,android.R.anim.fade_out)
    }
   }
   bar.addView(item,LinearLayout.LayoutParams(0,-1,1f).apply { setMargins(CompanionUi.dp(activity,2),0,CompanionUi.dp(activity,2),0) })
  }
  shell.addView(bar,LinearLayout.LayoutParams(-1,CompanionUi.dp(activity,64)))
  return shell
 }
}
