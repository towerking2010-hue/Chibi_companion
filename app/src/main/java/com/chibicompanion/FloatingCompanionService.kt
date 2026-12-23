package com.chibicompanion

import android.app.*
import android.content.*
import android.graphics.PixelFormat
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import android.os.Build
import android.os.IBinder
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.media.MediaMetadataRetriever
import android.widget.*
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import java.util.Locale
import java.util.concurrent.Executors

class FloatingCompanionService : Service(), TextToSpeech.OnInitListener {
    private lateinit var wm: WindowManager
    private var avatar: MikoSpriteView? = null
    private var chatPanel: LinearLayout? = null
    private var chatParams: WindowManager.LayoutParams? = null
    private var replyBubble: LinearLayout? = null
    private var replyParams: WindowManager.LayoutParams? = null
    private var replyPulse: android.animation.ObjectAnimator? = null
    private var replyTyping: android.animation.ValueAnimator? = null
    private var replyTextView: TextView? = null
    private var replyPages: List<String> = emptyList()
    private var lastSpokenReplyPage: Int = -1
    private var pendingAttachment: Uri? = null
    private var pendingAttachmentName: String = ""
    private var pendingAttachmentMime: String = ""
    private var pendingVoiceText: String = ""
    private var avatarParams: WindowManager.LayoutParams? = null
    private var lastTap = 0L
    private var downX = 0f; private var downY = 0f; private var originX = 0; private var originY = 0; private var downAt = 0L; private var dragging = false
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var tts: TextToSpeech

    private val POS_PREFS = "miko_floating_position"
    private val POS_X = "pos_x"
    private val POS_Y = "pos_y"

    private fun loadSavedPosition(): Pair<Int, Int> {
        val prefs = getSharedPreferences(POS_PREFS, MODE_PRIVATE)
        val x = prefs.getInt(POS_X, -1)
        val y = prefs.getInt(POS_Y, -1)
        return Pair(x, y)
    }

    private fun savePosition(x: Int, y: Int) {
        getSharedPreferences(POS_PREFS, MODE_PRIVATE).edit()
            .putInt(POS_X, x)
            .putInt(POS_Y, y)
            .apply()
    }

    override fun onCreate() {
        super.onCreate()
        MikoAssetInstaller.install(this)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        tts = TextToSpeech(this, this)
        startForeground(41, notification())
        MikoPresenceStore.setVisible(this, true)
        showAvatar()
    }

    private fun notification(): Notification {
        val id = "chibi_companion"
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(id, "Floating companion", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MikoHomeActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, FloatingCompanionService::class.java).setAction("STOP_COMPANION"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, id).setContentTitle("Miko is here")
            .setContentText("Double-tap Miko to chat").setSmallIcon(android.R.drawable.sym_def_app_icon)
            .setContentIntent(open).addAction(android.R.drawable.ic_menu_close_clear_cancel, "Turn off", stop).setOngoing(true).build()
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP_COMPANION") { stopSelf(); return START_NOT_STICKY }
        if (intent?.action == ACTION_AUTO_POSITION) {
            moveAvatarTo(intent.getIntExtra(EXTRA_POSITION_X, 8), intent.getIntExtra(EXTRA_POSITION_Y, CompanionUi.dp(this, 150)))
            return START_STICKY
        }
        if (intent?.action == "RELOAD_MIKO_ASSETS") {
            avatar?.let { runCatching { wm.removeView(it) } }
            avatar = null
            showAvatar()
            return START_STICKY
        }
        if (intent?.action == ACTION_ATTACHMENT_READY) {
            pendingAttachment = intent.data
            pendingAttachmentName = intent.getStringExtra(EXTRA_ATTACHMENT_NAME) ?: "attachment"
            pendingAttachmentMime = intent.getStringExtra(EXTRA_ATTACHMENT_MIME) ?: "application/octet-stream"
            hideChat(); showChat()
            return START_STICKY
        }
        if (intent?.action == ACTION_VOICE_READY) {
            pendingVoiceText = intent.getStringExtra(EXTRA_VOICE_TEXT).orEmpty()
            hideChat(); showChat()
            return START_STICKY
        }
        if (intent?.action == "OPEN_CHAT") {
            if (chatPanel == null) showChat()
            return START_STICKY
        }
        if (intent?.action == ScreenCaptureActivity.ACTION_SCREEN_CAPTURE_READY) {
            handleCapturedScreen()
            return START_STICKY
        }
        return START_STICKY
    }

