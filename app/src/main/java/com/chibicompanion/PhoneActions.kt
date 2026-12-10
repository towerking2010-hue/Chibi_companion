package com.chibicompanion

import android.content.Context
import android.content.Intent
import android.net.Uri

object PhoneActions {
    fun tryHandle(ctx:Context, raw:String):String? {
        return try {
        val q=raw.trim()
        val lower=q.lowercase()
        if (lower == "cancel action") {
            ctx.getSharedPreferences("miko_control", Context.MODE_PRIVATE).edit().remove("pending_tap").remove("pending_tap_at").apply()
            return "Okay, I cancelled that action."
        }
        if (lower == "confirm tap") {
            if (!MikoAccessibilityService.isEnabled(ctx)) return "Enable Miko Control in Settings first."
            val prefs = ctx.getSharedPreferences("miko_control", Context.MODE_PRIVATE)
            val pending = prefs.getString("pending_tap", null) ?: return "There isn't an action waiting for confirmation."
            val created = prefs.getLong("pending_tap_at", 0L)
            prefs.edit().remove("pending_tap").remove("pending_tap_at").apply()
            if (System.currentTimeMillis() - created > 45_000L) return "That confirmation expired. Ask me to tap it again."
            return if (MikoAccessibilityService.tap(pending)) "Done. I tapped '$pending'." else "I couldn't find '$pending' on the current screen."
        }
        if (lower in setOf("what's on my screen", "what is on my screen", "read my screen", "inspect my screen", "describe this screen", "what can you see")) {
            if (MikoAccessibilityService.isEnabled(ctx)) return MikoAccessibilityService.screenSummary()
        }
        if (lower.startsWith("tap ") || lower.startsWith("click ") || lower.startsWith("press button ")) {
            val target = when {
                lower.startsWith("tap ") -> q.substring(4).trim()
                lower.startsWith("click ") -> q.substring(6).trim()
                else -> q.substring("press button ".length).trim()
            }.removePrefix("the ").trim()
            if (target.isBlank()) return "Tell me the label of the button or item to tap."
            if (!MikoAccessibilityService.isEnabled(ctx)) return "To control other apps, enable Miko Control in Settings → Miko Control first."
            val sensitive = Regex("\\b(send|submit|pay|purchase|buy|delete|remove|transfer|confirm|call|order|post|publish|share|install|uninstall)\\b", RegexOption.IGNORE_CASE).containsMatchIn(target)
            if (sensitive) {
                ctx.getSharedPreferences("miko_control", Context.MODE_PRIVATE).edit()
                    .putString("pending_tap", target).putLong("pending_tap_at", System.currentTimeMillis()).apply()
                return "That button may send, change, or remove something. If you've checked the screen and want me to tap '$target', say 'confirm tap'. Say 'cancel action' to stop."
            }
            return if (MikoAccessibilityService.tap(target)) "Done. I tapped '$target'." else "I couldn't find a tappable item labelled '$target' on this screen."
        }
        if (lower.startsWith("type ") || lower.startsWith("enter text ") || lower.startsWith("write ")) {
            val value = when {
                lower.startsWith("type ") -> q.substring(5)
                lower.startsWith("enter text ") -> q.substring("enter text ".length)
                else -> q.substring(6)
            }.trim()
            if (value.isBlank()) return "Tell me what text to enter."
            if (!MikoAccessibilityService.isEnabled(ctx)) return "Enable Miko Control in Settings → Miko Control before I can type in other apps."
            return if (MikoAccessibilityService.type(value)) "I entered that text in the focused field. I haven't submitted it."
                else "I couldn't find a focused text field. Tap the field first, then ask me to type."
        }
        if (lower in setOf("scroll down", "swipe down", "scroll up", "swipe up")) {
            if (!MikoAccessibilityService.isEnabled(ctx)) return "Enable Miko Control in Settings → Miko Control to scroll in other apps."
            val direction = if (lower.endsWith("up")) "up" else "down"
            return if (MikoAccessibilityService.scroll(direction)) "Scrolled $direction."
                else "I couldn't scroll this screen."
        }
        if (lower in setOf("go back", "press back", "back")) {
            if (!MikoAccessibilityService.isEnabled(ctx)) return "Enable Miko Control in Settings → Miko Control to use Back from Miko."
            return if (MikoAccessibilityService.back()) "Going back." else "Android didn't accept the Back action."
        }
        if (lower in setOf("go home", "home screen", "press home", "go to home screen")) {
            if (MikoAccessibilityService.isEnabled(ctx)) return if (MikoAccessibilityService.home()) "Taking you home." else "Android didn't accept the Home action."
        }
        if (lower in setOf("open notifications", "show notifications")) {
            if (!MikoAccessibilityService.isEnabled(ctx)) return "Enable Miko Control in Settings → Miko Control to open notifications."
            return if (MikoAccessibilityService.notifications()) "Opening notifications." else "Android didn't open notifications."
        }
        if (lower in setOf("open quick settings", "show quick settings")) {
            if (!MikoAccessibilityService.isEnabled(ctx)) return "Enable Miko Control in Settings → Miko Control to open Quick Settings."
            return if (MikoAccessibilityService.quickSettings()) "Opening Quick Settings." else "Android didn't open Quick Settings."
        }
        if (lower.startsWith("open app ") || lower.startsWith("launch app ")) {
            val name = if (lower.startsWith("open app ")) q.substring("open app ".length).trim()
                else q.substring("launch app ".length).trim()
            if (name.isBlank()) return "Which app should I open?"
            if (!MikoAccessibilityService.isEnabled(ctx)) return "Enable Miko Control in Settings → Miko Control before I launch apps by name."
            return if (MikoAccessibilityService.launchApp(name)) "Opening $name."
                else "I couldn't find an installed app named '$name'."
        }
        if (lower in listOf("show notes", "my notes", "open notes", "show my notes", "notes")) {
            ctx.startActivity(Intent(ctx, NotesActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return "Here are your private notes. Keep all your brilliant ideas in one place! ♡"
        }
        if (lower in listOf("show tasks", "my tasks", "open tasks", "show my tasks", "task list")) {
            ctx.startActivity(Intent(ctx, TasksActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return "Here is your task list. Let's get things done! ♡"
        }
        if (lower.startsWith("add task ") || lower.startsWith("remember task ") || lower.startsWith("todo ")) {
            val title = when {
                lower.startsWith("add task ") -> q.substring("add task ".length).trim()
                lower.startsWith("remember task ") -> q.substring("remember task ".length).trim()
                else -> q.substring("todo ".length).trim()
            }
            if (title.isBlank()) return "What should I add to your task list?"
            TaskStore.add(ctx, title)
            return "Added '$title' to your task list. One step at a time! ♡"
        }
        if (lower == "what time is it" || lower == "current time" || lower == "tell me the time") {
            val now = java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault()).format(java.util.Date())
            return "It's $now."
        }
        if (lower == "what's the date" || lower == "what is the date" || lower == "today's date") {
            val today = java.text.SimpleDateFormat("EEEE, d MMMM yyyy", java.util.Locale.getDefault()).format(java.util.Date())
            return "Today is $today."
        }
        if (lower.startsWith("directions to ") || lower.startsWith("navigate to ") || lower.startsWith("take me to ")) {
            val destination = q.substringAfter(" to ", "").trim()
            if (destination.isBlank()) return "Where would you like to go?"
            val mapIntent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + Uri.encode(destination)))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                ctx.startActivity(mapIntent)
                "I opened navigation for $destination. Check the route before you start."
            } catch (_: Exception) {
                val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(destination)))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(web)
                "I opened Maps search for $destination."
            }
        }
        if (lower.startsWith("create event ") || lower.startsWith("add calendar event ")) {
            val title = if (lower.startsWith("create event ")) q.substring("create event ".length).trim()
                else q.substring("add calendar event ".length).trim()
            if (title.isBlank()) return "Tell me the event title."
            val event = Intent(Intent.ACTION_INSERT, android.provider.CalendarContract.Events.CONTENT_URI)
                .putExtra(android.provider.CalendarContract.Events.TITLE, title)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(event)
            return "I opened a new calendar event titled '$title'. Add the date and time, then save it."
        }
        if (lower.startsWith("email ")) {
            val recipient = q.substringAfter("email ").trim()
            if (recipient.isBlank()) return "Who should I address the email to?"
            val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Uri.encode(recipient)))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(mail)
            return "I opened an email draft. Review the recipient and message before sending."
        }
        val settingsAction = when {
            lower in listOf("open wifi settings", "wifi settings", "open wi-fi settings") -> android.provider.Settings.ACTION_WIFI_SETTINGS
            lower in listOf("open bluetooth settings", "bluetooth settings") -> android.provider.Settings.ACTION_BLUETOOTH_SETTINGS
            lower in listOf("open display settings", "display settings", "brightness settings") -> android.provider.Settings.ACTION_DISPLAY_SETTINGS
            lower in listOf("open sound settings", "sound settings", "volume settings") -> android.provider.Settings.ACTION_SOUND_SETTINGS
            lower in listOf("open battery settings", "battery settings") -> android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS
            lower in listOf("open location settings", "location settings", "gps settings") -> android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS
            lower in listOf("open accessibility settings", "accessibility settings") -> android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS
            else -> null
        }
        if (settingsAction != null) {
            ctx.startActivity(Intent(settingsAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return "I opened the relevant Android settings. You stay in control of the change."
        }
        if (lower in listOf("open camera", "launch camera", "take a photo", "take photo")) {
            return try {
                ctx.startActivity(Intent("android.media.action.IMAGE_CAPTURE").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "Camera is open. You can frame and take the photo."
            } catch (_: Exception) { "I couldn't find a camera app on this phone." }
        }
        if (lower.startsWith("remind me to ")) {
            val match = Regex("^remind me to (.+?) in (\\d+)\\s*(seconds?|secs?|minutes?|mins?|hours?|hrs?)$", RegexOption.IGNORE_CASE).find(q)
            if (match != null) {
                val task = match.groupValues[1].trim()
                val amount = match.groupValues[2].toLongOrNull() ?: return "I couldn't read that reminder delay."
                val unit = match.groupValues[3].lowercase()
                val multiplier = when {
                    unit.startsWith("hour") || unit.startsWith("hr") -> 3_600_000L
                    unit.startsWith("sec") -> 1_000L
                    else -> 60_000L
                }
                val delay = runCatching { Math.multiplyExact(amount, multiplier) }.getOrNull()
                    ?: return "That reminder is too far in the future."
                if (task.isBlank() || delay !in 1_000L..(30L * 24 * 60 * 60 * 1000)) return "Choose a reminder between 1 second and 30 days from now."
                if (!ReminderScheduler.schedule(ctx, task, delay)) {
                    return "I need notification permission before I can remind you. Allow notifications for Miko in Android Settings, then try again."
                }
                val duration = when {
                    amount == 1L && unit.startsWith("hour") -> "1 hour"
                    unit.startsWith("hour") || unit.startsWith("hr") -> "$amount hours"
                    amount == 1L && unit.startsWith("min") -> "1 minute"
                    unit.startsWith("min") -> "$amount minutes"
                    amount == 1L -> "1 second"
                    else -> "$amount seconds"
                }
                return "Okay! I'll remind you about '$task' in $duration. ♡"
            }
            val task = q.substringAfter("remind me to ").trim()
            if (task.isBlank()) return "What should I remind you about?"
            val event = Intent(Intent.ACTION_INSERT, android.provider.CalendarContract.Events.CONTENT_URI)
                .putExtra(android.provider.CalendarContract.Events.TITLE, "Reminder: $task")
                .putExtra(android.provider.CalendarContract.Events.DESCRIPTION, "Created with Miko")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(event)
            return "I opened a calendar reminder draft for '$task'. Choose its date and time, then save it."
        }
        if (lower in setOf("see my screen", "look at my screen", "what's on my screen", "what is on my screen", "read my screen", "inspect my screen")) {
            val capture = Intent(ctx, ScreenCaptureActivity::class.java)
                .putExtra(ScreenCaptureActivity.EXTRA_NOTIFY_SERVICE, MikoPresenceStore.isVisible(ctx))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(capture)
            return "Android will ask you to share your screen for this capture. Approve it and I'll take a look."
        }
        if (lower in setOf("go home", "home screen", "press home", "go to home screen")) {
            ctx.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return "Taking you to the home screen. ♡"
        }
        if (lower.startsWith("close ") || lower.startsWith("quit ") || lower.startsWith("force stop ")) {
            ctx.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return "I took you back to the home screen. Android won't let Miko force-stop another app; swipe it away from Recent apps to close it completely."
        }
        val navigation = when {
            lower in listOf("go back", "press back", "back") -> "back"
            lower in listOf("open notifications", "show notifications") -> "notifications"
            lower in listOf("open quick settings", "show quick settings") -> "quick_settings"
            lower in listOf("scroll down", "swipe down") -> "scroll_down"
            lower in listOf("scroll up", "swipe up") -> "scroll_up"
            else -> null
        }
        if (navigation != null) {
            return "I can't control system navigation without Android's Accessibility permission. You can use the phone's Back, Home, notifications and Quick Settings gestures directly."
        }
        if (lower == "open folder" || lower == "choose folder" || lower.startsWith("browse folder")) {
            val i=Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
            return "Choose the folder you want me to open. Android will ask you to grant access first."
        }
        if (lower.startsWith("set alarm") || lower.startsWith("wake me")) {
            val time = Regex("(?:at|for)\\s+(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?", RegexOption.IGNORE_CASE).find(q)
                ?: return "Tell me the alarm time, for example: set alarm for 7:30 AM."
            var hour = time.groupValues[1].toIntOrNull() ?: return "I couldn't read that alarm time."
            val minute = time.groupValues[2].ifBlank { "0" }.toIntOrNull() ?: 0
            val meridiem = time.groupValues[3].lowercase()
            if (meridiem == "pm" && hour < 12) hour += 12
            if (meridiem == "am" && hour == 12) hour = 0
            if (hour !in 0..23 || minute !in 0..59) return "That doesn't look like a valid time."
            val i = Intent(android.provider.AlarmClock.ACTION_SET_ALARM)
                .putExtra(android.provider.AlarmClock.EXTRA_HOUR, hour)
                .putExtra(android.provider.AlarmClock.EXTRA_MINUTES, minute)
                .putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, false)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
            return "I opened your clock with that alarm ready. Please confirm and save it there. ♡"
        }
        if (lower.startsWith("set timer") || lower.startsWith("start timer")) {
            val seconds = Regex("(\\d+)\\s*(seconds?|secs?|minutes?|mins?|hours?|hrs?)", RegexOption.IGNORE_CASE).find(q)
                ?: return "Tell me a duration, like: set timer for 10 minutes."
            val amount = seconds.groupValues[1].toIntOrNull() ?: return "I couldn't read that duration."
            val unit = seconds.groupValues[2].lowercase()
            val total = amount * when {
                unit.startsWith("hour") || unit.startsWith("hr") -> 3600
                unit.startsWith("sec") -> 1
                else -> 60
            }
            val i = Intent(android.provider.AlarmClock.ACTION_SET_TIMER)
                .putExtra(android.provider.AlarmClock.EXTRA_LENGTH, total.coerceIn(1, 86400))
                .putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, false)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
            return "Your timer is ready in the Clock app. Check it and start it there. ♡"
        }
        // Use Android-owned Contacts and Storage Access Framework pickers; no silent access to private data.
        if (lower in setOf("show contacts", "open contacts", "my contacts", "find contact", "search contacts") || lower.startsWith("find contact ") || lower.startsWith("search contacts for ")) {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, android.provider.ContactsContract.Contacts.CONTENT_URI).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return "I opened your contacts. Search for the person there, then tap their number to call. ♡"
        }
        if (lower in setOf("find files", "search files", "open files", "browse files", "my files") || lower.startsWith("find file ") || lower.startsWith("search files for ") || lower.startsWith("open file ")) {
            ctx.startActivity(Intent(ctx, MikoFilesActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return "Miko’s private file shelf is open. Choose a folder once, then search and browse its contents on this phone."
        }
        val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        when (lower) {
            "volume up", "turn volume up", "increase volume" -> { audio.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_RAISE, android.media.AudioManager.FLAG_SHOW_UI); return "Turning the media volume up. ♡" }
            "volume down", "turn volume down", "decrease volume" -> { audio.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_LOWER, android.media.AudioManager.FLAG_SHOW_UI); return "Turning the media volume down." }
            "mute", "mute volume", "mute phone" -> { audio.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_MUTE, android.media.AudioManager.FLAG_SHOW_UI); return "Media audio muted." }
            "unmute", "unmute volume", "unmute phone" -> { audio.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_UNMUTE, android.media.AudioManager.FLAG_SHOW_UI); return "Media audio unmuted." }
        }
        if (lower in setOf("turn on flashlight", "flashlight on", "torch on", "turn on torch")) {
            val camera = ctx.getSystemService(Context.CAMERA_SERVICE) as android.hardware.camera2.CameraManager
            val id = camera.cameraIdList.firstOrNull { camera.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
                ?: return "This phone does not report an available camera flash."
            camera.setTorchMode(id, true); return "Flashlight on. ♡"
        }
        if (lower in setOf("turn off flashlight", "flashlight off", "torch off", "turn off torch")) {
            val camera = ctx.getSystemService(Context.CAMERA_SERVICE) as android.hardware.camera2.CameraManager
            val id = camera.cameraIdList.firstOrNull { camera.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
                ?: return "This phone does not report an available camera flash."
            camera.setTorchMode(id, false); return "Flashlight off."
        }
        if (lower.startsWith("call ")) {
            val target = q.substringAfter("call ").trim()
            if (target.isBlank()) return "Who would you like to call?"
            if (target.any { it.isLetter() }) {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, android.provider.ContactsContract.Contacts.CONTENT_URI).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return "I opened Contacts. Search for $target, open their contact, then tap their number. I will not place a call without your confirmation."
            }
            ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(target))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return "I opened the dialer with $target. Check the number and tap call when you are ready."
        }
        if (lower.startsWith("text ") || lower.startsWith("sms ")) {
            val rest = q.substringAfter(' ').trim()
            val number = rest.substringBefore(' ').trim()
            val body = rest.substringAfter(' ', "")
            if (number.isBlank()) return "Tell me the phone number to text."
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number)))
                .putExtra("sms_body", body).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(intent)
            return "I opened a text draft. Review it and press send yourself."
        }
        // Multi-step media command: launch YouTube directly into its search results.
        val youtubeSearch = Regex(
            "^(?:miko[, ]+)?(?:open|launch|go to)\\s+(?:youtube|you tube|yt)\\s+(?:and\\s+)?(?:search(?:\\s+for)?|find)\\s+(.+)$",
            RegexOption.IGNORE_CASE
        ).find(q)
        val searchOnYoutube = Regex(
            "^(?:miko[, ]+)?(?:search(?:\\s+for)?|find)\\s+(.+?)\\s+on\\s+(?:youtube|you tube|yt)$",
            RegexOption.IGNORE_CASE
        ).find(q)
        val playOnYoutube = Regex(
            "^(?:miko[, ]+)?play\\s+(.+?)\\s+on\\s+(?:youtube|you tube|yt)$",
            RegexOption.IGNORE_CASE
        ).find(q)
        val videoQuery = (youtubeSearch ?: searchOnYoutube ?: playOnYoutube)?.groupValues?.get(1)?.trim()
        if (!videoQuery.isNullOrBlank()) {
            val url = "https://www.youtube.com/results?search_query=" + Uri.encode(videoQuery)
            val youtubeIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .setPackage("com.google.android.youtube")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                ctx.startActivity(youtubeIntent)
                "Opening YouTube and searching for $videoQuery. ♡"
            } catch (_: Exception) {
                val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(browserIntent)
                "I couldn't open the YouTube app, so I opened its search results in your browser for $videoQuery."
            }
        }
        if (lower.startsWith("search ") || lower.startsWith("google ")) {
            val term=q.substringAfter(' ')
            val i=Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q="+Uri.encode(term))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i); return "There! I opened a search for $term. Don't get distracted, okay?"
        }
        if (lower.startsWith("open ") || lower.startsWith("launch ")) {
            val requested = q.substringAfter(' ').trim()
            if (requested.isBlank()) return "Which app should I open?"
            val names = requested.split(Regex("\\s*(?:,|&|\\band\\b|\\bthen\\b)\\s*", RegexOption.IGNORE_CASE))
                .map { it.trim() }.filter { it.isNotBlank() }
            val pm = ctx.packageManager
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val matches = pm.queryIntentActivities(launcher, 0)
            fun normalized(value: String): String = java.text.Normalizer.normalize(
                value.lowercase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD
            ).replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9]+"), "")
            fun findApp(name: String) = matches.firstOrNull { info ->
                normalized(info.loadLabel(pm).toString()) == normalized(name)
            } ?: matches.firstOrNull { info ->
                normalized(info.loadLabel(pm).toString()).contains(normalized(name)) ||
                    normalized(info.activityInfo.packageName.substringAfterLast('.')).contains(normalized(name))
            }
            val found = names.mapNotNull { name -> findApp(name)?.let { name to it } }
                .distinctBy { it.second.activityInfo.packageName }
            val missing = names.filter { wanted -> found.none { it.first.equals(wanted, true) } }
            if (found.isEmpty()) {
                if (requested.equals("settings", true)) {
                    ctx.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    return "Opening Android Settings."
                }
                return "I couldn't find an installed app named $requested. Try its usual name; capital letters do not matter."
            }
            val launchIntents = found.map { (_, app) ->
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setClassName(app.activityInfo.packageName, app.activityInfo.name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }.toTypedArray()
            ctx.startActivities(launchIntents)
            val opened = found.joinToString(" and ") { it.second.loadLabel(pm).toString() }
            return if (missing.isEmpty()) "Opened $opened. There you go. ♡"
                else "I opened $opened, but couldn't find ${missing.joinToString(" and ")}."
        }
        null
        } catch (e: Exception) {
            "I could not complete that action. Android may not have a compatible app or permission ready."
        }
    }
}
