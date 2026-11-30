package com.chibicompanion

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MikoDownloadsActivity : Activity() {
    private lateinit var list: LinearLayout
    private lateinit var status: android.widget.TextView
    private val manager by lazy { getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CompanionUi.applySystemBars(this)
        val root = CompanionUi.column(this, 12).apply {
            setPadding(CompanionUi.dp(this@MikoDownloadsActivity, 18), CompanionUi.dp(this@MikoDownloadsActivity, 16),
                CompanionUi.dp(this@MikoDownloadsActivity, 18), CompanionUi.dp(this@MikoDownloadsActivity, 28))
            setBackgroundColor(CompanionUi.bg)
        }
        root.addView(CompanionUi.button(this, "←  Back to Miko") { finish() })
        root.addView(CompanionUi.heading(this, "Miko's downloads", 25f))
        root.addView(CompanionUi.text(this, "Files downloaded by Miko's in-app browser appear here. Android manages the actual download storage.", 12f, CompanionUi.muted))
        status = CompanionUi.text(this, "Loading downloads…", 12f, CompanionUi.muted)
        root.addView(status)
        root.addView(CompanionUi.button(this, "↻  Refresh") { refresh() })
        list = CompanionUi.column(this, 9)
        val scroll = ScrollView(this).apply { addView(list); isFillViewport = true }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(MikoHubNavigation.attach(this, root, "tools"))
        refresh()
    }

    private fun refresh() {
        list.removeAllViews()
        val query = DownloadManager.Query()
        val cursor = runCatching { manager.query(query) }.getOrNull()
        if (cursor == null) {
            status.text = "Android couldn't read the download list."
            return
        }
        val items = mutableListOf<DownloadItem>()
        cursor.use {
            val idCol = it.getColumnIndex(DownloadManager.COLUMN_ID)
            val titleCol = it.getColumnIndex(DownloadManager.COLUMN_TITLE)
            val statusCol = it.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val totalCol = it.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val soFarCol = it.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val reasonCol = it.getColumnIndex(DownloadManager.COLUMN_REASON)
            val dateCol = it.getColumnIndex(DownloadManager.COLUMN_LAST_MODIFIED_TIMESTAMP)
            while (it.moveToNext()) {
                val id = it.getLong(idCol)
                val state = it.getInt(statusCol)
                val label = when (state) {
                    DownloadManager.STATUS_SUCCESSFUL -> "Completed"
                    DownloadManager.STATUS_FAILED -> "Failed"
                    DownloadManager.STATUS_PAUSED -> "Paused"
                    else -> "Downloading"
                }
                items.add(DownloadItem(id, it.getString(titleCol) ?: "Downloaded file", label,
                    it.getLong(soFarCol), it.getLong(totalCol), if (reasonCol >= 0) it.getInt(reasonCol) else 0,
                    if (dateCol >= 0) it.getLong(dateCol) else 0L, state))
            }
        }
        status.text = "${items.size} download${if (items.size == 1) "" else "s"} on this device"
        if (items.isEmpty()) {
            list.addView(CompanionUi.text(this, "Nothing downloaded yet. Open Explore the web and download a file to see it here.", 13f, CompanionUi.muted))
            return
        }
        items.sortedByDescending { it.date }.forEach { item ->
            val card = CompanionUi.card(this, 13, CompanionUi.surfaceRaised)
            card.addView(CompanionUi.text(this, item.title, 14f, CompanionUi.ink, true))
            val detail = if (item.total > 0L) {
                "${android.text.format.Formatter.formatFileSize(this, item.done)} / ${android.text.format.Formatter.formatFileSize(this, item.total)}"
            } else item.state
            card.addView(CompanionUi.text(this, "${item.state} · $detail" +
                if (item.state == "Failed") " · error ${item.reason}" else "", 11f, CompanionUi.muted))
            if (item.date > 0L) card.addView(CompanionUi.text(this,
                SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(item.date)), 10f, CompanionUi.muted))
            val actions = CompanionUi.row(this)
            if (item.status == DownloadManager.STATUS_SUCCESSFUL) {
                actions.addView(CompanionUi.button(this, "Open", true) { open(item.id) }, LinearLayout.LayoutParams(0, -2, 1f))
            }
            actions.addView(CompanionUi.button(this, "Remove") {
                android.app.AlertDialog.Builder(this)
                    .setTitle("Remove this download?")
                    .setMessage("This removes the download from Android's download list and deletes its downloaded file.")
                    .setNegativeButton("Keep", null)
                    .setPositiveButton("Remove") { _, _ -> manager.remove(item.id); refresh() }
                    .show()
            }, LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(actions)
            list.addView(card)
        }
    }

    private fun open(id: Long) {
        val uri: Uri? = runCatching { manager.getUriForDownloadedFile(id) }.getOrNull()
        if (uri == null) {
            Toast.makeText(this, "This download isn't ready to open.", Toast.LENGTH_SHORT).show()
            return
        }
        val mime = contentResolver.getType(uri) ?: "*/*"
        try {
            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (_: Exception) {
            Toast.makeText(this, "No installed app can open this file type.", Toast.LENGTH_LONG).show()
        }
    }

    private data class DownloadItem(val id: Long, val title: String, val state: String,
        val done: Long, val total: Long, val reason: Int, val date: Long, val status: Int)
}