    private fun overlayType() = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    private fun showAvatar() {
        val v = MikoSpriteView(this)
        // WindowManager.LayoutParams dimensions are pixels, so convert dp explicitly.
        // The old 136x164 raw-pixel window rendered Miko as a tiny sticker on high-density phones.
        val overlayWidth = CompanionUi.dp(this, 190)
        val overlayHeight = CompanionUi.dp(this, 270)

        // Load saved position
        val (savedX, savedY) = loadSavedPosition()
        val metrics = resources.displayMetrics
        val defaultX = 8
        val defaultY = CompanionUi.dp(this@FloatingCompanionService, 150)
        val maxX = (metrics.widthPixels - overlayWidth).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - overlayHeight - CompanionUi.dp(this, 28)).coerceAtLeast(0)

        val startX = if (savedX >= 0) savedX.coerceIn(0, maxX) else defaultX
        val startY = if (savedY >= 0) savedY.coerceIn(CompanionUi.dp(this, 24), maxY) else defaultY

        val lp = WindowManager.LayoutParams(overlayWidth, overlayHeight, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; x = startX; y = startY }

        v.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX=e.rawX; downY=e.rawY; originX=lp.x; originY=lp.y
                    downAt=System.currentTimeMillis(); dragging=false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx=e.rawX-downX; val dy=e.rawY-downY
                    if (kotlin.math.abs(dx)>8 || kotlin.math.abs(dy)>8) dragging=true
                    if (dragging) {
                        lp.x=originX+dx.toInt(); lp.y=originY+dy.toInt()
                        runCatching { wm.updateViewLayout(v,lp) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val now=System.currentTimeMillis()
                    val held=now-downAt
                    if (dragging) {
                        // Keep Miko wherever the user drops her; only clamp to visible screen bounds.
                        val maxX = (metrics.widthPixels - lp.width).coerceAtLeast(0)
                        val maxY = (metrics.heightPixels - lp.height - CompanionUi.dp(this, 28)).coerceAtLeast(0)
                        lp.x = lp.x.coerceIn(0, maxX)
                        lp.y = lp.y.coerceIn(CompanionUi.dp(this, 24), maxY)
                        runCatching { wm.updateViewLayout(v, lp) }
                        // Save position
                        savePosition(lp.x, lp.y)
                        avatar?.resumeAnimation()
                        repositionReplyBubble()
                    } else if (held>=550L) {
                        lastTap=0L
                    } else if (now-lastTap < 420L) {
                        lastTap=0L
                        toggleChat()
                    } else {
                        lastTap=now
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> true
                else -> false
            }
        }
        runCatching { wm.addView(v,lp); avatar=v; avatarParams=lp }.onFailure { stopSelf() }
    }

