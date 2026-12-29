package com.chibicompanion

import android.app.Activity
import android.animation.ValueAnimator
import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.concurrent.Executors

class ChatActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var transcriptList: LinearLayout
    private lateinit var transcriptScroll: ScrollView
    private lateinit var input: EditText
    private lateinit var tts: TextToSpeech
    private var recognizer: SpeechRecognizer? = null
    private val worker = Executors.newSingleThreadExecutor()
    private var replySequence = 0
    private var screenVisionInProgress = false
    private lateinit var avatar: MikoSpriteView
    private lateinit var conversation: MikoConversationRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CompanionUi.applySystemBars(this)
        tts=TextToSpeech(this,this)
        conversation = MikoConversationRepository(applicationContext)
        val root=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(CompanionUi.dp(this@ChatActivity,18),CompanionUi.dp(this@ChatActivity,16),CompanionUi.dp(this@ChatActivity,18),CompanionUi.dp(this@ChatActivity,14))
            setBackgroundColor(CompanionUi.bg)
        }
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, CompanionUi.dp(this@ChatActivity, 4), 0, CompanionUi.dp(this@ChatActivity, 4))
        }
        val title = CompanionUi.column(this, 0)
        title.addView(CompanionUi.heading(this, "A little chat", 21f))
        title.addView(CompanionUi.text(this, "Just between us  ♡", 11f, CompanionUi.muted))
        header.addView(title, LinearLayout.LayoutParams(0, -2, 1f).apply {
            leftMargin = CompanionUi.dp(this@ChatActivity, 12)
        })
        avatar = MikoSpriteView(this)
        header.addView(avatar, LinearLayout.LayoutParams(CompanionUi.dp(this, 62), CompanionUi.dp(this, 62)))
        root.addView(header)
        val transcriptCard=CompanionUi.column(this,16).apply {
            background=CompanionUi.panel(this@ChatActivity,CompanionUi.white,26)
            elevation=CompanionUi.dp(this@ChatActivity,2).toFloat()
        }
        transcriptList = CompanionUi.column(this, 4)
        transcriptScroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(0, 0, 0, CompanionUi.dp(this@ChatActivity, 8))
            addView(transcriptList)
        }
        transcriptCard.addView(transcriptScroll,LinearLayout.LayoutParams(-1,0,1f))
        val cardLp=LinearLayout.LayoutParams(-1,0,1f); cardLp.topMargin=CompanionUi.dp(this,12); cardLp.bottomMargin=CompanionUi.dp(this,10)
        root.addView(transcriptCard,cardLp)
        val composer = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
            background = CompanionUi.panel(this@ChatActivity, CompanionUi.white, 24)
            setPadding(CompanionUi.dp(this@ChatActivity, 6), CompanionUi.dp(this@ChatActivity, 6),
                CompanionUi.dp(this@ChatActivity, 6), CompanionUi.dp(this@ChatActivity, 6))
            elevation = CompanionUi.dp(this@ChatActivity, 3).toFloat()
        }
        input = EditText(this).apply {
            hint = "Write to Miko…"
            textSize = 14f
            maxLines = 4
            setTextColor(CompanionUi.ink)
            setHintTextColor(CompanionUi.muted)
            background = android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
            minHeight = CompanionUi.dp(this@ChatActivity, 46)
            setPadding(CompanionUi.dp(this@ChatActivity, 10), CompanionUi.dp(this@ChatActivity, 10),
                CompanionUi.dp(this@ChatActivity, 4), CompanionUi.dp(this@ChatActivity, 10))
        }
        composer.addView(CompanionUi.button(this, "＋") { showAttachmentActions() },
            LinearLayout.LayoutParams(CompanionUi.dp(this, 42), CompanionUi.dp(this, 44)))
        composer.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        composer.addView(CompanionUi.button(this, "◖") { startVoiceInput() },
            LinearLayout.LayoutParams(CompanionUi.dp(this, 42), CompanionUi.dp(this, 44)).apply {
                marginStart = CompanionUi.dp(this@ChatActivity, 4)
            })
        composer.addView(CompanionUi.button(this, "↑", true) { sendMessage() },
            LinearLayout.LayoutParams(CompanionUi.dp(this, 46), CompanionUi.dp(this, 46)).apply {
                marginStart = CompanionUi.dp(this@ChatActivity, 4)
            })
        root.addView(composer)
        setContentView(MikoHubNavigation.attach(this, root, "chat"))
        for (index in 0 until root.childCount) {
            val child = root.getChildAt(index)
            child.alpha = 0f
            child.translationY = CompanionUi.dp(this, 10).toFloat()
            child.animate().alpha(1f).translationY(0f)
                .setStartDelay((index * 45L).coerceAtMost(220L))
                .setDuration(260)
                .setInterpolator(android.view.animation.DecelerateInterpolator())
                .start()
        }
        renderTranscript()
        intent.getStringExtra(EXTRA_PROMPT)?.let { prompt ->
            input.setText(prompt); input.setSelection(input.text.length)
            if (prompt.endsWith(" ")) input.requestFocus() else input.post { sendMessage() }
        }
    }

    private fun renderTranscript(showThinking: Boolean = false, animateLastMiko: Boolean = false) {
        if (!::transcriptList.isInitialized) return
        transcriptList.removeAllViews()
        val entries = conversation.messages()
        if (entries.isEmpty()) {
            addMessageBubble("Miko", "Hiii! I'm here. What can I help you with? ✦")
        } else {
            entries.forEachIndexed { index, entry ->
                val role = if (entry.role == "user") "You" else "Miko"
                addMessageBubble(role, entry.content,
                    animateText = animateLastMiko && index == entries.lastIndex && entry.role == "assistant")
            }
        }
        if (showThinking) addMessageBubble("Miko", "Thinking…", isThinking = true)
        transcriptScroll.post { transcriptScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun addMessageBubble(role: String, message: String, isThinking: Boolean = false, animateText: Boolean = false) {
        val fromUser = role.equals("You", true)
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = if (fromUser) Gravity.END else Gravity.START
            setPadding(0, CompanionUi.dp(this@ChatActivity, 4), 0, CompanionUi.dp(this@ChatActivity, 4))
        }
        val bubble = CompanionUi.column(this, 12).apply {
            background = if (fromUser) CompanionUi.panel(this@ChatActivity, CompanionUi.surfaceRaised, 18)
                else CompanionUi.panel(this@ChatActivity, CompanionUi.surfaceRaised, 20)
        }
        bubble.addView(CompanionUi.eyebrow(this, if (fromUser) "YOU" else "MIKO  ✦"))
        val messageView = CompanionUi.text(this, if (animateText) "" else message, 14f, CompanionUi.ink, isThinking).apply {
            maxWidth = CompanionUi.dp(this@ChatActivity, 292)
        }
        bubble.addView(messageView)
        if (animateText) {
            messageView.post {
                ValueAnimator.ofInt(0, message.length).apply {
                    duration = (message.length * 14L).coerceIn(240L, 1700L)
                    addUpdateListener { value ->
                        val count = value.animatedValue as Int
                        messageView.text = message.substring(0, count)
                    }
                    start()
                }
            }
        }
        line.addView(bubble, LinearLayout.LayoutParams(-2, -2))
        line.alpha = 0f
        line.translationY = CompanionUi.dp(this, 12).toFloat()
        line.scaleX = .98f
        line.scaleY = .98f
        transcriptList.addView(line, LinearLayout.LayoutParams(-1, -2))
        line.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
            .setDuration(if (isThinking) 180 else 240)
            .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
    }

    private fun moodForText(userText: String, reply: String): String {
        val user = userText.lowercase()
        val answer = reply.lowercase()
        return when {
            "dance" in user -> "little dance"
            "wave" in user || "say hello" in user || user.trim() in setOf("hello", "hi", "hey") -> "wave"
            listOf("haha", "lol", "that's funny", "😂", "🤣").any { it in answer } -> "laughing"
            listOf("sorry", "sad", "unfortunately", "that sounds hard").any { it in answer } -> "sad"
            listOf("wow", "surprise", "astonishing", "amazing news").any { it in answer } -> "astonished"
            listOf("tired", "sleepy", "good night").any { it in user } -> "sleepy"
            listOf("thinking", "let me think", "consider").any { it in answer } -> "thinking"
            listOf("angry", "annoyed", "irritating").any { it in answer } -> "annoyed"
            listOf("blush", "shy", "embarrass").any { it in answer } -> "blush"
            answer.isNotBlank() -> "happy"
            else -> "idle"
        }
    }

    private fun sendMessage() {
        val message=input.text.toString().trim()
        if(message.isEmpty()) return
        input.text.clear()
        avatar.setMood("thinking")
        conversation.addUserMessage(message)
        renderTranscript(showThinking = true)
        val sequence=++replySequence
        worker.execute {
            val answer = conversation.replyTo(this, message).text
            runOnUiThread {
                if(isFinishing || isDestroyed) return@runOnUiThread
                avatar.setMood(moodForText(message, answer))
                renderTranscript(animateLastMiko = true)
                if(::tts.isInitialized) speakReply(answer, "miko-"+sequence)
            }
        }
    }

    private fun speakReply(text: String, utteranceId: String) {
        MikoSupertonicVoice.speak(
            context = this,
            text = text,
            onFallback = {
                runOnUiThread {
                    if (!isFinishing && !isDestroyed && ::tts.isInitialized) {
                        Toast.makeText(this, "Using Android voice. Install Miko's offline voice in Settings → Voice.", Toast.LENGTH_LONG).show()
                        CompanionVoice.configure(this, tts, text)
                        tts.speak(SpeechText.forTts(text), TextToSpeech.QUEUE_FLUSH, null, utteranceId)
                    }
                }
            },
            onEngineError = { reason ->
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        Toast.makeText(this, "Miko's offline voice failed: $reason", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onStart = {
                runOnUiThread { if (!isFinishing && !isDestroyed && ::avatar.isInitialized) avatar.startTalking() }
            },
            onDone = {
                runOnUiThread { if (!isFinishing && !isDestroyed && ::avatar.isInitialized) avatar.stopTalking() }
            }
        )
    }

    private fun showAttachmentActions() {
        val options = arrayOf("Share my screen", "Take a photo", "Attach a file to floating chat")
        android.app.AlertDialog.Builder(this)
            .setTitle("Add to Miko")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> startScreenCapture()
                    1 -> startActivity(Intent(this, QuickCameraActivity::class.java))
                    else -> startActivity(Intent(this, QuickAttachmentActivity::class.java))
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun startScreenCapture() {
        if (screenVisionInProgress) return
        startActivity(Intent(this, ScreenCaptureActivity::class.java)
            .putExtra(ScreenCaptureActivity.EXTRA_NOTIFY_SERVICE, false))
    }

    override fun onResume() {
        super.onResume()
        val screenshot = ScreenCaptureStore.latestJpeg ?: return
        ScreenCaptureStore.latestJpeg = null
        if (screenVisionInProgress) return
        screenVisionInProgress = true
        conversation.addUserMessage("[Shared a screen capture]")
        renderTranscript(showThinking = true)
        worker.execute {
            val answer = conversation.analyzeScreenCapture(this, screenshot)
            screenshot.fill(0)
            runOnUiThread {
                screenVisionInProgress = false
                if (!isFinishing && !isDestroyed) {
                    avatar.setMood("thinking")
                    renderTranscript(animateLastMiko = true)
                    if (::tts.isInitialized) speakReply(answer, "miko-screen")
                }
            }
        }
    }

    private fun startVoiceInput() {
        if(!SpeechRecognizer.isRecognitionAvailable(this)){ toast("Speech recognition isn't available on this phone"); return }
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),VOICE_PERMISSION); return
        }
        recognizer?.destroy()
        recognizer=SpeechRecognizer.createSpeechRecognizer(this).also { r ->
            r.setRecognitionListener(object:RecognitionListener {
                override fun onReadyForSpeech(params:Bundle?){toast("Listening…")}
                override fun onBeginningOfSpeech(){}
                override fun onRmsChanged(rmsdB:Float){}
                override fun onBufferReceived(buffer:ByteArray?){}
                override fun onEndOfSpeech(){}
                override fun onError(error:Int){toast("I couldn't hear that clearly. Try again.")}
                override fun onResults(results:Bundle?){
                    val words=results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if(!words.isNullOrBlank()) { input.setText(words); sendMessage() }
                }
                override fun onPartialResults(partialResults:Bundle?){}
                override fun onEvent(eventType:Int,params:Bundle?){}
            })
            val intent=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
            }
            r.startListening(intent)
        }
    }

    override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==VOICE_PERMISSION && grantResults.firstOrNull()==PackageManager.PERMISSION_GRANTED) startVoiceInput()
        else if(requestCode==VOICE_PERMISSION) toast("Microphone permission is needed for voice input")
    }
    override fun onInit(status:Int) {
        if(status==TextToSpeech.SUCCESS) {
            CompanionVoice.configure(this,tts)
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) { runOnUiThread { if (::avatar.isInitialized) avatar.startTalking() } }
                override fun onDone(utteranceId: String?) { runOnUiThread { if (::avatar.isInitialized) avatar.stopTalking() } }
                override fun onError(utteranceId: String?) { runOnUiThread { if (::avatar.isInitialized) avatar.stopTalking() } }
            })
        }
    }
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_SHORT).show()
    override fun onDestroy(){
        worker.shutdownNow(); recognizer?.destroy()
        if(::tts.isInitialized){tts.stop();tts.shutdown()}
        super.onDestroy()
    }
    companion object {
        const val EXTRA_PROMPT="com.chibicompanion.EXTRA_PROMPT"
        private const val VOICE_PERMISSION=702
    }
}
