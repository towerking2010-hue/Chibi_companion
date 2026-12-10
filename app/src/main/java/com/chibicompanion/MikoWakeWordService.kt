package com.chibicompanion

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.Process
import android.provider.Settings
import android.util.Log
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import kotlin.concurrent.thread
import java.util.concurrent.atomic.AtomicBoolean

object MikoWakeWordPreferences {
    private const val FILE = "miko_wake_word"
    private const val ENABLED = "enabled"
    private const val LAST_ERROR = "last_error"
    private const val WAKE_PHRASE = "wake_phrase"
    private fun prefs(context: android.content.Context) = context.getSharedPreferences(FILE, 0)
    fun lastError(context: android.content.Context) = prefs(context).getString(LAST_ERROR, "") ?: ""
    fun setLastError(context: android.content.Context, value: String) { prefs(context).edit().putString(LAST_ERROR, value).apply() }
    fun isEnabled(context: android.content.Context) = prefs(context).getBoolean(ENABLED, false)
    fun isNativeWakeWordSupported() = android.os.Process.is64Bit()
    fun setEnabled(context: android.content.Context, enabled: Boolean) { prefs(context).edit().putBoolean(ENABLED, enabled).apply() }
    fun wakePhrase(context: android.content.Context) = prefs(context).getString(WAKE_PHRASE, "HEY MIKO") ?: "HEY MIKO"
    fun setWakePhrase(context: android.content.Context, phrase: String) {
        prefs(context).edit().putString(WAKE_PHRASE, if (phrase.equals("MIKO", true)) "MIKO" else "HEY MIKO").apply()
    }
    fun wakePhraseLabel(context: android.content.Context) = if (wakePhrase(context) == "MIKO") "Miko" else "Hey Miko"
    fun keywordAsset(context: android.content.Context) = if (wakePhrase(context) == "MIKO") "keywords_miko.txt" else "keywords_hey_miko.txt"
}

class MikoWakeWordService : Service() {
    companion object {
        const val ACTION_START = "com.chibicompanion.wakeword.START"
        const val ACTION_STOP = "com.chibicompanion.wakeword.STOP"
        const val ACTION_RESUME = "com.chibicompanion.wakeword.RESUME"
        const val ACTION_PAUSE = "com.chibicompanion.wakeword.PAUSE"
        private const val TAG = "MikoWakeWord"
        private const val CHANNEL_ID = "miko_wake_word"
        private const val NOTIFICATION_ID = 904
        private const val SAMPLE_RATE = 16000
    }