    private fun moveAvatarTo(x: Int, y: Int) {
        val view = avatar ?: return
        val params = avatarParams ?: return
        val startX = params.x
        val startY = params.y
        val endX = x.coerceIn(0, (resources.displayMetrics.widthPixels - params.width).coerceAtLeast(0))
        val endY = y.coerceIn(CompanionUi.dp(this, 24),
            (resources.displayMetrics.heightPixels - params.height - CompanionUi.dp(this, 28)).coerceAtLeast(0))
        android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 420L
            interpolator = android.view.animation.DecelerateInterpolator()
            addUpdateListener { animation ->
                val fraction = animation.animatedValue as Float
                params.x = (startX + (endX - startX) * fraction).toInt()
                params.y = (startY + (endY - startY) * fraction).toInt()
                runCatching { wm.updateViewLayout(view, params) }
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    savePosition(params.x, params.y)
                    view.resumeAnimation()
                    repositionReplyBubble()
                }
            })
            start()
        }
    }

    private fun repositionReplyBubble() {
        val bubble = replyBubble ?: return
        val params = replyParams ?: return
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val avatarX = avatarParams?.x ?: CompanionUi.dp(this, 8)
        val avatarY = avatarParams?.y ?: CompanionUi.dp(this, 150)
        val avatarH = avatarParams?.height ?: CompanionUi.dp(this, 270)
        val bubbleH = bubble.height.takeIf { it > 0 } ?: CompanionUi.dp(this, 190)
        val margin = CompanionUi.dp(this, 28)
        val placeAbove = avatarY > bubbleH + CompanionUi.dp(this, 48)
        params.gravity = Gravity.TOP or if (avatarX < screenW / 2) Gravity.END else Gravity.START
        params.y = if (placeAbove) {
            (avatarY - bubbleH - CompanionUi.dp(this, 12)).coerceAtLeast(margin)
        } else {
            (avatarY + avatarH + CompanionUi.dp(this, 12))
                .coerceAtMost(screenH - bubbleH - margin)
        }
        params.x = CompanionUi.dp(this, 12)
        runCatching { wm.updateViewLayout(bubble, params) }
    }

    private fun toggleChat() { if (chatPanel == null) showChat() else hideChat() }

    /** Compact Google-Assistant-style composer: it never opens a transcript-sized overlay. */
    private fun showChat() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(CompanionUi.dp(this@FloatingCompanionService, 10), CompanionUi.dp(this@FloatingCompanionService, 8),
                CompanionUi.dp(this@FloatingCompanionService, 10), CompanionUi.dp(this@FloatingCompanionService, 8))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(245, 240, 255), Color.rgb(230, 244, 250))).apply {
                cornerRadius = CompanionUi.dp(this@FloatingCompanionService, 24).toFloat()
                setStroke(CompanionUi.dp(this@FloatingCompanionService, 1), CompanionUi.stroke)
            }
            elevation = CompanionUi.dp(this@FloatingCompanionService, 14).toFloat()
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(CompanionUi.dp(this@FloatingCompanionService, 4), 0,
                CompanionUi.dp(this@FloatingCompanionService, 2), CompanionUi.dp(this@FloatingCompanionService, 5))
        }
        top.addView(TextView(this).apply {
            text = "✦  MIKO  ·  QUICK CHAT"; textSize = 11f; letterSpacing = .08f
            setTypeface(typeface, android.graphics.Typeface.BOLD); setTextColor(CompanionUi.cyan)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(TextView(this).apply {
            text = "FULL CHAT ↗"; textSize = 10f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(CompanionUi.muted); setPadding(8, 7, 8, 7)
            setOnClickListener { hideChat(); startActivity(Intent(this@FloatingCompanionService, ChatActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        })
        top.addView(TextView(this).apply {
            text = "×"; textSize = 21f; setTextColor(CompanionUi.muted); setPadding(12, 0, 4, 0)
            setOnClickListener { hideChat() }
        })
        panel.addView(top)

        val attachment = TextView(this).apply {
            tag = "miko_attachment"; textSize = 11f; setTextColor(CompanionUi.muted)
            visibility = if (pendingAttachment != null) View.VISIBLE else View.GONE
            text = if (pendingAttachment != null) "📎 $pendingAttachmentName" else ""
            setPadding(8, 4, 8, 4)
            setOnClickListener { pendingAttachment = null; pendingAttachmentName = ""; pendingAttachmentMime = ""; visibility = View.GONE }
        }
        panel.addView(attachment)

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val attach = TextView(this).apply {
            text = "＋"; textSize = 24f; setTextColor(CompanionUi.lavender); gravity = Gravity.CENTER
            setPadding(6, 0, 10, 0)
            setOnClickListener { startActivity(Intent(this@FloatingCompanionService, QuickAttachmentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        row.addView(attach, LinearLayout.LayoutParams(CompanionUi.dp(this, 34), CompanionUi.dp(this, 48)))
        val camera = TextView(this).apply {
            text = "📷"; textSize = 18f; gravity = Gravity.CENTER; setTextColor(CompanionUi.lavender)
            setOnClickListener { startActivity(Intent(this@FloatingCompanionService, QuickCameraActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        row.addView(camera, LinearLayout.LayoutParams(CompanionUi.dp(this, 34), CompanionUi.dp(this, 48)))
        val screen = TextView(this).apply {
            text = "▣"; textSize = 18f; gravity = Gravity.CENTER; setTextColor(CompanionUi.cyan)
            contentDescription = "Share screen with Miko"
            setOnClickListener {
                startActivity(Intent(this@FloatingCompanionService, ScreenCaptureActivity::class.java)
                    .putExtra(ScreenCaptureActivity.EXTRA_NOTIFY_SERVICE, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        row.addView(screen, LinearLayout.LayoutParams(CompanionUi.dp(this, 34), CompanionUi.dp(this, 48)))
        val voice = TextView(this).apply {
            text = "🎙"; textSize = 18f; gravity = Gravity.CENTER; setTextColor(CompanionUi.lavender)
            setOnClickListener { startActivity(Intent(this@FloatingCompanionService, QuickVoiceActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        row.addView(voice, LinearLayout.LayoutParams(CompanionUi.dp(this, 34), CompanionUi.dp(this, 48)))
        val input = EditText(this).apply {
            hint = "Say something to Miko…"; textSize = 14f; maxLines = 3
            setTextColor(CompanionUi.ink); setHintTextColor(CompanionUi.muted)
            background = GradientDrawable().apply {
                setColor(CompanionUi.surfaceRaised); cornerRadius = CompanionUi.dp(this@FloatingCompanionService, 17).toFloat()
                setStroke(CompanionUi.dp(this@FloatingCompanionService, 1), CompanionUi.stroke)
            }
            setPadding(CompanionUi.dp(this@FloatingCompanionService, 12), CompanionUi.dp(this@FloatingCompanionService, 9),
                CompanionUi.dp(this@FloatingCompanionService, 12), CompanionUi.dp(this@FloatingCompanionService, 9))
        }
        if (pendingVoiceText.isNotBlank()) { input.setText(pendingVoiceText); input.setSelection(input.text.length); pendingVoiceText = "" }
        row.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        val send = TextView(this).apply {
            text = "➤"; textSize = 21f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(CompanionUi.lavender); cornerRadius = CompanionUi.dp(this@FloatingCompanionService, 16).toFloat()
            }
            setPadding(8, 0, 8, 0)
            setOnClickListener {
                val typed = input.text.toString().trim()
                val uri = pendingAttachment
                if (typed.isEmpty() && uri == null) return@setOnClickListener
                input.text.clear()
                val name = pendingAttachmentName
                val mime = pendingAttachmentMime
                pendingAttachment = null; pendingAttachmentName = ""; pendingAttachmentMime = ""
                attachment.visibility = View.GONE
                input.hint = "Message sent · keep chatting…"
                input.requestFocus()
                submitQuickMessage(typed, uri, name, mime)
            }
        }
        row.addView(send, LinearLayout.LayoutParams(CompanionUi.dp(this, 42), CompanionUi.dp(this, 48)))
        panel.addView(row)

        val width = (resources.displayMetrics.widthPixels - CompanionUi.dp(this, 20)).coerceAtLeast(CompanionUi.dp(this, 260))
        val lp = WindowManager.LayoutParams(width, WindowManager.LayoutParams.WRAP_CONTENT, overlayType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = CompanionUi.dp(this@FloatingCompanionService, 18)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        panel.alpha = 0f
        panel.translationY = CompanionUi.dp(this, 30).toFloat()
        panel.scaleX = .97f
        panel.scaleY = .97f
        runCatching {
            wm.addView(panel, lp); chatPanel = panel; chatParams = lp
            panel.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setDuration(260).setInterpolator(android.view.animation.DecelerateInterpolator()).start()
            input.requestFocus()
            input.post { (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(input, InputMethodManager.SHOW_IMPLICIT) }
        }
    }

    private fun submitQuickMessage(message: String, uri: Uri?, name: String, mime: String) {
        val userLine = buildString {
            if (message.isNotBlank()) append(message)
            if (uri != null) { if (isNotEmpty()) append("\n"); append("[Attachment: ").append(name).append("]") }
        }
        ChatHistory.add(this, "You", userLine)
        avatar?.setMood("thinking")
        showReplyBubble("Miko is thinking…")
        worker.execute {
            val answer = try {
                if (uri == null) {
                    CompanionMemory.handleExplicitRequest(this@FloatingCompanionService, message)
                        ?: PhoneActions.tryHandle(this@FloatingCompanionService, message)
                        ?: AiClient.reply(this@FloatingCompanionService, message)
                } else when {
                    mime.startsWith("image/") -> {
                        val bitmap = contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) }
                            ?: throw IllegalStateException("Couldn't read that image")
                        askWithBitmap(message.ifBlank { "Please look at this image and help me with it." }, bitmap)
                    }
                    mime == "application/pdf" || name.endsWith(".pdf", true) -> {
                        val fd = contentResolver.openFileDescriptor(uri, "r") ?: throw IllegalStateException("Couldn't open that PDF")
                        val renderer = PdfRenderer(fd)
                        if (renderer.pageCount == 0) { renderer.close(); fd.close(); throw IllegalStateException("That PDF has no pages") }
                        val page = renderer.openPage(0)
                        val scale = minOf(1f, 1500f / maxOf(page.width, page.height))
                        val bitmap = Bitmap.createBitmap((page.width * scale).toInt().coerceAtLeast(1), (page.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close(); renderer.close(); fd.close()
                        askWithBitmap("This is the first page of the attached PDF $name. " + message, bitmap)
                    }
                    mime.startsWith("video/") -> {
                        val retriever = MediaMetadataRetriever()
                        retriever.setDataSource(this@FloatingCompanionService, uri)
                        val bitmap = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            ?: throw IllegalStateException("Couldn't extract a frame from that video")
                        retriever.release()
                        askWithBitmap("This is an opening frame from the attached video $name, not the full video. " + message, bitmap)
                    }
                    mime.startsWith("text/") || name.endsWith(".txt", true) || name.endsWith(".md", true) || name.endsWith(".csv", true) -> {
                        val text = (contentResolver.openInputStream(uri) ?: throw IllegalStateException("Could not open file")).bufferedReader().use { it.readText().take(24000) }
                        AiClient.reply(this@FloatingCompanionService,
                            (message + "\n\nAttached file ($name):\n" + text).trim())
                    }
                    else -> "I attached $name, but I can currently read images, text files, the first page of PDFs, and an opening video frame. Office documents and other binary formats are not readable yet."
                }
            } catch (e: Exception) {
                OfflineCompanion.reply(message.ifBlank { "I couldn't read that attachment." })
            }
            ChatHistory.add(this@FloatingCompanionService, "Miko", answer)
            mainThread {
                avatar?.setMood(moodForText(message, answer))
                if (::tts.isInitialized) {
                    CompanionVoice.configure(this@FloatingCompanionService, tts)
                    speakReplyInPages(answer, "miko-quick-reply")
                } else showReplyBubble(answer)
            }
        }
    }

    private fun askWithBitmap(prompt: String, bitmap: Bitmap): String {
        val out = ByteArrayOutputStream()
        try {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            return AiClient.replyWithImage(this, prompt, out.toByteArray())
        } finally { bitmap.recycle() }
    }

    private fun moodForText(userText: String, reply: String): String {
        val user = userText.lowercase()
        val answer = reply.lowercase()
        return when {
            listOf("dance", "celebrate", "party").any { it in user } -> "little dance"
            listOf("wave", "say hello", "hello", "good morning", "good evening").any { it in user } ||
                user.trim() in setOf("hi", "hey", "hello") -> "wave"
            listOf("haha", "lol", "that's funny", "😂", "🤣", "hilarious").any { it in answer } -> "laughing"
            listOf("sorry", "sad", "unfortunately", "that sounds hard", "i'm sorry", "i understand").any { it in answer } -> "sad"
            listOf("wow", "surprise", "astonishing", "amazing news", "no way").any { it in answer } -> "astonished"
            listOf("tired", "sleepy", "good night").any { it in user } -> "sleepy"
            listOf("let me think", "consider", "hmm", "interesting question").any { it in answer } -> "thinking"
            listOf("angry", "annoyed", "irritating", "grumpy").any { it in answer } -> "annoyed"
            listOf("blush", "shy", "embarrass", "love you", "cute").any { it in user } -> "blush"
            else -> when (MikoEmotion.fromReply(reply)) {
                "excited", "determined", "happy", "affectionate" -> "happy"
                "confused" -> "thinking"
                "angry", "pouty" -> "annoyed"
                "crying", "sad" -> "sad"
                "shy" -> "blush"
                "sleepy" -> "sleepy"
                "surprised" -> "astonished"
                "teasing" -> "laughing"
                else -> if (answer.isNotBlank()) "happy" else "idle"
            }
        }
    }

    /** Break long replies into readable pages; the next page appears as its TTS segment begins. */
    private fun splitReplyPages(message: String): List<String> {
        val clean = message.trim()
        if (clean.length <= 200) return listOf(clean)
        val pages = mutableListOf<String>()
        var remaining = clean
        while (remaining.isNotBlank()) {
            if (remaining.length <= 200) { pages += remaining; break }
            var cut = remaining.lastIndexOf(' ', 200).takeIf { it >= 130 } ?: 200
            val sentence = maxOf(remaining.lastIndexOf(". ", cut), remaining.lastIndexOf("? ", cut), remaining.lastIndexOf("! ", cut))
            if (sentence >= 130) cut = sentence + 1
            pages += remaining.substring(0, cut).trim()
            remaining = remaining.substring(cut).trim()
        }
        return pages
    }

    private fun speakReplyInPages(message: String, prefix: String) {
        replyPages = splitReplyPages(message)
        if (replyPages.isEmpty()) return
        showReplyBubble(replyPages.first())
        lastSpokenReplyPage = -1
        val spoken = replyPages.mapIndexedNotNull { index, page ->
            SpeechText.forTts(page).takeIf { it.isNotBlank() }?.let { index to it }
        }
        if (spoken.isEmpty()) {
            avatar?.setMood("idle")
            return
        }
        lastSpokenReplyPage = spoken.last().first
        spoken.forEachIndexed { spokenIndex, (pageIndex, speech) ->
            val mode = if (spokenIndex == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            tts.speak(speech, mode, null, "$prefix-$pageIndex")
        }
    }

    private fun renderReplyPage(page: String) {
        val target = replyTextView ?: return
        replyTyping?.cancel()
        target.text = ""
        target.alpha = 0f
        target.translationY = CompanionUi.dp(this, 8).toFloat()
        target.animate().alpha(1f).translationY(0f).setDuration(180).start()
        replyTyping = android.animation.ValueAnimator.ofInt(0, page.length).apply {
            duration = (page.length * 48L).coerceIn(420L, 9600L)
            addUpdateListener { value ->
                val count = value.animatedValue as Int
                target.text = page.substring(0, count)
            }
            start()
        }
    }

    private fun showReplyBubble(message: String) {
        replyPulse?.cancel()
        replyTyping?.cancel()
        replyPulse = null
        replyBubble?.let { runCatching { wm.removeView(it) } }
        replyTextView = null
        val bubble = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(CompanionUi.dp(this@FloatingCompanionService, 14), CompanionUi.dp(this@FloatingCompanionService, 10),
                CompanionUi.dp(this@FloatingCompanionService, 14), CompanionUi.dp(this@FloatingCompanionService, 12))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(242, 235, 253), Color.rgb(226, 241, 249))).apply {
                cornerRadius = CompanionUi.dp(this@FloatingCompanionService, 22).toFloat()
                setStroke(CompanionUi.dp(this@FloatingCompanionService, 1), CompanionUi.stroke)
            }
            elevation = CompanionUi.dp(this@FloatingCompanionService, 10).toFloat()
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(TextView(this).apply {
            text = "✦  MIKO'S REPLY"; textSize = 10f; letterSpacing = .08f
            setTypeface(typeface, android.graphics.Typeface.BOLD); setTextColor(CompanionUi.cyan)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(TextView(this).apply { text = "×"; textSize = 20f; setTextColor(CompanionUi.muted); setOnClickListener { hideReplyBubble() } })
        bubble.addView(header)
        val replyText = TextView(this).apply {
            text = ""
            textSize = 14f; setTextColor(CompanionUi.ink)
            maxLines = 7
            setLineSpacing(CompanionUi.dp(this@FloatingCompanionService, 3).toFloat(), 1.04f)
            setOnClickListener { startActivity(Intent(this@FloatingCompanionService, ChatActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        replyTextView = replyText
        bubble.addView(replyText)
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val avatarX = avatarParams?.x ?: CompanionUi.dp(this, 8)
        val avatarY = avatarParams?.y ?: CompanionUi.dp(this, 150)
        val avatarH = avatarParams?.height ?: CompanionUi.dp(this, 270)
        val bubbleW = (screenW * .76f).toInt().coerceAtMost(screenW - CompanionUi.dp(this, 24))
        val bubbleH = CompanionUi.dp(this, 190)
        val placeAbove = avatarY > bubbleH + CompanionUi.dp(this, 48)
        val lp = WindowManager.LayoutParams(bubbleW, WindowManager.LayoutParams.WRAP_CONTENT, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or if (avatarX < screenW / 2) Gravity.END else Gravity.START
            y = if (placeAbove) (avatarY - bubbleH - CompanionUi.dp(this@FloatingCompanionService, 12)).coerceAtLeast(CompanionUi.dp(this@FloatingCompanionService, 28))
                else (avatarY + avatarH + CompanionUi.dp(this@FloatingCompanionService, 12)).coerceAtMost(screenH - bubbleH - CompanionUi.dp(this@FloatingCompanionService, 28))
            x = CompanionUi.dp(this@FloatingCompanionService, 12)
        }
        bubble.alpha = 0f
        bubble.translationY = CompanionUi.dp(this, 18).toFloat()
        bubble.scaleX = .94f
        bubble.scaleY = .94f
        runCatching {
            wm.addView(bubble, lp); replyBubble = bubble; replyParams = lp
            bubble.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setDuration(300).setInterpolator(android.view.animation.OvershootInterpolator(0.85f)).start()
            bubble.post { repositionReplyBubble() }
        }
        if (message.trim().equals("Miko is thinking…", true)) {
            replyText.text = message
            replyPulse = android.animation.ObjectAnimator.ofFloat(replyText, View.ALPHA, .48f, 1f).apply {
                duration = 650L; repeatCount = android.animation.ValueAnimator.INFINITE
                repeatMode = android.animation.ValueAnimator.REVERSE; start()
            }
        } else renderReplyPage(message)
    }

    private fun hideReplyBubble() {
        replyPulse?.cancel()
        replyPulse = null
        replyTyping?.cancel()
        replyTyping = null
        replyTextView = null
        val bubble = replyBubble
        replyBubble = null
        replyParams = null
        bubble?.animate()?.alpha(0f)?.translationY(CompanionUi.dp(this, 12).toFloat())
            ?.scaleX(.96f)?.scaleY(.96f)?.setDuration(160)
            ?.withEndAction { bubble?.let { view -> runCatching { wm.removeView(view) } } }?.start()
    }

        private fun handleCapturedScreen() {
        val screenshot = ScreenCaptureStore.latestJpeg ?: return
        ScreenCaptureStore.latestJpeg = null
        worker.execute {
            val answer = runCatching {
                AiClient.replyWithImage(this@FloatingCompanionService,
                    "Describe the app and content visible on my screen. Help me understand or interact with it. Be careful with sensitive information.", screenshot)
            }.getOrElse {
                "I captured the screen, but I couldn't understand the image. Connect a vision-capable provider such as Gemini and try again."
            }
            screenshot.fill(0)
            ChatHistory.add(this@FloatingCompanionService, "Miko", answer)
            mainThread {
                avatar?.setMood("thinking")
                if (::tts.isInitialized) {
                    CompanionVoice.configure(this@FloatingCompanionService, tts)
                    speakReplyInPages(answer, "screen-vision")
                } else showReplyBubble(answer)
            }
        }
    }

    private fun hideChat() {
        val panel = chatPanel ?: return
        chatPanel = null
        chatParams = null
        panel.animate().alpha(0f).translationY(CompanionUi.dp(this, 24).toFloat())
            .scaleX(.97f).scaleY(.97f).setDuration(180)
            .withEndAction { runCatching { wm.removeView(panel) } }.start()
    }
    private fun mainThread(block:()->Unit) { android.os.Handler(mainLooper).post(block) }
    override fun onInit(status:Int) {
        if(status==TextToSpeech.SUCCESS) {
            CompanionVoice.configure(this, tts)
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    mainThread {
                        val id = utteranceId.orEmpty()
                        val index = id.substringAfterLast('-').toIntOrNull()
                        if (index != null && index in replyPages.indices) renderReplyPage(replyPages[index])
                        avatar?.startTalking()
                    }
                }
                override fun onDone(utteranceId: String?) {
                    mainThread {
                        avatar?.stopTalking()
                        val id = utteranceId.orEmpty()
                        val index = id.substringAfterLast('-').toIntOrNull()
                        if (!tts.isSpeaking && (index == null || index >= lastSpokenReplyPage)) avatar?.setMood("idle")
                    }
                }
                override fun onError(utteranceId: String?) {
                    mainThread { avatar?.stopTalking(); avatar?.setMood("idle") }
                }
            })
        }
    }
    override fun onDestroy() {
        MikoPresenceStore.setVisible(this, false)
        hideChat(); hideReplyBubble(); avatar?.stopTalking(); avatar?.let { runCatching { wm.removeView(it) } }; avatar=null
        worker.shutdownNow(); if(::tts.isInitialized) { tts.stop(); tts.shutdown() }
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_AUTO_POSITION = "com.chibicompanion.AUTO_POSITION"
        const val EXTRA_POSITION_X = "position_x"
        const val EXTRA_POSITION_Y = "position_y"
        const val ACTION_ATTACHMENT_READY = "com.chibicompanion.QUICK_ATTACHMENT_READY"
        const val EXTRA_ATTACHMENT_NAME = "attachment_name"
        const val EXTRA_ATTACHMENT_MIME = "attachment_mime"
        const val ACTION_VOICE_READY = "com.chibicompanion.QUICK_VOICE_READY"
        const val EXTRA_VOICE_TEXT = "voice_text"
    }
}
