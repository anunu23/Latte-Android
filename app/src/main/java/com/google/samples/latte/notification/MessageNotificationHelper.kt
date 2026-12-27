package com.google.samples.latte.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.google.samples.latte.MainActivity
import com.google.samples.latte.R
import com.google.samples.latte.model.ChatConversation
import com.google.samples.latte.model.ChatMessage
import com.google.samples.latte.model.MessageType
import com.google.samples.latte.model.UserProfile
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Quản lý thông báo tin nhắn mới đến theo chuẩn Android MessagingStyle:
 * - Kênh IMPORTANCE_HIGH để bật banner heads-up kèm tên người gửi, nội dung & ảnh đại diện.
 * - Nút "Trả lời" trực tiếp ngay trên thanh thông báo qua RemoteInput (FLAG_MUTABLE + explicit Intent chuẩn Android 14/15).
 * - Nút "Mở tin nhắn" và thao tác chạm vào thông báo mở thẳng đúng cuộc trò chuyện đó.
 */
object MessageNotificationHelper {

    const val CHANNEL_ID = "latte_messages_channel"
    const val CHANNEL_NAME = "Tin nhắn Latte"

    const val ACTION_DIRECT_REPLY = "com.google.samples.latte.action.DIRECT_REPLY"
    const val KEY_TEXT_REPLY = "key_latte_direct_reply"

    const val EXTRA_CONVERSATION_ID = "extra_conversation_id"
    const val EXTRA_OPEN_CHAT_TAB = "extra_open_chat_tab"
    const val EXTRA_OPEN_CONVERSATION_ID = "extra_open_conversation_id"

