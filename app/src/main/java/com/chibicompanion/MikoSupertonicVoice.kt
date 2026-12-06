package com.chibicompanion

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.k2fsa.sherpa.onnx.*
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/** Free, local Supertonic 3 voice. Model is downloaded once and then runs offline. */
object MikoSupertonicVoice {
    private const val MODEL_URL = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/sherpa-onnx-supertonic-3-tts-int8-2026-05-11.tar.bz2"
    private const val MODEL_DIR = "miko-supertonic-3"
    private const val PREFS = "miko_natural_voice"
    private val worker = Executors.newSingleThreadExecutor()
    @Volatile private var engine: OfflineTts? = null

    fun isDownloaded(context: Context): Boolean = modelDir(context).let { dir ->
        listOf("duration_predictor.int8.onnx","text_encoder.int8.onnx","vector_estimator.int8.onnx",
            "vocoder.int8.onnx","tts.json","unicode_indexer.bin","voice.bin").all { File(dir,it).length() > 0L }
    }

    fun selectedSpeaker(context: Context) = context.getSharedPreferences(PREFS,0).getInt("speaker",0).coerceIn(0,4)
    fun setSpeaker(context: Context, id: Int) { context.getSharedPreferences(PREFS,0).edit().putInt("speaker",id.coerceIn(0,4)).apply() }
    fun speed(context: Context) = context.getSharedPreferences(PREFS,0).getFloat("speed",0.96f).coerceIn(0.75f,1.2f)
    fun setSpeed(context: Context, value: Float) { context.getSharedPreferences(PREFS,0).edit().putFloat("speed",value.coerceIn(0.75f,1.2f)).apply() }

    private fun modelDir(context: Context) = File(context.filesDir, MODEL_DIR)

    fun download(context: Context, progress: (String) -> Unit, done: (Boolean,String) -> Unit) {
        worker.execute {
            try {
                val dir=modelDir(context)
                if (!isDownloaded(context)) {
                    dir.deleteRecursively(); dir.mkdirs()
                    val archive=File(context.cacheDir,"miko-supertonic.tar.bz2")
                    progress("Downloading free voice model…")
                    val connection=(URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
                        connectTimeout=20000; readTimeout=60000; instanceFollowRedirects=true
                    }
                    try {
                        connection.inputStream.use { input -> archive.outputStream().use { output ->
                            val buffer=ByteArray(64*1024); var total=0L
                            while(true) { val n=input.read(buffer); if(n<0) break; output.write(buffer,0,n); total+=n
                                progress("Downloading voice model · ${total/1024/1024} MB")
                            }
                        } }
                    } finally { connection.disconnect() }
                    progress("Installing voice model…")
                    BZip2CompressorInputStream(BufferedInputStream(archive.inputStream())).use { bz ->
                        TarArchiveInputStream(bz).use { tar ->
                            while(true) {
                                val entry=tar.nextTarEntry ?: break
                                val target=File(dir,File(entry.name).name).canonicalFile
                                require(target.path.startsWith(dir.canonicalPath+File.separator) || target==dir) { "Invalid model archive path" }
                                if(entry.isDirectory) target.mkdirs() else {
                                    target.parentFile?.mkdirs()
                                    target.outputStream().use { out ->
                                        val buffer=ByteArray(64*1024)
                                        var remaining=entry.size
                                        while(remaining>0) {
                                            val n=tar.read(buffer,0,minOf(buffer.size.toLong(),remaining).toInt())
                                            if(n<0) throw IllegalStateException("Incomplete model archive entry: ${entry.name}")
                                            out.write(buffer,0,n)
                                            remaining-=n
                                        }
                                    }
                                }
                            }
                        }
                    }
                    archive.delete()
                    require(isDownloaded(context)) { "The downloaded model is incomplete." }
                }
                done(true,"Miko's offline voice is ready ♡")
            } catch(e:Exception) { done(false,e.message ?: "Voice model download failed") }
        }
    }

    fun speak(
        context: Context,
        text: String,
        onFallback: () -> Unit = {},
        onStart: () -> Unit = {},
        onDone: () -> Unit = {},
        onEngineError: (String) -> Unit = {}
    ) {
        if (!isDownloaded(context)) { onFallback(); return }
        val app=context.applicationContext
        worker.execute {
            var track: AudioTrack? = null
            var started = false
            try {
                val tts=engine ?: run {
                    val d=modelDir(app)
                    val config=OfflineTtsConfig(model=OfflineTtsModelConfig(
                        supertonic=OfflineTtsSupertonicModelConfig(
                            durationPredictor=File(d,"duration_predictor.int8.onnx").path,
                            textEncoder=File(d,"text_encoder.int8.onnx").path,
                            vectorEstimator=File(d,"vector_estimator.int8.onnx").path,
                            vocoder=File(d,"vocoder.int8.onnx").path,
                            ttsJson=File(d,"tts.json").path,
                            unicodeIndexer=File(d,"unicode_indexer.bin").path,
                            voiceStyle=File(d,"voice.bin").path),
                        numThreads=2, provider="cpu"))
                    OfflineTts(config=config).also { engine=it }
                }
                val japanese=text.any { Character.UnicodeScript.of(it.code) in setOf(
                    Character.UnicodeScript.HIRAGANA,Character.UnicodeScript.KATAKANA,Character.UnicodeScript.HAN) }
                val lang=if(japanese) "ja" else "en"
                val gen=GenerationConfig(sid=selectedSpeaker(app),speed=speed(app),numSteps=5,extra=mapOf("lang" to lang))
                val audio=tts.generateWithConfig(text,gen)
                val minBuffer=AudioTrack.getMinBufferSize(audio.sampleRate,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT)
                track=AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(audio.sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                    .setBufferSizeInBytes(maxOf(minBuffer,audio.samples.size*2)).setTransferMode(AudioTrack.MODE_STREAM).build()
                val pcm=ShortArray(audio.samples.size) { i -> (audio.samples[i].coerceIn(-1f,1f)*32767f).toInt().toShort() }
                track.play()
                started = true
                onStart()
                var offset=0
                while (offset < pcm.size) {
                    val written = track.write(pcm, offset, pcm.size - offset)
                    if (written <= 0) throw IllegalStateException("Audio output stopped before the voice finished")
                    offset += written
                }
                while (track.playbackHeadPosition < pcm.size && track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    Thread.sleep(20)
                }
            } catch (error: Exception) {
                onFallback()
                onEngineError(error.message ?: error.javaClass.simpleName)
            } finally {
                runCatching { if (track?.playState == AudioTrack.PLAYSTATE_PLAYING) track?.stop() }
                runCatching { track?.release() }
                if (started) onDone()
            }
        }
    }

    fun release() { engine?.release(); engine=null }
}
