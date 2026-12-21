package com.chibicompanion

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.Settings
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast

/** Miko Library: everyday destinations grouped by purpose, not a wall of controls. */
class MikoToolsActivity : Activity() {
    private var pendingTorchCommand: String? = null
    private val torchPermissionRequest = 731

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CompanionUi.applySystemBars(this)

        val content = CompanionUi.column(this, 18).apply {
            setPadding(CompanionUi.dp(this@MikoToolsActivity, 20), CompanionUi.dp(this@MikoToolsActivity, 18),
                CompanionUi.dp(this@MikoToolsActivity, 20), CompanionUi.dp(this@MikoToolsActivity, 28))
            setBackgroundColor(CompanionUi.bg)
        }
        content.addView(CompanionUi.eyebrow(this, "MIKO"))
        content.addView(CompanionUi.heading(this, "Studio", 30f))
        content.addView(CompanionUi.text(this, "A few places to make, explore and unwind.", 13f, CompanionUi.muted))
        content.addView(deviceStatus())

        section(content, "GET THINGS DONE")
        featureRow(content,
            Triple("Tasks", "Plans and reminders", { startActivity(Intent(this, TasksActivity::class.java)) }),
            Triple("Notes", "Private notes", { startActivity(Intent(this, NotesActivity::class.java)) }))

        section(content, "YOUR COLLECTION")
        featureRow(content,
            Triple("Files", "Folders you choose", { startActivity(Intent(this, MikoFilesActivity::class.java)) }),
            Triple("Downloads", "Saved web files", { startActivity(Intent(this, MikoDownloadsActivity::class.java)) }))
        featureRow(content,
            Triple("Gallery", "Pictures you select", { startActivity(Intent(this, MikoGalleryActivity::class.java)) }),
            Triple("PDF reader", "Read selected documents", { startActivity(Intent(this, MikoReaderActivity::class.java)) }))

        section(content, "PLAY & EXPLORE")
        featureRow(content,
            Triple("Web", "Search and read online", { startActivity(Intent(this, ExploreActivity::class.java)) }),
            Triple("Games", "Play with Miko", { startActivity(Intent(this, MikoGamesActivity::class.java)) }))
        featureRow(content,
            Triple("Miko's room", "Spend a little time together", { startActivity(Intent(this, MikoRoomActivity::class.java)) }),
            Triple("Local media", "Play audio from your phone", { startActivity(Intent(this, MikoMediaActivity::class.java)) }))

        section(content, "DEVICE")
        featureRow(content,
            Triple("Device controls", "Flashlight, volume and settings", { showDeviceControls() }),
            Triple("Contacts & messages", "Open Android's safe compose screens", { showCommunicationOptions() }))

        content.addView(CompanionUi.text(this,
            "Miko uses Android's own confirmation screens for sensitive phone actions. Your calls and messages are never sent without your confirmation.",
            11f, CompanionUi.muted).apply {
            gravity = Gravity.CENTER
            setPadding(CompanionUi.dp(this@MikoToolsActivity, 4), CompanionUi.dp(this@MikoToolsActivity, 8),
                CompanionUi.dp(this@MikoToolsActivity, 4), 0)
        })

        val scroll = ScrollView(this).apply { isFillViewport = true; addView(content) }
        setContentView(MikoHubNavigation.attach(this, scroll, "library"))
    }

    private fun deviceStatus() = CompanionUi.row(this).apply {
        val battery = this@MikoToolsActivity.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val percent = if (level >= 0 && scale > 0) "${level * 100 / scale}%" else "—"
        val manager = this@MikoToolsActivity.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork)
        val connection = when {
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Wi-Fi"
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "Mobile"
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "Ethernet"
            else -> "Offline"
        }
        background = CompanionUi.panel(this@MikoToolsActivity, CompanionUi.surface, 16)
        setPadding(CompanionUi.dp(this@MikoToolsActivity, 14), CompanionUi.dp(this@MikoToolsActivity, 12),
            CompanionUi.dp(this@MikoToolsActivity, 14), CompanionUi.dp(this@MikoToolsActivity, 12))
        addView(CompanionUi.text(this@MikoToolsActivity, "Battery  $percent", 12f, CompanionUi.ink, true),
            LinearLayout.LayoutParams(0, -2, 1f))
        addView(CompanionUi.text(this@MikoToolsActivity, connection, 12f, CompanionUi.muted))
    }

    private fun section(root: LinearLayout, title: String) {
        root.addView(CompanionUi.eyebrow(this, title).apply {
            setPadding(2, CompanionUi.dp(this@MikoToolsActivity, 10), 0, CompanionUi.dp(this@MikoToolsActivity, 2))
        })
    }

    private fun featureRow(
        root: LinearLayout,
        first: Triple<String, String, () -> Unit>,
        second: Triple<String, String, () -> Unit>
    ) {
        val row = CompanionUi.row(this)
        row.addView(featureTile(first.first, first.second, first.third),
            LinearLayout.LayoutParams(0, CompanionUi.dp(this, 88), 1f).apply {
                marginEnd = CompanionUi.dp(this@MikoToolsActivity, 6)
            })
        row.addView(featureTile(second.first, second.second, second.third),
            LinearLayout.LayoutParams(0, CompanionUi.dp(this, 88), 1f).apply {
                marginStart = CompanionUi.dp(this@MikoToolsActivity, 6)
            })
        root.addView(row)
    }

    private fun featureTile(title: String, detail: String, action: () -> Unit) =
        CompanionUi.column(this, 13).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = CompanionUi.panel(this@MikoToolsActivity, CompanionUi.surface, 18)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
            addView(CompanionUi.text(this@MikoToolsActivity, title, 14f, CompanionUi.ink, true))
            addView(CompanionUi.text(this@MikoToolsActivity, detail, 11f, CompanionUi.muted))
        }

    private fun showDeviceControls() {
        val options = arrayOf("Turn flashlight on", "Turn flashlight off", "Volume up", "Volume down",
            "Wi-Fi settings", "Bluetooth settings", "Battery settings")
        AlertDialog.Builder(this).setTitle("Device controls").setItems(options) { _, index ->
            when (index) {
                0 -> runCommand("turn on flashlight")
                1 -> runCommand("turn off flashlight")
                2 -> runCommand("volume up")
                3 -> runCommand("volume down")
                4 -> openSettings(Settings.ACTION_WIFI_SETTINGS)
                5 -> openSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
                6 -> openSettings(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            }
        }.setNegativeButton("Close", null).show()
    }

    private fun showCommunicationOptions() {
        AlertDialog.Builder(this).setTitle("Communication")
            .setItems(arrayOf("Open contacts", "Write a message")) { _, index ->
                if (index == 0) {
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, android.provider.ContactsContract.Contacts.CONTENT_URI)) }
                        .onFailure { toast("Contacts are unavailable") }
                } else {
                    runCatching { startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))) }
                        .onFailure { toast("Messages are unavailable") }
                }
            }.setNegativeButton("Close", null).show()
    }

    private fun runCommand(command: String) {
        if (command.contains("flashlight") && Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            pendingTorchCommand = command
            requestPermissions(arrayOf(Manifest.permission.CAMERA), torchPermissionRequest)
            return
        }
        PhoneActions.tryHandle(this, command)?.let { toast(it) }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == torchPermissionRequest) {
            val command = pendingTorchCommand
            pendingTorchCommand = null
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED && command != null) runCommand(command)
            else toast("Camera permission is needed for the flashlight.")
        }
    }

    private fun openSettings(action: String) {
        runCatching { startActivity(Intent(action)) }.onFailure { toast("Android settings are unavailable.") }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
