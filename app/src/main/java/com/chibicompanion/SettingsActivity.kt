package com.chibicompanion

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.*
import android.text.InputType
import android.graphics.Color
import android.content.Intent
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

class SettingsActivity : Activity(), android.speech.tts.TextToSpeech.OnInitListener {
    private lateinit var tts: android.speech.tts.TextToSpeech
    private lateinit var providerList: TextView
    private val importAnimationsRequest = 811
    private var advancedSectionCount = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CompanionUi.applySystemBars(this)
        tts = android.speech.tts.TextToSpeech(this, this)

        val scroll = ScrollView(this).apply { setBackgroundColor(CompanionUi.bg); isFillViewport = true }
        val root = CompanionUi.column(this, 0).apply {
            setPadding(CompanionUi.dp(this@SettingsActivity, 24), CompanionUi.dp(this@SettingsActivity, 26),
                CompanionUi.dp(this@SettingsActivity, 24), CompanionUi.dp(this@SettingsActivity, 40))
        }
        scroll.addView(root)
        root.addView(CompanionUi.eyebrow(this, "Personalise"))
        root.addView(CompanionUi.heading(this, "Advanced settings", 28f))
        root.addView(CompanionUi.text(this, "Less-used controls and integrations. Open only the sections you need.", 13f, CompanionUi.muted))
        root.addView(CompanionUi.spacer(this, 8))

        val summon = card("QUICK SUMMON")
        summon.addView(CompanionUi.text(this,
            "Set Miko as the default digital assistant, then check Samsung's separate Device assistance app selector too. On some Galaxy builds these two settings can show different selections; choose Miko in both where available.",
            13f, CompanionUi.muted))
        addSpaced(summon, CompanionUi.button(this, "Open assistant settings ♡", true) {
            runCatching { startActivity(Intent(android.provider.Settings.ACTION_VOICE_INPUT_SETTINGS)) }
                .onFailure { runCatching { startActivity(Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) } }
        }, 10)
        addSection(root, summon)

        val wakeWord = card("HANDS-FREE · HEY MIKO")
        if (MikoWakeWordPreferences.isNativeWakeWordSupported()) {
            wakeWord.addView(CompanionUi.text(this,
                "Offline wake-word detection. To open Miko automatically after “Hey Miko”, set Miko as your phone's default digital assistant below. Audio is processed on this phone and is not saved or uploaded. Android shows a microphone indicator and an ongoing notification. Continuous listening uses battery.",
                13f, CompanionUi.muted))
            addSpaced(wakeWord, CompanionUi.button(this, "Enable Hey Miko", true) {
                enableWakeWord()
            }, 10)
            addSpaced(wakeWord, CompanionUi.button(this, "Turn off wake word") {
                disableWakeWord()
            }, 10)
            addSpaced(wakeWord, CompanionUi.text(this,
                when {
                    MikoWakeWordPreferences.lastError(this).isNotBlank() -> "Wake-word error: ${MikoWakeWordPreferences.lastError(this)}"
                    MikoWakeWordPreferences.isEnabled(this) -> "Status: enabled · on-device listener"
                    else -> "Status: off"
                }, 12f, if (MikoWakeWordPreferences.lastError(this).isNotBlank()) Color.rgb(255, 145, 145) else CompanionUi.success), 8)
        } else {
            wakeWord.addView(CompanionUi.text(this,
                "This compatibility build is designed for 32-bit Android devices. The offline Hey Miko engine needs 64-bit native libraries, so it is disabled here. Tap the microphone in chat to use normal voice input.",
                13f, CompanionUi.muted))
        }
        addSpaced(wakeWord, CompanionUi.button(this, "Check both assistant settings", true) {
            runCatching { startActivity(Intent(android.provider.Settings.ACTION_VOICE_INPUT_SETTINGS)) }
                .onFailure { runCatching { startActivity(Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) } }
        }, 10)
        addSection(root, wakeWord)


        val voice = card("VOICE")
        voice.addView(CompanionUi.text(this, "Miko's natural voice", 16f, CompanionUi.ink, true))
        voice.addView(CompanionUi.text(this,
            "Supertonic is Miko's preferred offline voice. Android Text-to-Speech is only used when the natural voice has not been installed or cannot play.",
            12f, CompanionUi.muted))
        addSpaced(voice, CompanionUi.button(this, "Open natural voice settings") {
            startActivity(Intent(this, MikoVoiceSettingsActivity::class.java))
        }, 12)
        addSection(root, voice)

