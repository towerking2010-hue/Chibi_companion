package com.chibicompanion

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.net.Uri
import android.widget.Toast

/**
 * Android ACTION_ASSIST entry point. This also makes Miko eligible for the
 * assistant role on devices that enumerate ACTION_ASSIST handlers.
 */
class MikoAssistActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Ensure the activity is properly visible to the system
        if (Build.VERSION.SDK_INT >= 29) {
            // This activity is launched via the ASSIST pathway, it should be
            // treated as an assistant interaction
        }

        if (Settings.canDrawOverlays(this)) {
            val service = Intent(this, FloatingCompanionService::class.java)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
            Toast.makeText(this, "Miko is here. Speak when the microphone opens ♡", Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, QuickVoiceActivity::class.java))
        } else {
            Toast.makeText(this, "Allow Miko to display over other apps to summon her.", Toast.LENGTH_LONG).show()
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        // Small delay to ensure service starts before activity finishes
        android.os.Handler(mainLooper).postDelayed({ finish() }, 500)
    }
}