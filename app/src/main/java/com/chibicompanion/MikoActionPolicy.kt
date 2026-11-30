package com.chibicompanion

/**
 * Small, deterministic policy layer for local assistant actions.
 *
 * This is intentionally conservative: the app may automate low-risk local tasks
 * only when Trusted Actions is enabled. External or destructive actions remain
 * user-mediated through Android-owned UI and are never silently executed.
 */
enum class MikoActionClass {
    READ_ONLY,
    TRUSTED_LOCAL,
    USER_MEDIATED,
    NOT_A_COMMAND
}

object MikoActionPolicy {
    fun classify(raw: String): MikoActionClass {
        val q = raw.trim().lowercase(java.util.Locale.ROOT)
        if (q.isBlank()) return MikoActionClass.NOT_A_COMMAND

        val trusted = listOf(
            Regex("^(add task|remember task|todo)\\s+.+"),
            Regex("^remind me to\\s+.+"),
            Regex("^(turn on|turn off) (flashlight|torch)$"),
            Regex("^(flashlight|torch) (on|off)$"),
            Regex("^(volume up|turn volume up|increase volume|volume down|turn volume down|decrease volume|mute|mute volume|mute phone|unmute|unmute volume|unmute phone)$")
        )
        if (trusted.any { it.matches(q) }) return MikoActionClass.TRUSTED_LOCAL

        // These actions may open a draft or an Android-owned picker, but Miko
        // must never send, publish, purchase, delete, or share on the user's behalf.
        val mediated = listOf(
            "text ", "sms ", "email ", "call ", "delete ", "remove ", "erase ",
            "send ", "share ", "upload ", "publish ", "post ", "purchase ",
            "buy ", "pay ", "transfer ", "book ", "record "
        )
        if (mediated.any { q.startsWith(it) }) return MikoActionClass.USER_MEDIATED

        return MikoActionClass.NOT_A_COMMAND
    }

    fun requiresTrustedPermission(raw: String): Boolean =
        classify(raw) == MikoActionClass.TRUSTED_LOCAL
}
