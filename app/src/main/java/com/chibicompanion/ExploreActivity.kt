package com.chibicompanion

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast

/** A lightweight in-app browser. Web content is isolated from Miko's native app APIs. */
class ExploreActivity : Activity() {
    private lateinit var address: EditText
    private lateinit var browser: WebView
    private lateinit var progress: android.widget.ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CompanionUi.applySystemBars(this)
        val root = CompanionUi.column(this, 12).apply {
            setPadding(CompanionUi.dp(this@ExploreActivity, 14), CompanionUi.dp(this@ExploreActivity, 12),
                CompanionUi.dp(this@ExploreActivity, 14), CompanionUi.dp(this@ExploreActivity, 12))
            setBackgroundColor(CompanionUi.bg)
        }
        root.addView(CompanionUi.heading(this, "Explore with Miko", 23f))
        root.addView(CompanionUi.text(this, "Search the web and read pages without leaving Miko.", 12f, CompanionUi.muted))
        address = EditText(this).apply {
            hint = "Search or enter a website"
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_GO
            setTextColor(CompanionUi.ink); setHintTextColor(CompanionUi.muted)
            background = CompanionUi.panel(this@ExploreActivity, CompanionUi.surfaceRaised, 14)
            setPadding(CompanionUi.dp(this@ExploreActivity, 12), 0, CompanionUi.dp(this@ExploreActivity, 12), 0)
            setOnEditorActionListener { _, action, event ->
                if (action == EditorInfo.IME_ACTION_GO || event?.keyCode == KeyEvent.KEYCODE_ENTER) {
                    loadAddress(text.toString()); true
                } else false
            }
        }
        root.addView(address)
        val controls = CompanionUi.row(this)
        controls.addView(CompanionUi.button(this, "←") { if (browser.canGoBack()) browser.goBack() }, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(CompanionUi.button(this, "→") { if (browser.canGoForward()) browser.goForward() }, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(CompanionUi.button(this, "↻") { browser.reload() }, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(CompanionUi.button(this, "Home") { loadAddress("https://www.google.com") }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(controls)
        progress = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        root.addView(progress)
        browser = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val uri = request?.url ?: return false
                    if (uri.scheme == "http" || uri.scheme == "https") return false
                    return openExternal(uri)
                }
                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    address.setText(url ?: "")
                    this@ExploreActivity.progress.visibility = android.view.View.VISIBLE
                }
                override fun onPageFinished(view: WebView?, url: String?) {
                    address.setText(url ?: "")
                    this@ExploreActivity.progress.visibility = android.view.View.GONE
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    this@ExploreActivity.progress.progress = newProgress
                    this@ExploreActivity.progress.visibility = if (newProgress >= 100) android.view.View.GONE else android.view.View.VISIBLE
                }
            }
            setDownloadListener { url, userAgent, disposition, mime, _ ->
                runCatching {
                    val request = DownloadManager.Request(Uri.parse(url))
                        .setTitle(URLUtil.guessFileName(url, disposition, mime))
                        .setDescription("Downloading with Miko")
                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        .setAllowedOverMetered(true)
                        .setAllowedOverRoaming(false)
                    if (!userAgent.isNullOrBlank()) request.addRequestHeader("User-Agent", userAgent)
                    val manager = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                    manager.enqueue(request)
                    Toast.makeText(this@ExploreActivity, "Download started. Find it in Downloads.", Toast.LENGTH_LONG).show()
                }.onFailure { Toast.makeText(this@ExploreActivity, "Couldn't start this download.", Toast.LENGTH_SHORT).show() }
            }
        }
        root.addView(browser, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(CompanionUi.button(this, "← Back to Miko") { finish() })
        setContentView(MikoHubNavigation.attach(this, root, "explore"))
        loadAddress(intent.getStringExtra("url") ?: "https://www.google.com")
    }

    private fun loadAddress(raw: String) {
        val value = raw.trim()
        if (value.isEmpty()) return
        val target = if (value.contains(" ") || (!value.contains("://") && !value.contains(".") && value !in listOf("localhost"))) {
            "https://www.google.com/search?q=" + Uri.encode(value)
        } else if (!value.contains("://")) "https://$value" else value
        val uri = runCatching { Uri.parse(target) }.getOrNull()
        if (uri?.scheme !in listOf("http", "https")) {
            Toast.makeText(this, "Only secure web addresses are supported.", Toast.LENGTH_SHORT).show()
            return
        }
        browser.loadUrl(target)
    }

    private fun openExternal(uri: Uri): Boolean {
        return try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
            true
        } catch (_: Exception) {
            Toast.makeText(this, "No app can open this link.", Toast.LENGTH_SHORT).show()
            true
        }
    }

    override fun onBackPressed() {
        if (::browser.isInitialized && browser.canGoBack()) browser.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::browser.isInitialized) {
            browser.stopLoading()
            browser.destroy()
        }
        super.onDestroy()
    }
}
