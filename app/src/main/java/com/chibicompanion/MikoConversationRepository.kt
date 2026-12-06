package com.chibicompanion

import android.content.Context

/**
 * Local-first conversation boundary between presentation and assistant/domain logic.
 * Activities render returned data; they do not decide routing or persist assistant turns.
 */
class MikoConversationRepository(context: Context) {
    private val appContext = context.applicationContext

    fun messages(): List<MikoChatMessage> = ChatHistory.messages(appContext)

    fun addUserMessage(message: String) {
        ChatHistory.add(appContext, "user", message)
    }

    fun replyTo(actionContext: Context, message: String): MikoReply {
        val reply = MikoOrchestrator.reply(actionContext, message)
        ChatHistory.add(appContext, "assistant", reply.text)
        MikoBondStore.recordConversation(appContext)
        return reply
    }

    fun analyzeScreenCapture(actionContext: Context, jpeg: ByteArray): String {
        val answer = runCatching {
            AiClient.replyWithImage(
                actionContext,
                "Describe what is visible on my phone screen and help me understand it. Do not claim to tap or control anything.",
                jpeg
            )
        }.getOrElse {
            "I captured the screen, but I couldn't analyse it. Connect a vision-capable provider such as Gemini and try again."
        }
        ChatHistory.add(appContext, "assistant", answer)
        MikoBondStore.recordConversation(appContext)
        return answer
    }
}
