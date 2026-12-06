package com.chibicompanion

import android.content.Intent
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.os.Bundle
import android.provider.Settings
import android.util.Log

class MikoVoiceInteractionService : VoiceInteractionService() {
    companion object {
        @Volatile private var active: MikoVoiceInteractionService? = null
        fun showWakeWordSession(context: android.content.Context): Boolean {
            val service = active ?: return false
            if (!service.ready) return false
            android.os.Handler(service.mainLooper).post {
                runCatching { service.showSession(Bundle().apply { putBoolean("miko_wake_word", true) }, 0) }
                    .onFailure { Log.e("MikoVoiceInteraction", "Could not show wake-word session", it) }
            }
            return true
        }
    }
    @Volatile private var ready = false
    override fun onCreate() {
        super.onCreate()
        active = this
        Log.d("MikoVoiceInteraction", "VoiceInteractionService created")
    }
    override fun onReady() {
        super.onReady()
        ready = true
        Log.d("MikoVoiceInteraction", "VoiceInteractionService ready")
    }
    override fun onShutdown() {
        ready = false
        super.onShutdown()
    }
    override fun onDestroy() { ready = false; if (active === this) active = null; super.onDestroy() }
}

class MikoVoiceSessionService : VoiceInteractionSessionService() {
    override fun onCreate() {
        super.onCreate()
        Log.d("MikoVoiceInteraction", "VoiceSessionService created in process: ${android.os.Process.myPid()}")
    }

    override fun onNewSession(args: Bundle?): VoiceInteractionSession = MikoVoiceSession(this)
}

private class MikoVoiceSession(service: android.content.Context) : VoiceInteractionSession(service) {
    override fun onPrepareShow(args: Bundle?, showFlags: Int) {
        super.onPrepareShow(args, showFlags)
        // Miko renders her own assistant activity. Suppress the framework's empty
        // session window so it cannot cover or race the assistant activity on One UI.
        setUiEnabled(false)
    }

    override fun onCreate() {
        super.onCreate()
        Log.d("MikoVoiceInteraction", "VoiceSession created")
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        Log.d("MikoVoiceInteraction", "onShow called, flags=$showFlags, overlay=${Settings.canDrawOverlays(context)}")

        // Launch through Android's dedicated assistant-activity pathway.
        // Starting an overlay foreground service directly from the session can
        // be blocked by background-start restrictions on some Android builds.
        val destination = if (Settings.canDrawOverlays(context)) MikoAssistActivity::class.java else MikoHomeActivity::class.java
        val intent = Intent(context, destination)
        if (args?.getBoolean("miko_wake_word", false) == true) intent.putExtra("miko_wake_word", true)
        startAssistantActivity(intent)
        finish()
    }

    override fun onHide() {
        super.onHide()
        Log.d("MikoVoiceInteraction", "onHide called")
    }
}