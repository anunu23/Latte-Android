package com.google.samples.latte.model

import kotlinx.serialization.Serializable

@Serializable
enum class MusicSourceType {
    YOUTUBE,
    YOUTUBE_MUSIC,
    AUDIO_FILE
}

@Serializable
enum class FriendshipStatus {
    NONE,
    REQUEST_SENT,
    REQUEST_RECEIVED,
    FRIENDS,
    BLOCKED
}

@Serializable
enum class NotificationType {
    POST_LIKE,
    PHOTO_LIKE,
    COMMENT,
    COMMENT_REPLY,
    COMMENT_MENTION,
    POST_SHARE,
    FRIEND_REQUEST,
    FRIEND_ACCEPTED
}

@Serializable
enum class FriendRequestState {
    PENDING,
    ACCEPTED,
    DECLINED
}

@Serializable
data class AppNotification(
    val id: String = "",
    val type: NotificationType = NotificationType.POST_LIKE,
    val actor: UserProfile = UserProfile(),
    val targetPostId: String? = null,
    val targetCommentId: String? = null,
    val previewText: String = "",
    val previewImageUrl: String = "",
    val isRead: Boolean = false,
    val requestState: FriendRequestState = FriendRequestState.PENDING,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Serializable
data class UserProfile(
    val uid: String = "",
    val displayName: String = "",
    val username: String = "",
    val email: String = "",
    val avatarUrl: String = "",
    val coverUrl: String = "",
    val bio: String = "Yêu âm nhạc & kết nối cảm xúc",
    val hometown: String = "",
    val birthDate: String = "",
    val hobbies: List<String> = emptyList(),
    val isOnline: Boolean = true,
    val lastSeenEpochMs: Long = 0L,
    val nowListeningTitle: String? = null
)

@Serializable
data class MusicTrack(
    val videoId: String = "",
    val title: String = "",
    val artist: String = "",
    val thumbnailUrl: String = "",
    val sourceType: MusicSourceType = MusicSourceType.YOUTUBE_MUSIC,
    val originalUrl: String = "",
    val addedByUid: String = "",
    val addedByName: String = "",
    val audioFormat: String = ""
) {
    val isDirectAudio: Boolean get() = sourceType == MusicSourceType.AUDIO_FILE
}

@Serializable
data class SyncPlaybackState(
    val roomId: String = "",
    val roomLabel: String = "",
    val currentTrack: MusicTrack? = null,
    val queue: List<MusicTrack> = emptyList(),
    val isPlaying: Boolean = true,
    val positionSeconds: Float = 0f,
    val lastUpdatedEpochMs: Long = System.currentTimeMillis(),
    val updatedByUid: String = "",
    val roomType: String = "CHAT_SHARED",
    val listenerProfiles: List<UserProfile> = emptyList(),
    val sessionActive: Boolean = false,
    val pendingInviteId: String? = null,
    val pendingInviterUid: String = "",
    val pendingInviterName: String = "",
    val pendingInviteeUid: String = "",
    val pendingInviteTrack: MusicTrack? = null,
    val pendingInviteCreatedAtMs: Long = 0L,
    val pendingInviteExpiresAtMs: Long = 0L,
    val pendingInviteMessageId: String? = null
) {
    /**
     * Tính toán vị trí phát đồng bộ thời gian thực (bù độ trễ mạng & thời gian trôi qua).
     */
    fun expectedPositionNow(serverClockOffsetMs: Long = 0L): Float {
        if (!isPlaying || currentTrack == null) return positionSeconds
        val nowServerMs = System.currentTimeMillis() + serverClockOffsetMs
        val elapsedSec = ((nowServerMs - lastUpdatedEpochMs).coerceAtLeast(0L)) / 1000f
        return (positionSeconds + elapsedSec).coerceAtLeast(0f)
    }
}

@Serializable
data class PostComment(
    val id: String = "",
    val postId: String = "",
    val author: UserProfile = UserProfile(),
    val text: String = "",
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val parentCommentId: String? = null,
    val replyToName: String? = null,
    val replyToUid: String? = null,
    val mentionedUids: List<String> = emptyList()
)

@Serializable
data class FeedPost(
    val id: String = "",
    val author: UserProfile = UserProfile(),
    val text: String = "",
    val imageUrls: List<String> = emptyList(),
    val attachedTrack: MusicTrack? = null,
    val likedByUids: List<String> = emptyList(),
    val comments: List<PostComment> = emptyList(),
    val shareCount: Int = 0,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val sharedBy: UserProfile? = null,
    val shareCaption: String = "",
    val sharedAtEpochMs: Long? = null
)

@Serializable
enum class MessageType {
    TEXT,
    IMAGE,
    VIDEO,
    STICKER,
    GIF,
    MUSIC_SYNC,
    SYSTEM
}

@Serializable
data class ChatMessage(
    val id: String = "",
    val conversationId: String = "",
    val sender: UserProfile = UserProfile(),
    val type: MessageType = MessageType.TEXT,
    val text: String = "",
    val mediaUrl: String = "",
    val stickerEmoji: String = "",
    val stickerLabel: String = "",
    val attachedTrack: MusicTrack? = null,
    val reactions: Map<String, String> = emptyMap(),
    val isRecalled: Boolean = false,
    val visibleToUid: String? = null,
    val inviteId: String? = null,
    val inviteStatus: String = "",
    val inviteExpiresAtEpochMs: Long = 0L,
    val replyToMessageId: String? = null,
    val replyToSenderUid: String = "",
    val replyToSenderName: String = "",
    val replyToPreview: String = "",
    val replyToType: String = "",
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Serializable
data class ChatConversation(
    val id: String = "",
    val partner: UserProfile = UserProfile(),
    val lastMessagePreview: String = "",
    val lastUpdatedEpochMs: Long = System.currentTimeMillis(),
    val unreadCount: Int = 0,
    val syncRoomId: String = "",
    val isGroup: Boolean = false,
    val groupName: String = "",
    val groupAvatarUrl: String = "",
    val memberUids: List<String> = emptyList(),
    val adminUid: String = "",
    val themeColorHex: Long = 0L,
    val nicknamesByUid: Map<String, String> = emptyMap()
) {
    fun displayTitle(meta: ConversationMetaState? = null): String {
        if (isGroup) {
            return meta?.groupName?.takeIf { it.isNotBlank() }
                ?: groupName.ifBlank { "Nhóm trò chuyện" }
        }
        val nick = meta?.nicknamesByUid?.get(partner.uid)?.takeIf { it.isNotBlank() }
            ?: nicknamesByUid[partner.uid]?.takeIf { it.isNotBlank() }
        return nick ?: partner.displayName.ifBlank { "Người dùng Latte" }
    }

    fun effectiveNameFor(uid: String, fallbackName: String, meta: ConversationMetaState? = null): String {
        val nick = meta?.nicknamesByUid?.get(uid)?.takeIf { it.isNotBlank() }
            ?: nicknamesByUid[uid]?.takeIf { it.isNotBlank() }
        return nick ?: fallbackName.ifBlank { "Người dùng Latte" }
    }
}

@Serializable
data class ConversationMetaState(
    val typingByUid: Map<String, Boolean> = emptyMap(),
    val deliveredAtByUid: Map<String, Long> = emptyMap(),
    val seenAtByUid: Map<String, Long> = emptyMap(),
    val nicknamesByUid: Map<String, String> = emptyMap(),
    val themeColorHex: Long = 0L,
    val groupName: String = "",
    val memberUids: List<String> = emptyList(),
    val adminUid: String = ""
)

/**
 * Ô nghe nhạc (Kết nối với người lạ):
 * - host: Avatar của người mời nghe nhạc.
 * - guest: null => hiển thị Avatar bí ẩn (?); khác null => hiển thị Avatar của người nghe cùng.
 */
@Serializable
data class ListeningBox(
    val id: String = "",
    val host: UserProfile = UserProfile(),
    val guest: UserProfile? = null,
    val track: MusicTrack = MusicTrack(),
    val vibeTag: String = "Chill đêm khuya",
    val inviteNote: String = "Nghe chung bài này với mình nhé!",
    val syncRoomId: String = "",
    val floatingEmojis: List<String> = emptyList(),
    val roomMessages: List<ChatMessage> = emptyList(),
    val createdAtEpochMs: Long = System.currentTimeMillis()
)