        val animations = card("MIKO'S EXPRESSIONS")
        animations.addView(CompanionUi.text(this,
            "Give her a little life. Preview her expressions here, then install the transparent animation pack.",
            13f, CompanionUi.muted))
        val preview = MikoSpriteView(this)
        addSpaced(animations, preview, 8, 230)
        val previewActions = CompanionUi.row(this)
        listOf("idle" to "Idle", "thinking" to "Think", "happy" to "Happy").forEach { (mood, label) ->
            val action = CompanionUi.button(this, label) { preview.setMood(mood) }
            previewActions.addView(action, LinearLayout.LayoutParams(0, CompanionUi.dp(this, 52), 1f).apply {
                marginStart = CompanionUi.dp(this@SettingsActivity, 4)
                marginEnd = CompanionUi.dp(this@SettingsActivity, 4)
            })
        }
        addSpaced(animations, previewActions, 8)
        addSpaced(animations, CompanionUi.text(this, animationStatus(), 12f, CompanionUi.muted), 8)
        addSpaced(animations, CompanionUi.button(this, "Install / update Miko's 11 animations", true) {
            pickAnimations()
        }, 12)
        addSection(root, animations)

        val ai = card("AI CONNECTIONS")
        ai.addView(CompanionUi.text(this, "Cloud AI is optional. No provider is called until you add your own key.", 12f, CompanionUi.muted))
        val provider = field("Provider: gemini, groq, openrouter, or custom")
        val key = field("API key — encrypted on this device").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val model = field("Model (optional)")
        val endpoint = field("Custom HTTPS endpoint (custom only)")
        listOf(provider,key,model,endpoint).forEach { ai.addView(it) }
        providerList = CompanionUi.text(this, "", 11f, CompanionUi.muted)
        ai.addView(providerList)
        providerList.setOnClickListener { showProviderManager() }
        addSpaced(ai, CompanionUi.button(this, "Manage saved providers") { showProviderManager() }, 12)
        addSpaced(ai, CompanionUi.button(this, "Save provider", true) {
            val p=provider.text.toString().trim().lowercase()
            val k=key.text.toString().trim()
            val url=endpoint.text.toString().trim()
            if(p !in listOf("gemini","groq","openrouter","custom") || k.isBlank() || (p=="custom" && !url.startsWith("https://"))) {
                toast("Choose a supported provider, enter a key, and use HTTPS for custom providers")
            } else {
                ProviderStore.add(this,p,k,model.text.toString().trim(),url)
                key.text.clear(); refreshProviders(); toast("Provider saved securely ♡")
            }
        }, 10)
        addSpaced(ai, CompanionUi.button(this, "Clear saved providers") {
            MikoSheet.show(this, "AI CONNECTIONS", "Remove saved providers?", "This removes every saved cloud API credential from this phone. No provider will be called until you add one again.", actionLabel = "Clear saved providers") {
                ProviderStore.clear(this)
                refreshProviders()
                toast("Saved provider keys cleared")
            }
        }, 10)
        refreshProviders()
        addSection(root, ai)

        val memory = card("MEMORY")
        memory.addView(CompanionUi.text(this, "Miko's memories are stored locally and encrypted.", 12f, CompanionUi.muted))
        addSpaced(memory, CompanionUi.button(this, "View and manage memories") { showMemoryManager() }, 12)
        addSection(root, memory)

        val behavior = card("BEHAVIOUR")
        behavior.addView(CompanionUi.text(this, "Choose how proactive Miko should be.", 12f, CompanionUi.muted))
        addSpaced(behavior, CompanionUi.button(this, "Proactive mode: " + AssistantPreferences.proactiveMode(this).uppercase()) {
            val modes=arrayOf("Quiet — only respond when I interact","Optional — occasional helpful check-ins","Active — proactively suggest useful actions")
            val values=arrayOf(AssistantPreferences.QUIET,AssistantPreferences.OPTIONAL,AssistantPreferences.ACTIVE)
            AlertDialog.Builder(this).setTitle("How proactive should she be?")
                .setSingleChoiceItems(modes,values.indexOf(AssistantPreferences.proactiveMode(this))) { d,w ->
                    AssistantPreferences.setProactiveMode(this,values[w]); d.dismiss(); recreate()
                }.setNegativeButton("Cancel",null).show()
        }, 12)
        addSection(root, behavior)

