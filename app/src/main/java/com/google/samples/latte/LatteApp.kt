package com.google.samples.latte

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.decode.VideoFrameDecoder
import com.google.firebase.FirebaseApp
import com.google.samples.latte.data.AuthRepository
import com.google.samples.latte.data.LatteRepository
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.notification.ActivityNotificationHelper
import com.google.samples.latte.notification.MessageNotificationHelper

class LatteApp : Application(), ImageLoaderFactory {

    var isFirebaseConfigured: Boolean = false
        private set

    lateinit var authRepository: AuthRepository
        private set

    lateinit var repository: LatteRepository
        private set

    // Theo dõi màn hình hội thoại đang mở để không bật thông báo trùng khi người dùng đang đọc trực tiếp
    @Volatile
    var isAppInForeground: Boolean = false

    @Volatile
    var visibleConversationId: String? = null

    @Volatile
    var isViewingNotificationsTab: Boolean = false

    @Volatile
    var notificationsEnabled: Boolean = true

    override fun onCreate() {
        super.onCreate()
        isFirebaseConfigured = try {
            FirebaseApp.initializeApp(this) != null || FirebaseApp.getApps(this).isNotEmpty()
        } catch (_: Exception) {
            false
        }

        authRepository = AuthRepository()
        repository = LatteRepository(this)
        MessageNotificationHelper.createChannel(this)
        ActivityNotificationHelper.createChannel(this)

        repository.onIncomingMessageListener = { conversation, message ->
            val selfUser = authRepository.currentUser.value ?: UserProfile(
                uid = "me_local",
                displayName = "Bạn",
                email = ""
            )
            val isViewingSameChat = isAppInForeground && visibleConversationId == conversation.id
            if (notificationsEnabled && !isViewingSameChat && message.sender.uid != selfUser.uid && !repository.isBlocked(selfUser.uid, message.sender.uid)) {
                val recent = repository.getRecentMessages(conversation.id, limit = 5)
                MessageNotificationHelper.showIncomingMessageNotification(
                    context = this,
                    conversation = conversation,
                    recentMessages = recent,
                    selfUser = selfUser
                )
            }
        }

        repository.onIncomingActivityNotificationListener = { item ->
            val selfUser = authRepository.currentUser.value ?: UserProfile(
                uid = "me_local",
                displayName = "Bạn",
                email = ""
            )
            val viewingNotifScreen = isAppInForeground && isViewingNotificationsTab
            if (notificationsEnabled && !viewingNotifScreen && item.actor.uid != selfUser.uid && !repository.isBlocked(selfUser.uid, item.actor.uid)) {
                ActivityNotificationHelper.showActivityNotification(
                    context = this,
                    item = item
                )
            }
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                if (Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }
}
