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
import androidx.core.content.ContextCompat
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.google.samples.latte.MainActivity
import com.google.samples.latte.R
import com.google.samples.latte.model.AppNotification
import com.google.samples.latte.model.FriendRequestState
import com.google.samples.latte.model.NotificationType
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Quản lý thông báo đẩy cho hoạt động mạng xã hội (thích bài viết, thích ảnh, bình luận,
 * chia sẻ, lời mời kết bạn):
 * - Tách kênh riêng IMPORTANCE_HIGH ('latte_activity_channel') để không ảnh hưởng kênh tin nhắn hay phát nhạc nền.
 * - Với lời mời kết bạn, hiển thị thêm 2 nút hành động "Chấp nhận" và "Từ chối" ngay trên thanh thông báo.
 */
object ActivityNotificationHelper {

    const val CHANNEL_ID = "latte_activity_channel"
    const val CHANNEL_NAME = "Hoạt động Latte"

    const val ACTION_ACCEPT_FRIEND = "com.google.samples.latte.action.ACCEPT_FRIEND_REQUEST"
    const val ACTION_DECLINE_FRIEND = "com.google.samples.latte.action.DECLINE_FRIEND_REQUEST"

    const val EXTRA_NOTIFICATION_ID = "extra_activity_notif_id"
    const val EXTRA_REQUESTER_UID = "extra_requester_uid"
    const val EXTRA_OPEN_NOTIFICATIONS_TAB = "extra_open_notifications_tab"

    private val notifScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun notificationIdFor(itemId: String): Int =
        9000 + (abs(itemId.hashCode()) % 10000)

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Thông báo lượt thích, bình luận, chia sẻ và lời mời kết bạn"
                enableLights(true)
                enableVibration(true)
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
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

    fun formatActionText(item: AppNotification): String = when (item.type) {
        NotificationType.POST_LIKE -> "đã thích bài viết của bạn."
        NotificationType.PHOTO_LIKE -> "đã thích ảnh của bạn."
        NotificationType.COMMENT -> {
            val snippet = item.previewText.trim()
            if (snippet.isNotEmpty()) "đã bình luận: \"$snippet\"" else "đã bình luận về bài viết của bạn."
        }
        NotificationType.COMMENT_REPLY -> {
            val snippet = item.previewText.trim()
            if (snippet.isNotEmpty()) "đã trả lời bình luận của bạn: \"$snippet\"" else "đã trả lời bình luận của bạn."
        }
        NotificationType.COMMENT_MENTION -> {
            val snippet = item.previewText.trim()
            if (snippet.isNotEmpty()) "đã nhắc đến bạn trong bình luận: \"$snippet\"" else "đã nhắc đến bạn trong một bình luận."
        }
        NotificationType.POST_SHARE -> "đã chia sẻ bài viết của bạn."
        NotificationType.FRIEND_REQUEST -> "đã gửi lời mời kết bạn cho bạn."
        NotificationType.FRIEND_ACCEPTED -> "đã chấp nhận lời mời kết bạn."
    }

    fun showActivityNotification(context: Context, item: AppNotification) {
        val appContext = context.applicationContext
        createChannel(appContext)
        if (!hasNotificationPermission(appContext)) return

        notifScope.launch {
            val avatarBitmap = loadCircularAvatar(appContext, item.actor.avatarUrl)
            postNotification(appContext, item, avatarBitmap)
        }
    }

    fun cancelNotification(context: Context, itemId: String) {
        try {
            NotificationManagerCompat.from(context.applicationContext)
                .cancel(notificationIdFor(itemId))
        } catch (_: Exception) {
        }
    }

    fun cancelByRequester(context: Context, notifications: List<AppNotification>, requesterUid: String) {
        notifications
            .filter { it.type == NotificationType.FRIEND_REQUEST && it.actor.uid == requesterUid }
            .forEach { cancelNotification(context, it.id) }
    }

    private fun postNotification(
        context: Context,
        item: AppNotification,
        actorAvatar: Bitmap?
    ) {
        val notifId = notificationIdFor(item.id)
        val actorName = item.actor.displayName.ifBlank { "Người dùng Latte" }
        val bodyText = formatActionText(item)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_NOTIFICATIONS_TAB, true)
            putExtra(EXTRA_NOTIFICATION_ID, item.id)
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            notifId * 10 + 1,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_latte_logo)
            .setContentTitle(actorName)
            .setContentText(bodyText)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(
                        val isCommentStyle = item.type == NotificationType.COMMENT ||
                            item.type == NotificationType.COMMENT_REPLY ||
                            item.type == NotificationType.COMMENT_MENTION
                        if (!isCommentStyle && item.previewText.isNotBlank()) {
                            "$bodyText\n\"${item.previewText.trim()}\""
                        } else {
                            bodyText
                        }
                    )
            )
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(openPendingIntent)
            .apply {
                if (actorAvatar != null) {
                    setLargeIcon(actorAvatar)
                }
            }

        if (item.type == NotificationType.FRIEND_REQUEST && item.requestState == FriendRequestState.PENDING) {
            val acceptIntent = Intent(context, ActivityNotificationReceiver::class.java).apply {
                action = ACTION_ACCEPT_FRIEND
                putExtra(EXTRA_NOTIFICATION_ID, item.id)
                putExtra(EXTRA_REQUESTER_UID, item.actor.uid)
            }
            val acceptPendingIntent = PendingIntent.getBroadcast(
                context,
                notifId * 10 + 2,
                acceptIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val declineIntent = Intent(context, ActivityNotificationReceiver::class.java).apply {
                action = ACTION_DECLINE_FRIEND
                putExtra(EXTRA_NOTIFICATION_ID, item.id)
                putExtra(EXTRA_REQUESTER_UID, item.actor.uid)
            }
            val declinePendingIntent = PendingIntent.getBroadcast(
                context,
                notifId * 10 + 3,
                declineIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            builder
                .addAction(0, "Chấp nhận", acceptPendingIntent)
                .addAction(0, "Từ chối", declinePendingIntent)
        }

        try {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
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