    private val listening = AtomicBoolean(false)
    @Volatile private var worker: Thread? = null
    @Volatile private var activeRecorder: AudioRecord? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!MikoWakeWordPreferences.isNativeWakeWordSupported()) {
            MikoWakeWordPreferences.setEnabled(this, false)
            MikoWakeWordPreferences.setLastError(this, "Offline wake word requires a 64-bit build. Voice chat remains available.")
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_STOP -> {
                MikoWakeWordPreferences.setEnabled(this, false)
                listening.set(false)
                runCatching { activeRecorder?.stop() }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                listening.set(false)
                runCatching { activeRecorder?.stop() }
                return START_STICKY
            }
            ACTION_RESUME -> {
                if (MikoWakeWordPreferences.isEnabled(this)) {
                    showListeningNotification("Listening for “${MikoWakeWordPreferences.wakePhraseLabel(this)}” · on-device")
                    startListeningIfNeeded()
                }
                return START_STICKY
            }
            else -> {
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    MikoWakeWordPreferences.setEnabled(this, false)
                    stopSelf()
                    return START_NOT_STICKY
                }
                MikoWakeWordPreferences.setEnabled(this, true)
                showListeningNotification("Listening for “${MikoWakeWordPreferences.wakePhraseLabel(this)}” · on-device")
                startListeningIfNeeded()
                return START_STICKY
            }
        }
    }

    private fun showListeningNotification(message: String) {
        val talkIntent = Intent(this, QuickVoiceActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val talkPending = PendingIntent.getActivity(
            this, 904, talkIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPending = PendingIntent.getService(
            this, 905, Intent(this, MikoWakeWordService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(when { message.contains("failed", true) -> "Miko wake word unavailable"; message.contains("detected", true) -> "Miko heard you"; else -> "Miko wake word is on" })
            .setContentText(message)
            .setContentIntent(talkPending)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .addAction(Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_btn_speak_now), "Talk to Miko", talkPending).build())
            .addAction(Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_delete), "Turn off", stopPending).build())
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Miko wake word", NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when Miko is listening locally for her wake word."
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    @Synchronized
    private fun startListeningIfNeeded() {
        if (listening.get()) return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            MikoWakeWordPreferences.setEnabled(this, false)
            stopSelf()
            return
        }
        listening.set(true)
        worker = thread(name = "MikoHeyMikoKws", start = true) { listenLoop() }
    }

    private fun listenLoop() {
        var spotter: KeywordSpotter? = null
        var stream: com.k2fsa.sherpa.onnx.OnlineStream? = null
        var recorder: AudioRecord? = null
        var wakeDetected = false
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val modelDir = "kws"
            val model = OnlineModelConfig(
                transducer = OnlineTransducerModelConfig(
                    encoder = "$modelDir/encoder.int8.onnx",
                    decoder = "$modelDir/decoder.onnx",
                    joiner = "$modelDir/joiner.int8.onnx"
                ),
                tokens = "$modelDir/tokens.txt",
                numThreads = 1,
                provider = "cpu",
                modelType = "zipformer2"
            )
            spotter = KeywordSpotter(
                assetManager = assets,
                config = KeywordSpotterConfig(
                    featConfig = FeatureConfig(sampleRate = SAMPLE_RATE, featureDim = 80),
                    modelConfig = model,
                    keywordsFile = "$modelDir/${MikoWakeWordPreferences.keywordAsset(this)}",
                    keywordsScore = 1.7f,
                    keywordsThreshold = 0.30f,
                    maxActivePaths = 4
                )
            )
            stream = spotter.createStream()

            val minBytes = AudioRecord.getMinBufferSize(
                SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBytes <= 0) error("This phone could not initialize the microphone audio format.")
            val bufferBytes = maxOf(minBytes, SAMPLE_RATE * 2 / 2)
            recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes
            )
            activeRecorder = recorder
            if (recorder.state != AudioRecord.STATE_INITIALIZED) error("Microphone initialization failed.")
            recorder.startRecording()
            val pcm = ShortArray(1600)

            while (listening.get() && !Thread.currentThread().isInterrupted) {
                val count = recorder.read(pcm, 0, pcm.size)
                if (count <= 0) continue
                val samples = FloatArray(count) { pcm[it] / 32768.0f }
                stream.acceptWaveform(samples, sampleRate = SAMPLE_RATE)
                while (spotter.isReady(stream)) {
                    spotter.decode(stream)
                    val detected = spotter.getResult(stream).keyword
                    if (detected.isNotBlank()) {
                        spotter.reset(stream)
                        Log.i(TAG, "Wake phrase detected")
                        wakeDetected = true
                        listening.set(false)
                        break
                    }
                }
                if (wakeDetected) break
            }
        } catch (error: Exception) {
            MikoWakeWordPreferences.setLastError(this, error.message ?: error.javaClass.simpleName)
            Log.e(TAG, "Wake-word listener stopped: ${error.message}", error)
            if (MikoWakeWordPreferences.isEnabled(this)) {
                showListeningNotification("Wake-word engine failed: ${error.message ?: error.javaClass.simpleName}")
            }
            listening.set(false)
        } finally {
            runCatching { recorder?.stop() }
            runCatching { recorder?.release() }
            activeRecorder = null
            runCatching { stream?.release() }
            runCatching { spotter?.release() }
            worker = null
            if (wakeDetected) onWakePhraseDetected()
        }
    }

    private fun onWakePhraseDetected() {
        listening.set(false)
        MikoWakeWordPreferences.setLastError(this, "")
        val opened = if (Settings.canDrawOverlays(this)) runCatching {
            val intent = Intent(this, FloatingCompanionService::class.java).setAction("OPEN_CHAT")
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
            true
        }.getOrDefault(false) else false

        showListeningNotification(
            if (opened) "Miko opened · tap the mic or type your request"
            else "Miko heard you · enable display over other apps or tap Talk to Miko"
        )
        android.os.Handler(mainLooper).postDelayed({
            if (MikoWakeWordPreferences.isEnabled(this)) {
                showListeningNotification("Listening for “${MikoWakeWordPreferences.wakePhraseLabel(this)}” · on-device")
                startListeningIfNeeded()
            }
        }, 1800L)
    }

    override fun onDestroy() {
        listening.set(false)
        runCatching { activeRecorder?.stop() }
        worker?.interrupt()
        super.onDestroy()
    }
}
