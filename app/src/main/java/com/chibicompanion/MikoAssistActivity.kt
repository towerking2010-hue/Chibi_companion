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
            // The system assistant gesture should summon Miko and open her compact composer immediately.
            android.os.Handler(mainLooper).postDelayed({
                runCatching { startService(Intent(this, FloatingCompanionService::class.java).setAction("OPEN_CHAT")) }
                if (intent.getBooleanExtra("miko_wake_word", false)) {
                    runCatching { startActivity(Intent(this, QuickVoiceActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)) }
                }
            }, 280L)
            Toast.makeText(this, "Miko summoned ♡", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Allow Miko to display over other apps to summon her.", Toast.LENGTH_LONG).show()
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        // Small delay to ensure service starts before activity finishes
        android.os.Handler(mainLooper).postDelayed({ finish() }, 500)
    }
}