        val trusted = card("TRUSTED ACTIONS")
        trusted.addView(CompanionUi.text(this,
            "When enabled, Miko can carry out approved low-risk actions on this phone, such as adding tasks, setting supported reminders and adjusting media controls. Messages, calls, purchases, deletion and sharing remain under your direct control.",
            13f, CompanionUi.muted))
        addSpaced(trusted, CompanionUi.button(
            this,
            if (AssistantPreferences.trustedActionsEnabled(this)) "Trusted actions: ON" else "Trusted actions: OFF",
            AssistantPreferences.trustedActionsEnabled(this)
        ) {
            val enabled = AssistantPreferences.trustedActionsEnabled(this)
            AlertDialog.Builder(this)
                .setTitle(if (enabled) "Pause trusted actions?" else "Enable trusted actions?")
                .setMessage(if (enabled)
                    "Miko will stop automatically carrying out supported low-risk local actions until you turn this back on."
                else
                    "Miko may automatically add tasks, create supported reminders and adjust local media controls. External or destructive actions still require your direct involvement.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton(if (enabled) "Pause" else "Enable") { _, _ ->
                    AssistantPreferences.setTrustedActionsEnabled(this, !enabled)
                    recreate()
                }
                .show()
        }, 12)
        addSection(root, trusted)

