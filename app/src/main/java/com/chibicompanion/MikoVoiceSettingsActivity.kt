package com.chibicompanion

import android.app.Activity
import android.os.Bundle
import android.widget.*
import java.util.Locale

/** Focused setup for Miko's actual on-device voice engine. */
class MikoVoiceSettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CompanionUi.applySystemBars(this)
        val scroll = ScrollView(this)
        val root = CompanionUi.column(this, 18).apply {
            setPadding(CompanionUi.dp(this@MikoVoiceSettingsActivity, 22), CompanionUi.dp(this@MikoVoiceSettingsActivity, 22),
                CompanionUi.dp(this@MikoVoiceSettingsActivity, 22), CompanionUi.dp(this@MikoVoiceSettingsActivity, 28))
            setBackgroundColor(CompanionUi.bg)
        }
        root.addView(CompanionUi.eyebrow(this, "MIKO SETTINGS"))
        root.addView(CompanionUi.heading(this, "Voice", 28f))
        root.addView(CompanionUi.text(this, "Choose Miko's voice once. After the model is installed, speech is generated on your phone without an internet connection.", 14f, CompanionUi.muted))
        val statusCard = CompanionUi.card(this, 16, CompanionUi.surface)
        val status = CompanionUi.text(this, "", 14f, CompanionUi.ink, true)
        val detail = CompanionUi.text(this, "", 12f, CompanionUi.muted)
        statusCard.addView(status)
        statusCard.addView(detail)
        root.addView(statusCard)
        val download = CompanionUi.button(this, "", true) {}
        root.addView(download)
        fun refreshStatus() {
            val ready = MikoSupertonicVoice.isDownloaded(this)
            status.text = if (ready) "Miko's offline voice is installed" else "Android voice is currently being used"
            detail.text = if (ready) "Supertonic model files are present. Test playback below to verify the engine."
                else "The natural voice model has not been installed yet. Download it below; Android TTS is only a temporary fallback."
            download.text = if (ready) "Check / repair voice model" else "Download Miko's natural voice"
        }
        refreshStatus()
        download.setOnClickListener {
            download.isEnabled = false
            download.text = "Preparing download…"
            status.text = "Installing Miko's voice"
            detail.text = "Keep Miko open while the model downloads. This is a one-time download."
            MikoSupertonicVoice.download(this, { message ->
                runOnUiThread { detail.text = message }
            }) { ok, message ->
                runOnUiThread {
                    status.text = if (ok) "Voice model installed" else "Voice installation failed"
                    detail.text = message
                    download.text = if (ok) "Voice model installed ✓" else "Try download again"
                    download.isEnabled = true
                }
            }
        }
        root.addView(CompanionUi.eyebrow(this, "VOICE CHARACTER"))
        val speaker = Spinner(this)
        speaker.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, (0..4).map { "Voice ${it + 1}" })
        speaker.setSelection(MikoSupertonicVoice.selectedSpeaker(this))
        speaker.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                MikoSupertonicVoice.setSpeaker(this@MikoVoiceSettingsActivity, position)
            }
        }
        root.addView(speaker)
        root.addView(CompanionUi.eyebrow(this, "SPEAKING SPEED"))
        val speed = SeekBar(this).apply {
            max = 45
            progress = ((MikoSupertonicVoice.speed(this@MikoVoiceSettingsActivity) - .75f) * 100).toInt().coerceIn(0, 45)
        }
        val speedLabel = CompanionUi.text(this, "", 12f, CompanionUi.muted)
        fun updateSpeed() {
            val value = .75f + speed.progress / 100f
            MikoSupertonicVoice.setSpeed(this, value)
            speedLabel.text = String.format(Locale.getDefault(), "%.2f× speed", value)
        }
        speed.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, progress: Int, fromUser: Boolean) = updateSpeed()
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        updateSpeed()
        root.addView(speed)
        root.addView(speedLabel)
        val testStatus = CompanionUi.text(this, "Test playback to confirm the natural voice is working.", 12f, CompanionUi.muted)
        root.addView(CompanionUi.button(this, "Test Miko's natural voice") {
            if (!MikoSupertonicVoice.isDownloaded(this)) {
                testStatus.text = "Install the voice model first. Android TTS is not the natural voice."
            } else {
                testStatus.text = "Starting Supertonic voice…"
                MikoSupertonicVoice.speak(
                    context = this,
                    text = "Hello! I'm Miko. よろしくね！",
                    onFallback = { runOnUiThread { testStatus.text = "Supertonic model unavailable. Android voice would be used in chat." } },
                    onStart = { runOnUiThread { testStatus.text = "Playing Miko's natural offline voice." } },
                    onDone = { runOnUiThread { testStatus.text = "Playback finished. Supertonic is working." } },
                    onEngineError = { reason -> runOnUiThread { testStatus.text = "Supertonic error: $reason" } }
                )
            }
        })
        root.addView(testStatus)
        root.addView(CompanionUi.text(this, "The model downloads once and then runs locally. Runtime: sherpa-onnx (Apache-2.0). Model: Supertonic (OpenRAIL-M).", 11f, CompanionUi.muted))
        root.addView(CompanionUi.button(this, "Back to settings") { finish() })
        scroll.addView(root)
        setContentView(MikoHubNavigation.attach(this, scroll, "settings"))
    }
}
