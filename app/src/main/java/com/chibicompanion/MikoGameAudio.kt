package com.chibicompanion

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.ToneGenerator
import android.media.AudioManager
import kotlin.math.PI
import kotlin.math.sin
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Original, procedurally generated low-volume arcade loop. No network, audio assets,
 * or third-party music are used. Audio runs only while the games screen is visible.
 */
object MikoGameAudio {
    private const val PREFS = "miko_arcade_audio"
    private const val MUSIC = "music_enabled"
    private const val RATE = 22050
    private val running = AtomicBoolean(false)
    @Volatile private var worker: Thread? = null
    @Volatile private var track: AudioTrack? = null
    @Volatile private var tones: ToneGenerator? = null

    fun isEnabled(context: Context) = context.getSharedPreferences(PREFS, 0).getBoolean(MUSIC, true)
    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, 0).edit().putBoolean(MUSIC, enabled).apply()
        if (!enabled) stop() else start()
    }

    @Synchronized fun start() {
        if (running.get()) return
        running.set(true)
        worker = Thread({ playLoop() }, "MikoArcadeMusic").apply { isDaemon = true; start() }
    }

    private fun playLoop() {
        var audio: AudioTrack? = null
        try {
            val min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val bufferSize = maxOf(min, 4096)
            audio = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            track = audio
            audio.play()
            val notes = doubleArrayOf(523.25, 659.25, 783.99, 659.25, 587.33, 698.46, 880.0, 698.46)
            val noteFrames = (RATE * 0.34).toInt()
            val samples = ShortArray(noteFrames)
            while (running.get()) {
                for (frequency in notes) {
                    if (!running.get()) break
                    for (i in samples.indices) {
                        val t = i.toDouble() / RATE
                        val edge = minOf(1.0, i / 420.0, (samples.size - i) / 650.0)
                        val fundamental = sin(2.0 * PI * frequency * t)
                        val overtone = sin(2.0 * PI * frequency * 2.0 * t) * 0.18
                        samples[i] = ((fundamental + overtone) * edge * 780.0).toInt().toShort()
                    }
                    var offset = 0
                    while (running.get() && offset < samples.size) {
                        val written = audio.write(samples, offset, samples.size - offset)
                        if (written <= 0) break
                        offset += written
                    }
                }
            }
        } catch (_: Exception) {
            // Audio is optional; a device audio route change must never crash a game.
        } finally {
            runCatching { audio?.pause() }
            runCatching { audio?.flush() }
            runCatching { audio?.release() }
            if (track === audio) track = null
            running.set(false)
            worker = null
        }
    }

    @Synchronized fun stop() {
        running.set(false)
        runCatching { track?.pause() }
        runCatching { track?.flush() }
        worker?.interrupt()
        worker = null
    }

    @Synchronized fun effect(kind: String) {
        try {
            val generator = tones ?: ToneGenerator(AudioManager.STREAM_MUSIC, 38).also { tones = it }
            val tone = when (kind) {
                "win" -> ToneGenerator.TONE_PROP_ACK
                "match" -> ToneGenerator.TONE_PROP_PROMPT
                "loss" -> ToneGenerator.TONE_PROP_NACK
                else -> ToneGenerator.TONE_PROP_BEEP
            }
            generator.startTone(tone, if (kind == "win") 260 else 100)
        } catch (_: Exception) { }
    }
}
