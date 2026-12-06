package com.chibicompanion

import android.content.Context
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Installs the bundled Miko art packs once, automatically, on first app launch.
 * Existing user-imported packs are preserved. ZIP entries are allow-listed and size-limited.
 */
object MikoAssetInstaller {
    private const val PREFS = "miko_asset_install"
    private const val VERSION = 1
    private val animations = setOf(
        "idle.webp", "happy.webp", "laughing.webp", "annoyed.webp", "astonished.webp",
        "blush.webp", "sad.webp", "sleepy.webp", "thinking.webp", "wave.webp", "little dance.webp"
    )
    private val sprites = setOf(
        "miko_mouth_closed.webp", "miko_mouth_half.webp", "miko_mouth_open.webp"
    )

    @Synchronized
    fun install(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getInt("version", 0) >= VERSION) return

        val animationDir = File(app.filesDir, "miko_animations")
        val spriteDir = File(app.filesDir, "miko_assets")
        val stagedAnimations = File(app.cacheDir, "miko_animations_install")
        val stagedSprites = File(app.cacheDir, "miko_sprites_install")
        try {
            stagedAnimations.deleteRecursively()
            stagedSprites.deleteRecursively()
            require(unpack(app, "Miko_Transparent_Animations.zip", stagedAnimations, animations, 8L * 1024 * 1024) == animations) {
                "Bundled Miko animation pack is incomplete"
            }
            require(unpack(app, "Miko_mouth_images_transparent_WebP.zip", stagedSprites, sprites, 5L * 1024 * 1024) == sprites) {
                "Bundled Miko mouth pack is incomplete"
            }
            animationDir.mkdirs()
            spriteDir.mkdirs()
            animations.forEach { name ->
                val target = File(animationDir, name)
                if (!target.exists() || target.length() == 0L) File(stagedAnimations, name).copyTo(target, overwrite = true)
            }
            sprites.forEach { name ->
                val target = File(spriteDir, name)
                if (!target.exists() || target.length() == 0L) File(stagedSprites, name).copyTo(target, overwrite = true)
            }
            require(animations.all { File(animationDir, it).length() > 0L } &&
                sprites.all { File(spriteDir, it).length() > 0L }) { "Miko art installation did not complete" }
            prefs.edit().putInt("version", VERSION).apply()
        } catch (_: Exception) {
            // Do not mark the install complete: a later launch can retry safely.
        } finally {
            stagedAnimations.deleteRecursively()
            stagedSprites.deleteRecursively()
        }
    }

    private fun unpack(
        context: Context,
        assetName: String,
        destination: File,
        allowList: Set<String>,
        maxEntryBytes: Long
    ): Set<String> {
        val extracted = mutableSetOf<String>()
        var total = 0L
        context.assets.open(assetName).use { raw ->
            ZipInputStream(raw).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val name = entry.name.substringAfterLast('/')
                    if (!entry.isDirectory && name in allowList) {
                        val target = File(destination, name)
                        var entryBytes = 0L
                        target.outputStream().use { output ->
                            val buffer = ByteArray(8192)
                            while (true) {
                                val count = zip.read(buffer)
                                if (count < 0) break
                                entryBytes += count
                                total += count
                                require(entryBytes <= maxEntryBytes && total <= 80L * 1024 * 1024) {
                                    "Miko asset archive exceeds safe size limits"
                                }
                                output.write(buffer, 0, count)
                            }
                        }
                        require(entryBytes > 0L) { "Empty Miko asset: $name" }
                        extracted += name
                    }
                    zip.closeEntry()
                }
            }
        }
        return extracted
    }
}
