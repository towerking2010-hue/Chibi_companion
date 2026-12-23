package com.chibicompanion
import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast

class MikoCharacterActivity : Activity() {
    private lateinit var preview: MikoSpriteView
    private var selected = "idle"
    private val moods = listOf("idle" to "Calm","happy" to "Happy","thinking" to "Thinking","wave" to "Wave","annoyed" to "Tsundere","blush" to "Shy","sleepy" to "Sleepy","astonished" to "Surprised")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CompanionUi.applySystemBars(this)
        selected = MikoCharacterPreferences.homeMood(this)
        val scroll = ScrollView(this).apply { isFillViewport = true; overScrollMode = View.OVER_SCROLL_NEVER }
        val root = CompanionUi.column(this).apply {
            setPadding(CompanionUi.dp(this@MikoCharacterActivity,22),CompanionUi.dp(this@MikoCharacterActivity,20),CompanionUi.dp(this@MikoCharacterActivity,22),CompanionUi.dp(this@MikoCharacterActivity,24))
        }
        root.addView(CompanionUi.eyebrow(this,"MIKO'S PERSONALITY"))
        root.addView(CompanionUi.heading(this,"Her little moods",29f))
        root.addView(CompanionUi.text(this,"Choose the expression that greets you on Home. Her mood can still change naturally while you chat.",13f,CompanionUi.muted))
        val stage = CompanionUi.column(this,8).apply {
            gravity=Gravity.CENTER
            background=CompanionUi.gradient(this@MikoCharacterActivity,0xFFF0EAFE.toInt(),0xFFE8F7FC.toInt(),30)
            setPadding(CompanionUi.dp(this@MikoCharacterActivity,12),CompanionUi.dp(this@MikoCharacterActivity,12),CompanionUi.dp(this@MikoCharacterActivity,12),CompanionUi.dp(this@MikoCharacterActivity,12))
        }
        preview = MikoSpriteView(this)
        stage.addView(preview,LinearLayout.LayoutParams(-1,CompanionUi.dp(this,300)))
        root.addView(stage,LinearLayout.LayoutParams(-1,-2).apply { topMargin=CompanionUi.dp(this@MikoCharacterActivity,18) })
        root.addView(CompanionUi.eyebrow(this,"CHOOSE HER GREETING").apply {
            setPadding(0,CompanionUi.dp(this@MikoCharacterActivity,22),0,CompanionUi.dp(this@MikoCharacterActivity,10))
        })
        moods.chunked(2).forEach { pair ->
            val row=CompanionUi.row(this)
            pair.forEach { (mood,label) ->
                val tile=CompanionUi.column(this,6).apply {
                    gravity=Gravity.CENTER
                    background=CompanionUi.panel(this@MikoCharacterActivity,if(selected==mood) 0xFFEAE4FF.toInt() else CompanionUi.white,18)
                    setPadding(CompanionUi.dp(this@MikoCharacterActivity,10),CompanionUi.dp(this@MikoCharacterActivity,12),CompanionUi.dp(this@MikoCharacterActivity,10),CompanionUi.dp(this@MikoCharacterActivity,12))
                    isClickable=true
                    isFocusable=true
                    setOnClickListener { selected=mood; preview.setMood(mood); refreshTiles(root) }
                }
                tile.tag=mood
                tile.addView(CompanionUi.text(this,glyph(mood),23f,CompanionUi.accent,true))
                tile.addView(CompanionUi.text(this,label,12f,CompanionUi.ink,true))
                row.addView(tile,LinearLayout.LayoutParams(0,CompanionUi.dp(this,82),1f).apply {
                    if(row.childCount>0) marginStart=CompanionUi.dp(this@MikoCharacterActivity,8)
                })
            }
            if(pair.size==1) row.addView(View(this),LinearLayout.LayoutParams(0,1,1f))
            root.addView(row,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=CompanionUi.dp(this@MikoCharacterActivity,8) })
        }
        root.addView(CompanionUi.button(this,"Save her greeting  ♡",true) {
            MikoCharacterPreferences.setHomeMood(this,selected)
            Toast.makeText(this,"Miko's greeting updated ♡",Toast.LENGTH_SHORT).show()
            finish()
        },LinearLayout.LayoutParams(-1,CompanionUi.dp(this,54)).apply { topMargin=CompanionUi.dp(this@MikoCharacterActivity,12) })
        root.addView(CompanionUi.text(this,"All expressions are included in the app and work offline.",11f,CompanionUi.muted).apply {
            gravity=Gravity.CENTER
            setPadding(8,CompanionUi.dp(this@MikoCharacterActivity,14),8,0)
        })
        scroll.addView(root)
        setContentView(MikoHubNavigation.attach(this,scroll,"settings"))
        preview.setMood(selected)
        CompanionUi.animateEntrance(root)
    }
    private fun refreshTiles(root: LinearLayout) {
        fun walk(v: View) {
            if(v is LinearLayout) {
                val mood=v.tag as? String
                if(mood!=null) v.background=CompanionUi.panel(this,if(mood==selected) 0xFFEAE4FF.toInt() else CompanionUi.white,18)
                for(i in 0 until v.childCount) walk(v.getChildAt(i))
            }
        }
        walk(root)
    }
    private fun glyph(m:String)=when(m) {
        "happy"->"✧"; "thinking"->"…"; "wave"->"♡"; "annoyed"->"⌁"
        "blush"->"❀"; "sleepy"->"☾"; "astonished"->"✦"; else->"☼"
    }
}