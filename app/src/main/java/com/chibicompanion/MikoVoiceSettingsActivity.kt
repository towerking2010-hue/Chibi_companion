package com.chibicompanion

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import android.content.Intent
import android.speech.tts.TextToSpeech

class MikoVoiceSettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CompanionUi.applySystemBars(this)
        val root=CompanionUi.column(this,16).apply {
            setPadding(CompanionUi.dp(this@MikoVoiceSettingsActivity,20),CompanionUi.dp(this@MikoVoiceSettingsActivity,20),
                CompanionUi.dp(this@MikoVoiceSettingsActivity,20),CompanionUi.dp(this@MikoVoiceSettingsActivity,28))
            setBackgroundColor(CompanionUi.bg)
        }
        root.addView(CompanionUi.heading(this,"Miko's voice ♡",26f))
        root.addView(CompanionUi.text(this,"A natural multilingual voice that runs on your phone. Download once; speech works offline afterwards.",14f,CompanionUi.muted))
        val status=CompanionUi.text(this,if(MikoSupertonicVoice.isDownloaded(this)) "Offline voice installed ♡" else "Offline voice not downloaded yet",13f,CompanionUi.ink,true)
        root.addView(status)
        val download=CompanionUi.button(this,if(MikoSupertonicVoice.isDownloaded(this)) "Check voice model" else "Download free voice model",true) {}
        root.addView(download)
        download.setOnClickListener {
            download.isEnabled=false
            MikoSupertonicVoice.download(this,{ message -> runOnUiThread { status.text=message } }) { ok,message ->
                runOnUiThread { status.text=message; download.text=if(ok) "Voice ready ✓" else "Try download again"; download.isEnabled=true }
            }
        }
        root.addView(CompanionUi.eyebrow(this,"FEMALE VOICE"))
        val speaker=Spinner(this)
        speaker.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,(0..4).map { "Female voice F${it+1}" })
        speaker.setSelection(MikoSupertonicVoice.selectedSpeaker(this))
        speaker.onItemSelectedListener=object: android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent:android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent:android.widget.AdapterView<*>?,view:android.view.View?,position:Int,id:Long) {
                MikoSupertonicVoice.setSpeaker(this@MikoVoiceSettingsActivity,position)
            }
        }
        root.addView(speaker)
        root.addView(CompanionUi.eyebrow(this,"SPEECH SPEED"))
        val speed=SeekBar(this).apply { max=45; progress=((MikoSupertonicVoice.speed(this@MikoVoiceSettingsActivity)-0.75f)*100).toInt().coerceIn(0,45) }
        root.addView(speed)
        val speedLabel=CompanionUi.text(this,"",12f,CompanionUi.muted)
        fun updateSpeed() { val value=.75f+speed.progress/100f; MikoSupertonicVoice.setSpeed(this,value); speedLabel.text="Speed · ${"%.2f".format(value)}×" }
        speed.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s:SeekBar?,p:Int,user:Boolean)=updateSpeed()
            override fun onStartTrackingTouch(s:SeekBar?) {}
            override fun onStopTrackingTouch(s:SeekBar?) {}
        })
        updateSpeed(); root.addView(speedLabel)
        root.addView(CompanionUi.button(this,"Test Miko's voice") {
            if(MikoSupertonicVoice.isDownloaded(this)) MikoSupertonicVoice.speak(this,"Hello! I'm Miko. よろしくね！")
            else Toast.makeText(this,"Download the voice model first.",Toast.LENGTH_SHORT).show()
        })
        root.addView(CompanionUi.text(this,"Free open-source engine · Supertonic model licence: OpenRAIL-M · sherpa-onnx runtime: Apache-2.0. Model download requires internet once; speech is then on-device.",11f,CompanionUi.muted))
        root.addView(CompanionUi.button(this,"Done") { finish() })
        setContentView(root)
    }
}
