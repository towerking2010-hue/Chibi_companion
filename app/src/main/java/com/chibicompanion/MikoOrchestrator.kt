package com.chibicompanion

import android.content.Context

enum class MikoReplySource {
    MEMORY,
    PHONE_ACTION,
    CLOUD_AI,
    OFFLINE,
    OFFLINE_FALLBACK
}

data class MikoReply(
    val text: String,
    val source: MikoReplySource
)

/**
 * Single entry point for user-facing Miko requests.
 *
 * UI surfaces should call this instead of independently deciding whether a
 * message belongs to memory, Android actions, cloud AI, or offline fallback.
 */
object MikoOrchestrator {
    fun reply(context: Context, message: String): MikoReply {
        MikoTaskExecutor.tryRun(context, message)?.let {
            return MikoReply(it, MikoReplySource.PHONE_ACTION)
        }

        CompanionMemory.handleExplicitRequest(context, message)?.let {
            return MikoReply(it, MikoReplySource.MEMORY)
        }

        if (MikoActionPolicy.requiresTrustedPermission(message) &&
            !AssistantPreferences.trustedActionsEnabled(context)
        ) {
            return MikoReply(
                "Trusted actions are paused, so I haven't changed anything. You can enable them in Settings → Trusted Actions, or give me a different command. ♡",
                MikoReplySource.PHONE_ACTION
            )
        }

        PhoneActions.tryHandle(context, message)?.let {
            return MikoReply(it, MikoReplySource.PHONE_ACTION)
        }

        val hasCloudProvider = ProviderStore.all(context).isNotEmpty()
        return try {
            val answer = AiClient.reply(context, message)
            MikoReply(
                answer,
                if (hasCloudProvider) MikoReplySource.CLOUD_AI else MikoReplySource.OFFLINE
            )
        } catch (_: Exception) {
            MikoReply(OfflineCompanion.reply(message), MikoReplySource.OFFLINE_FALLBACK)
        }
    }
}