    private val notifScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun notificationIdFor(conversationId: String): Int =
        8000 + (abs(conversationId.hashCode()) % 10000)

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Hiển thị tin nhắn mới đến và hỗ trợ trả lời nhanh trên thanh thông báo"
                enableLights(true)
                enableVibration(true)
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    fun formatMessagePreview(message: ChatMessage): String = if (message.isRecalled) "Tin nhắn đã được thu hồi" else when (message.type) {
        MessageType.TEXT -> message.text
        MessageType.IMAGE -> if (message.text.isNotBlank()) "📷 ${message.text}" else "📷 Đã gửi một hình ảnh"
        MessageType.VIDEO -> "🎬 Đã gửi một video"
        MessageType.STICKER -> if (message.stickerEmoji.isNotBlank()) "${message.stickerEmoji} Nhãn dán: ${message.stickerLabel}" else "🧩 Nhãn dán: ${message.stickerLabel.ifBlank { "Sticker" }}"
        MessageType.GIF -> "GIF • ${message.text.ifBlank { "Ảnh động" }}"
        MessageType.MUSIC_SYNC -> "🎧 Chia sẻ bài hát: ${message.attachedTrack?.title ?: message.text}"
        MessageType.SYSTEM -> message.text
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun showIncomingMessageNotification(
        context: Context,
        conversation: ChatConversation,
        recentMessages: List<ChatMessage>,
        selfUser: UserProfile
    ) {
        val appContext = context.applicationContext
        createChannel(appContext)
        if (!hasNotificationPermission(appContext)) return

        notifScope.launch {
            val avatarBitmap = loadCircularAvatar(appContext, conversation.partner.avatarUrl)
            postMessageNotification(
                context = appContext,
                conversation = conversation,
                recentMessages = recentMessages,
                selfUser = selfUser,
                partnerAvatar = avatarBitmap,
                silentUpdate = false
            )
        }
    }

    suspend fun updateNotificationAfterReply(
        context: Context,
        conversation: ChatConversation,
        recentMessages: List<ChatMessage>,
        selfUser: UserProfile
    ) {
        val appContext = context.applicationContext
        createChannel(appContext)
        if (!hasNotificationPermission(appContext)) return

        val avatarBitmap = loadCircularAvatar(appContext, conversation.partner.avatarUrl)
        postMessageNotification(
            context = appContext,
            conversation = conversation,
            recentMessages = recentMessages,
            selfUser = selfUser,
            partnerAvatar = avatarBitmap,
            silentUpdate = true
        )
    }

    fun cancelForConversation(context: Context, conversationId: String) {
        try {
            NotificationManagerCompat.from(context.applicationContext)
                .cancel(notificationIdFor(conversationId))
        } catch (_: Exception) {
        }
    }

    private fun postMessageNotification(
        context: Context,
        conversation: ChatConversation,
        recentMessages: List<ChatMessage>,
        selfUser: UserProfile,
        partnerAvatar: Bitmap?,
        silentUpdate: Boolean
    ) {
        val notifId = notificationIdFor(conversation.id)
        val partner = conversation.partner
        val convTitle = conversation.displayTitle()

        val partnerIcon = partnerAvatar?.let { IconCompat.createWithBitmap(it) }
        val partnerPerson = Person.Builder()
            .setKey(partner.uid.ifBlank { conversation.id })
            .setName(convTitle)
            .apply { if (!conversation.isGroup && partnerIcon != null) setIcon(partnerIcon) }
            .build()

        val selfPerson = Person.Builder()
            .setKey(selfUser.uid.ifBlank { "me" })
            .setName(selfUser.displayName.ifBlank { "Bạn" })
            .build()

        val style = NotificationCompat.MessagingStyle(selfPerson)
            .setGroupConversation(conversation.isGroup)
            .apply {
                if (conversation.isGroup) {
                    setConversationTitle(convTitle)
                }
            }

        val messagesToShow = recentMessages.takeLast(5)
        if (messagesToShow.isEmpty()) {
            style.addMessage(conversation.lastMessagePreview, System.currentTimeMillis(), partnerPerson)
        } else {
            messagesToShow.forEach { msg ->
                val isFromOther = msg.sender.uid != selfUser.uid
                val msgPerson = if (!isFromOther) {
                    null
                } else if (conversation.isGroup) {
                    Person.Builder()
                        .setKey(msg.sender.uid.ifBlank { "other" })
                        .setName(conversation.effectiveNameFor(msg.sender.uid, msg.sender.displayName))
                        .build()
                } else {
                    partnerPerson
                }
                style.addMessage(
                    formatMessagePreview(msg),
                    msg.createdAtEpochMs,
                    msgPerson
                )
            }
        }

        val latestSummary = messagesToShow.lastOrNull()?.let { formatMessagePreview(it) }
            ?: conversation.lastMessagePreview

        // 1. Intent mở thẳng đúng cuộc trò chuyện (gắn cả vào chạm thân thông báo lẫn nút "Mở tin nhắn")
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CHAT_TAB, true)
            putExtra(EXTRA_OPEN_CONVERSATION_ID, conversation.id)
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            notifId * 10 + 1,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 2. Intent Trả lời trực tiếp bằng RemoteInput (BẮT BUỘC explicit Intent + FLAG_MUTABLE trên Android 12–15)
        val remoteInput = RemoteInput.Builder(KEY_TEXT_REPLY)
            .setLabel("Trả lời $convTitle...")
            .build()

        val replyIntent = Intent(context, MessageNotificationReceiver::class.java).apply {
            action = ACTION_DIRECT_REPLY
            putExtra(EXTRA_CONVERSATION_ID, conversation.id)
        }
        val replyFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val replyPendingIntent = PendingIntent.getBroadcast(
            context,
            notifId * 10 + 2,
            replyIntent,
            replyFlags
        )

        val replyAction = NotificationCompat.Action.Builder(
            0,
            "Trả lời",
            replyPendingIntent
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(true)
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .setShowsUserInterface(false)
            .build()

        val openAction = NotificationCompat.Action.Builder(
            0,
            "Mở tin nhắn",
            openPendingIntent
        )
            .setShowsUserInterface(true)
            .build()

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_latte_logo)
            .setContentTitle(convTitle)
            .setContentText(latestSummary)
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(if (silentUpdate) 0 else NotificationCompat.DEFAULT_ALL)
            .setOnlyAlertOnce(silentUpdate)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(openPendingIntent)
            .addAction(replyAction)
            .addAction(openAction)
            .apply {
                if (partnerAvatar != null) {
                    setLargeIcon(partnerAvatar)
                }
            }
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (_: SecurityException) {
        }
    }

    private suspend fun loadCircularAvatar(context: Context, avatarUrl: String): Bitmap? {
        if (avatarUrl.isBlank()) return null
        return withTimeoutOrNull(1200L) {
            try {
                val request = ImageRequest.Builder(context)
                    .data(avatarUrl)
                    .allowHardware(false)
                    .size(128)
                    .build()
                val result = context.imageLoader.execute(request)
                val drawable = (result as? SuccessResult)?.drawable
                val rawBitmap = (drawable as? BitmapDrawable)?.bitmap ?: return@withTimeoutOrNull null
                cropCircleBitmap(rawBitmap, 128)
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun cropCircleBitmap(source: Bitmap, targetSize: Int): Bitmap {
        val output = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val destRect = RectF(0f, 0f, targetSize.toFloat(), targetSize.toFloat())
        canvas.drawOval(destRect, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)

        val side = minOf(source.width, source.height)
        val left = (source.width - side) / 2
        val top = (source.height - side) / 2
        val srcRect = Rect(left, top, left + side, top + side)
        canvas.drawBitmap(source, srcRect, destRect, paint)
        return output
    }
}
