package com.chibicompanion

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import java.util.Locale

/** Voice output and hands-free wake phrase setup. */
class MikoVoiceSettingsActivity : Activity() {
    private lateinit var wakeStatus: TextView
    private lateinit var wakeToggle: TextView
    private var pendingWakeStart = false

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
        root.addView(CompanionUi.text(this, "Choose how Miko speaks and how to summon her hands-free. You do not need to make Miko your phone's default assistant.", 14f, CompanionUi.muted))

        root.addView(CompanionUi.eyebrow(this, "HANDS-FREE ACCESS"))
        val wakeCard = CompanionUi.card(this, 16, CompanionUi.surface)
        wakeCard.addView(CompanionUi.text(this, "Wake Miko by voice", 16f, CompanionUi.ink, true))
        wakeCard.addView(CompanionUi.text(this,
            "When enabled, Miko listens locally on your phone for her wake phrase. Saying it opens the floating quick chat above your current app. A persistent Android notification shows when listening is active.",
            12f, CompanionUi.muted))
        val phrase = Spinner(this)
        phrase.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            listOf("Hey Miko · recommended", "Miko · may trigger accidentally"))
        phrase.setSelection(if (MikoWakeWordPreferences.wakePhrase(this) == "MIKO") 1 else 0)
        phrase.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) {}
            override fun onItemSelected(parent: AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                val selected = if (position == 1) "MIKO" else "HEY MIKO"
                if (selected == MikoWakeWordPreferences.wakePhrase(this@MikoVoiceSettingsActivity)) return
                val wasEnabled = MikoWakeWordPreferences.isEnabled(this@MikoVoiceSettingsActivity)
                if (wasEnabled) stopWakeWord()
                MikoWakeWordPreferences.setWakePhrase(this@MikoVoiceSettingsActivity, selected)
                refreshWakeWordStatus()
                if (wasEnabled) window.decorView.postDelayed({ startWakeWord() }, 350L)
            }
        }
        wakeCard.addView(phrase)
        wakeStatus = CompanionUi.text(this, "", 12f, CompanionUi.muted)
        wakeCard.addView(wakeStatus)
        wakeToggle = CompanionUi.button(this, "Enable wake phrase", true) { toggleWakeWord() }
        wakeCard.addView(wakeToggle)
        wakeCard.addView(CompanionUi.text(this,
            "“Miko” is shorter but can be mistaken for ordinary conversation. “Hey Miko” is the safer default. Wake-word matching runs on-device; your microphone is not streamed to a cloud wake-word service.",
            11f, CompanionUi.muted))
        root.addView(wakeCard)
        refreshWakeWordStatus()

        root.addView(CompanionUi.eyebrow(this, "VOICE OUTPUT"))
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
        speaker.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) {}
            override fun onItemSelected(parent: AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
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
        scroll.addView(root)
        setContentView(MikoHubNavigation.attach(this, scroll, "settings"))
    }

    private fun toggleWakeWord() {
        if (MikoWakeWordPreferences.isEnabled(this)) stopWakeWord() else startWakeWord()
    }

    private fun startWakeWord() {
        if (!MikoWakeWordPreferences.isNativeWakeWordSupported()) {
            wakeStatus.text = "Hands-free wake word requires a 64-bit Miko build. Use the microphone button instead."
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_WAKE_MIC)
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            pendingWakeStart = true
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        val intent = Intent(this, MikoWakeWordService::class.java).setAction(MikoWakeWordService.ACTION_START)
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
            wakeStatus.text = "Starting local wake-word listener…"
            wakeToggle.text = "Turn off wake phrase"
        } catch (error: Exception) {
            wakeStatus.text = "Could not start wake-word listener: ${error.message ?: error.javaClass.simpleName}"
        }
    }

    private fun stopWakeWord() {
        MikoWakeWordPreferences.setEnabled(this, false)
        startService(Intent(this, MikoWakeWordService::class.java).setAction(MikoWakeWordService.ACTION_STOP))
        refreshWakeWordStatus()
    }

    private fun refreshWakeWordStatus() {
        if (!::wakeStatus.isInitialized || !::wakeToggle.isInitialized) return
        val enabled = MikoWakeWordPreferences.isEnabled(this)
        wakeToggle.text = if (enabled) "Turn off wake phrase" else "Enable wake phrase"
        wakeStatus.text = when {
            !MikoWakeWordPreferences.isNativeWakeWordSupported() ->
                "This install is 32-bit. Install the ARM64 build to use offline wake words."
            enabled -> "Listening for “${MikoWakeWordPreferences.wakePhraseLabel(this)}” · on-device"
            MikoWakeWordPreferences.lastError(this).isNotBlank() ->
                "Off · ${MikoWakeWordPreferences.lastError(this)}"
            else -> "Off · Enable the microphone permission and overlay permission to summon Miko hands-free."
        }
    }

    override fun onResume() {
        super.onResume()
        if (pendingWakeStart) {
            pendingWakeStart = false
            if (Settings.canDrawOverlays(this)) startWakeWord() else refreshWakeWordStatus()
        } else refreshWakeWordStatus()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_WAKE_MIC) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startWakeWord()
            else {
                wakeStatus.text = "Microphone permission is required for wake-word detection."
                refreshWakeWordStatus()
            }
        }
    }

    companion object { private const val REQUEST_WAKE_MIC = 917 }
}
