package com.google.samples.latte.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.google.samples.latte.LatteApp
import com.google.samples.latte.model.MessageType
import com.google.samples.latte.model.UserProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Nhận nội dung trả lời nhanh (RemoteInput) từ thanh thông báo, ghi thẳng vào kho tin nhắn chung
 * trên LatteApp và cập nhật lại thẻ thông báo MessagingStyle mà không làm kêu chuông lần 2.
 */
class MessageNotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != MessageNotificationHelper.ACTION_DIRECT_REPLY) return

        val conversationId = intent.getStringExtra(MessageNotificationHelper.EXTRA_CONVERSATION_ID)
            ?.takeIf { it.isNotBlank() }
            ?: return

        val replyText = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(MessageNotificationHelper.KEY_TEXT_REPLY)
            ?.toString()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: return

        val app = context.applicationContext as? LatteApp ?: return
        val pendingResult = goAsync()

        val selfUser = app.authRepository.currentUser.value ?: UserProfile(
            uid = "me_local",
            displayName = "Bạn",
            email = ""
        )

        // Ghi tin nhắn trả lời trực tiếp vào LatteRepository dùng chung để UI đang mở đồng bộ tức thì
        app.repository.sendMessage(
            conversationId = conversationId,
            sender = selfUser,
            type = MessageType.TEXT,
            text = replyText
        )

        val updatedConv = app.repository.getConversation(conversationId)
        val recentMsgs = app.repository.getRecentMessages(conversationId, limit = 5)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (updatedConv != null) {
                    MessageNotificationHelper.updateNotificationAfterReply(
                        context = app,
                        conversation = updatedConv,
                        recentMessages = recentMsgs,
                        selfUser = selfUser
                    )
                } else {
                    MessageNotificationHelper.cancelForConversation(app, conversationId)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
