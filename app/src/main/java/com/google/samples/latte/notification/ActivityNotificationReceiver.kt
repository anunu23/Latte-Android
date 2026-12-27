package com.google.samples.latte.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.samples.latte.LatteApp
import com.google.samples.latte.model.UserProfile

/**
 * Xử lý 2 nút hành động "Chấp nhận" / "Từ chối" lời mời kết bạn ngay trên thanh thông báo điện thoại.
 */
class ActivityNotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != ActivityNotificationHelper.ACTION_ACCEPT_FRIEND &&
            action != ActivityNotificationHelper.ACTION_DECLINE_FRIEND
        ) {
            return
        }

        val notifId = intent.getStringExtra(ActivityNotificationHelper.EXTRA_NOTIFICATION_ID).orEmpty()
        val requesterUid = intent.getStringExtra(ActivityNotificationHelper.EXTRA_REQUESTER_UID)
            ?.takeIf { it.isNotBlank() }
            ?: return

        val app = context.applicationContext as? LatteApp ?: return
        val selfUser = app.authRepository.currentUser.value ?: UserProfile(
            uid = "me_local",
            displayName = "Bạn",
            email = ""
        )
        val requester = app.repository.getUserProfile(requesterUid) ?: return

        when (action) {
            ActivityNotificationHelper.ACTION_ACCEPT_FRIEND -> {
                app.repository.acceptFriendRequest(selfUser, requester)
            }
            ActivityNotificationHelper.ACTION_DECLINE_FRIEND -> {
                app.repository.declineFriendRequest(selfUser.uid, requester.uid)
            }
        }

        if (notifId.isNotBlank()) {
            ActivityNotificationHelper.cancelNotification(app, notifId)
        }
    }
}