        setContentView(MikoHubNavigation.attach(this, scroll, "settings"))
        CompanionUi.animateEntrance(root)
    }

    private fun card(label: String) = CompanionUi.column(this,22).apply {
        background=CompanionUi.panel(this@SettingsActivity,CompanionUi.surface,20)
        addView(CompanionUi.text(this@SettingsActivity,label,11f,CompanionUi.cyan,true))
        addView(CompanionUi.spacer(this@SettingsActivity,4))
    }
    private fun field(hintText: String) = android.widget.EditText(this).apply {
        hint=hintText; setSingleLine(); textSize=13f
        setTextColor(CompanionUi.ink); setHintTextColor(CompanionUi.muted)
        setPadding(CompanionUi.dp(this@SettingsActivity,16),CompanionUi.dp(this@SettingsActivity,16),CompanionUi.dp(this@SettingsActivity,16),CompanionUi.dp(this@SettingsActivity,16))
        minHeight=CompanionUi.dp(this@SettingsActivity,64)
        background=CompanionUi.panel(this@SettingsActivity,CompanionUi.surfaceRaised,14)
        val lp=android.widget.LinearLayout.LayoutParams(-1,-2); lp.topMargin=CompanionUi.dp(this@SettingsActivity,14); layoutParams=lp
    }
    private fun addSection(root: LinearLayout, section: View) {
        val card = section as? LinearLayout ?: return
        val title = (card.getChildAt(0) as? TextView)?.text?.toString()
            ?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "Settings"
        val body = CompanionUi.column(this, 0)
        while (card.childCount > 2) {
            val child = card.getChildAt(2)
            card.removeViewAt(2)
            body.addView(child)
        }
        card.removeAllViews()
        val expanded = advancedSectionCount++ == 0
        val header = CompanionUi.row(this).apply {
            gravity = android.view.Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
        }
        val heading = CompanionUi.text(this, title, 14f, CompanionUi.ink, true)
        val toggle = CompanionUi.text(this, if (expanded) "Hide" else "Open", 11f, CompanionUi.cyan, true)
        header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(toggle)
        body.visibility = if (expanded) View.VISIBLE else View.GONE
        header.setOnClickListener {
            val show = body.visibility != View.VISIBLE
            body.visibility = if (show) View.VISIBLE else View.GONE
            toggle.text = if (show) "Hide" else "Open"
        }
        card.addView(header)
        card.addView(body)
        root.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = CompanionUi.dp(this@SettingsActivity, 12)
        })
    }

    private fun addSpaced(parent: LinearLayout, child: View, top: Int = 12, fixedHeight: Int? = null) {
        val params = LinearLayout.LayoutParams(-1, fixedHeight?.let { CompanionUi.dp(this, it) } ?: -2)
        params.topMargin = CompanionUi.dp(this, top)
        parent.addView(child, params)
    }

    private fun animationStatus(): String {
        val dir = File(filesDir, "miko_animations")
        val expected = listOf("idle.webp", "happy.webp", "laughing.webp", "annoyed.webp",
            "astonished.webp", "blush.webp", "sad.webp", "sleepy.webp", "thinking.webp", "wave.webp", "little dance.webp")
        val count = expected.count { File(dir, it).isFile && File(dir, it).length() > 0L }
        return if (count == expected.size) "✓ All 11 transparent animations are installed."
            else "$count of 11 animations installed. Import the ZIP to unlock idle, thinking, happy, wave and more."
    }

    private fun pickAnimations() {
        val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/zip"
        }
        startActivityForResult(pick, importAnimationsRequest)
    }

    @Deprecated("Android document picker callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != importAnimationsRequest || resultCode != RESULT_OK || data?.data == null) return
        installAnimations(data.data!!)
    }

    private fun installAnimations(uri: Uri) {
        val expected = setOf("idle.webp", "happy.webp", "laughing.webp", "annoyed.webp", "astonished.webp",
            "blush.webp", "sad.webp", "sleepy.webp", "thinking.webp", "wave.webp", "little dance.webp")
        val staging = File(cacheDir, "miko_animation_import").apply { deleteRecursively(); mkdirs() }
        val imported = mutableSetOf<String>()
        try {
            contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input).use { zip ->
                    var totalBytes = 0L
                    var entry = zip.nextEntry
                    while (entry != null) {
                        val name = entry.name.substringAfterLast('/')
                        if (!entry.isDirectory && name in expected) {
                            val target = File(staging, name)
                            FileOutputStream(target).use { output ->
                                val buffer = ByteArray(8192)
                                var entryBytes = 0L
                                while (true) {
                                    val count = zip.read(buffer)
                                    if (count < 0) break
                                    entryBytes += count
                                    totalBytes += count
                                    require(entryBytes <= 8L * 1024 * 1024 && totalBytes <= 50L * 1024 * 1024) {
                                        "Animation pack exceeds the safe import size"
                                    }
                                    output.write(buffer, 0, count)
                                }
                            }
                            imported.add(name)
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            } ?: error("Unable to open the selected ZIP")
            require(imported.containsAll(expected)) { "This ZIP contains ${imported.size} of the 11 required animations." }
            val destination = File(filesDir, "miko_animations").apply { mkdirs() }
            expected.forEach { name -> File(staging, name).copyTo(File(destination, name), overwrite = true) }
            if (MikoPresenceStore.isVisible(this)) startService(Intent(this, FloatingCompanionService::class.java).setAction("RELOAD_MIKO_ASSETS"))
            Toast.makeText(this, "All 11 Miko animations installed ♡", Toast.LENGTH_LONG).show()
            recreate()
        } catch (error: Exception) {
            Toast.makeText(this, "Animation import failed: ${error.message ?: "invalid ZIP"}", Toast.LENGTH_LONG).show()
        } finally {
            staging.deleteRecursively()
        }
    }

    private fun refreshProviders() {
        val list=ProviderStore.all(this)
        providerList.text=if(list.isEmpty()) "No providers saved • basic offline fallback only" else
            "Fallback order:\n"+list.mapIndexed { i,v -> "${i+1}. ${v.name} — ${v.model.ifBlank { "default model" }}" }.joinToString("\n")
    }
    private fun showProviderManager() {
        val providers = ProviderStore.all(this)
        if (providers.isEmpty()) { toast("No saved providers yet"); return }
        val labels = providers.mapIndexed { i, p -> "${i + 1}. ${p.name} • ${p.model.ifBlank { "default model" }}" }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Saved AI providers")
            .setItems(labels) { _, index ->
                AlertDialog.Builder(this).setTitle("Remove ${providers[index].name}?")
                    .setMessage("This deletes its encrypted API key from this device.")
                    .setNegativeButton("Keep", null)
                    .setPositiveButton("Remove") { _, _ -> ProviderStore.removeAt(this, index); refreshProviders(); toast("Provider removed") }
                    .show()
            }.setNegativeButton("Close", null).show()
    }
    private fun showVoicePicker() {
        val voices=CompanionVoice.options(tts)
        if(voices.isEmpty()) {
            AlertDialog.Builder(this).setTitle("No extra voices found")
                .setMessage("Install a voice pack using the button above, then return here.")
                .setPositiveButton("OK",null).show(); return
        }
        val labels=voices.map { CompanionVoice.label(it) }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Choose her voice")
            .setSingleChoiceItems(labels,voices.indexOfFirst { it.name==CompanionVoice.selectedName(this) }) { d,w ->
                CompanionVoice.select(this,tts,voices[w]); toast("Voice updated ♡"); d.dismiss()
            }.setNegativeButton("Cancel",null).show()
    }
    private fun showMemoryManager() {
        val items=CompanionMemory.all(this)
        val builder=AlertDialog.Builder(this).setTitle("Her memories — stored on this phone")
        if (items.isEmpty()) {
            builder.setMessage("Miko hasn't saved any memories yet. Add something important and she'll keep it encrypted on this phone. You can review or delete it here anytime.")
                .setPositiveButton("＋  Add a memory") { _,_ -> showAddMemoryDialog() }
                .setNegativeButton("Close",null)
                .show()
            return
        }
        val labels=(items.map { "✦  $it" }+"＋  Add a memory").toTypedArray()
        builder.setItems(labels) { _,which ->
            if(which==items.size) showAddMemoryDialog()
            else AlertDialog.Builder(this).setTitle("Delete this memory?")
                .setMessage(items[which]).setPositiveButton("Delete") { _,_ -> CompanionMemory.remove(this,which); toast("Memory deleted") }
                .setNegativeButton("Keep",null).show()
        }.setNeutralButton("Clear all") { _,_ ->
            AlertDialog.Builder(this).setTitle("Clear all memories?").setMessage("This cannot be undone.")
                .setPositiveButton("Clear") { _,_ -> CompanionMemory.clear(this); toast("All memories cleared") }
                .setNegativeButton("Cancel",null).show()
        }.setNegativeButton("Close",null).show()
    }

    private fun showAddMemoryDialog() {
        val input=EditText(this).apply {
            hint="Something you want her to remember"
            setTextColor(CompanionUi.ink)
            setHintTextColor(CompanionUi.muted)
            inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        AlertDialog.Builder(this).setTitle("Add a memory").setView(input)
            .setPositiveButton("Save") { _,_ ->
                if(CompanionMemory.add(this,input.text.toString())) toast("Memory saved securely ♡")
                else toast("Please enter more detail")
            }.setNegativeButton("Cancel",null).show()
    }

    private fun enableWakeWord() {
        if (!MikoWakeWordPreferences.isNativeWakeWordSupported()) {
            toast("Offline Hey Miko is unavailable in this 32-bit compatibility build.")
            return
        }
        val permissions = mutableListOf(android.Manifest.permission.RECORD_AUDIO)
        if (android.os.Build.VERSION.SDK_INT >= 33) permissions.add(android.Manifest.permission.POST_NOTIFICATIONS)
        val missing = permissions.filter { checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), 912)
        } else startWakeWordService()
    }

    private fun startWakeWordService() {
        MikoWakeWordPreferences.setEnabled(this, true)
        val intent = Intent(this, MikoWakeWordService::class.java).setAction(MikoWakeWordService.ACTION_START)
        try {
            if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
            toast("Hey Miko is on. You can say “Hey Miko” from another app.")
            recreate()
        } catch (error: Exception) {
            MikoWakeWordPreferences.setEnabled(this, false)
            toast("Couldn't start wake word: ${error.message ?: "check microphone permission"}")
        }
    }

    private fun disableWakeWord() {
        MikoWakeWordPreferences.setEnabled(this, false)
        startService(Intent(this, MikoWakeWordService::class.java).setAction(MikoWakeWordService.ACTION_STOP))
        toast("Hey Miko is off.")
        recreate()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 912) {
            if (grantResults.isNotEmpty() && grantResults.all { it == android.content.pm.PackageManager.PERMISSION_GRANTED }) {
                startWakeWordService()
            } else {
                toast("Microphone and notification permissions are needed for visible wake-word listening.")
            }
        }
    }

    override fun onInit(status: Int) { if(status==android.speech.tts.TextToSpeech.SUCCESS) CompanionVoice.configure(this,tts) }
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_SHORT).show()
    override fun onDestroy(){ if(::tts.isInitialized){tts.stop();tts.shutdown()}; super.onDestroy() }
}
