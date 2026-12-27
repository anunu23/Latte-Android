package com.google.samples.latte.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import com.google.samples.latte.model.AppNotification
import com.google.samples.latte.model.ChatConversation
import com.google.samples.latte.model.ChatMessage
import com.google.samples.latte.model.ConversationMetaState
import com.google.samples.latte.model.FeedPost
import com.google.samples.latte.model.FriendRequestState
import com.google.samples.latte.model.FriendshipStatus
import com.google.samples.latte.model.ListeningBox
import com.google.samples.latte.model.MessageType
import com.google.samples.latte.model.MusicSourceType
import com.google.samples.latte.model.MusicTrack
import com.google.samples.latte.model.NotificationType
import com.google.samples.latte.model.PostComment
import com.google.samples.latte.model.SyncPlaybackState
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.util.SearchUtils
import com.google.samples.latte.util.SharedAudioCloudSync
import com.google.samples.latte.util.LocalMediaVault
import com.google.samples.latte.util.SharedMediaCloudSync
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Kho dữ liệu trung tâm của Latte:
 * - Chế độ Cloud (đăng nhập Google thật): đồng bộ 2 chiều thời gian thực qua Firebase Realtime Database
 *   (users, usernames, posts, conversations, user_conversations, messages, listening_boxes,
 *   sync_rooms, friendships, friend_requests, outgoing_friend_requests, blocks, notifications)
 *   kết hợp Offline Disk Persistence (SQLite) & keepSynced(true) để KHÔNG BAO GIỜ mất bài viết,
 *   lượt thích, bình luận, chia sẻ khi thoát app hoặc mất mạng tạm thời.
 *   Email TUYỆT ĐỐI KHÔNG được ghi vào nhánh công khai /users/{uid}.
 * - Chế độ Demo cục bộ (gmail_*): lưu và khôi phục toàn bộ trạng thái xuống bộ nhớ máy qua LocalStateStorage.
 */
class LatteRepository(context: Context) {

    private val appContext = context.applicationContext
    private val hasFirebase = FirebaseApp.getApps(appContext).isNotEmpty()
    private val databaseInstance: FirebaseDatabase? by lazy {
        if (!hasFirebase) return@lazy null
        try {
            val appUrl = FirebaseApp.getInstance().options.databaseUrl
                ?.takeIf { it.isNotBlank() }
                ?: DEFAULT_RTDB_URL
            FirebaseDatabase.getInstance(appUrl)
        } catch (_: Exception) {
            try {
                FirebaseDatabase.getInstance()
            } catch (_: Exception) {
                null
            }
        }
    }

    private val db: FirebaseDatabase?
        get() = databaseInstance

    @Volatile
    var isCloudMode: Boolean = false
        private set

    @Volatile
    private var cloudUid: String = ""

    @Volatile
    private var cloudSessionStartMs: Long = 0L

    private val _serverClockOffsetMs = MutableStateFlow(0L)
    val serverClockOffsetMs: StateFlow<Long> = _serverClockOffsetMs.asStateFlow()

    var onIncomingMessageListener: ((ChatConversation, ChatMessage) -> Unit)? = null
    var onIncomingActivityNotificationListener: ((AppNotification) -> Unit)? = null
    var onRemovedActivityNotificationListener: ((String) -> Unit)? = null
    var onSyncErrorListener: ((String) -> Unit)? = null

    private var lastPermissionWarningMs: Long = 0L

    // Người dùng mẫu CHỈ dùng ở chế độ Demo cục bộ
    private val userLanAnh = UserProfile(
        uid = "u_lananh",
        displayName = "Lan Anh",
        username = "lananh_music",
        email = "",
        avatarUrl = "https://i.pravatar.cc/250?img=47",
        coverUrl = "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=1200",
        bio = "Nghiện Indie Việt & Lofi đêm mưa 🌧️",
        hometown = "Hà Nội, Việt Nam",
        birthDate = "12/04/2000",
        hobbies = listOf("Indie Việt", "Lofi", "Đi dạo phố đêm", "Cà phê sữa"),
        isOnline = true,
        nowListeningTitle = "Lạ Lùng - Vũ."
    )
    private val userHoangNam = UserProfile(
        uid = "u_hoangnam",
        displayName = "Hoàng Nam",
        username = "hoangnam_dev",
        email = "",
        avatarUrl = "https://i.pravatar.cc/250?img=12",
        coverUrl = "https://images.unsplash.com/photo-1498050108023-c5249f4df085?w=1200",
        bio = "Code đêm cùng YouTube Music 🎧",
        hometown = "Đà Nẵng, Việt Nam",
        birthDate = "28/09/1999",
        hobbies = listOf("Lập trình", "Synthwave", "Chơi game", "Đọc sách"),
        isOnline = true,
        nowListeningTitle = "lofi hip hop radio"
    )
    private val userThaoVy = UserProfile(
        uid = "u_thaovy",
        displayName = "Thảo Vy",
        username = "thaovy_art",
        email = "",
        avatarUrl = "https://i.pravatar.cc/250?img=32",
        coverUrl = "https://images.unsplash.com/photo-1507838153414-b4b713384a76?w=1200",
        bio = "Acoustic & Chill Vibes ☕",
        hometown = "TP. Hồ Chí Minh, Việt Nam",
        birthDate = "05/11/2002",
        hobbies = listOf("Acoustic", "Vẽ tranh", "Du lịch", "Matcha Latte"),
        isOnline = true
    )
    private val userQuocanh = UserProfile(
        uid = "u_quocanh",
        displayName = "Quốc Anh",
        username = "quocanh_hn",
        email = "",
        avatarUrl = "https://i.pravatar.cc/250?img=59",
        coverUrl = "https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=1200",
        bio = "Thích chia sẻ playlist hay mỗi tối",
        hometown = "Hải Phòng, Việt Nam",
        birthDate = "19/02/2001",
        hobbies = listOf("Jazz", "Piano", "Xem phim", "Nhiếp ảnh"),
        isOnline = false
    )

    private val sampleTrackLofi = MusicTrack(
        videoId = "jfKfPfyJRdk",
        title = "lofi hip hop radio 📚 beats to relax/study to",
        artist = "Lofi Girl",
        thumbnailUrl = "https://i.ytimg.com/vi/jfKfPfyJRdk/mqdefault.jpg",
        sourceType = MusicSourceType.YOUTUBE_MUSIC,
        originalUrl = "https://music.youtube.com/watch?v=jfKfPfyJRdk",
        addedByUid = userLanAnh.uid,
        addedByName = userLanAnh.displayName
    )
    private val sampleTrackIndie = MusicTrack(
        videoId = "F5tS5m86bOI",
        title = "Lạ Lùng",
        artist = "Vũ.",
        thumbnailUrl = "https://i.ytimg.com/vi/F5tS5m86bOI/mqdefault.jpg",
        sourceType = MusicSourceType.YOUTUBE_MUSIC,
        originalUrl = "https://music.youtube.com/watch?v=F5tS5m86bOI",
        addedByUid = userHoangNam.uid,
        addedByName = userHoangNam.displayName
    )
    private val sampleTrackSynth = MusicTrack(
        videoId = "4xDzrJKXOOY",
        title = "synthwave radio 🌌 beats to chill/game to",
        artist = "Lofi Girl Synthwave",
        thumbnailUrl = "https://i.ytimg.com/vi/4xDzrJKXOOY/mqdefault.jpg",
        sourceType = MusicSourceType.YOUTUBE,
        originalUrl = "https://www.youtube.com/watch?v=4xDzrJKXOOY",
        addedByUid = userThaoVy.uid,
        addedByName = userThaoVy.displayName
    )
    private val sampleTrackJazz = MusicTrack(
        videoId = "Dx5qFachd3A",
        title = "Relaxing Jazz Piano Radio - Slow Jazz Music",
        artist = "Cafe Music BGM",
        thumbnailUrl = "https://i.ytimg.com/vi/Dx5qFachd3A/mqdefault.jpg",
        sourceType = MusicSourceType.YOUTUBE_MUSIC,
        originalUrl = "https://music.youtube.com/watch?v=Dx5qFachd3A",
        addedByUid = userQuocanh.uid,
        addedByName = userQuocanh.displayName
    )

    // StateFlows cho UI
    private val _allUsers = MutableStateFlow<List<UserProfile>>(emptyList())
    val allUsers: StateFlow<List<UserProfile>> = _allUsers.asStateFlow()

    private val _posts = MutableStateFlow<List<FeedPost>>(emptyList())
    val posts: StateFlow<List<FeedPost>> = _posts.asStateFlow()

    private val _conversations = MutableStateFlow<List<ChatConversation>>(emptyList())
    val conversations: StateFlow<List<ChatConversation>> = _conversations.asStateFlow()

    private val _messagesByConv = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    val messagesByConv: StateFlow<Map<String, List<ChatMessage>>> = _messagesByConv.asStateFlow()

    private val _convMetaById = MutableStateFlow<Map<String, ConversationMetaState>>(emptyMap())
    val convMetaById: StateFlow<Map<String, ConversationMetaState>> = _convMetaById.asStateFlow()

    private val _sendingMessageIds = MutableStateFlow<Set<String>>(emptySet())
    val sendingMessageIds: StateFlow<Set<String>> = _sendingMessageIds.asStateFlow()

    @Volatile
    var isAppInForeground: Boolean = false

    @Volatile
    var activeVisibleConversationId: String? = null

    private val _listeningBoxes = MutableStateFlow<List<ListeningBox>>(emptyList())
    val listeningBoxes: StateFlow<List<ListeningBox>> = _listeningBoxes.asStateFlow()

    private val _syncRooms = MutableStateFlow<Map<String, SyncPlaybackState>>(emptyMap())
    val syncRooms: StateFlow<Map<String, SyncPlaybackState>> = _syncRooms.asStateFlow()

    private val _activeSyncRoomId = MutableStateFlow<String?>(null)
    val activeSyncRoomId: StateFlow<String?> = _activeSyncRoomId.asStateFlow()

    private val _friendshipsByUser = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val friendshipsByUser: StateFlow<Map<String, Set<String>>> = _friendshipsByUser.asStateFlow()

    private val _blockedByUser = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val blockedByUser: StateFlow<Map<String, Set<String>>> = _blockedByUser.asStateFlow()

    private val _outgoingFriendRequests = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val outgoingFriendRequests: StateFlow<Map<String, Set<String>>> = _outgoingFriendRequests.asStateFlow()

    private val _incomingFriendRequests = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val incomingFriendRequests: StateFlow<Map<String, Set<String>>> = _incomingFriendRequests.asStateFlow()

    private val _notifications = MutableStateFlow<List<AppNotification>>(emptyList())
    val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

    // Bộ nhớ cache nội bộ
    private val knownUsersByUid = mutableMapOf<String, UserProfile>()
    private val seededFriendUsers = mutableSetOf<String>()
    private val syncRoomToBoxId = mutableMapOf<String, String>()

    // Listener quản lý vòng đời Firebase
    private val attachedListeners = mutableListOf<Pair<DatabaseReference, ValueEventListener>>()
    private val keptSyncedRefs = mutableListOf<DatabaseReference>()
    private val messageListeners = mutableMapOf<String, Pair<DatabaseReference, ValueEventListener>>()
    private val convMetaListeners = mutableMapOf<String, Pair<DatabaseReference, ValueEventListener>>()
    private val lastDeliveredWritten = mutableMapOf<String, Long>()
    private val lastSeenWritten = mutableMapOf<String, Long>()
    private val lastTypingStateSent = mutableMapOf<String, Pair<Boolean, Long>>()
    private val syncRoomListeners = mutableMapOf<String, Pair<DatabaseReference, ValueEventListener>>()
    private val confirmedConversations = mutableSetOf<String>()
    private val seededMessageConvs = mutableSetOf<String>()
    private val seenMessageIds = mutableSetOf<String>()
    private var seededNotificationsLoaded = false
    private val seenNotificationIds = mutableSetOf<String>()
    private var seededPostsLoaded = false
    private var seededFriendshipsLoaded = false
    private var previousMyFriends: Set<String> = emptySet()
    private val commentNotifiedUids = mutableMapOf<String, Set<String>>()
    private val clearedBeforeByConv = mutableMapOf<String, Long>()
    private val hiddenConversations = mutableSetOf<String>()
    private val processedInviteIds = mutableSetOf<String>()

    // Raw snapshots để rehydrate khi /users cập nhật tên/avatar mới
    private var lastPostsSnapshot: DataSnapshot? = null
    private var lastUserConvsSnapshot: DataSnapshot? = null
    private val lastMessageSnapshots = mutableMapOf<String, DataSnapshot>()
    private var lastBoxesSnapshot: DataSnapshot? = null
    private var lastNotifsSnapshot: DataSnapshot? = null

    init {
        if (hasFirebase) {
            observeFirebaseClockOffset()
        }
        seedDemoData()
    }

    private fun reportSyncError(actionLabel: String, error: Throwable?) {
        val raw = error?.message.orEmpty()
        val isPermission = raw.contains("Permission denied", ignoreCase = true)
        val now = System.currentTimeMillis()
        if (isPermission && now - lastPermissionWarningMs < 4000L) return
        if (isPermission) lastPermissionWarningMs = now
        val userMsg = if (isPermission) {
            "Firebase chặn quyền $actionLabel — hãy vào Realtime Database → Rules và bấm Publish bộ rule mới!"
        } else {
            "Lỗi đồng bộ $actionLabel: ${raw.ifBlank { "Không thể kết nối Firebase" }}"
        }
        onSyncErrorListener?.invoke(userMsg)
    }

    private fun reportDbError(actionLabel: String, error: DatabaseError) {
        if (error.code == DatabaseError.PERMISSION_DENIED) {
            val now = System.currentTimeMillis()
            if (now - lastPermissionWarningMs < 4000L) return
            lastPermissionWarningMs = now
            onSyncErrorListener?.invoke(
                "Firebase chặn quyền đọc $actionLabel — hãy kiểm tra & Publish lại Rules trên Firebase Console!"
            )
        }
    }

    private fun publicAvatarOrBlank(url: String): String =
        if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
            url
        } else {
            ""
        }

    private fun observeFirebaseClockOffset() {
        try {
            val offsetRef = db?.getReference(".info/serverTimeOffset") ?: return
            offsetRef.addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val offset = (snapshot.value as? Number)?.toLong() ?: 0L
                    _serverClockOffsetMs.value = offset
                }

                override fun onCancelled(error: DatabaseError) = Unit
            })
        } catch (_: Exception) {
        }
    }

    private fun persistDemoIfNeeded() {
        if (isCloudMode) return
        val snapshot = LocalDemoSnapshot(
            posts = _posts.value,
            conversations = _conversations.value,
            messagesByConv = _messagesByConv.value,
            listeningBoxes = _listeningBoxes.value,
            friendshipsByUser = _friendshipsByUser.value.mapValues { it.value.toList() },
            blockedByUser = _blockedByUser.value.mapValues { it.value.toList() },
            outgoingFriendRequests = _outgoingFriendRequests.value.mapValues { it.value.toList() },
            incomingFriendRequests = _incomingFriendRequests.value.mapValues { it.value.toList() },
            notifications = _notifications.value,
            usersByUid = knownUsersByUid.toMap(),
            clearedBeforeByConv = clearedBeforeByConv.toMap()
        )
        LocalStateStorage.saveDemoSnapshotAsync(appContext, snapshot)
    }

    private fun seedDemoData() {
        knownUsersByUid.clear()
        listOf(userLanAnh, userHoangNam, userThaoVy, userQuocanh).forEach {
            knownUsersByUid[it.uid] = it
        }
        seededFriendUsers.clear()
        seededFriendUsers.addAll(knownUsersByUid.keys)
        _allUsers.value = listOf(userLanAnh, userHoangNam, userThaoVy, userQuocanh)

        _posts.value = listOf(
            FeedPost(
                id = "post_1",
                author = userLanAnh,
                text = "Đêm Hà Nội se lạnh, mở một chút Lofi trên YouTube Music rồi ngắm phố phường. Ai đang thức nghe chung không? ✨🎧",
                imageUrls = listOf(
                    "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=900",
                    "https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=900"
                ),
                attachedTrack = sampleTrackLofi,
                likedByUids = listOf(userHoangNam.uid, userThaoVy.uid),
                comments = listOf(
                    PostComment(
                        id = "c_1",
                        postId = "post_1",
                        author = userHoangNam,
                        text = "Beat này nghe tập trung code cực kỳ luôn!",
                        createdAtEpochMs = System.currentTimeMillis() - 900_000L
                    ),
                    PostComment(
                        id = "c_1_r1",
                        postId = "post_1",
                        author = userLanAnh,
                        text = "Đúng rồi, bật thêm chế độ lặp lại nữa là hết sảy!",
                        createdAtEpochMs = System.currentTimeMillis() - 600_000L,
                        parentCommentId = "c_1",
                        replyToName = userHoangNam.displayName
                    )
                ),
                shareCount = 5,
                createdAtEpochMs = System.currentTimeMillis() - 1_800_000L
            ),
            FeedPost(
                id = "post_2",
                author = userHoangNam,
                text = "Góc làm việc cuối tuần. Mình vừa tạo một Ô nghe nhạc bên tab Kết nối, mọi người ghé vào nghe chung cho vui nhé!",
                imageUrls = listOf(
                    "https://images.unsplash.com/photo-1498050108023-c5249f4df085?w=900"
                ),
                attachedTrack = sampleTrackSynth,
                likedByUids = listOf(userLanAnh.uid),
                comments = emptyList(),
                shareCount = 2,
                createdAtEpochMs = System.currentTimeMillis() - 7_200_000L
            ),
            FeedPost(
                id = "post_3",
                author = userThaoVy,
                text = "Âm nhạc luôn là cách nhanh nhất để hai người lạ hiểu được tâm trạng của nhau mà không cần nói một lời nào.",
                imageUrls = emptyList(),
                attachedTrack = sampleTrackJazz,
                likedByUids = listOf(userLanAnh.uid, userHoangNam.uid, userQuocanh.uid),
                comments = emptyList(),
                shareCount = 9,
                createdAtEpochMs = System.currentTimeMillis() - 14_400_000L
            )
        )

        _conversations.value = listOf(
            ChatConversation(
                id = "conv_lananh",
                partner = userLanAnh,
                lastMessagePreview = "🎧 Đang đồng bộ: lofi hip hop radio",
                lastUpdatedEpochMs = System.currentTimeMillis() - 120_000L,
                unreadCount = 1,
                syncRoomId = "sync_conv_lananh"
            ),
            ChatConversation(
                id = "conv_hoangnam",
                partner = userHoangNam,
                lastMessagePreview = "Gửi link YT Music bài mới đi bro!",
                lastUpdatedEpochMs = System.currentTimeMillis() - 3_600_000L,
                unreadCount = 0,
                syncRoomId = "sync_conv_hoangnam"
            ),
            ChatConversation(
                id = "conv_thaovy",
                partner = userThaoVy,
                lastMessagePreview = "Đã gửi một ảnh GIF",
                lastUpdatedEpochMs = System.currentTimeMillis() - 18_000_000L,
                unreadCount = 0,
                syncRoomId = "sync_conv_thaovy"
            )
        )

        _messagesByConv.value = mapOf(
            "conv_lananh" to listOf(
                ChatMessage(
                    id = "m_1",
                    conversationId = "conv_lananh",
                    sender = userLanAnh,
                    type = MessageType.TEXT,
                    text = "Chào bạn! Tối nay nghe chung list YouTube Music này với mình không?",
                    createdAtEpochMs = System.currentTimeMillis() - 600_000L
                ),
                ChatMessage(
                    id = "m_2",
                    conversationId = "conv_lananh",
                    sender = userLanAnh,
                    type = MessageType.STICKER,
                    stickerEmoji = "🎧",
                    stickerLabel = "Đang phiêu",
                    createdAtEpochMs = System.currentTimeMillis() - 540_000L
                ),
                ChatMessage(
                    id = "m_3",
                    conversationId = "conv_lananh",
                    sender = userLanAnh,
                    type = MessageType.MUSIC_SYNC,
                    text = "Đã bật đồng bộ nhạc trực tiếp",
                    attachedTrack = sampleTrackLofi,
                    createdAtEpochMs = System.currentTimeMillis() - 120_000L
                )
            ),
            "conv_hoangnam" to listOf(
                ChatMessage(
                    id = "m_4",
                    conversationId = "conv_hoangnam",
                    sender = userHoangNam,
                    type = MessageType.TEXT,
                    text = "Gửi link YT Music bài mới đi bro!",
                    createdAtEpochMs = System.currentTimeMillis() - 3_600_000L
                )
            ),
            "conv_thaovy" to listOf(
                ChatMessage(
                    id = "m_5",
                    conversationId = "conv_thaovy",
                    sender = userThaoVy,
                    type = MessageType.GIF,
                    mediaUrl = MediaCatalog.trendingGifs.first().url,
                    text = "Mèo nghe nhạc gật gù",
                    createdAtEpochMs = System.currentTimeMillis() - 18_000_000L
                )
            )
        )

        _listeningBoxes.value = listOf(
            ListeningBox(
                id = "box_1",
                host = userLanAnh,
                guest = null,
                track = sampleTrackLofi,
                vibeTag = "Lofi học bài",
                inviteNote = "Tìm một bạn lạ cùng học bài & chạy deadline tối nay 📚",
                syncRoomId = "sync_box_1",
                createdAtEpochMs = System.currentTimeMillis() - 300_000L
            ),
            ListeningBox(
                id = "box_2",
                host = userHoangNam,
                guest = null,
                track = sampleTrackIndie,
                vibeTag = "Indie Việt",
                inviteNote = "Fan của Vũ. vào nghe cùng mình nhé!",
                syncRoomId = "sync_box_2",
                createdAtEpochMs = System.currentTimeMillis() - 650_000L
            ),
            ListeningBox(
                id = "box_3",
                host = userThaoVy,
                guest = userQuocanh,
                track = sampleTrackJazz,
                vibeTag = "Chill đêm khuya",
                inviteNote = "Jazz piano nhẹ nhàng thư giãn đầu óc ☕",
                syncRoomId = "sync_box_3",
                createdAtEpochMs = System.currentTimeMillis() - 1_200_000L
            ),
            ListeningBox(
                id = "box_4",
                host = userQuocanh,
                guest = null,
                track = sampleTrackSynth,
                vibeTag = "US-UK",
                inviteNote = "Synthwave xuyên màn đêm 🌌 Bấm vào nghe cùng!",
                syncRoomId = "sync_box_4",
                createdAtEpochMs = System.currentTimeMillis() - 2_400_000L
            )
        )

        _syncRooms.value = mapOf(
            "sync_conv_lananh" to SyncPlaybackState(
                roomId = "sync_conv_lananh",
                roomLabel = "Trò chuyện cùng Lan Anh",
                currentTrack = sampleTrackLofi,
                queue = listOf(sampleTrackLofi, sampleTrackIndie),
                isPlaying = true,
                positionSeconds = 18f,
                lastUpdatedEpochMs = System.currentTimeMillis(),
                updatedByUid = userLanAnh.uid,
                listenerProfiles = listOf(userLanAnh)
            ),
            "sync_box_1" to SyncPlaybackState(
                roomId = "sync_box_1",
                roomLabel = "Ô nghe nhạc • Lan Anh",
                currentTrack = sampleTrackLofi,
                queue = listOf(sampleTrackLofi),
                isPlaying = true,
                positionSeconds = 42f,
                lastUpdatedEpochMs = System.currentTimeMillis(),
                updatedByUid = userLanAnh.uid,
                listenerProfiles = listOf(userLanAnh)
            ),
            "sync_box_2" to SyncPlaybackState(
                roomId = "sync_box_2",
                roomLabel = "Ô nghe nhạc • Hoàng Nam",
                currentTrack = sampleTrackIndie,
                queue = listOf(sampleTrackIndie),
                isPlaying = true,
                positionSeconds = 65f,
                lastUpdatedEpochMs = System.currentTimeMillis(),
                updatedByUid = userHoangNam.uid,
                listenerProfiles = listOf(userHoangNam)
            ),
            "sync_box_3" to SyncPlaybackState(
                roomId = "sync_box_3",
                roomLabel = "Ô nghe nhạc • Thảo Vy & Quốc Anh",
                currentTrack = sampleTrackJazz,
                queue = listOf(sampleTrackJazz),
                isPlaying = true,
                positionSeconds = 95f,
                lastUpdatedEpochMs = System.currentTimeMillis(),
                updatedByUid = userThaoVy.uid,
                listenerProfiles = listOf(userThaoVy, userQuocanh)
            ),
            "sync_box_4" to SyncPlaybackState(
                roomId = "sync_box_4",
                roomLabel = "Ô nghe nhạc • Quốc Anh",
                currentTrack = sampleTrackSynth,
                queue = listOf(sampleTrackSynth),
                isPlaying = true,
                positionSeconds = 12f,
                lastUpdatedEpochMs = System.currentTimeMillis(),
                updatedByUid = userQuocanh.uid,
                listenerProfiles = listOf(userQuocanh)
            )
        )

        _friendshipsByUser.value = mapOf(
            userLanAnh.uid to setOf(userHoangNam.uid, userThaoVy.uid, userQuocanh.uid),
            userHoangNam.uid to setOf(userLanAnh.uid, userThaoVy.uid, userQuocanh.uid),
            userThaoVy.uid to setOf(userLanAnh.uid, userHoangNam.uid, userQuocanh.uid),
            userQuocanh.uid to setOf(userLanAnh.uid, userHoangNam.uid, userThaoVy.uid)
        )
        _blockedByUser.value = emptyMap()
        _outgoingFriendRequests.value = emptyMap()
        _incomingFriendRequests.value = emptyMap()
        _notifications.value = listOf(
            AppNotification(
                id = "notif_seed_1",
                type = NotificationType.POST_LIKE,
                actor = userHoangNam,
                targetPostId = "post_1",
                previewText = "Đêm Hà Nội se lạnh, mở một chút Lofi trên YouTube Music...",
                previewImageUrl = "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=400",
                isRead = false,
                createdAtEpochMs = System.currentTimeMillis() - 420_000L
            ),
            AppNotification(
                id = "notif_seed_2",
                type = NotificationType.PHOTO_LIKE,
                actor = userThaoVy,
                targetPostId = "post_1",
                previewText = "Ảnh trong bài viết đêm Hà Nội",
                previewImageUrl = "https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=900",
                isRead = false,
                createdAtEpochMs = System.currentTimeMillis() - 960_000L
            ),
            AppNotification(
                id = "notif_seed_3",
                type = NotificationType.COMMENT,
                actor = userLanAnh,
                targetPostId = "post_1",
                previewText = "Đúng rồi, bật thêm chế độ lặp lại nữa là hết sảy!",
                previewImageUrl = "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=400",
                isRead = true,
                createdAtEpochMs = System.currentTimeMillis() - 2_400_000L
            ),
            AppNotification(
                id = "notif_seed_4",
                type = NotificationType.POST_SHARE,
                actor = userQuocanh,
                targetPostId = "post_2",
                previewText = "Góc làm việc cuối tuần. Mình vừa tạo một Ô nghe nhạc...",
                previewImageUrl = "https://images.unsplash.com/photo-1498050108023-c5249f4df085?w=400",
                isRead = true,
                createdAtEpochMs = System.currentTimeMillis() - 5_400_000L
            )
        )
    }

    private fun clearAllDataForCloud() {
        knownUsersByUid.clear()
        seededFriendUsers.clear()
        syncRoomToBoxId.clear()
        confirmedConversations.clear()
        seededMessageConvs.clear()
        seenMessageIds.clear()
        seededNotificationsLoaded = false
        seenNotificationIds.clear()
        seededPostsLoaded = false
        seededFriendshipsLoaded = false
        previousMyFriends = emptySet()
        commentNotifiedUids.clear()
        clearedBeforeByConv.clear()
        hiddenConversations.clear()
        processedInviteIds.clear()
        lastDeliveredWritten.clear()
        lastSeenWritten.clear()
        lastTypingStateSent.clear()
        _convMetaById.value = emptyMap()
        _sendingMessageIds.value = emptySet()
        lastPostsSnapshot = null
        lastUserConvsSnapshot = null
        lastMessageSnapshots.clear()
        lastBoxesSnapshot = null
        lastNotifsSnapshot = null

        _allUsers.value = emptyList()
        _posts.value = emptyList()
        _conversations.value = emptyList()
        _messagesByConv.value = emptyMap()
        _listeningBoxes.value = emptyList()
        _syncRooms.value = emptyMap()
        _activeSyncRoomId.value = null
        _friendshipsByUser.value = emptyMap()
        _blockedByUser.value = emptyMap()
        _outgoingFriendRequests.value = emptyMap()
        _incomingFriendRequests.value = emptyMap()
        _notifications.value = emptyList()
    }

    fun attachDemoSession(user: UserProfile): UserProfile {
        detachCloudSession(null)
        isCloudMode = false
        cloudUid = user.uid
        val saved = LocalStateStorage.loadDemoSnapshot(appContext)
        if (saved != null && saved.posts.isNotEmpty()) {
            knownUsersByUid.clear()
            knownUsersByUid.putAll(saved.usersByUid)
            clearedBeforeByConv.clear()
            clearedBeforeByConv.putAll(saved.clearedBeforeByConv)
            _allUsers.value = knownUsersByUid.values.sortedBy { SearchUtils.normalizeForSearch(it.displayName) }
            _posts.value = saved.posts.sortedByDescending { it.sharedAtEpochMs ?: it.createdAtEpochMs }
            _conversations.value = saved.conversations.sortedByDescending { it.lastUpdatedEpochMs }
            _messagesByConv.value = saved.messagesByConv
            _listeningBoxes.value = saved.listeningBoxes
            _friendshipsByUser.value = saved.friendshipsByUser.mapValues { it.value.toSet() }
            _blockedByUser.value = saved.blockedByUser.mapValues { it.value.toSet() }
            _outgoingFriendRequests.value = saved.outgoingFriendRequests.mapValues { it.value.toSet() }
            _incomingFriendRequests.value = saved.incomingFriendRequests.mapValues { it.value.toSet() }
            _notifications.value = saved.notifications
            seededFriendUsers.clear()
            seededFriendUsers.addAll(knownUsersByUid.keys)
            val savedMe = knownUsersByUid[user.uid]?.copy(email = user.email, isOnline = true) ?: user
            knownUsersByUid[savedMe.uid] = savedMe.copy(email = "")
            ensureInitialFriendsFor(savedMe)
            return savedMe
        } else {
            seedDemoData()
            ensureInitialFriendsFor(user)
            persistDemoIfNeeded()
            return user
        }
    }

    /**
     * Bật đồng bộ Firebase Realtime Database 2 chiều cho tài khoản Google thật.
     * Toàn bộ dữ liệu mẫu sẽ được xoá sạch để chỉ hiển thị người dùng & bài viết thật.
     */
    fun attachCloudSession(user: UserProfile) {
        val database = db ?: return
        detachCloudSession(null)
        isCloudMode = true
        cloudUid = user.uid
        cloudSessionStartMs = System.currentTimeMillis() + _serverClockOffsetMs.value
        clearAllDataForCloud()

        val safeMe = user.copy(email = "")
        knownUsersByUid[safeMe.uid] = safeMe
        _allUsers.value = listOf(safeMe)
        LocalStateStorage.saveCachedCloudProfile(appContext, safeMe)
        clearedBeforeByConv.putAll(LocalStateStorage.loadChatClearedBeforeMap(appContext, safeMe.uid))

        // Dọn dẹp dự phòng các tệp nhạc & media trung chuyển quá hạn (nhạc 24h, GIF/ảnh/sticker 7 ngày)
        SharedAudioCloudSync.cleanupExpiredOwnedUploads(appContext)
        SharedMediaCloudSync.cleanupExpiredOwnedUploads(appContext)

        // Cập nhật trạng thái Online & mốc thời gian ngoại tuyến (lastSeenEpochMs)
        val connectedRef = database.getReference(".info/connected")
        val onlineRef = database.getReference("users/${user.uid}/isOnline")
        val lastSeenRef = database.getReference("users/${user.uid}/lastSeenEpochMs")
        addTrackedListener(connectedRef, object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val connected = snapshot.getValue(Boolean::class.java) ?: false
                if (connected) {
                    try {
                        onlineRef.onDisconnect().setValue(false)
                        lastSeenRef.onDisconnect().setValue(ServerValue.TIMESTAMP)
                        onlineRef.setValue(true)
                        lastSeenRef.setValue(ServerValue.TIMESTAMP)
                    } catch (_: Exception) {
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) = Unit
        })

        // 1. Users
        val usersRef = database.getReference("users")
        keepSynced(usersRef)
        addTrackedListener(usersRef, object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val parsed = mutableListOf<UserProfile>()
                knownUsersByUid.clear()
                for (child in snapshot.children) {
                    val u = parseUserSnapshot(child) ?: continue
                    knownUsersByUid[u.uid] = u
                    parsed.add(u)
                }
                if (safeMe.uid !in knownUsersByUid) {
                    knownUsersByUid[safeMe.uid] = safeMe
                    parsed.add(safeMe)
                }
                _allUsers.value = parsed.sortedBy { SearchUtils.normalizeForSearch(it.displayName) }
                rehydrateAllFromUsers()
            }

            override fun onCancelled(error: DatabaseError) {
                reportDbError("danh sách người dùng", error)
            }
        })

        // 2. Posts (bài đăng, lượt thích, bình luận, chia sẻ)
        val postsRef = database.getReference("posts")
        keepSynced(postsRef)
        addTrackedListener(postsRef, object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                lastPostsSnapshot = snapshot
                applyPostsSnapshot(snapshot)
            }

            override fun onCancelled(error: DatabaseError) {
                reportDbError("bảng tin", error)
            }
        })

        // 3. Conversations list của riêng tài khoản hiện tại
        val userConvsRef = database.getReference("user_conversations/${user.uid}")
        keepSynced(userConvsRef)
        addTrackedListener(userConvsRef, object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                lastUserConvsSnapshot = snapshot
                applyUserConversationsSnapshot(snapshot)
            }

            override fun onCancelled(error: DatabaseError) {
                reportDbError("cuộc trò chuyện", error)
            }
        })

        // 4. Listening Boxes
        val boxesRef = database.getReference("listening_boxes")
        keepSynced(boxesRef)
        addTrackedListener(boxesRef, object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                lastBoxesSnapshot = snapshot
                applyListeningBoxesSnapshot(snapshot)
            }

            override fun onCancelled(error: DatabaseError) {
                reportDbError("ô nghe nhạc", error)
            }
        })

        // 5. Friendships
        val friendshipsRef = database.getReference("friendships")
        keepSynced(friendshipsRef)
        addTrackedListener(friendshipsRef, object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val map = mutableMapOf<String, Set<String>>()
                for (userSnap in snapshot.children) {
                    val uid = userSnap.key ?: continue
                    val friends = userSnap.children.mapNotNull { c ->
                        if (c.getValue(Boolean::class.java) == true) c.key else null
                    }.toSet()
                    if (friends.isNotEmpty()) map[uid] = friends
                }
                val myFriends = map[user.uid].orEmpty()
                val removedFriends = if (seededFriendshipsLoaded) previousMyFriends - myFriends else emptySet()
                previousMyFriends = myFriends
                seededFriendshipsLoaded = true
                _friendshipsByUser.value = map
                pruneStaleFriendNotifications(myFriends, removedFriends)
            }

            override fun onCancelled(error: DatabaseError) = Unit
        })

        // 6. Incoming friend requests
        val incomingReqRef = database.getReference("friend_requests/${user.uid}")
        keepSynced(incomingReqRef)
        addTrackedListener(incomingReqRef, object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val incoming = snapshot.children.mapNotNull { c ->
                    if (c.getValue(Boolean::class.java) == true) c.key else null
                }.toSet()
                _incomingFriendRequests.update { it + (user.uid to incoming) }
            }

            override fun onCancelled(error: DatabaseError) = Unit
        })

        // 7. Outgoing friend requests
        val outgoingReqRef = database.getReference("outgoing_friend_requests/${user.uid}")
        keepSynced(outgoingReqRef)
        addTrackedListener(outgoingReqRef, object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val outgoing = snapshot.children.mapNotNull { c ->
                    if (c.getValue(Boolean::class.java) == true) c.key else null
                }.toSet()
                _outgoingFriendRequests.update { it + (user.uid to outgoing) }
            }

            override fun onCancelled(error: DatabaseError) = Unit
        })

        // 8. Blocks
        val blocksRef = database.getReference("blocks/${user.uid}")
        keepSynced(blocksRef)
        addTrackedListener(blocksRef, object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val blocked = snapshot.children.mapNotNull { c ->
                    if (c.getValue(Boolean::class.java) == true) c.key else null
                }.toSet()
                _blockedByUser.update { it + (user.uid to blocked) }
            }

            override fun onCancelled(error: DatabaseError) = Unit
        })

        // 9. Notifications
        val notifsRef = database.getReference("notifications/${user.uid}")
        keepSynced(notifsRef)
        addTrackedListener(notifsRef, object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                lastNotifsSnapshot = snapshot
                applyNotificationsSnapshot(snapshot, isInitialBatch = !seededNotificationsLoaded)
                seededNotificationsLoaded = true
            }

            override fun onCancelled(error: DatabaseError) = Unit
        })
    }

    private fun keepSynced(ref: DatabaseReference) {
        try {
            ref.keepSynced(true)
            keptSyncedRefs.add(ref)
        } catch (_: Exception) {
        }
    }

    fun detachCloudSession(signingOutUid: String?) {
        val database = db
        if (!signingOutUid.isNullOrBlank() && isCloudMode && database != null) {
            try {
                clearAllTypingStatus(signingOutUid)
                database.getReference("users/$signingOutUid/isOnline").setValue(false)
                database.getReference("users/$signingOutUid/lastSeenEpochMs").setValue(ServerValue.TIMESTAMP)
            } catch (_: Exception) {
            }
        }
        attachedListeners.forEach { (ref, listener) ->
            try {
                ref.removeEventListener(listener)
            } catch (_: Exception) {
            }
        }
        attachedListeners.clear()

        keptSyncedRefs.forEach { ref ->
            try {
                ref.keepSynced(false)
            } catch (_: Exception) {
            }
        }
        keptSyncedRefs.clear()

        messageListeners.values.forEach { (ref, listener) ->
            try {
                ref.removeEventListener(listener)
            } catch (_: Exception) {
            }
        }
        messageListeners.clear()

        syncRoomListeners.values.forEach { (ref, listener) ->
            try {
                ref.removeEventListener(listener)
            } catch (_: Exception) {
            }
        }
        syncRoomListeners.clear()

        convMetaListeners.values.forEach { (ref, listener) ->
            try {
                ref.removeEventListener(listener)
            } catch (_: Exception) {
            }
        }
        convMetaListeners.clear()

        isCloudMode = false
        cloudUid = ""
        confirmedConversations.clear()
        seededMessageConvs.clear()
        seenMessageIds.clear()
        seededNotificationsLoaded = false
        seenNotificationIds.clear()
        seededPostsLoaded = false
        seededFriendshipsLoaded = false
        previousMyFriends = emptySet()
        commentNotifiedUids.clear()
        clearedBeforeByConv.clear()
        hiddenConversations.clear()
        processedInviteIds.clear()
        lastDeliveredWritten.clear()
        lastSeenWritten.clear()
        lastTypingStateSent.clear()
        _convMetaById.value = emptyMap()
        _sendingMessageIds.value = emptySet()
    }

    private fun addTrackedListener(ref: DatabaseReference, listener: ValueEventListener) {
        ref.addValueEventListener(listener)
        attachedListeners.add(ref to listener)
    }

    fun markUserPresence(uid: String, isOnline: Boolean) {
        if (!isCloudMode || uid.isBlank()) return
        try {
            val database = db ?: return
            database.getReference("users/$uid/isOnline").setValue(isOnline)
            database.getReference("users/$uid/lastSeenEpochMs").setValue(ServerValue.TIMESTAMP)
        } catch (_: Exception) {
        }
    }

    private fun ensureConversationMetaListener(convId: String) {
        val database = db ?: return
        if (!isCloudMode || convId.isBlank() || convId in convMetaListeners) return
        val ref = database.getReference("conversations/$convId")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) return
                val typingMap = mutableMapOf<String, Boolean>()
                for (c in snapshot.child("typing").children) {
                    val uid = c.key ?: continue
                    if (c.getValue(Boolean::class.java) == true) typingMap[uid] = true
                }
                val deliveredMap = mutableMapOf<String, Long>()
                for (c in snapshot.child("deliveredAt").children) {
                    val uid = c.key ?: continue
                    val ts = (c.value as? Number)?.toLong() ?: continue
                    if (ts > 0L) deliveredMap[uid] = ts
                }
                val seenMap = mutableMapOf<String, Long>()
                for (c in snapshot.child("seenAt").children) {
                    val uid = c.key ?: continue
                    val ts = (c.value as? Number)?.toLong() ?: continue
                    if (ts > 0L) seenMap[uid] = ts
                }
                val nicknamesMap = mutableMapOf<String, String>()
                for (c in snapshot.child("nicknames").children) {
                    val uid = c.key ?: continue
                    val nick = c.getValue(String::class.java)?.trim().orEmpty()
                    if (nick.isNotBlank()) nicknamesMap[uid] = nick
                }
                val themeColorHex = (snapshot.child("themeColorHex").value as? Number)?.toLong() ?: 0L
                val groupName = snapshot.child("groupName").getValue(String::class.java).orEmpty()
                val adminUid = snapshot.child("adminUid").getValue(String::class.java).orEmpty()
                val memberUids = snapshot.child("participants").children.mapNotNull { c ->
                    if (c.getValue(Boolean::class.java) == true) c.key else null
                }

                val nextMeta = ConversationMetaState(
                    typingByUid = typingMap,
                    deliveredAtByUid = deliveredMap,
                    seenAtByUid = seenMap,
                    nicknamesByUid = nicknamesMap,
                    themeColorHex = themeColorHex,
                    groupName = groupName,
                    memberUids = memberUids,
                    adminUid = adminUid
                )
                if (_convMetaById.value[convId] != nextMeta) {
                    _convMetaById.update { map ->
                        if (map[convId] == nextMeta) map else map + (convId to nextMeta)
                    }
                }

                // Chỉ phát lại danh sách _conversations nếu các thuộc tính hiển thị thực sự thay đổi
                // (tránh recompose toàn bộ 4 tab khi typing/deliveredAt/seenAt cập nhật)
                val currentConv = _conversations.value.find { it.id == convId }
                if (currentConv != null) {
                    val nextGroupName = if (currentConv.isGroup && groupName.isNotBlank()) groupName else currentConv.groupName
                    val nextMembers = if (memberUids.isNotEmpty()) memberUids else currentConv.memberUids
                    val nextAdmin = adminUid.ifBlank { currentConv.adminUid }
                    val convDisplayChanged = currentConv.nicknamesByUid != nicknamesMap ||
                        currentConv.themeColorHex != themeColorHex ||
                        currentConv.groupName != nextGroupName ||
                        currentConv.memberUids != nextMembers ||
                        currentConv.adminUid != nextAdmin
                    if (convDisplayChanged) {
                        _conversations.update { list ->
                            list.map { conv ->
                                if (conv.id != convId) conv
                                else conv.copy(
                                    nicknamesByUid = nicknamesMap,
                                    themeColorHex = themeColorHex,
                                    groupName = if (conv.isGroup && groupName.isNotBlank()) groupName else conv.groupName,
                                    memberUids = if (memberUids.isNotEmpty()) memberUids else conv.memberUids,
                                    adminUid = adminUid.ifBlank { conv.adminUid }
                                )
                            }
                        }
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        convMetaListeners[convId] = ref to listener
    }

    private fun updateDeliveredAtIfNeeded(convId: String, upToEpochMs: Long) {
        if (!isCloudMode || cloudUid.isBlank() || upToEpochMs <= 0L) return
        val prev = maxOf(
            lastDeliveredWritten[convId] ?: 0L,
            _convMetaById.value[convId]?.deliveredAtByUid?.get(cloudUid) ?: 0L
        )
        if (upToEpochMs <= prev) return
        lastDeliveredWritten[convId] = upToEpochMs
        _convMetaById.update { map ->
            val cur = map[convId] ?: ConversationMetaState()
            map + (convId to cur.copy(deliveredAtByUid = cur.deliveredAtByUid + (cloudUid to upToEpochMs)))
        }
        try {
            db?.getReference("conversations/$convId/deliveredAt/$cloudUid")?.setValue(upToEpochMs)
        } catch (_: Exception) {
        }
    }

    private fun updateSeenAtIfNeeded(convId: String, upToEpochMs: Long) {
        if (!isCloudMode || cloudUid.isBlank() || upToEpochMs <= 0L) return
        updateDeliveredAtIfNeeded(convId, upToEpochMs)
        val prev = maxOf(
            lastSeenWritten[convId] ?: 0L,
            _convMetaById.value[convId]?.seenAtByUid?.get(cloudUid) ?: 0L
        )
        if (upToEpochMs <= prev) return
        lastSeenWritten[convId] = upToEpochMs
        _convMetaById.update { map ->
            val cur = map[convId] ?: ConversationMetaState()
            map + (convId to cur.copy(seenAtByUid = cur.seenAtByUid + (cloudUid to upToEpochMs)))
        }
        try {
            db?.getReference("conversations/$convId/seenAt/$cloudUid")?.setValue(upToEpochMs)
        } catch (_: Exception) {
        }
    }

    fun setTypingStatus(conversationId: String, userUid: String, isTyping: Boolean) {
        if (conversationId.isBlank() || userUid.isBlank()) return
        val now = System.currentTimeMillis()
        val prev = lastTypingStateSent[conversationId]
        if (prev != null && prev.first == isTyping && (!isTyping || now - prev.second < 3500L)) {
            return
        }
        lastTypingStateSent[conversationId] = isTyping to now
        if (!isCloudMode) {
            _convMetaById.update { map ->
                val cur = map[conversationId] ?: ConversationMetaState()
                val nextTyping = if (isTyping) cur.typingByUid + (userUid to true) else cur.typingByUid - userUid
                map + (conversationId to cur.copy(typingByUid = nextTyping))
            }
            return
        }
        try {
            val typingRef = db?.getReference("conversations/$conversationId/typing/$userUid") ?: return
            if (isTyping) {
                typingRef.onDisconnect().removeValue()
                typingRef.setValue(true)
            } else {
                typingRef.removeValue()
            }
        } catch (_: Exception) {
        }
    }

    fun clearAllTypingStatus(userUid: String) {
        if (userUid.isBlank()) return
        val activeConvIds = lastTypingStateSent.filter { it.value.first }.keys.toList()
        activeConvIds.forEach { cId ->
            setTypingStatus(cId, userUid, false)
        }
    }

    private fun ensureMessageListener(convId: String) {
        val database = db ?: return
        if (!isCloudMode || convId in messageListeners) return
        val ref = database.getReference("messages/$convId")
        keepSynced(ref)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                lastMessageSnapshots[convId] = snapshot
                val isInitial = convId !in seededMessageConvs
                applyMessagesSnapshot(convId, snapshot, isInitialBatch = isInitial)
                seededMessageConvs.add(convId)
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        messageListeners[convId] = ref to listener
    }

    private fun ensureSyncRoomListener(roomId: String) {
        val database = db ?: return
        if (!isCloudMode || roomId.isBlank() || roomId in syncRoomListeners) return
        val ref = database.getReference("sync_rooms/$roomId")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    _syncRooms.update { rooms -> rooms - roomId }
                    return
                }
                val parsed = parseSyncRoomSnapshot(roomId, snapshot) ?: return
                val prev = _syncRooms.value[roomId]
                _syncRooms.update { rooms ->
                    val cur = rooms[roomId]
                    if (cur != null &&
                        cur.lastUpdatedEpochMs == parsed.lastUpdatedEpochMs &&
                        cur.isPlaying == parsed.isPlaying &&
                        cur.sessionActive == parsed.sessionActive &&
                        cur.pendingInviteId == parsed.pendingInviteId &&
                        cur.pendingInviteExpiresAtMs == parsed.pendingInviteExpiresAtMs &&
                        cur.listenerProfiles.size == parsed.listenerProfiles.size &&
                        cur.currentTrack?.videoId == parsed.currentTrack?.videoId &&
                        cur.currentTrack?.originalUrl == parsed.currentTrack?.originalUrl &&
                        cur.updatedByUid == parsed.updatedByUid
                    ) {
                        rooms
                    } else {
                        rooms + (roomId to parsed)
                    }
                }
                if (parsed.roomType == "CHAT_SHARED") {
                    val isParticipant = parsed.listenerProfiles.any { it.uid == cloudUid }
                    val justActivated = parsed.sessionActive &&
                        parsed.currentTrack != null &&
                        (prev == null || !prev.sessionActive) &&
                        isParticipant
                    if (justActivated && _activeSyncRoomId.value == null) {
                        _activeSyncRoomId.value = roomId
                    } else if (!parsed.sessionActive && prev?.sessionActive == true && _activeSyncRoomId.value == roomId) {
                        _activeSyncRoomId.value = null
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        ref.addValueEventListener(listener)
        syncRoomListeners[roomId] = ref to listener
    }

    // ================= CLOUD PROFILE & UNIQUE USERNAME =================

    suspend fun fetchCloudUserProfile(uid: String): Result<UserProfile?> {
        val database = db ?: return Result.failure(IllegalStateException("Chưa khởi tạo Firebase"))
        return try {
            val snap = database.getReference("users/$uid").get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                Result.success(parseUserSnapshot(snap))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun isUsernameAvailable(rawUsername: String, currentUid: String): Result<Boolean> {
        val normalized = SearchUtils.normalizeUsername(rawUsername)
        val validationError = SearchUtils.validateUsername(normalized)
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        val database = db ?: return Result.failure(IllegalStateException("Chưa khởi tạo Firebase"))
        return try {
            val snap = database.getReference("usernames/$normalized").get().await()
            val ownerUid = snap.getValue(String::class.java)
            Result.success(ownerUid.isNullOrBlank() || ownerUid == currentUid)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Lưu hồ sơ công khai lên Firebase RTDB (KHÔNG ghi email) và khoá username duy nhất tại /usernames/{username}.
     */
    suspend fun saveCloudUserProfile(
        profile: UserProfile,
        previousUsername: String = ""
    ): Result<UserProfile> {
        val database = db ?: return Result.failure(IllegalStateException("Chưa khởi tạo Firebase"))
        val cleanName = profile.displayName.trim()
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Vui lòng nhập tên hiển thị"))
        }
        val cleanUsername = SearchUtils.normalizeUsername(profile.username)
        val validationError = SearchUtils.validateUsername(cleanUsername)
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        val prevClean = SearchUtils.normalizeUsername(previousUsername)

        // 1. Giữ chỗ username tại /usernames/{cleanUsername} (Firebase Rule chặn trùng lặp ở server!)
        try {
            val unameRef = database.getReference("usernames/$cleanUsername")
            val existing = unameRef.get().await().getValue(String::class.java)
            if (!existing.isNullOrBlank() && existing != profile.uid) {
                return Result.failure(IllegalStateException("Username @$cleanUsername đã có người sử dụng!"))
            }
            unameRef.setValue(profile.uid).await()
        } catch (e: Exception) {
            val msg = e.message.orEmpty()
            return if (msg.contains("Permission denied", ignoreCase = true)) {
                Result.failure(
                    IllegalStateException("Không thể giữ username (có thể đã bị trùng hoặc chưa Publish bộ Firebase Rules mới).")
                )
            } else {
                Result.failure(e)
            }
        }

        // 2. Ghi hồ sơ công khai (TUYỆT ĐỐI KHÔNG đưa email vào /users/{uid})
        val publicProfile = profile.copy(
            displayName = cleanName,
            username = cleanUsername,
            email = "",
            bio = profile.bio.trim(),
            hometown = profile.hometown.trim(),
            birthDate = profile.birthDate.trim(),
            hobbies = profile.hobbies.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            isOnline = true
        )
        return try {
            val userMap = mapOf(
                "uid" to publicProfile.uid,
                "displayName" to publicProfile.displayName,
                "username" to publicProfile.username,
                "avatarUrl" to publicProfile.avatarUrl,
                "coverUrl" to publicProfile.coverUrl,
                "bio" to publicProfile.bio,
                "hometown" to publicProfile.hometown,
                "birthDate" to publicProfile.birthDate,
                "hobbies" to publicProfile.hobbies,
                "isOnline" to true,
                "nowListeningTitle" to (publicProfile.nowListeningTitle ?: ""),
                "updatedAtEpochMs" to System.currentTimeMillis()
            )
            database.getReference("users/${publicProfile.uid}").updateChildren(userMap).await()

            // Giải phóng username cũ nếu người dùng vừa đổi username
            if (prevClean.isNotBlank() && prevClean != cleanUsername) {
                try {
                    database.getReference("usernames/$prevClean").removeValue()
                } catch (_: Exception) {
                }
            }

            knownUsersByUid[publicProfile.uid] = publicProfile
            _allUsers.update { list ->
                (list.filterNot { it.uid == publicProfile.uid } + publicProfile)
                    .sortedBy { SearchUtils.normalizeForSearch(it.displayName) }
            }
            LocalStateStorage.saveCachedCloudProfile(appContext, publicProfile)
            Result.success(publicProfile.copy(email = profile.email))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ================= SNAPSHOT PARSING & REHYDRATION =================

    private fun rehydrateAllFromUsers() {
        lastPostsSnapshot?.let { applyPostsSnapshot(it) }
        lastUserConvsSnapshot?.let { applyUserConversationsSnapshot(it) }
        lastMessageSnapshots.forEach { (convId, snap) ->
            applyMessagesSnapshot(convId, snap, isInitialBatch = true)
        }
        lastBoxesSnapshot?.let { applyListeningBoxesSnapshot(it) }
        lastNotifsSnapshot?.let { applyNotificationsSnapshot(it, isInitialBatch = true) }
    }

    private fun resolveUser(
        uid: String,
        fallbackName: String = "",
        fallbackUsername: String = "",
        fallbackAvatar: String = ""
    ): UserProfile {
        if (uid.isBlank()) {
            return UserProfile(
                uid = "",
                displayName = fallbackName.ifBlank { "Người dùng Latte" },
                username = fallbackUsername,
                avatarUrl = fallbackAvatar
            )
        }
        knownUsersByUid[uid]?.let { return it }
        return UserProfile(
            uid = uid,
            displayName = fallbackName.ifBlank { "Người dùng Latte" },
            username = fallbackUsername,
            avatarUrl = fallbackAvatar.ifBlank { "https://i.pravatar.cc/200?u=$uid" },
            isOnline = false
        )
    }

    private fun parseUserSnapshot(snap: DataSnapshot): UserProfile? {
        val uid = snap.child("uid").getValue(String::class.java) ?: snap.key ?: return null
        val displayName = snap.child("displayName").getValue(String::class.java).orEmpty()
        val username = snap.child("username").getValue(String::class.java).orEmpty()
        val hobbies = snap.child("hobbies").children.mapNotNull { it.getValue(String::class.java) }
        val nowListening = snap.child("nowListeningTitle").getValue(String::class.java)?.takeIf { it.isNotBlank() }
        return UserProfile(
            uid = uid,
            displayName = displayName.ifBlank { "Người dùng Latte" },
            username = username,
            email = "", // Luôn ẩn email trên dữ liệu công khai
            avatarUrl = snap.child("avatarUrl").getValue(String::class.java)
                .orEmpty()
                .ifBlank { "https://i.pravatar.cc/200?u=$uid" },
            coverUrl = snap.child("coverUrl").getValue(String::class.java).orEmpty(),
            bio = snap.child("bio").getValue(String::class.java).orEmpty(),
            hometown = snap.child("hometown").getValue(String::class.java).orEmpty(),
            birthDate = snap.child("birthDate").getValue(String::class.java).orEmpty(),
            hobbies = hobbies,
            isOnline = snap.child("isOnline").getValue(Boolean::class.java) ?: false,
            lastSeenEpochMs = (snap.child("lastSeenEpochMs").value as? Number)?.toLong() ?: 0L,
            nowListeningTitle = nowListening
        )
    }

    private fun parseTrackSnapshot(snap: DataSnapshot): MusicTrack? {
        if (!snap.exists()) return null
        val videoId = snap.child("videoId").getValue(String::class.java).orEmpty()
        val originalUrl = snap.child("originalUrl").getValue(String::class.java).orEmpty()
        if (videoId.isBlank() && originalUrl.isBlank()) return null
        val sourceRaw = snap.child("sourceType").getValue(String::class.java).orEmpty()
        val sourceType = runCatching { MusicSourceType.valueOf(sourceRaw) }
            .getOrDefault(MusicSourceType.YOUTUBE_MUSIC)
        return MusicTrack(
            videoId = videoId,
            title = snap.child("title").getValue(String::class.java).orEmpty(),
            artist = snap.child("artist").getValue(String::class.java).orEmpty(),
            thumbnailUrl = snap.child("thumbnailUrl").getValue(String::class.java).orEmpty(),
            sourceType = sourceType,
            originalUrl = originalUrl,
            addedByUid = snap.child("addedByUid").getValue(String::class.java).orEmpty(),
            addedByName = snap.child("addedByName").getValue(String::class.java).orEmpty(),
            audioFormat = snap.child("audioFormat").getValue(String::class.java).orEmpty()
        )
    }

    private fun trackToMap(track: MusicTrack): Map<String, Any> = mapOf(
        "videoId" to track.videoId,
        "title" to track.title,
        "artist" to track.artist,
        "thumbnailUrl" to track.thumbnailUrl,
        "sourceType" to track.sourceType.name,
        "originalUrl" to track.originalUrl,
        "addedByUid" to track.addedByUid,
        "addedByName" to track.addedByName,
        "audioFormat" to track.audioFormat
    )

    private fun applyPostsSnapshot(snapshot: DataSnapshot) {
        val list = mutableListOf<FeedPost>()
        for (child in snapshot.children) {
            val id = child.child("id").getValue(String::class.java) ?: child.key ?: continue
            val authorUid = child.child("authorUid").getValue(String::class.java).orEmpty()
            val author = resolveUser(
                uid = authorUid,
                fallbackName = child.child("authorName").getValue(String::class.java).orEmpty(),
                fallbackUsername = child.child("authorUsername").getValue(String::class.java).orEmpty(),
                fallbackAvatar = child.child("authorAvatarUrl").getValue(String::class.java).orEmpty()
            )
            val imageUrls = child.child("imageUrls").children.mapNotNull { it.getValue(String::class.java) }
            val attachedTrack = parseTrackSnapshot(child.child("attachedTrack"))
            val likedBy = child.child("likedBy").children.mapNotNull { c ->
                if (c.getValue(Boolean::class.java) == true) c.key else null
            }
            val comments = child.child("comments").children.mapNotNull { c ->
                val cid = c.child("id").getValue(String::class.java) ?: c.key ?: return@mapNotNull null
                val cAuthorUid = c.child("authorUid").getValue(String::class.java).orEmpty()
                val cAuthor = resolveUser(
                    uid = cAuthorUid,
                    fallbackName = c.child("authorName").getValue(String::class.java).orEmpty(),
                    fallbackUsername = c.child("authorUsername").getValue(String::class.java).orEmpty(),
                    fallbackAvatar = c.child("authorAvatarUrl").getValue(String::class.java).orEmpty()
                )
                val cMentionedUids = c.child("mentionedUids").children.mapNotNull { it.getValue(String::class.java) }
                val cNotifiedUids = c.child("notifiedUids").children.mapNotNull { n ->
                    if (n.getValue(Boolean::class.java) == true) n.key else null
                }.toSet()
                if (cNotifiedUids.isNotEmpty()) {
                    commentNotifiedUids[cid] = cNotifiedUids
                }
                PostComment(
                    id = cid,
                    postId = id,
                    author = cAuthor,
                    text = c.child("text").getValue(String::class.java).orEmpty(),
                    createdAtEpochMs = (c.child("createdAtEpochMs").value as? Number)?.toLong() ?: 0L,
                    parentCommentId = c.child("parentCommentId").getValue(String::class.java)?.takeIf { it.isNotBlank() },
                    replyToName = c.child("replyToName").getValue(String::class.java)?.takeIf { it.isNotBlank() },
                    replyToUid = c.child("replyToUid").getValue(String::class.java)?.takeIf { it.isNotBlank() },
                    mentionedUids = cMentionedUids
                )
            }.sortedBy { it.createdAtEpochMs }

            val sharedByUid = child.child("sharedByUid").getValue(String::class.java).orEmpty()
            val sharedBy = if (sharedByUid.isNotBlank()) {
                resolveUser(
                    uid = sharedByUid,
                    fallbackName = child.child("sharedByName").getValue(String::class.java).orEmpty(),
                    fallbackUsername = child.child("sharedByUsername").getValue(String::class.java).orEmpty(),
                    fallbackAvatar = child.child("sharedByAvatarUrl").getValue(String::class.java).orEmpty()
                )
            } else null

            list.add(
                FeedPost(
                    id = id,
                    author = author,
                    text = child.child("text").getValue(String::class.java).orEmpty(),
                    imageUrls = imageUrls,
                    attachedTrack = attachedTrack,
                    likedByUids = likedBy,
                    comments = comments,
                    shareCount = (child.child("shareCount").value as? Number)?.toInt() ?: 0,
                    createdAtEpochMs = (child.child("createdAtEpochMs").value as? Number)?.toLong() ?: 0L,
                    sharedBy = sharedBy,
                    shareCaption = child.child("shareCaption").getValue(String::class.java).orEmpty(),
                    sharedAtEpochMs = (child.child("sharedAtEpochMs").value as? Number)?.toLong()
                )
            )
        }
        _posts.value = list.sortedByDescending { it.sharedAtEpochMs ?: it.createdAtEpochMs }
        seededPostsLoaded = true
        pruneStaleCommentNotifications()
    }

    private fun applyUserConversationsSnapshot(snapshot: DataSnapshot) {
        val convs = mutableListOf<ChatConversation>()
        val updatedCutoffs = mutableSetOf<String>()
        hiddenConversations.clear()
        for (child in snapshot.children) {
            val convId = child.child("convId").getValue(String::class.java) ?: child.key ?: continue
            val remoteCutoff = (child.child("clearedBeforeEpochMs").value as? Number)?.toLong() ?: 0L
            val localCutoff = clearedBeforeByConv[convId] ?: 0L
            if (remoteCutoff > localCutoff) {
                clearedBeforeByConv[convId] = remoteCutoff
                LocalStateStorage.saveChatClearedBefore(appContext, cloudUid, convId, remoteCutoff)
                updatedCutoffs.add(convId)
            }
            val isHidden = child.child("hidden").getValue(Boolean::class.java) ?: false
            if (isHidden) {
                hiddenConversations.add(convId)
                // Gỡ listener & xoá cache RAM của hội thoại đã xoá bên phía mình
                _messagesByConv.update { map -> map - convId }
                lastMessageSnapshots.remove(convId)
                seededMessageConvs.remove(convId)
                messageListeners.remove(convId)?.let { (ref, listener) ->
                    try {
                        ref.removeEventListener(listener)
                        ref.keepSynced(false)
                    } catch (_: Exception) {
                    }
                }
                convMetaListeners.remove(convId)?.let { (ref, listener) ->
                    try {
                        ref.removeEventListener(listener)
                    } catch (_: Exception) {
                    }
                }
                _convMetaById.update { it - convId }
                continue
            }
            val isGroup = child.child("isGroup").getValue(Boolean::class.java) ?: false
            val partnerUid = child.child("partnerUid").getValue(String::class.java).orEmpty()
            if (!isGroup && partnerUid.isBlank()) continue
            val groupName = child.child("groupName").getValue(String::class.java).orEmpty()
            val meta = _convMetaById.value[convId]
            val partner = if (isGroup) {
                UserProfile(uid = "", displayName = groupName.ifBlank { "Nhóm trò chuyện" })
            } else {
                resolveUser(uid = partnerUid)
            }
            val syncRoomId = child.child("syncRoomId").getValue(String::class.java)
                .orEmpty()
                .ifBlank { "sync_$convId" }
            val conv = ChatConversation(
                id = convId,
                partner = partner,
                lastMessagePreview = child.child("lastMessagePreview").getValue(String::class.java).orEmpty(),
                lastUpdatedEpochMs = (child.child("lastUpdatedEpochMs").value as? Number)?.toLong() ?: 0L,
                unreadCount = (child.child("unreadCount").value as? Number)?.toInt() ?: 0,
                syncRoomId = syncRoomId,
                isGroup = isGroup,
                groupName = meta?.groupName?.takeIf { it.isNotBlank() } ?: groupName,
                memberUids = meta?.memberUids.orEmpty(),
                adminUid = meta?.adminUid.orEmpty(),
                themeColorHex = meta?.themeColorHex ?: 0L,
                nicknamesByUid = meta?.nicknamesByUid.orEmpty()
            )
            convs.add(conv)
            confirmedConversations.add(convId)
            ensureMessageListener(convId)
            ensureConversationMetaListener(convId)
            ensureSyncRoomListener(syncRoomId)
        }
        _conversations.value = convs.sortedByDescending { it.lastUpdatedEpochMs }
        updatedCutoffs.forEach { cId ->
            lastMessageSnapshots[cId]?.let { snap ->
                applyMessagesSnapshot(cId, snap, isInitialBatch = true)
            }
        }
    }

    private fun applyMessagesSnapshot(convId: String, snapshot: DataSnapshot, isInitialBatch: Boolean) {
        if (convId in hiddenConversations) {
            _messagesByConv.update { map -> map - convId }
            return
        }
        val cutoff = clearedBeforeByConv[convId] ?: 0L
        val msgs = mutableListOf<ChatMessage>()
        val newlyArrived = mutableListOf<ChatMessage>()
        for (child in snapshot.children) {
            val msg = parseMessageSnapshot(convId, child) ?: continue
            if (cutoff > 0L && msg.createdAtEpochMs <= cutoff) continue
            if (!msg.visibleToUid.isNullOrBlank() && msg.visibleToUid != cloudUid) continue
            msgs.add(msg)
            if (isInitialBatch) {
                seenMessageIds.add(msg.id)
            } else if (msg.id !in seenMessageIds) {
                seenMessageIds.add(msg.id)
                val shouldNotify = msg.createdAtEpochMs >= cloudSessionStartMs - 5000L && (
                    (msg.sender.uid != cloudUid && msg.type != MessageType.SYSTEM) ||
                        (msg.type == MessageType.SYSTEM && msg.visibleToUid == cloudUid)
                    )
                if (shouldNotify) {
                    newlyArrived.add(msg)
                }
            }
        }
        val sorted = msgs.sortedBy { it.createdAtEpochMs }
        _messagesByConv.update { it + (convId to sorted) }

        // Tự động ghi nhận "Đã nhận" khi máy người nhận đồng bộ được tin nhắn của đối phương;
        // nếu đang mở đúng cuộc trò chuyện đó thì ghi nhận luôn "Đã xem"!
        val maxIncomingTs = sorted
            .filter { it.sender.uid != cloudUid && it.type != MessageType.SYSTEM }
            .maxOfOrNull { it.createdAtEpochMs } ?: 0L
        if (maxIncomingTs > 0L) {
            updateDeliveredAtIfNeeded(convId, maxIncomingTs)
            if (isAppInForeground && activeVisibleConversationId == convId) {
                updateSeenAtIfNeeded(convId, maxIncomingTs)
                if (newlyArrived.isNotEmpty()) {
                    try {
                        db?.getReference("user_conversations/$cloudUid/$convId/unreadCount")?.setValue(0)
                    } catch (_: Exception) {
                    }
                    _conversations.update { list ->
                        list.map { if (it.id == convId) it.copy(unreadCount = 0) else it }
                    }
                }
            }
        }

        if (newlyArrived.isNotEmpty()) {
            val conv = _conversations.value.find { it.id == convId }
            if (conv != null) {
                newlyArrived.forEach { incoming ->
                    onIncomingMessageListener?.invoke(conv, incoming)
                }
            }
        }
    }

    private fun parseMessageSnapshot(convId: String, child: DataSnapshot): ChatMessage? {
        val id = child.child("id").getValue(String::class.java) ?: child.key ?: return null
        val senderUid = child.child("senderUid").getValue(String::class.java).orEmpty()
        val sender = resolveUser(
            uid = senderUid,
            fallbackName = child.child("senderName").getValue(String::class.java).orEmpty(),
            fallbackUsername = child.child("senderUsername").getValue(String::class.java).orEmpty(),
            fallbackAvatar = child.child("senderAvatarUrl").getValue(String::class.java).orEmpty()
        )
        val typeRaw = child.child("type").getValue(String::class.java).orEmpty()
        val type = runCatching { MessageType.valueOf(typeRaw) }.getOrDefault(MessageType.TEXT)
        val reactions = mutableMapOf<String, String>()
        for (r in child.child("reactions").children) {
            val rKey = r.key ?: continue
            val rVal = r.getValue(String::class.java) ?: continue
            reactions[rKey] = rVal
        }
        return ChatMessage(
            id = id,
            conversationId = convId,
            sender = sender,
            type = type,
            text = child.child("text").getValue(String::class.java).orEmpty(),
            mediaUrl = child.child("mediaUrl").getValue(String::class.java).orEmpty(),
            stickerEmoji = child.child("stickerEmoji").getValue(String::class.java).orEmpty(),
            stickerLabel = child.child("stickerLabel").getValue(String::class.java).orEmpty(),
            attachedTrack = parseTrackSnapshot(child.child("attachedTrack")),
            reactions = reactions,
            isRecalled = child.child("isRecalled").getValue(Boolean::class.java) ?: false,
            visibleToUid = child.child("visibleToUid").getValue(String::class.java)?.takeIf { it.isNotBlank() },
            inviteId = child.child("inviteId").getValue(String::class.java)?.takeIf { it.isNotBlank() },
            inviteStatus = child.child("inviteStatus").getValue(String::class.java).orEmpty(),
            inviteExpiresAtEpochMs = (child.child("inviteExpiresAtEpochMs").value as? Number)?.toLong() ?: 0L,
            replyToMessageId = child.child("replyToMessageId").getValue(String::class.java)?.takeIf { it.isNotBlank() },
            replyToSenderUid = child.child("replyToSenderUid").getValue(String::class.java).orEmpty(),
            replyToSenderName = child.child("replyToSenderName").getValue(String::class.java).orEmpty(),
            replyToPreview = child.child("replyToPreview").getValue(String::class.java).orEmpty(),
            replyToType = child.child("replyToType").getValue(String::class.java).orEmpty(),
            createdAtEpochMs = (child.child("createdAtEpochMs").value as? Number)?.toLong() ?: 0L
        )
    }

    private fun applyListeningBoxesSnapshot(snapshot: DataSnapshot) {
        val boxes = mutableListOf<ListeningBox>()
        for (child in snapshot.children) {
            val id = child.child("id").getValue(String::class.java) ?: child.key ?: continue
            val hostUid = child.child("hostUid").getValue(String::class.java).orEmpty()
            val guestUid = child.child("guestUid").getValue(String::class.java).orEmpty()
            val host = resolveUser(
                uid = hostUid,
                fallbackName = child.child("hostName").getValue(String::class.java).orEmpty(),
                fallbackUsername = child.child("hostUsername").getValue(String::class.java).orEmpty(),
                fallbackAvatar = child.child("hostAvatarUrl").getValue(String::class.java).orEmpty()
            )
            val guest = if (guestUid.isNotBlank()) {
                resolveUser(
                    uid = guestUid,
                    fallbackName = child.child("guestName").getValue(String::class.java).orEmpty(),
                    fallbackUsername = child.child("guestUsername").getValue(String::class.java).orEmpty(),
                    fallbackAvatar = child.child("guestAvatarUrl").getValue(String::class.java).orEmpty()
                )
            } else null
            val track = parseTrackSnapshot(child.child("track")) ?: MusicTrack()
            val syncRoomId = child.child("syncRoomId").getValue(String::class.java)
                .orEmpty()
                .ifBlank { "sync_$id" }
            val emojis = child.child("floatingEmojis").children.mapNotNull { it.getValue(String::class.java) }.takeLast(12)
            val roomMsgs = child.child("roomMessages").children.mapNotNull { parseMessageSnapshot(id, it) }
                .sortedBy { it.createdAtEpochMs }

            boxes.add(
                ListeningBox(
                    id = id,
                    host = host,
                    guest = guest,
                    track = track,
                    vibeTag = child.child("vibeTag").getValue(String::class.java).orEmpty(),
                    inviteNote = child.child("inviteNote").getValue(String::class.java).orEmpty(),
                    syncRoomId = syncRoomId,
                    floatingEmojis = emojis,
                    roomMessages = roomMsgs,
                    createdAtEpochMs = (child.child("createdAtEpochMs").value as? Number)?.toLong() ?: 0L
                )
            )
            ensureSyncRoomListener(syncRoomId)
        }
        _listeningBoxes.value = boxes.sortedWith(
            compareBy<ListeningBox> { if (it.guest == null) 0 else 1 }
                .thenByDescending { it.createdAtEpochMs }
        )
    }

    private fun parseSyncRoomSnapshot(roomId: String, snap: DataSnapshot): SyncPlaybackState? {
        val track = parseTrackSnapshot(snap.child("track")) ?: run {
            val vid = snap.child("videoId").getValue(String::class.java).orEmpty()
            if (vid.isBlank()) null else MusicTrack(
                videoId = vid,
                title = snap.child("title").getValue(String::class.java).orEmpty(),
                artist = snap.child("artist").getValue(String::class.java).orEmpty(),
                thumbnailUrl = "https://i.ytimg.com/vi/$vid/mqdefault.jpg",
                sourceType = MusicSourceType.YOUTUBE_MUSIC,
                originalUrl = "https://music.youtube.com/watch?v=$vid"
            )
        }
        val listenerUids = snap.child("listeners").children.mapNotNull { c ->
            if (c.getValue(Boolean::class.java) == true) c.key else null
        }
        val listeners = listenerUids.map { resolveUser(it) }
        val posSec = (snap.child("positionSeconds").value as? Number)?.toFloat() ?: 0f
        return SyncPlaybackState(
            roomId = roomId,
            roomLabel = snap.child("roomLabel").getValue(String::class.java).orEmpty(),
            currentTrack = track,
            queue = listOfNotNull(track),
            isPlaying = snap.child("isPlaying").getValue(Boolean::class.java) ?: false,
            positionSeconds = posSec,
            lastUpdatedEpochMs = (snap.child("lastUpdatedEpochMs").value as? Number)?.toLong()
                ?: System.currentTimeMillis(),
            updatedByUid = snap.child("updatedByUid").getValue(String::class.java).orEmpty(),
            roomType = snap.child("roomType").getValue(String::class.java).orEmpty().ifBlank { "CHAT_SHARED" },
            listenerProfiles = listeners,
            sessionActive = snap.child("sessionActive").getValue(Boolean::class.java)
                ?: (track != null && snap.child("pendingInviteId").getValue(String::class.java).isNullOrBlank()),
            pendingInviteId = snap.child("pendingInviteId").getValue(String::class.java)?.takeIf { it.isNotBlank() },
            pendingInviterUid = snap.child("pendingInviterUid").getValue(String::class.java).orEmpty(),
            pendingInviterName = snap.child("pendingInviterName").getValue(String::class.java).orEmpty(),
            pendingInviteeUid = snap.child("pendingInviteeUid").getValue(String::class.java).orEmpty(),
            pendingInviteTrack = parseTrackSnapshot(snap.child("pendingInviteTrack")),
            pendingInviteCreatedAtMs = (snap.child("pendingInviteCreatedAtMs").value as? Number)?.toLong() ?: 0L,
            pendingInviteExpiresAtMs = (snap.child("pendingInviteExpiresAtMs").value as? Number)?.toLong() ?: 0L,
            pendingInviteMessageId = snap.child("pendingInviteMessageId").getValue(String::class.java)?.takeIf { it.isNotBlank() }
        )
    }

    private fun applyNotificationsSnapshot(snapshot: DataSnapshot, isInitialBatch: Boolean) {
        val list = mutableListOf<AppNotification>()
        val newlyArrived = mutableListOf<AppNotification>()
        val currentIds = mutableSetOf<String>()
        for (child in snapshot.children) {
            val id = child.child("id").getValue(String::class.java) ?: child.key ?: continue
            currentIds.add(id)
            val actorUid = child.child("actorUid").getValue(String::class.java).orEmpty()
            val actor = resolveUser(
                uid = actorUid,
                fallbackName = child.child("actorName").getValue(String::class.java).orEmpty(),
                fallbackUsername = child.child("actorUsername").getValue(String::class.java).orEmpty(),
                fallbackAvatar = child.child("actorAvatarUrl").getValue(String::class.java).orEmpty()
            )
            val typeRaw = child.child("type").getValue(String::class.java).orEmpty()
            val type = runCatching { NotificationType.valueOf(typeRaw) }.getOrDefault(NotificationType.POST_LIKE)
            val stateRaw = child.child("requestState").getValue(String::class.java).orEmpty()
            val reqState = runCatching { FriendRequestState.valueOf(stateRaw) }.getOrDefault(FriendRequestState.PENDING)
            val item = AppNotification(
                id = id,
                type = type,
                actor = actor,
                targetPostId = child.child("targetPostId").getValue(String::class.java)?.takeIf { it.isNotBlank() },
                targetCommentId = child.child("targetCommentId").getValue(String::class.java)?.takeIf { it.isNotBlank() },
                previewText = child.child("previewText").getValue(String::class.java).orEmpty(),
                previewImageUrl = child.child("previewImageUrl").getValue(String::class.java).orEmpty(),
                isRead = child.child("isRead").getValue(Boolean::class.java) ?: false,
                requestState = reqState,
                createdAtEpochMs = (child.child("createdAtEpochMs").value as? Number)?.toLong() ?: 0L
            )
            list.add(item)
            if (isInitialBatch) {
                seenNotificationIds.add(id)
            } else if (id !in seenNotificationIds) {
                seenNotificationIds.add(id)
                if (!item.isRead && item.actor.uid != cloudUid && item.createdAtEpochMs >= cloudSessionStartMs - 5000L) {
                    newlyArrived.add(item)
                }
            }
        }
        if (!isInitialBatch) {
            val removedIds = seenNotificationIds - currentIds
            if (removedIds.isNotEmpty()) {
                seenNotificationIds.removeAll(removedIds)
                removedIds.forEach { rId ->
                    onRemovedActivityNotificationListener?.invoke(rId)
                }
            }
        }
        _notifications.value = list.sortedByDescending { it.createdAtEpochMs }
        newlyArrived.forEach { onIncomingActivityNotificationListener?.invoke(it) }
        if (seededFriendshipsLoaded) {
            pruneStaleFriendNotifications(_friendshipsByUser.value[cloudUid].orEmpty(), emptySet())
        }
        if (seededPostsLoaded) {
            pruneStaleCommentNotifications()
        }
    }

    private fun pruneStaleFriendNotifications(myFriends: Set<String>, justRemovedFriends: Set<String>) {
        if (!isCloudMode || cloudUid.isBlank()) return
        val now = System.currentTimeMillis() + _serverClockOffsetMs.value
        val staleIds = _notifications.value.filter { item ->
            val isFriendAcceptedNotif = item.type == NotificationType.FRIEND_ACCEPTED ||
                (item.type == NotificationType.FRIEND_REQUEST && item.requestState == FriendRequestState.ACCEPTED)
            if (!isFriendAcceptedNotif) return@filter false
            val actorUid = item.actor.uid
            if (actorUid in myFriends) return@filter false
            actorUid in justRemovedFriends || (now - item.createdAtEpochMs > 15_000L)
        }.map { it.id }

        if (staleIds.isNotEmpty()) {
            val staleSet = staleIds.toSet()
            _notifications.update { list -> list.filterNot { it.id in staleSet } }
            staleIds.forEach { nId ->
                onRemovedActivityNotificationListener?.invoke(nId)
                try {
                    db?.getReference("notifications/$cloudUid/$nId")?.removeValue()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun pruneStaleCommentNotifications() {
        if (!isCloudMode || cloudUid.isBlank() || !seededPostsLoaded) return
        val now = System.currentTimeMillis() + _serverClockOffsetMs.value
        val postsById = _posts.value.associateBy { it.id }
        val staleIds = _notifications.value.filter { item ->
            val isCommentNotif = item.type == NotificationType.COMMENT ||
                item.type == NotificationType.COMMENT_REPLY ||
                item.type == NotificationType.COMMENT_MENTION
            if (!isCommentNotif) return@filter false
            val pId = item.targetPostId ?: return@filter false
            val cId = item.targetCommentId ?: return@filter false
            if (now - item.createdAtEpochMs < 10_000L) return@filter false
            val post = postsById[pId]
            post == null || post.comments.none { it.id == cId }
        }.map { it.id }

        if (staleIds.isNotEmpty()) {
            val staleSet = staleIds.toSet()
            _notifications.update { list -> list.filterNot { it.id in staleSet } }
            staleIds.forEach { nId ->
                onRemovedActivityNotificationListener?.invoke(nId)
                try {
                    db?.getReference("notifications/$cloudUid/$nId")?.removeValue()
                } catch (_: Exception) {
                }
            }
        }
    }

    // ================= FEED ACTIONS =================

    fun createPost(
        author: UserProfile,
        text: String,
        imageUrls: List<String>,
        attachedTrack: MusicTrack?
    ) {
        val now = System.currentTimeMillis() + _serverClockOffsetMs.value
        val postId = "post_${now}_${UUID.randomUUID().toString().take(6)}"
        val safeAuthor = author.copy(email = "")
        val newPost = FeedPost(
            id = postId,
            author = safeAuthor,
            text = text.trim(),
            imageUrls = imageUrls,
            attachedTrack = attachedTrack,
            createdAtEpochMs = now
        )
        _posts.update { listOf(newPost) + it.filterNot { p -> p.id == postId } }

        if (isCloudMode) {
            try {
                val map = mutableMapOf<String, Any?>(
                    "id" to postId,
                    "authorUid" to safeAuthor.uid,
                    "authorName" to safeAuthor.displayName,
                    "authorUsername" to safeAuthor.username,
                    "authorAvatarUrl" to publicAvatarOrBlank(safeAuthor.avatarUrl),
                    "text" to newPost.text,
                    "imageUrls" to imageUrls,
                    "shareCount" to 0,
                    "createdAtEpochMs" to now
                )
                if (attachedTrack != null) {
                    map["attachedTrack"] = trackToMap(attachedTrack)
                }
                db?.getReference("posts/$postId")
                    ?.setValue(map)
                    ?.addOnFailureListener { err ->
                        _posts.update { list -> list.filterNot { it.id == postId } }
                        reportSyncError("đăng bài", err)
                    }
            } catch (e: Exception) {
                _posts.update { list -> list.filterNot { it.id == postId } }
                reportSyncError("đăng bài", e)
            }
        } else {
            persistDemoIfNeeded()
        }
    }

    fun toggleLikePost(postId: String, userUid: String) {
        val targetPost = _posts.value.find { it.id == postId } ?: return
        val wasLiked = userUid in targetPost.likedByUids
        val willLike = !wasLiked
        _posts.update { current ->
            current.map { post ->
                if (post.id != postId) post
                else {
                    val updatedLikes = if (wasLiked) {
                        post.likedByUids - userUid
                    } else {
                        post.likedByUids + userUid
                    }
                    post.copy(likedByUids = updatedLikes)
                }
            }
        }

        if (isCloudMode) {
            try {
                val likeRef = db?.getReference("posts/$postId/likedBy/$userUid") ?: return
                val task = if (willLike) likeRef.setValue(true) else likeRef.removeValue()
                task.addOnFailureListener { err ->
                    // Hoàn tác nếu server từ chối ghi
                    _posts.update { current ->
                        current.map { post ->
                            if (post.id != postId) post
                            else {
                                val reverted = if (wasLiked) {
                                    (post.likedByUids + userUid).distinct()
                                } else {
                                    post.likedByUids - userUid
                                }
                                post.copy(likedByUids = reverted)
                            }
                        }
                    }
                    reportSyncError("lượt thích", err)
                }

                if (willLike) {
                    val ownerUid = targetPost.sharedBy?.uid ?: targetPost.author.uid
                    if (ownerUid.isNotBlank() && ownerUid != userUid) {
                        val actor = getUserProfile(userUid) ?: return
                        pushCloudActivityNotification(
                            targetUid = ownerUid,
                            type = NotificationType.POST_LIKE,
                            actor = actor,
                            targetPostId = postId,
                            previewText = targetPost.text.take(70),
                            previewImageUrl = publicAvatarOrBlank(targetPost.imageUrls.firstOrNull().orEmpty())
                        )
                    }
                }
            } catch (e: Exception) {
                reportSyncError("lượt thích", e)
            }
        } else {
            persistDemoIfNeeded()
        }
    }

    private fun commentNotifId(commentId: String, targetUid: String): String =
        "notif_cmt_${safeKey(commentId)}_${safeKey(targetUid)}"

    private fun friendRequestNotifId(senderUid: String): String =
        "notif_friend_req_${safeKey(senderUid)}"

    private fun friendAcceptedNotifId(accepterUid: String): String =
        "notif_friend_acc_${safeKey(accepterUid)}"

    fun addComment(
        postId: String,
        author: UserProfile,
        text: String,
        parentCommentId: String? = null,
        replyToName: String? = null,
        replyToUid: String? = null
    ) {
        if (text.isBlank()) return
        val now = System.currentTimeMillis() + _serverClockOffsetMs.value
        val cmtId = "cmt_${now}_${UUID.randomUUID().toString().take(6)}"
        val safeAuthor = author.copy(email = "")
        val trimmedText = text.trim()

        // Tìm tất cả người dùng được gắn tag bằng @username trong nội dung bình luận
        val mentionedUsernames = SearchUtils.extractMentionedUsernames(trimmedText)
        val usersByUsername = knownUsersByUid.values
            .filter { it.username.isNotBlank() }
            .associateBy { SearchUtils.normalizeUsername(it.username) }
        val mentionedUsers = mentionedUsernames
            .mapNotNull { uname -> usersByUsername[uname] }
            .filter { it.uid != safeAuthor.uid }
            .distinctBy { it.uid }
        val mentionedUids = mentionedUsers.map { it.uid }

        val targetPost = _posts.value.find { it.id == postId }
        val resolvedReplyToUid = replyToUid?.takeIf { it.isNotBlank() }
            ?: if (!parentCommentId.isNullOrBlank() && !replyToName.isNullOrBlank()) {
                targetPost?.comments
                    ?.firstOrNull { it.author.displayName == replyToName }
                    ?.author?.uid
            } else {
                null
            }

        val comment = PostComment(
            id = cmtId,
            postId = postId,
            author = safeAuthor,
            text = trimmedText,
            createdAtEpochMs = now,
            parentCommentId = parentCommentId,
            replyToName = replyToName,
            replyToUid = resolvedReplyToUid,
            mentionedUids = mentionedUids
        )

        val ownerUid = targetPost?.sharedBy?.uid ?: targetPost?.author?.uid.orEmpty()
        val notifiedSet = linkedSetOf<String>()
        val notifPlan = mutableListOf<Pair<String, NotificationType>>()
        // Ưu tiên: COMMENT_REPLY > COMMENT_MENTION > COMMENT (mỗi người tối đa 1 thông báo/bình luận)
        if (!resolvedReplyToUid.isNullOrBlank() && resolvedReplyToUid != safeAuthor.uid) {
            notifiedSet.add(resolvedReplyToUid)
            notifPlan.add(resolvedReplyToUid to NotificationType.COMMENT_REPLY)
        }
        mentionedUids.forEach { mUid ->
            if (mUid != safeAuthor.uid && notifiedSet.add(mUid)) {
                notifPlan.add(mUid to NotificationType.COMMENT_MENTION)
            }
        }
        if (ownerUid.isNotBlank() && ownerUid != safeAuthor.uid && notifiedSet.add(ownerUid)) {
            notifPlan.add(ownerUid to NotificationType.COMMENT)
        }

        if (notifiedSet.isNotEmpty()) {
            commentNotifiedUids[cmtId] = notifiedSet.toSet()
        }

        _posts.update { current ->
            current.map { post ->
                if (post.id == postId) post.copy(comments = post.comments + comment) else post
            }
        }

        if (isCloudMode) {
            try {
                val map = mapOf(
                    "id" to cmtId,
                    "postId" to postId,
                    "authorUid" to safeAuthor.uid,
                    "authorName" to safeAuthor.displayName,
                    "authorUsername" to safeAuthor.username,
                    "authorAvatarUrl" to publicAvatarOrBlank(safeAuthor.avatarUrl),
                    "text" to comment.text,
                    "createdAtEpochMs" to now,
                    "parentCommentId" to (parentCommentId ?: ""),
                    "replyToName" to (replyToName ?: ""),
                    "replyToUid" to (resolvedReplyToUid ?: ""),
                    "mentionedUids" to mentionedUids,
                    "notifiedUids" to notifiedSet.associateWith { true }
                )
                db?.getReference("posts/$postId/comments/$cmtId")
                    ?.setValue(map)
                    ?.addOnFailureListener { err ->
                        commentNotifiedUids.remove(cmtId)
                        _posts.update { current ->
                            current.map { post ->
                                if (post.id == postId) {
                                    post.copy(comments = post.comments.filterNot { it.id == cmtId })
                                } else post
                            }
                        }
                        reportSyncError("bình luận", err)
                    }

                val previewImg = publicAvatarOrBlank(targetPost?.imageUrls?.firstOrNull().orEmpty())
                notifPlan.forEach { (targetUid, notifType) ->
                    pushCloudActivityNotification(
                        targetUid = targetUid,
                        type = notifType,
                        actor = safeAuthor,
                        targetPostId = postId,
                        targetCommentId = cmtId,
                        previewText = comment.text.take(80),
                        previewImageUrl = previewImg,
                        customId = commentNotifId(cmtId, targetUid)
                    )
                }
            } catch (e: Exception) {
                reportSyncError("bình luận", e)
            }
        } else {
            persistDemoIfNeeded()
        }
    }

    fun deleteComment(postId: String, commentId: String, actorUid: String): Boolean {
        val targetPost = _posts.value.find { it.id == postId } ?: return false
        val targetComment = targetPost.comments.find { it.id == commentId } ?: return false
        val postOwnerUid = targetPost.sharedBy?.uid ?: targetPost.author.uid
        val canDelete = targetComment.author.uid == actorUid || postOwnerUid == actorUid
        if (!canDelete) return false

        // Nếu xoá bình luận cha thì xoá luôn các phản hồi con bên dưới (giống Facebook)
        val commentsToDelete = targetPost.comments.filter {
            it.id == commentId || it.parentCommentId == commentId
        }
        val deleteIds = commentsToDelete.map { it.id }.toSet()
        val prevComments = targetPost.comments

        _posts.update { current ->
            current.map { post ->
                if (post.id == postId) {
                    post.copy(comments = post.comments.filterNot { it.id in deleteIds })
                } else post
            }
        }

        // Xoá các thông báo liên quan cục bộ (nếu có) và huỷ banner trên máy mình
        val localRemovedNotifIds = _notifications.value
            .filter { it.targetCommentId in deleteIds }
            .map { it.id }
        if (localRemovedNotifIds.isNotEmpty()) {
            val localSet = localRemovedNotifIds.toSet()
            _notifications.update { list -> list.filterNot { it.id in localSet } }
            localRemovedNotifIds.forEach { onRemovedActivityNotificationListener?.invoke(it) }
        }

        if (isCloudMode) {
            try {
                // Xoá thông báo trả lời / gắn tag / bình luận của từng bình luận bị xoá trên tất cả máy người nhận
                commentsToDelete.forEach { c ->
                    val targets = buildSet {
                        if (postOwnerUid.isNotBlank()) add(postOwnerUid)
                        c.replyToUid?.takeIf { it.isNotBlank() }?.let { add(it) }
                        addAll(c.mentionedUids.filter { it.isNotBlank() })
                        commentNotifiedUids.remove(c.id)?.let { addAll(it) }
                    }
                    targets.forEach { tUid ->
                        db?.getReference("notifications/$tUid/${commentNotifId(c.id, tUid)}")
                            ?.removeValue()
                    }
                }
                localRemovedNotifIds.forEach { nId ->
                    if (cloudUid.isNotBlank()) {
                        db?.getReference("notifications/$cloudUid/$nId")?.removeValue()
                    }
                }

                // Xoá các phản hồi con trước rồi mới xoá bình luận cha để khớp security rules
                val childReplies = commentsToDelete.filter { it.id != commentId }
                childReplies.forEach { reply ->
                    db?.getReference("posts/$postId/comments/${reply.id}")?.removeValue()
                }
                db?.getReference("posts/$postId/comments/$commentId")
                    ?.removeValue()
                    ?.addOnFailureListener { err ->
                        _posts.update { current ->
                            current.map { post ->
                                if (post.id == postId) post.copy(comments = prevComments) else post
                            }
                        }
                        reportSyncError("xoá bình luận", err)
                    }
            } catch (e: Exception) {
                _posts.update { current ->
                    current.map { post ->
                        if (post.id == postId) post.copy(comments = prevComments) else post
                    }
                }
                reportSyncError("xoá bình luận", e)
            }
        } else {
            commentsToDelete.forEach { commentNotifiedUids.remove(it.id) }
            persistDemoIfNeeded()
        }
        return true
    }

    fun deletePost(postId: String, currentUid: String): Boolean {
        val target = _posts.value.find { it.id == postId } ?: return false
        val isOwner = (target.sharedBy == null && target.author.uid == currentUid) ||
            (target.sharedBy?.uid == currentUid)
        if (!isOwner) return false

        val previousList = _posts.value
        val postOwnerUid = target.sharedBy?.uid ?: target.author.uid
        _posts.update { current -> current.filterNot { it.id == postId } }

        val localRemovedNotifIds = _notifications.value
            .filter { it.targetPostId == postId }
            .map { it.id }
        if (localRemovedNotifIds.isNotEmpty()) {
            val localSet = localRemovedNotifIds.toSet()
            _notifications.update { list -> list.filterNot { it.id in localSet } }
            localRemovedNotifIds.forEach { onRemovedActivityNotificationListener?.invoke(it) }
        }

        if (isCloudMode) {
            try {
                // Dọn thông báo bình luận / gắn tag / trả lời gắn với bài viết bị xoá
                target.comments.forEach { c ->
                    val targets = buildSet {
                        if (postOwnerUid.isNotBlank()) add(postOwnerUid)
                        c.replyToUid?.takeIf { it.isNotBlank() }?.let { add(it) }
                        addAll(c.mentionedUids.filter { it.isNotBlank() })
                        commentNotifiedUids.remove(c.id)?.let { addAll(it) }
                    }
                    targets.forEach { tUid ->
                        db?.getReference("notifications/$tUid/${commentNotifId(c.id, tUid)}")
                            ?.removeValue()
                    }
                }
                localRemovedNotifIds.forEach { nId ->
                    if (cloudUid.isNotBlank()) {
                        db?.getReference("notifications/$cloudUid/$nId")?.removeValue()
                    }
                }

                db?.getReference("posts/$postId")
                    ?.removeValue()
                    ?.addOnFailureListener { err ->
                        _posts.value = previousList
                        reportSyncError("xoá bài viết", err)
                    }
            } catch (e: Exception) {
                _posts.value = previousList
                reportSyncError("xoá bài viết", e)
            }
        } else {
            persistDemoIfNeeded()
        }
        return true
    }

    fun incrementShareCount(postId: String) {
        _posts.update { current ->
            current.map { post ->
                if (post.id == postId) post.copy(shareCount = post.shareCount + 1) else post
            }
        }
        if (isCloudMode) {
            try {
                db?.getReference("posts/$postId/shareCount")
                    ?.setValue(ServerValue.increment(1))
                    ?.addOnFailureListener { err ->
                        reportSyncError("lượt chia sẻ", err)
                    }
            } catch (e: Exception) {
                reportSyncError("lượt chia sẻ", e)
            }
        } else {
            persistDemoIfNeeded()
        }
    }

    fun refreshPosts() {
        if (isCloudMode) {
            db?.getReference("posts")?.get()
                ?.addOnSuccessListener { snap ->
                    lastPostsSnapshot = snap
                    applyPostsSnapshot(snap)
                }
                ?.addOnFailureListener { err -> reportSyncError("tải bảng tin", err) }
        } else {
            _posts.update { current ->
                current.sortedByDescending { it.sharedAtEpochMs ?: it.createdAtEpochMs }.toList()
            }
        }
    }

    fun refreshConversations() {
        if (isCloudMode && cloudUid.isNotBlank()) {
            db?.getReference("user_conversations/$cloudUid")?.get()
                ?.addOnSuccessListener { snap ->
                    lastUserConvsSnapshot = snap
                    applyUserConversationsSnapshot(snap)
                }
                ?.addOnFailureListener { err -> reportSyncError("tải tin nhắn", err) }
        } else {
            _conversations.update { current ->
                current.sortedByDescending { it.lastUpdatedEpochMs }.toList()
            }
        }
    }

    fun refreshListeningBoxes() {
        if (isCloudMode) {
            db?.getReference("users")?.get()?.addOnSuccessListener { snap ->
                val parsed = mutableListOf<UserProfile>()
                for (child in snap.children) {
                    val u = parseUserSnapshot(child) ?: continue
                    knownUsersByUid[u.uid] = u
                    parsed.add(u)
                }
                if (parsed.isNotEmpty()) {
                    _allUsers.value = parsed.sortedBy { SearchUtils.normalizeForSearch(it.displayName) }
                }
            }
            db?.getReference("listening_boxes")?.get()
                ?.addOnSuccessListener { snap ->
                    lastBoxesSnapshot = snap
                    applyListeningBoxesSnapshot(snap)
                }
                ?.addOnFailureListener { err -> reportSyncError("tải ô nghe nhạc", err) }
        } else {
            _listeningBoxes.update { current ->
                current.sortedWith(
                    compareBy<ListeningBox> { if (it.guest == null) 0 else 1 }
                        .thenByDescending { it.createdAtEpochMs }
                )
            }
        }
    }

    fun refreshNotifications() {
        if (isCloudMode && cloudUid.isNotBlank()) {
            db?.getReference("notifications/$cloudUid")?.get()
                ?.addOnSuccessListener { snap ->
                    lastNotifsSnapshot = snap
                    applyNotificationsSnapshot(snap, isInitialBatch = true)
                }
                ?.addOnFailureListener { err -> reportSyncError("tải thông báo", err) }
        } else {
            _notifications.update { current ->
                current.sortedByDescending { it.createdAtEpochMs }.toList()
            }
        }
    }

    fun getUserProfile(uid: String): UserProfile? {
        knownUsersByUid[uid]?.let { return it }
        if (!isCloudMode) {
            listOf(userLanAnh, userHoangNam, userThaoVy, userQuocanh).find { it.uid == uid }?.let { return it }
        }
        _posts.value.forEach { post ->
            if (post.author.uid == uid) return post.author
            if (post.sharedBy?.uid == uid) return post.sharedBy
            post.comments.find { it.author.uid == uid }?.let { return it.author }
        }
        _conversations.value.find { it.partner.uid == uid }?.let { return it.partner }
        _listeningBoxes.value.forEach { box ->
            if (box.host.uid == uid) return box.host
            if (box.guest?.uid == uid) return box.guest
        }
        return null
    }

    fun syncAuthorProfile(updatedUser: UserProfile) {
        val safeUser = updatedUser.copy(email = "")
        knownUsersByUid[safeUser.uid] = safeUser
        _allUsers.update { list ->
            (list.filterNot { it.uid == safeUser.uid } + safeUser)
                .sortedBy { SearchUtils.normalizeForSearch(it.displayName) }
        }
        _posts.update { list ->
            list.map { post ->
                val newAuthor = if (post.author.uid == safeUser.uid) safeUser else post.author
                val newSharedBy = if (post.sharedBy?.uid == safeUser.uid) safeUser else post.sharedBy
                val newComments = post.comments.map { c ->
                    if (c.author.uid == safeUser.uid) c.copy(author = safeUser) else c
                }
                post.copy(author = newAuthor, sharedBy = newSharedBy, comments = newComments)
            }
        }
        _listeningBoxes.update { list ->
            list.map { box ->
                box.copy(
                    host = if (box.host.uid == safeUser.uid) safeUser else box.host,
                    guest = if (box.guest?.uid == safeUser.uid) safeUser else box.guest
                )
            }
        }
        if (isCloudMode && safeUser.uid == cloudUid) {
            LocalStateStorage.saveCachedCloudProfile(appContext, safeUser)
        } else if (!isCloudMode) {
            persistDemoIfNeeded()
        }
    }

    fun sharePostToProfile(originalPost: FeedPost, sharer: UserProfile, caption: String): FeedPost {
        val now = System.currentTimeMillis() + _serverClockOffsetMs.value
        val shareId = "share_${now}_${UUID.randomUUID().toString().take(6)}"
        val safeSharer = sharer.copy(email = "")
        val sharedEntry = FeedPost(
            id = shareId,
            author = originalPost.author.copy(email = ""),
            text = originalPost.text,
            imageUrls = originalPost.imageUrls,
            attachedTrack = originalPost.attachedTrack,
            likedByUids = emptyList(),
            comments = emptyList(),
            shareCount = 0,
            createdAtEpochMs = now,
            sharedBy = safeSharer,
            shareCaption = caption.trim(),
            sharedAtEpochMs = now
        )
        _posts.update { current ->
            val bumped = current.map { post ->
                if (post.id == originalPost.id) post.copy(shareCount = post.shareCount + 1) else post
            }
            listOf(sharedEntry) + bumped
        }

        if (isCloudMode) {
            try {
                val map = mutableMapOf<String, Any?>(
                    "id" to shareId,
                    "authorUid" to originalPost.author.uid,
                    "authorName" to originalPost.author.displayName,
                    "authorUsername" to originalPost.author.username,
                    "authorAvatarUrl" to publicAvatarOrBlank(originalPost.author.avatarUrl),
                    "text" to originalPost.text,
                    "imageUrls" to originalPost.imageUrls,
                    "shareCount" to 0,
                    "createdAtEpochMs" to now,
                    "sharedByUid" to safeSharer.uid,
                    "sharedByName" to safeSharer.displayName,
                    "sharedByUsername" to safeSharer.username,
                    "sharedByAvatarUrl" to publicAvatarOrBlank(safeSharer.avatarUrl),
                    "shareCaption" to caption.trim(),
                    "sharedAtEpochMs" to now
                )
                originalPost.attachedTrack?.let { map["attachedTrack"] = trackToMap(it) }
                db?.getReference("posts/$shareId")
                    ?.setValue(map)
                    ?.addOnFailureListener { err ->
                        _posts.update { current -> current.filterNot { it.id == shareId } }
                        reportSyncError("chia sẻ bài viết", err)
                    }
                db?.getReference("posts/${originalPost.id}/shareCount")
                    ?.setValue(ServerValue.increment(1))
                    ?.addOnFailureListener { err ->
                        reportSyncError("lượt chia sẻ", err)
                    }

                if (originalPost.author.uid.isNotBlank() && originalPost.author.uid != safeSharer.uid) {
                    pushCloudActivityNotification(
                        targetUid = originalPost.author.uid,
                        type = NotificationType.POST_SHARE,
                        actor = safeSharer,
                        targetPostId = originalPost.id,
                        previewText = caption.trim().ifBlank { originalPost.text.take(70) },
                        previewImageUrl = publicAvatarOrBlank(originalPost.imageUrls.firstOrNull().orEmpty())
                    )
                }
            } catch (e: Exception) {
                reportSyncError("chia sẻ bài viết", e)
            }
        } else {
            persistDemoIfNeeded()
        }
        return sharedEntry
    }

    // ================= FRIENDSHIP & BLOCK ACTIONS =================

    fun ensureInitialFriendsFor(user: UserProfile) {
        if (isCloudMode || user.uid.isBlank()) return
        val safeUser = user.copy(email = "")
        knownUsersByUid[safeUser.uid] = safeUser
        if (safeUser.uid !in seededFriendUsers) {
            seededFriendUsers.add(safeUser.uid)
            val initialFriends = setOf(userHoangNam.uid, userThaoVy.uid, userQuocanh.uid)
            _friendshipsByUser.update { map ->
                val mutable = map.toMutableMap()
                val mySet = mutable[safeUser.uid].orEmpty() + initialFriends
                mutable[safeUser.uid] = mySet
                initialFriends.forEach { fUid ->
                    mutable[fUid] = mutable[fUid].orEmpty() + safeUser.uid
                }
                mutable
            }
        }
    }

    fun getFriendsOf(uid: String): List<UserProfile> {
        val friendUids = _friendshipsByUser.value[uid].orEmpty()
        val blocked = _blockedByUser.value[uid].orEmpty()
        return friendUids
            .filter { it !in blocked && it != uid }
            .mapNotNull { getUserProfile(it) }
    }

    fun getFriendshipStatus(currentUid: String, targetUid: String): FriendshipStatus {
        if (currentUid.isBlank() || targetUid.isBlank() || currentUid == targetUid) {
            return FriendshipStatus.NONE
        }
        if (targetUid in _blockedByUser.value[currentUid].orEmpty()) {
            return FriendshipStatus.BLOCKED
        }
        if (targetUid in _friendshipsByUser.value[currentUid].orEmpty()) {
            return FriendshipStatus.FRIENDS
        }
        if (targetUid in _incomingFriendRequests.value[currentUid].orEmpty()) {
            return FriendshipStatus.REQUEST_RECEIVED
        }
        if (targetUid in _outgoingFriendRequests.value[currentUid].orEmpty()) {
            return FriendshipStatus.REQUEST_SENT
        }
        return FriendshipStatus.NONE
    }

    fun isBlocked(currentUid: String, otherUid: String): Boolean {
        return otherUid in _blockedByUser.value[currentUid].orEmpty()
    }

    fun sendFriendRequest(currentUser: UserProfile, targetUser: UserProfile) {
        if (currentUser.uid == targetUser.uid) return
        if (isBlocked(currentUser.uid, targetUser.uid)) return
        if (targetUser.uid in _friendshipsByUser.value[currentUser.uid].orEmpty()) return
        if (targetUser.uid in _incomingFriendRequests.value[currentUser.uid].orEmpty()) return
        val safeMe = currentUser.copy(email = "")
        knownUsersByUid[safeMe.uid] = safeMe
        knownUsersByUid[targetUser.uid] = targetUser.copy(email = "")

        _outgoingFriendRequests.update { map ->
            val mutable = map.toMutableMap()
            mutable[safeMe.uid] = mutable[safeMe.uid].orEmpty() + targetUser.uid
            mutable
        }
        _incomingFriendRequests.update { map ->
            val mutable = map.toMutableMap()
            mutable[targetUser.uid] = mutable[targetUser.uid].orEmpty() + safeMe.uid
            mutable
        }

        if (isCloudMode) {
            try {
                db?.getReference("outgoing_friend_requests/${safeMe.uid}/${targetUser.uid}")
                    ?.setValue(true)
                    ?.addOnFailureListener { err -> reportSyncError("gửi lời mời kết bạn", err) }
                db?.getReference("friend_requests/${targetUser.uid}/${safeMe.uid}")
                    ?.setValue(true)
                    ?.addOnFailureListener { err -> reportSyncError("gửi lời mời kết bạn", err) }
                pushCloudActivityNotification(
                    targetUid = targetUser.uid,
                    type = NotificationType.FRIEND_REQUEST,
                    actor = safeMe,
                    targetPostId = null,
                    previewText = if (safeMe.username.isNotBlank()) "@${safeMe.username}" else safeMe.bio,
                    previewImageUrl = "",
                    customId = friendRequestNotifId(safeMe.uid)
                )
            } catch (e: Exception) {
                reportSyncError("gửi lời mời kết bạn", e)
            }
        } else {
            persistDemoIfNeeded()
        }
    }

    fun cancelFriendRequest(senderUid: String, receiverUid: String) {
        _outgoingFriendRequests.update { map ->
            val mutable = map.toMutableMap()
            mutable[senderUid] = mutable[senderUid].orEmpty() - receiverUid
            mutable
        }
        _incomingFriendRequests.update { map ->
            val mutable = map.toMutableMap()
            mutable[receiverUid] = mutable[receiverUid].orEmpty() - senderUid
            mutable
        }
        if (isCloudMode) {
            try {
                db?.getReference("outgoing_friend_requests/$senderUid/$receiverUid")?.removeValue()
                db?.getReference("friend_requests/$receiverUid/$senderUid")?.removeValue()
                db?.getReference("notifications/$receiverUid/${friendRequestNotifId(senderUid)}")?.removeValue()
            } catch (_: Exception) {
            }
        } else {
            persistDemoIfNeeded()
        }
    }

    fun receiveFriendRequest(fromUser: UserProfile, toUser: UserProfile): AppNotification? {
        if (fromUser.uid == toUser.uid) return null
        if (isBlocked(toUser.uid, fromUser.uid)) return null
        if (fromUser.uid in _friendshipsByUser.value[toUser.uid].orEmpty()) return null
        knownUsersByUid[fromUser.uid] = fromUser.copy(email = "")
        knownUsersByUid[toUser.uid] = toUser.copy(email = "")

        _outgoingFriendRequests.update { map ->
            val mutable = map.toMutableMap()
            mutable[toUser.uid] = mutable[toUser.uid].orEmpty() - fromUser.uid
            mutable[fromUser.uid] = mutable[fromUser.uid].orEmpty() + toUser.uid
            mutable
        }
        _incomingFriendRequests.update { map ->
            val mutable = map.toMutableMap()
            mutable[fromUser.uid] = mutable[fromUser.uid].orEmpty() - toUser.uid
            mutable[toUser.uid] = mutable[toUser.uid].orEmpty() + fromUser.uid
            mutable
        }
        _notifications.update { list ->
            list.filterNot {
                it.type == NotificationType.FRIEND_REQUEST &&
                    it.actor.uid == fromUser.uid &&
                    it.requestState == FriendRequestState.PENDING
            }
        }
        val res = pushActivityNotification(
            type = NotificationType.FRIEND_REQUEST,
            actor = fromUser,
            targetPostId = null,
            previewText = if (fromUser.hometown.isNotBlank()) "Sống tại ${fromUser.hometown}" else fromUser.bio,
            previewImageUrl = ""
        )
        persistDemoIfNeeded()
        return res
    }

    fun acceptFriendRequest(currentUser: UserProfile, requesterUser: UserProfile) {
        if (currentUser.uid == requesterUser.uid) return
        if (isBlocked(currentUser.uid, requesterUser.uid)) return
        val safeMe = currentUser.copy(email = "")
        knownUsersByUid[safeMe.uid] = safeMe
        knownUsersByUid[requesterUser.uid] = requesterUser.copy(email = "")

        cancelFriendRequest(requesterUser.uid, safeMe.uid)
        cancelFriendRequest(safeMe.uid, requesterUser.uid)

        _friendshipsByUser.update { map ->
            val mutable = map.toMutableMap()
            mutable[safeMe.uid] = mutable[safeMe.uid].orEmpty() + requesterUser.uid
            mutable[requesterUser.uid] = mutable[requesterUser.uid].orEmpty() + safeMe.uid
            mutable
        }

        val matchingNotifIds = _notifications.value
            .filter {
                it.type == NotificationType.FRIEND_REQUEST &&
                    it.actor.uid == requesterUser.uid &&
                    it.requestState == FriendRequestState.PENDING
            }
            .map { it.id }

        _notifications.update { list ->
            list.map { item ->
                if (item.id in matchingNotifIds) {
                    item.copy(isRead = true, requestState = FriendRequestState.ACCEPTED)
                } else item
            }
        }

        if (isCloudMode) {
            try {
                db?.getReference("friendships/${safeMe.uid}/${requesterUser.uid}")
                    ?.setValue(true)
                    ?.addOnFailureListener { err -> reportSyncError("chấp nhận kết bạn", err) }
                db?.getReference("friendships/${requesterUser.uid}/${safeMe.uid}")
                    ?.setValue(true)
                    ?.addOnFailureListener { err -> reportSyncError("chấp nhận kết bạn", err) }
                matchingNotifIds.forEach { nId ->
                    db?.getReference("notifications/${safeMe.uid}/$nId")?.updateChildren(
                        mapOf("isRead" to true, "requestState" to FriendRequestState.ACCEPTED.name)
                    )
                }
                pushCloudActivityNotification(
                    targetUid = requesterUser.uid,
                    type = NotificationType.FRIEND_ACCEPTED,
                    actor = safeMe,
                    targetPostId = null,
                    previewText = "Hai bạn đã trở thành bạn bè",
                    previewImageUrl = "",
                    customId = friendAcceptedNotifId(safeMe.uid)
                )
            } catch (e: Exception) {
                reportSyncError("chấp nhận kết bạn", e)
            }
        } else {
            persistDemoIfNeeded()
        }
    }

    fun declineFriendRequest(currentUid: String, requesterUid: String) {
        cancelFriendRequest(requesterUid, currentUid)
        cancelFriendRequest(currentUid, requesterUid)

        val matchingNotifIds = _notifications.value
            .filter {
                it.type == NotificationType.FRIEND_REQUEST &&
                    it.actor.uid == requesterUid &&
                    it.requestState == FriendRequestState.PENDING
            }
            .map { it.id }

        _notifications.update { list ->
            list.map { item ->
                if (item.id in matchingNotifIds) {
                    item.copy(isRead = true, requestState = FriendRequestState.DECLINED)
                } else item
            }
        }
        if (isCloudMode) {
            try {
                matchingNotifIds.forEach { nId ->
                    db?.getReference("notifications/$currentUid/$nId")?.updateChildren(
                        mapOf("isRead" to true, "requestState" to FriendRequestState.DECLINED.name)
                    )
                }
            } catch (_: Exception) {
            }
        } else {
            persistDemoIfNeeded()
        }
    }

    fun unfriend(currentUid: String, targetUid: String) {
        cancelFriendRequest(currentUid, targetUid)
        cancelFriendRequest(targetUid, currentUid)
        _friendshipsByUser.update { map ->
            val mutable = map.toMutableMap()
            mutable[currentUid] = mutable[currentUid].orEmpty() - targetUid
            mutable[targetUid] = mutable[targetUid].orEmpty() - currentUid
            mutable
        }

        // Xoá các thông báo chấp nhận kết bạn / lời mời kết bạn giữa 2 người
        val matchingOwnNotifIds = _notifications.value
            .filter { item ->
                item.actor.uid == targetUid &&
                    (item.type == NotificationType.FRIEND_ACCEPTED || item.type == NotificationType.FRIEND_REQUEST)
            }
            .map { it.id }
        if (matchingOwnNotifIds.isNotEmpty()) {
            val ownSet = matchingOwnNotifIds.toSet()
            _notifications.update { list -> list.filterNot { it.id in ownSet } }
            matchingOwnNotifIds.forEach { nId ->
                onRemovedActivityNotificationListener?.invoke(nId)
            }
        }

        if (isCloudMode) {
            try {
                db?.getReference("friendships/$currentUid/$targetUid")?.removeValue()
                db?.getReference("friendships/$targetUid/$currentUid")?.removeValue()

                // Xoá theo ID cố định ở cả 2 bên (không cần quyền đọc thông báo của đối phương)
                db?.getReference("notifications/$targetUid/${friendAcceptedNotifId(currentUid)}")?.removeValue()
                db?.getReference("notifications/$targetUid/${friendRequestNotifId(currentUid)}")?.removeValue()
                db?.getReference("notifications/$currentUid/${friendAcceptedNotifId(targetUid)}")?.removeValue()
                db?.getReference("notifications/$currentUid/${friendRequestNotifId(targetUid)}")?.removeValue()

                // Xoá thêm mọi thông báo cũ dạng ID ngẫu nhiên trong hộp thư của chính mình
                matchingOwnNotifIds.forEach { nId ->
                    db?.getReference("notifications/$currentUid/$nId")?.removeValue()
                }
            } catch (_: Exception) {
            }
        } else {
            persistDemoIfNeeded()
        }
    }

    fun blockUser(currentUid: String, targetUid: String) {
        if (currentUid == targetUid) return
        unfriend(currentUid, targetUid)
        _blockedByUser.update { map ->
            val mutable = map.toMutableMap()
            mutable[currentUid] = mutable[currentUid].orEmpty() + targetUid
            mutable
        }
        _notifications.update { list ->
            list.map { item ->
                if (item.type == NotificationType.FRIEND_REQUEST &&
                    item.actor.uid == targetUid &&
                    item.requestState == FriendRequestState.PENDING
                ) {
                    item.copy(isRead = true, requestState = FriendRequestState.DECLINED)
                } else item
            }
        }
        if (isCloudMode) {
            try {
                db?.getReference("blocks/$currentUid/$targetUid")?.setValue(true)
            } catch (_: Exception) {
            }
        } else {
            persistDemoIfNeeded()
        }
    }

    fun unblockUser(currentUid: String, targetUid: String) {
        _blockedByUser.update { map ->
            val mutable = map.toMutableMap()
            mutable[currentUid] = mutable[currentUid].orEmpty() - targetUid
            mutable
        }
        if (isCloudMode) {
            try {
                db?.getReference("blocks/$currentUid/$targetUid")?.removeValue()
            } catch (_: Exception) {
            }
        } else {
            persistDemoIfNeeded()
        }
    }

    // ================= ACTIVITY NOTIFICATIONS ACTIONS =================

    private fun pushCloudActivityNotification(
        targetUid: String,
        type: NotificationType,
        actor: UserProfile,
        targetPostId: String?,
        previewText: String,
        previewImageUrl: String,
        targetCommentId: String? = null,
        customId: String? = null
    ) {
        if (!isCloudMode || targetUid.isBlank() || targetUid == actor.uid) return
        val now = System.currentTimeMillis() + _serverClockOffsetMs.value
        val id = customId?.takeIf { it.isNotBlank() }
            ?: "notif_${now}_${UUID.randomUUID().toString().take(6)}"
        val safeActor = actor.copy(email = "")
        val map = mapOf(
            "id" to id,
            "type" to type.name,
            "actorUid" to safeActor.uid,
            "actorName" to safeActor.displayName,
            "actorUsername" to safeActor.username,
            "actorAvatarUrl" to publicAvatarOrBlank(safeActor.avatarUrl),
            "targetPostId" to (targetPostId ?: ""),
            "targetCommentId" to (targetCommentId ?: ""),
            "previewText" to previewText.trim(),
            "previewImageUrl" to previewImageUrl,
            "isRead" to false,
            "requestState" to FriendRequestState.PENDING.name,
            "createdAtEpochMs" to now
        )
        try {
            db?.getReference("notifications/$targetUid/$id")?.setValue(map)
        } catch (_: Exception) {
        }
    }

    fun pushActivityNotification(
        type: NotificationType,
        actor: UserProfile,
        targetPostId: String? = null,
        previewText: String = "",
        previewImageUrl: String = ""
    ): AppNotification {
        val item = AppNotification(
            id = "notif_${UUID.randomUUID().toString().take(8)}",
            type = type,
            actor = actor.copy(email = ""),
            targetPostId = targetPostId,
            previewText = previewText.trim(),
            previewImageUrl = previewImageUrl,
            isRead = false,
            requestState = FriendRequestState.PENDING,
            createdAtEpochMs = System.currentTimeMillis()
        )
        _notifications.update { list -> listOf(item) + list }
        onIncomingActivityNotificationListener?.invoke(item)
        if (!isCloudMode) persistDemoIfNeeded()
        return item
    }

    fun markNotificationRead(notificationId: String) {
        _notifications.update { list ->
            list.map { if (it.id == notificationId) it.copy(isRead = true) else it }
        }
        if (isCloudMode && cloudUid.isNotBlank()) {
            try {
                db?.getReference("notifications/$cloudUid/$notificationId/isRead")?.setValue(true)
            } catch (_: Exception) {
            }
        } else {
            persistDemoIfNeeded()
        }
    }

    fun markAllNotificationsRead() {
        val unreadIds = _notifications.value.filter { !it.isRead }.map { it.id }
        _notifications.update { list ->
            list.map { if (!it.isRead) it.copy(isRead = true) else it }
        }
        if (isCloudMode && cloudUid.isNotBlank()) {
            try {
                unreadIds.forEach { nId ->
                    db?.getReference("notifications/$cloudUid/$nId/isRead")?.setValue(true)
                }
            } catch (_: Exception) {
            }
        } else {
            persistDemoIfNeeded()
        }
    }

    fun getAllSampleUsers(): List<UserProfile> =
        if (isCloudMode) _allUsers.value else listOf(userLanAnh, userHoangNam, userThaoVy, userQuocanh)

    // ================= CHAT & SYNCED MUSIC ACTIONS =================

    private fun safeKey(raw: String): String =
        raw.replace(Regex("[.#\\$\\[\\]/]"), "_")

    private fun directConversationId(uid1: String, uid2: String): String {
        val sorted = listOf(safeKey(uid1), safeKey(uid2)).sorted()
        return "conv_${sorted[0]}_${sorted[1]}"
    }

    private fun ensureCloudConversationExists(
        convId: String,
        myUid: String,
        partnerUid: String,
        syncRoomId: String,
        preview: String,
        now: Long,
        onFailed: () -> Unit = {},
        onReady: () -> Unit = {}
    ) {
        val database = db ?: return
        if (!isCloudMode) {
            onReady()
            return
        }
        if (convId in confirmedConversations) {
            onReady()
            return
        }
        val convMap = mapOf(
            "convId" to convId,
            "syncRoomId" to syncRoomId,
            "participants" to mapOf(myUid to true, partnerUid to true),
            "lastMessagePreview" to preview,
            "lastUpdatedEpochMs" to now
        )
        database.getReference("conversations/$convId").updateChildren(convMap)
            .addOnSuccessListener {
                confirmedConversations.add(convId)
                ensureMessageListener(convId)
                ensureConversationMetaListener(convId)
                ensureSyncRoomListener(syncRoomId)
                onReady()
            }
            .addOnFailureListener { err ->
                onFailed()
                reportSyncError("tạo cuộc trò chuyện", err)
            }
    }

    private fun buildCompactReplyPreview(msg: ChatMessage): String {
        if (msg.isRecalled) return "Tin nhắn đã được thu hồi"
        return when (msg.type) {
            MessageType.TEXT -> msg.text.replace('\n', ' ').trim().take(120)
            MessageType.IMAGE -> if (msg.text.isNotBlank()) "📷 ${msg.text.take(80)}" else "📷 Hình ảnh"
            MessageType.VIDEO -> "🎬 Video"
            MessageType.STICKER -> if (msg.stickerEmoji.isNotBlank()) "${msg.stickerEmoji} Nhãn dán: ${msg.stickerLabel}" else "🧩 Sticker: ${msg.stickerLabel.ifBlank { "Nhãn dán" }}"
            MessageType.GIF -> "GIF • ${msg.text.ifBlank { "Ảnh động" }}"
            MessageType.MUSIC_SYNC -> "🎵 ${msg.attachedTrack?.title ?: msg.text.ifBlank { "Bài hát" }}"
            MessageType.SYSTEM -> msg.text.take(100)
        }
    }

    fun sendMessage(
        conversationId: String,
        sender: UserProfile,
        type: MessageType,
        text: String = "",
        mediaUrl: String = "",
        stickerEmoji: String = "",
        stickerLabel: String = "",
        attachedTrack: MusicTrack? = null,
        visibleToUid: String? = null,
        inviteId: String? = null,
        inviteStatus: String = "",
        inviteExpiresAtEpochMs: Long = 0L,
        customMsgId: String? = null,
        bumpUnreadForPartner: Boolean = true,
        replyToMessage: ChatMessage? = null
    ) {
        val now = System.currentTimeMillis() + _serverClockOffsetMs.value
        val msgId = customMsgId?.takeIf { it.isNotBlank() }
            ?: "msg_${now}_${UUID.randomUUID().toString().take(6)}"
        val safeSender = sender.copy(email = "")
        val replyPreviewText = replyToMessage?.let { buildCompactReplyPreview(it) }.orEmpty()
        val message = ChatMessage(
            id = msgId,
            conversationId = conversationId,
            sender = safeSender,
            type = type,
            text = text,
            mediaUrl = mediaUrl,
            stickerEmoji = stickerEmoji,
            stickerLabel = stickerLabel,
            attachedTrack = attachedTrack,
            visibleToUid = visibleToUid,
            inviteId = inviteId,
            inviteStatus = inviteStatus,
            inviteExpiresAtEpochMs = inviteExpiresAtEpochMs,
            replyToMessageId = replyToMessage?.id,
            replyToSenderUid = replyToMessage?.sender?.uid.orEmpty(),
            replyToSenderName = replyToMessage?.sender?.displayName.orEmpty(),
            replyToPreview = replyPreviewText,
            replyToType = replyToMessage?.type?.name.orEmpty(),
            createdAtEpochMs = now
        )
        seenMessageIds.add(msgId)
        hiddenConversations.remove(conversationId)

        val currentViewerUid = if (isCloudMode) cloudUid else safeSender.uid
        val visibleLocally = visibleToUid.isNullOrBlank() || visibleToUid == currentViewerUid
        if (visibleLocally) {
            _messagesByConv.update { map ->
                val existing = map[conversationId].orEmpty().filterNot { it.id == msgId }
                map + (conversationId to (existing + message))
            }
        }

        val preview = when (type) {
            MessageType.TEXT -> text
            MessageType.IMAGE -> "📷 Đã gửi một hình ảnh"
            MessageType.VIDEO -> "🎬 Đã gửi một video"
            MessageType.STICKER -> if (stickerEmoji.isNotBlank()) "$stickerEmoji Nhãn dán: $stickerLabel" else "🧩 Sticker: ${stickerLabel.ifBlank { "Nhãn dán" }}"
            MessageType.GIF -> "GIF • " + text.ifBlank { "Ảnh động" }
            MessageType.MUSIC_SYNC -> if (inviteStatus == "PENDING") {
                "🎧 Mời nghe chung: ${attachedTrack?.title.orEmpty()}"
            } else {
                "🎧 Nghe chung: ${attachedTrack?.title.orEmpty()}"
            }
            MessageType.SYSTEM -> text
        }

        val targetConv = _conversations.value.find { it.id == conversationId }
        if (visibleLocally) {
            _conversations.update { list ->
                list.map { conv ->
                    if (conv.id == conversationId) {
                        conv.copy(
                            lastMessagePreview = preview,
                            lastUpdatedEpochMs = now,
                            unreadCount = 0
                        )
                    } else conv
                }.sortedByDescending { it.lastUpdatedEpochMs }
            }
        }

        if (isCloudMode && targetConv != null) {
            val database = db ?: return
            val isGroupConv = targetConv.isGroup
            val partnerUid = targetConv.partner.uid
            val syncRoomId = targetConv.syncRoomId.ifBlank { "sync_$conversationId" }
            val groupMembers = if (isGroupConv) {
                val metaMembers = _convMetaById.value[conversationId]?.memberUids.orEmpty()
                (metaMembers + targetConv.memberUids + safeSender.uid).filter { it.isNotBlank() }.distinct()
            } else emptyList()
            val trackSending = type != MessageType.SYSTEM
            if (trackSending) {
                _sendingMessageIds.update { it + msgId }
            }
            ensureCloudConversationExists(
                convId = conversationId,
                myUid = safeSender.uid,
                partnerUid = partnerUid,
                syncRoomId = syncRoomId,
                preview = preview,
                now = now,
                onFailed = {
                    if (trackSending) _sendingMessageIds.update { it - msgId }
                },
                onReady = {
                try {
                    val msgMap = mutableMapOf<String, Any?>(
                        "id" to msgId,
                        "conversationId" to conversationId,
                        "senderUid" to safeSender.uid,
                        "senderName" to safeSender.displayName,
                        "senderUsername" to safeSender.username,
                        "senderAvatarUrl" to publicAvatarOrBlank(safeSender.avatarUrl),
                        "type" to type.name,
                        "text" to text,
                        "mediaUrl" to mediaUrl,
                        "stickerEmoji" to stickerEmoji,
                        "stickerLabel" to stickerLabel,
                        "visibleToUid" to (visibleToUid ?: ""),
                        "inviteId" to (inviteId ?: ""),
                        "inviteStatus" to inviteStatus,
                        "inviteExpiresAtEpochMs" to inviteExpiresAtEpochMs,
                        "replyToMessageId" to (replyToMessage?.id ?: ""),
                        "replyToSenderUid" to replyToMessage?.sender?.uid.orEmpty(),
                        "replyToSenderName" to replyToMessage?.sender?.displayName.orEmpty(),
                        "replyToPreview" to replyPreviewText,
                        "replyToType" to replyToMessage?.type?.name.orEmpty(),
                        "createdAtEpochMs" to now
                    )
                    attachedTrack?.let { msgMap["attachedTrack"] = trackToMap(it) }
                    database.getReference("messages/$conversationId/$msgId")
                        .setValue(msgMap)
                        .addOnSuccessListener {
                            if (trackSending) _sendingMessageIds.update { it - msgId }
                        }
                        .addOnFailureListener { err ->
                            if (trackSending) _sendingMessageIds.update { it - msgId }
                            reportSyncError("gửi tin nhắn", err)
                        }

                    if (isGroupConv) {
                        val effGroupName = _convMetaById.value[conversationId]?.groupName
                            ?.takeIf { it.isNotBlank() } ?: targetConv.groupName
                        groupMembers.forEach { mUid ->
                            if (!visibleToUid.isNullOrBlank() && visibleToUid != mUid) return@forEach
                            val updates = mutableMapOf<String, Any?>(
                                "convId" to conversationId,
                                "isGroup" to true,
                                "groupName" to effGroupName,
                                "partnerUid" to "",
                                "syncRoomId" to syncRoomId,
                                "hidden" to false,
                                "lastMessagePreview" to preview,
                                "lastUpdatedEpochMs" to now
                            )
                            if (mUid == safeSender.uid) {
                                updates["unreadCount"] = 0
                            } else if (bumpUnreadForPartner) {
                                updates["unreadCount"] = ServerValue.increment(1)
                            }
                            database.getReference("user_conversations/$mUid/$conversationId").updateChildren(updates)
                        }
                    } else {
                        if (visibleToUid.isNullOrBlank() || visibleToUid == safeSender.uid) {
                            database.getReference("user_conversations/${safeSender.uid}/$conversationId").updateChildren(
                                mapOf(
                                    "convId" to conversationId,
                                    "isGroup" to false,
                                    "partnerUid" to partnerUid,
                                    "syncRoomId" to syncRoomId,
                                    "hidden" to false,
                                    "lastMessagePreview" to preview,
                                    "lastUpdatedEpochMs" to now,
                                    "unreadCount" to 0
                                )
                            )
                        }
                        if (partnerUid.isNotBlank() && (visibleToUid.isNullOrBlank() || visibleToUid == partnerUid)) {
                            val partnerUpdates = mutableMapOf<String, Any?>(
                                "convId" to conversationId,
                                "isGroup" to false,
                                "partnerUid" to safeSender.uid,
                                "syncRoomId" to syncRoomId,
                                "hidden" to false,
                                "lastMessagePreview" to preview,
                                "lastUpdatedEpochMs" to now
                            )
                            if (bumpUnreadForPartner) {
                                partnerUpdates["unreadCount"] = ServerValue.increment(1)
                            }
                            database.getReference("user_conversations/$partnerUid/$conversationId").updateChildren(partnerUpdates)
                        }
                    }
                    if (visibleToUid.isNullOrBlank()) {
                        database.getReference("conversations/$conversationId").updateChildren(
                            mapOf(
                                "lastMessagePreview" to preview,
                                "lastUpdatedEpochMs" to now
                            )
                        )
                    }
                } catch (e: Exception) {
                    if (trackSending) _sendingMessageIds.update { it - msgId }
                    reportSyncError("gửi tin nhắn", e)
                }
            }
            )
        } else {
            persistDemoIfNeeded()
        }
    }

    fun sendSystemNotice(
        conversationId: String,
        sender: UserProfile,
        text: String,
        visibleToUid: String? = null,
        customMsgId: String? = null,
        bumpUnreadForPartner: Boolean = false
    ) {
        sendMessage(
            conversationId = conversationId,
            sender = sender,
            type = MessageType.SYSTEM,
            text = text,
            visibleToUid = visibleToUid,
            customMsgId = customMsgId,
            bumpUnreadForPartner = bumpUnreadForPartner
        )
    }

    fun toggleMessageReaction(conversationId: String, messageId: String, userUid: String, emoji: String) {
        var nextEmoji: String? = null
        _messagesByConv.update { map ->
            val msgs = map[conversationId].orEmpty().map { msg ->
                if (msg.id != messageId) msg
                else {
                    val nextReactions = msg.reactions.toMutableMap()
                    if (nextReactions[userUid] == emoji) {
                        nextReactions.remove(userUid)
                        nextEmoji = null
                    } else {
                        nextReactions[userUid] = emoji
                        nextEmoji = emoji
                    }
                    msg.copy(reactions = nextReactions)
                }
            }
            map + (conversationId to msgs)
        }
        if (isCloudMode) {
            try {
                val ref = db?.getReference("messages/$conversationId/$messageId/reactions/$userUid")
                val value = nextEmoji
                if (value == null) ref?.removeValue() else ref?.setValue(value)
            } catch (_: Exception) {
            }
        } else {
            persistDemoIfNeeded()
        }
    }

    fun recallMessage(conversationId: String, messageId: String, actorUid: String): Boolean {
        val currentList = _messagesByConv.value[conversationId].orEmpty()
        val target = currentList.find { it.id == messageId } ?: return false
        if (target.sender.uid != actorUid || target.isRecalled) return false

        val prevMessages = currentList
        val prevConversations = _conversations.value
        val recalledText = "Tin nhắn đã được thu hồi"
        val recalledMsg = target.copy(
            type = MessageType.TEXT,
            text = recalledText,
            mediaUrl = "",
            stickerEmoji = "",
            stickerLabel = "",
            attachedTrack = null,
            reactions = emptyMap(),
            isRecalled = true
        )
        val isLastMessage = currentList.lastOrNull()?.id == messageId
        val targetConv = _conversations.value.find { it.id == conversationId }

        _messagesByConv.update { map ->
            val updated = map[conversationId].orEmpty().map { m ->
                if (m.id == messageId) recalledMsg else m
            }
            map + (conversationId to updated)
        }
        if (isLastMessage) {
            _conversations.update { list ->
                list.map { conv ->
                    if (conv.id == conversationId) conv.copy(lastMessagePreview = recalledText) else conv
                }
            }
        }

        target.attachedTrack?.let { oldTrack ->
            if (SharedAudioCloudSync.isSharedAudioUri(oldTrack.originalUrl)) {
                SharedAudioCloudSync.deleteSharedAudio(appContext, oldTrack.originalUrl)
            }
        }
        if (SharedMediaCloudSync.isSharedMediaUri(target.mediaUrl)) {
            SharedMediaCloudSync.deleteSharedMedia(appContext, target.mediaUrl)
        }

        if (isCloudMode) {
            try {
                val database = db ?: return true
                val recalledMap = mapOf<String, Any?>(
                    "id" to recalledMsg.id,
                    "conversationId" to conversationId,
                    "senderUid" to recalledMsg.sender.uid,
                    "senderName" to recalledMsg.sender.displayName,
                    "senderUsername" to recalledMsg.sender.username,
                    "senderAvatarUrl" to publicAvatarOrBlank(recalledMsg.sender.avatarUrl),
                    "type" to MessageType.TEXT.name,
                    "isRecalled" to true,
                    "text" to recalledText,
                    "mediaUrl" to "",
                    "stickerEmoji" to "",
                    "stickerLabel" to "",
                    "createdAtEpochMs" to recalledMsg.createdAtEpochMs
                )
                database.getReference("messages/$conversationId/$messageId")
                    .setValue(recalledMap)
                    .addOnFailureListener { err ->
                        _messagesByConv.update { it + (conversationId to prevMessages) }
                        _conversations.value = prevConversations
                        reportSyncError("thu hồi tin nhắn", err)
                    }

                if (isLastMessage && targetConv != null) {
                    if (targetConv.isGroup) {
                        val members = (_convMetaById.value[conversationId]?.memberUids.orEmpty() + targetConv.memberUids + actorUid)
                            .filter { it.isNotBlank() }.distinct()
                        members.forEach { mUid ->
                            database.getReference("user_conversations/$mUid/$conversationId/lastMessagePreview")
                                .setValue(recalledText)
                        }
                    } else {
                        val partnerUid = targetConv.partner.uid
                        database.getReference("user_conversations/$actorUid/$conversationId/lastMessagePreview")
                            .setValue(recalledText)
                        if (partnerUid.isNotBlank()) {
                            database.getReference("user_conversations/$partnerUid/$conversationId/lastMessagePreview")
                                .setValue(recalledText)
                        }
                    }
                    database.getReference("conversations/$conversationId/lastMessagePreview")
                        .setValue(recalledText)
                }
            } catch (e: Exception) {
                _messagesByConv.update { it + (conversationId to prevMessages) }
                _conversations.value = prevConversations
                reportSyncError("thu hồi tin nhắn", e)
            }
        } else {
            persistDemoIfNeeded()
        }
        return true
    }

    fun deleteConversation(conversationId: String, currentUid: String): Boolean {
        val target = _conversations.value.find { it.id == conversationId } ?: return false
        val prevConversations = _conversations.value
        val prevMessages = _messagesByConv.value[conversationId]
        val prevCutoff = clearedBeforeByConv[conversationId]
        val cutoffNow = System.currentTimeMillis() + _serverClockOffsetMs.value

        // Nếu đang nghe chung hoặc có lời mời chờ trong phòng này -> kết thúc / huỷ gọn trước khi xoá lịch sử
        val activeRoom = _syncRooms.value[target.syncRoomId]
        if (activeRoom != null && !activeRoom.pendingInviteId.isNullOrBlank() &&
            activeRoom.pendingInviterUid == currentUid
        ) {
            val me = getUserProfile(currentUid) ?: UserProfile(uid = currentUid)
            cancelListenInvite(target, me, activeRoom.pendingInviteId)
        }
        if (_activeSyncRoomId.value == target.syncRoomId) {
            val me = getUserProfile(currentUid) ?: UserProfile(uid = currentUid)
            leaveActiveSyncRoom(me, emitSystemNotice = false)
        }

        // Lưu mốc thời gian đã xoá lịch sử ở phía người xoá (không đụng lịch sử phía người kia)
        clearedBeforeByConv[conversationId] = cutoffNow
        hiddenConversations.add(conversationId)
        LocalStateStorage.saveChatClearedBefore(appContext, currentUid, conversationId, cutoffNow)

        _conversations.update { list -> list.filterNot { it.id == conversationId } }
        _messagesByConv.update { map -> map - conversationId }
        lastMessageSnapshots.remove(conversationId)
        confirmedConversations.remove(conversationId)
        seededMessageConvs.remove(conversationId)

        if (currentUid.isNotBlank()) {
            setTypingStatus(conversationId, currentUid, false)
        }
        messageListeners.remove(conversationId)?.let { (ref, listener) ->
            try {
                ref.removeEventListener(listener)
                ref.keepSynced(false)
            } catch (_: Exception) {
            }
        }
        convMetaListeners.remove(conversationId)?.let { (ref, listener) ->
            try {
                ref.removeEventListener(listener)
            } catch (_: Exception) {
            }
        }
        _convMetaById.update { it - conversationId }

        if (isCloudMode && currentUid.isNotBlank()) {
            try {
                db?.getReference("user_conversations/$currentUid/$conversationId")
                    ?.updateChildren(
                        mapOf(
                            "convId" to conversationId,
                            "isGroup" to target.isGroup,
                            "groupName" to target.groupName,
                            "partnerUid" to if (target.isGroup) "" else target.partner.uid,
                            "syncRoomId" to target.syncRoomId,
                            "hidden" to true,
                            "clearedBeforeEpochMs" to cutoffNow,
                            "lastMessagePreview" to "",
                            "unreadCount" to 0
                        )
                    )
                    ?.addOnFailureListener { err ->
                        hiddenConversations.remove(conversationId)
                        if (prevCutoff != null) clearedBeforeByConv[conversationId] = prevCutoff
                        else clearedBeforeByConv.remove(conversationId)
                        _conversations.value = prevConversations
                        if (prevMessages != null) {
                            _messagesByConv.update { it + (conversationId to prevMessages) }
                        }
                        reportSyncError("xoá hội thoại", err)
                    }
            } catch (e: Exception) {
                hiddenConversations.remove(conversationId)
                if (prevCutoff != null) clearedBeforeByConv[conversationId] = prevCutoff
                else clearedBeforeByConv.remove(conversationId)
                _conversations.value = prevConversations
                if (prevMessages != null) {
                    _messagesByConv.update { it + (conversationId to prevMessages) }
                }
                reportSyncError("xoá hội thoại", e)
            }
        } else {
            persistDemoIfNeeded()
        }
        return true
    }

    fun markConversationRead(conversationId: String) {
        _conversations.update { list ->
            list.map { if (it.id == conversationId) it.copy(unreadCount = 0) else it }
        }
        if (isCloudMode && cloudUid.isNotBlank()) {
            try {
                db?.getReference("user_conversations/$cloudUid/$conversationId/unreadCount")?.setValue(0)
            } catch (_: Exception) {
            }
            val maxIncomingTs = _messagesByConv.value[conversationId].orEmpty()
                .filter { it.sender.uid != cloudUid && it.type != MessageType.SYSTEM }
                .maxOfOrNull { it.createdAtEpochMs } ?: 0L
            if (maxIncomingTs > 0L) {
                updateSeenAtIfNeeded(conversationId, maxIncomingTs)
            }
        } else {
            persistDemoIfNeeded()
        }
    }

    fun getConversation(conversationId: String): ChatConversation? =
        _conversations.value.find { it.id == conversationId }

    fun getRecentMessages(conversationId: String, limit: Int = 5): List<ChatMessage> =
        _messagesByConv.value[conversationId].orEmpty().takeLast(limit)

    fun receiveIncomingMessage(
        conversationId: String,
        sender: UserProfile,
        type: MessageType = MessageType.TEXT,
        text: String = "",
        mediaUrl: String = "",
        stickerEmoji: String = "",
        stickerLabel: String = "",
        attachedTrack: MusicTrack? = null,
        suppressUnread: Boolean = false
    ): ChatMessage? {
        val targetConv = _conversations.value.find { it.id == conversationId } ?: return null
        val message = ChatMessage(
            id = "msg_in_${UUID.randomUUID().toString().take(8)}",
            conversationId = conversationId,
            sender = sender.copy(email = ""),
            type = type,
            text = text,
            mediaUrl = mediaUrl,
            stickerEmoji = stickerEmoji,
            stickerLabel = stickerLabel,
            attachedTrack = attachedTrack,
            createdAtEpochMs = System.currentTimeMillis()
        )
        _messagesByConv.update { map ->
            val existing = map[conversationId].orEmpty()
            map + (conversationId to (existing + message))
        }
        val preview = when (type) {
            MessageType.TEXT -> text
            MessageType.IMAGE -> if (text.isNotBlank()) "📷 $text" else "📷 Đã gửi một hình ảnh"
            MessageType.VIDEO -> "🎬 Đã gửi một video"
            MessageType.STICKER -> if (stickerEmoji.isNotBlank()) "$stickerEmoji Nhãn dán: $stickerLabel" else "🧩 Sticker: ${stickerLabel.ifBlank { "Nhãn dán" }}"
            MessageType.GIF -> "GIF • " + text.ifBlank { "Ảnh động" }
            MessageType.MUSIC_SYNC -> "🎧 Nghe chung: ${attachedTrack?.title.orEmpty()}"
            MessageType.SYSTEM -> text
        }
        var updatedConv: ChatConversation = targetConv
        _conversations.update { list ->
            list.map { conv ->
                if (conv.id == conversationId) {
                    val next = conv.copy(
                        lastMessagePreview = preview,
                        lastUpdatedEpochMs = message.createdAtEpochMs,
                        unreadCount = if (suppressUnread) conv.unreadCount else conv.unreadCount + 1
                    )
                    updatedConv = next
                    next
                } else conv
            }.sortedByDescending { it.lastUpdatedEpochMs }
        }
        onIncomingMessageListener?.invoke(updatedConv, message)
        if (!isCloudMode) persistDemoIfNeeded()
        return message
    }

    fun startOrOpenDirectChat(partner: UserProfile): ChatConversation {
        val existing = _conversations.value.find { !it.isGroup && it.partner.uid == partner.uid }
        if (existing != null) return existing

        val safePartner = partner.copy(email = "")
        val convId = if (isCloudMode && cloudUid.isNotBlank()) {
            directConversationId(cloudUid, safePartner.uid)
        } else {
            "conv_${safePartner.uid}"
        }
        val syncId = "sync_$convId"
        val now = System.currentTimeMillis() + _serverClockOffsetMs.value
        val preview = "Hãy gửi lời chào đến ${safePartner.displayName} ✨"
        hiddenConversations.remove(convId)

        val newConv = ChatConversation(
            id = convId,
            partner = safePartner,
            lastMessagePreview = preview,
            lastUpdatedEpochMs = now,
            unreadCount = 0,
            syncRoomId = syncId
        )
        _conversations.update { listOf(newConv) + it.filterNot { c -> c.id == convId } }

        if (isCloudMode && cloudUid.isNotBlank()) {
            val myUid = cloudUid
            ensureCloudConversationExists(
                convId = convId,
                myUid = myUid,
                partnerUid = safePartner.uid,
                syncRoomId = syncId,
                preview = preview,
                now = now
            )
            try {
                val reopenMap = mutableMapOf<String, Any?>(
                    "convId" to convId,
                    "partnerUid" to safePartner.uid,
                    "syncRoomId" to syncId,
                    "hidden" to false,
                    "lastMessagePreview" to preview,
                    "lastUpdatedEpochMs" to now,
                    "unreadCount" to 0
                )
                val cutoff = clearedBeforeByConv[convId] ?: 0L
                if (cutoff > 0L) {
                    reopenMap["clearedBeforeEpochMs"] = cutoff
                }
                db?.getReference("user_conversations/$myUid/$convId")?.updateChildren(reopenMap)
            } catch (_: Exception) {
            }
        } else {
            persistDemoIfNeeded()
        }
        return newConv
    }

    // ================= MUSIC TIME-SYNC ENGINE =================

    fun joinSyncRoom(
        roomId: String,
        roomLabel: String,
        user: UserProfile,
        initialTrack: MusicTrack? = null,
        roomType: String = "CHAT_SHARED"
    ) {
        val safeUser = user.copy(email = "")
        if (isCloudMode) ensureSyncRoomListener(roomId)

        _syncRooms.update { rooms ->
            val existing = rooms[roomId]
            val updated = if (existing != null) {
                val listeners = (existing.listenerProfiles.filterNot { it.uid == safeUser.uid } + safeUser)
                existing.copy(
                    listenerProfiles = listeners,
                    currentTrack = existing.currentTrack ?: initialTrack
                )
            } else {
                SyncPlaybackState(
                    roomId = roomId,
                    roomLabel = roomLabel,
                    currentTrack = initialTrack,
                    queue = listOfNotNull(initialTrack),
                    isPlaying = initialTrack != null,
                    positionSeconds = 0f,
                    lastUpdatedEpochMs = System.currentTimeMillis() + _serverClockOffsetMs.value,
                    updatedByUid = safeUser.uid,
                    roomType = roomType,
                    listenerProfiles = listOf(safeUser)
                )
            }
            pushRoomToFirebaseIfConfigured(updated)
            rooms + (roomId to updated)
        }
        _activeSyncRoomId.value = roomId
    }

    fun playTrackInSyncRoom(
        roomId: String,
        roomLabel: String,
        track: MusicTrack,
        actor: UserProfile,
        playImmediately: Boolean = true,
        roomType: String = "CHAT_SHARED",
        sessionActive: Boolean = true
    ) {
        val safeActor = actor.copy(email = "")
        if (isCloudMode) ensureSyncRoomListener(roomId)

        val previousTrack = _syncRooms.value[roomId]?.currentTrack
        if (previousTrack != null &&
            SharedAudioCloudSync.isSharedAudioUri(previousTrack.originalUrl) &&
            previousTrack.originalUrl != track.originalUrl
        ) {
            SharedAudioCloudSync.deleteSharedAudio(appContext, previousTrack.originalUrl)
        }

        _syncRooms.update { rooms ->
            val existing = rooms[roomId]
            val nextState = SyncPlaybackState(
                roomId = roomId,
                roomLabel = existing?.roomLabel?.ifBlank { roomLabel } ?: roomLabel,
                currentTrack = track,
                queue = listOf(track),
                isPlaying = playImmediately,
                positionSeconds = 0f,
                lastUpdatedEpochMs = System.currentTimeMillis() + _serverClockOffsetMs.value,
                updatedByUid = safeActor.uid,
                roomType = existing?.roomType ?: roomType,
                listenerProfiles = (existing?.listenerProfiles.orEmpty().filterNot { it.uid == safeActor.uid } + safeActor),
                sessionActive = sessionActive,
                pendingInviteId = null,
                pendingInviterUid = "",
                pendingInviterName = "",
                pendingInviteeUid = "",
                pendingInviteTrack = null,
                pendingInviteCreatedAtMs = 0L,
                pendingInviteExpiresAtMs = 0L,
                pendingInviteMessageId = null
            )
            pushRoomToFirebaseIfConfigured(nextState)
            rooms + (roomId to nextState)
        }
        _activeSyncRoomId.value = roomId
    }

    fun updateSyncPlayback(roomId: String, isPlaying: Boolean, positionSeconds: Float, actorUid: String) {
        _syncRooms.update { rooms ->
            val existing = rooms[roomId] ?: return@update rooms
            val updated = existing.copy(
                isPlaying = isPlaying,
                positionSeconds = positionSeconds.coerceAtLeast(0f),
                lastUpdatedEpochMs = System.currentTimeMillis() + _serverClockOffsetMs.value,
                updatedByUid = actorUid
            )
            pushRoomToFirebaseIfConfigured(updated)
            rooms + (roomId to updated)
        }
    }

    fun linkSyncRoomToBox(syncRoomId: String, boxId: String) {
        syncRoomToBoxId.entries.removeAll { it.value == boxId && it.key != syncRoomId }
        syncRoomToBoxId[syncRoomId] = boxId
    }

    private fun removeListeningBoxAndRoom(boxId: String): ListeningBox? {
        var removed: ListeningBox? = null
        _listeningBoxes.update { list ->
            val target = list.find { it.id == boxId }
            removed = target
            if (target != null) list.filterNot { it.id == boxId } else list
        }
        syncRoomToBoxId.entries.removeAll { it.value == boxId }
        removed?.let { box ->
            if (SharedAudioCloudSync.isSharedAudioUri(box.track.originalUrl)) {
                SharedAudioCloudSync.deleteSharedAudio(appContext, box.track.originalUrl)
            }
            _syncRooms.update { rooms -> rooms - box.syncRoomId }
            if (hasFirebase && isCloudMode) {
                try {
                    db?.getReference("listening_boxes/${box.id}")?.removeValue()
                    db?.getReference("sync_rooms/${box.syncRoomId}")?.removeValue()
                } catch (_: Exception) {
                }
            }
        }
        if (!isCloudMode) persistDemoIfNeeded()
        return removed
    }

    fun leaveActiveSyncRoom(user: UserProfile, emitSystemNotice: Boolean = true): ListeningBox? {
        val roomId = _activeSyncRoomId.value ?: return null
        val existing = _syncRooms.value[roomId]
        val linkedBoxId = syncRoomToBoxId.remove(roomId)
            ?: _listeningBoxes.value.find { it.syncRoomId == roomId }?.id

        val clearedState = existing?.copy(
            currentTrack = null,
            queue = emptyList(),
            isPlaying = false,
            positionSeconds = 0f,
            lastUpdatedEpochMs = System.currentTimeMillis() + _serverClockOffsetMs.value,
            updatedByUid = user.uid,
            listenerProfiles = emptyList(),
            sessionActive = false,
            pendingInviteId = null,
            pendingInviterUid = "",
            pendingInviterName = "",
            pendingInviteeUid = "",
            pendingInviteTrack = null,
            pendingInviteCreatedAtMs = 0L,
            pendingInviteExpiresAtMs = 0L,
            pendingInviteMessageId = null
        )

        _syncRooms.update { rooms ->
            if (clearedState != null) rooms + (roomId to clearedState) else rooms
        }
        _activeSyncRoomId.value = null

        // Kết thúc phiên nghe -> xoá hẳn tệp nhạc tạm trên Firebase RTDB và bộ nhớ đệm máy
        existing?.currentTrack?.let { activeTrack ->
            if (SharedAudioCloudSync.isSharedAudioUri(activeTrack.originalUrl)) {
                SharedAudioCloudSync.deleteSharedAudio(appContext, activeTrack.originalUrl)
            }
        }
        existing?.pendingInviteTrack?.let { pendingTrack ->
            if (SharedAudioCloudSync.isSharedAudioUri(pendingTrack.originalUrl)) {
                SharedAudioCloudSync.deleteSharedAudio(appContext, pendingTrack.originalUrl)
            }
        }

        if (isCloudMode && clearedState != null) {
            pushRoomToFirebaseIfConfigured(clearedState)
        }

        val removedBox = linkedBoxId?.let { removeListeningBoxAndRoom(it) }

        if (emitSystemNotice && existing?.roomType == "CHAT_SHARED") {
            val matchedConv = _conversations.value.find { it.syncRoomId == roomId }
            if (matchedConv != null) {
                sendSystemNotice(
                    conversationId = matchedConv.id,
                    sender = user,
                    text = "${user.displayName} đã rời nghe nhạc chung.",
                    bumpUnreadForPartner = false
                )
            }
        }
        return removedBox
    }

    // ================= LISTEN-TOGETHER INVITE (2 PHÚT TIMEOUT) =================

    fun sendListenInvite(
        conversation: ChatConversation,
        inviter: UserProfile,
        track: MusicTrack
    ) {
        val roomId = conversation.syncRoomId
        val existingRoom = _syncRooms.value[roomId]
        // Nếu có lời mời cũ đang chờ -> huỷ sạch trước khi gửi lời mời mới
        if (existingRoom != null && !existingRoom.pendingInviteId.isNullOrBlank()) {
            cancelListenInvite(conversation, inviter, existingRoom.pendingInviteId)
        }

        val now = System.currentTimeMillis() + _serverClockOffsetMs.value
        val expiresAt = now + LISTEN_INVITE_TIMEOUT_MS
        val inviteId = "inv_${now}_${UUID.randomUUID().toString().take(6)}"
        val inviteMsgId = "msginv_$inviteId"
        val safeInviter = inviter.copy(email = "")

        if (isCloudMode) ensureSyncRoomListener(roomId)

        val pendingRoom = SyncPlaybackState(
            roomId = roomId,
            roomLabel = "Nghe chung • ${conversation.partner.displayName}",
            currentTrack = null,
            queue = emptyList(),
            isPlaying = false,
            positionSeconds = 0f,
            lastUpdatedEpochMs = now,
            updatedByUid = safeInviter.uid,
            roomType = "CHAT_SHARED",
            listenerProfiles = listOf(safeInviter),
            sessionActive = false,
            pendingInviteId = inviteId,
            pendingInviterUid = safeInviter.uid,
            pendingInviterName = safeInviter.displayName,
            pendingInviteeUid = conversation.partner.uid,
            pendingInviteTrack = track,
            pendingInviteCreatedAtMs = now,
            pendingInviteExpiresAtMs = expiresAt,
            pendingInviteMessageId = inviteMsgId
        )
        _syncRooms.update { it + (roomId to pendingRoom) }
        pushRoomToFirebaseIfConfigured(pendingRoom)

        sendMessage(
            conversationId = conversation.id,
            sender = safeInviter,
            type = MessageType.MUSIC_SYNC,
            text = "${safeInviter.displayName} mời nghe chung: ${track.title}",
            attachedTrack = track,
            inviteId = inviteId,
            inviteStatus = "PENDING",
            inviteExpiresAtEpochMs = expiresAt,
            customMsgId = inviteMsgId,
            bumpUnreadForPartner = true
        )
    }

    fun acceptListenInvite(
        conversation: ChatConversation,
        invitee: UserProfile,
        inviteId: String
    ): Boolean {
        val roomId = conversation.syncRoomId
        val room = _syncRooms.value[roomId]
        val inviteMsg = _messagesByConv.value[conversation.id].orEmpty()
            .find { it.inviteId == inviteId }

        val track = room?.pendingInviteTrack ?: inviteMsg?.attachedTrack ?: return false
        val inviterUid = room?.pendingInviterUid?.ifBlank { null } ?: inviteMsg?.sender?.uid ?: return false
        val expiresAt = room?.pendingInviteExpiresAtMs?.takeIf { it > 0L }
            ?: inviteMsg?.inviteExpiresAtEpochMs ?: 0L
        val now = System.currentTimeMillis() + _serverClockOffsetMs.value
        if (expiresAt > 0L && now >= expiresAt) {
            expireListenInviteIfNeeded(conversation, inviteId)
            return false
        }
        val msgId = room?.pendingInviteMessageId ?: inviteMsg?.id ?: "msginv_$inviteId"
        val inviter = resolveUser(uid = inviterUid, fallbackName = room?.pendingInviterName.orEmpty())
        val safeInvitee = invitee.copy(email = "")

        processedInviteIds.add(inviteId)

        // Cập nhật trạng thái tin nhắn lời mời sang ACCEPTED
        _messagesByConv.update { map ->
            val updated = map[conversation.id].orEmpty().map { m ->
                if (m.id == msgId || m.inviteId == inviteId) m.copy(inviteStatus = "ACCEPTED") else m
            }
            map + (conversation.id to updated)
        }
        if (isCloudMode) {
            try {
                db?.getReference("messages/${conversation.id}/$msgId/inviteStatus")?.setValue("ACCEPTED")
            } catch (_: Exception) {
            }
        }

        // Bật phiên nghe chung chính thức cho cả 2 người từ 0:00
        val activeState = SyncPlaybackState(
            roomId = roomId,
            roomLabel = "Nghe chung • ${inviter.displayName} & ${safeInvitee.displayName}",
            currentTrack = track,
            queue = listOf(track),
            isPlaying = true,
            positionSeconds = 0f,
            lastUpdatedEpochMs = now,
            updatedByUid = safeInvitee.uid,
            roomType = "CHAT_SHARED",
            listenerProfiles = listOf(inviter, safeInvitee).distinctBy { it.uid },
            sessionActive = true,
            pendingInviteId = null,
            pendingInviterUid = "",
            pendingInviterName = "",
            pendingInviteeUid = "",
            pendingInviteTrack = null,
            pendingInviteCreatedAtMs = 0L,
            pendingInviteExpiresAtMs = 0L,
            pendingInviteMessageId = null
        )
        _syncRooms.update { it + (roomId to activeState) }
        _activeSyncRoomId.value = roomId
        pushRoomToFirebaseIfConfigured(activeState)

        sendSystemNotice(
            conversationId = conversation.id,
            sender = safeInvitee,
            text = "${safeInvitee.displayName} đã đồng ý nghe nhạc chung.",
            customMsgId = "sys_acc_${safeKey(inviteId)}",
            bumpUnreadForPartner = false
        )
        return true
    }

    fun declineListenInvite(
        conversation: ChatConversation,
        invitee: UserProfile,
        inviteId: String
    ) {
        finishRejectedInvite(
            conversation = conversation,
            actor = invitee,
            inviteId = inviteId,
            newStatus = "DECLINED",
            notifyInviterBusy = true
        )
    }

    fun cancelListenInvite(
        conversation: ChatConversation,
        inviter: UserProfile,
        inviteId: String
    ) {
        finishRejectedInvite(
            conversation = conversation,
            actor = inviter,
            inviteId = inviteId,
            newStatus = "CANCELLED",
            notifyInviterBusy = false
        )
    }

    fun expireListenInviteIfNeeded(
        conversation: ChatConversation,
        inviteId: String
    ) {
        val room = _syncRooms.value[conversation.syncRoomId]
        val inviteMsg = _messagesByConv.value[conversation.id].orEmpty()
            .find { it.inviteId == inviteId }
        val stillPending = (room?.pendingInviteId == inviteId) || (inviteMsg?.inviteStatus == "PENDING")
        if (!stillPending) return
        val expiresAt = room?.pendingInviteExpiresAtMs?.takeIf { it > 0L }
            ?: inviteMsg?.inviteExpiresAtEpochMs ?: 0L
        val now = System.currentTimeMillis() + _serverClockOffsetMs.value
        if (expiresAt <= 0L || now < expiresAt) return

        val actor = getUserProfile(cloudUid) ?: conversation.partner
        finishRejectedInvite(
            conversation = conversation,
            actor = actor,
            inviteId = inviteId,
            newStatus = "EXPIRED",
            notifyInviterBusy = true
        )
    }

    private fun finishRejectedInvite(
        conversation: ChatConversation,
        actor: UserProfile,
        inviteId: String,
        newStatus: String,
        notifyInviterBusy: Boolean
    ) {
        if (inviteId in processedInviteIds) return
        processedInviteIds.add(inviteId)

        val roomId = conversation.syncRoomId
        val room = _syncRooms.value[roomId]
        val inviteMsg = _messagesByConv.value[conversation.id].orEmpty()
            .find { it.inviteId == inviteId }

        val msgId = room?.pendingInviteMessageId ?: inviteMsg?.id ?: "msginv_$inviteId"
        val inviterUid = room?.pendingInviterUid?.ifBlank { null } ?: inviteMsg?.sender?.uid.orEmpty()
        val pendingTrack = room?.pendingInviteTrack ?: inviteMsg?.attachedTrack

        // Cập nhật trạng thái tin nhắn lời mời
        _messagesByConv.update { map ->
            val updated = map[conversation.id].orEmpty().map { m ->
                if (m.id == msgId || m.inviteId == inviteId) m.copy(inviteStatus = newStatus) else m
            }
            map + (conversation.id to updated)
        }
        if (isCloudMode) {
            try {
                db?.getReference("messages/${conversation.id}/$msgId/inviteStatus")?.setValue(newStatus)
            } catch (_: Exception) {
            }
        }

        // Xoá tệp nhạc tạm đã tải lên nếu có
        pendingTrack?.let { t ->
            if (SharedAudioCloudSync.isSharedAudioUri(t.originalUrl)) {
                SharedAudioCloudSync.deleteSharedAudio(appContext, t.originalUrl)
            }
        }

        // Xoá trạng thái chờ trên sync_rooms (nếu phòng chưa bước vào phiên mới)
        if (room == null || room.pendingInviteId == inviteId) {
            val cleared = SyncPlaybackState(
                roomId = roomId,
                roomLabel = room?.roomLabel.orEmpty(),
                currentTrack = null,
                queue = emptyList(),
                isPlaying = false,
                positionSeconds = 0f,
                lastUpdatedEpochMs = System.currentTimeMillis() + _serverClockOffsetMs.value,
                updatedByUid = actor.uid,
                roomType = "CHAT_SHARED",
                listenerProfiles = emptyList(),
                sessionActive = false
            )
            _syncRooms.update { it + (roomId to cleared) }
            pushRoomToFirebaseIfConfigured(cleared)
        }

        // Gửi thông báo hệ thống căn giữa (giống hình tròn đỏ người dùng gửi) cho bên người mời
        if (notifyInviterBusy && inviterUid.isNotBlank()) {
            sendSystemNotice(
                conversationId = conversation.id,
                sender = actor,
                text = "Người bạn này đang bận, hãy mời nghe nhạc vào dịp khác nhé!",
                visibleToUid = inviterUid,
                customMsgId = "sys_busy_${safeKey(inviteId)}",
                bumpUnreadForPartner = true
            )
        }
    }

    private fun pushRoomToFirebaseIfConfigured(state: SyncPlaybackState) {
        if (!hasFirebase || !isCloudMode) return
        try {
            val ref = db?.getReference("sync_rooms/${state.roomId}") ?: return
            val listenersMap = state.listenerProfiles
                .filter { it.uid.isNotBlank() }
                .associate { it.uid to true }
            val payload = mutableMapOf<String, Any?>(
                "roomId" to state.roomId,
                "roomLabel" to state.roomLabel,
                "roomType" to state.roomType,
                "isPlaying" to state.isPlaying,
                "positionSeconds" to state.positionSeconds,
                "lastUpdatedEpochMs" to state.lastUpdatedEpochMs,
                "updatedByUid" to state.updatedByUid,
                "listeners" to listenersMap,
                "videoId" to (state.currentTrack?.videoId ?: ""),
                "title" to (state.currentTrack?.title ?: ""),
                "artist" to (state.currentTrack?.artist ?: ""),
                "sessionActive" to state.sessionActive,
                "pendingInviteId" to (state.pendingInviteId ?: ""),
                "pendingInviterUid" to state.pendingInviterUid,
                "pendingInviterName" to state.pendingInviterName,
                "pendingInviteeUid" to state.pendingInviteeUid,
                "pendingInviteCreatedAtMs" to state.pendingInviteCreatedAtMs,
                "pendingInviteExpiresAtMs" to state.pendingInviteExpiresAtMs,
                "pendingInviteMessageId" to (state.pendingInviteMessageId ?: "")
            )
            state.currentTrack?.let { payload["track"] = trackToMap(it) }
            state.pendingInviteTrack?.let { payload["pendingInviteTrack"] = trackToMap(it) }
            ref.setValue(payload)
        } catch (_: Exception) {
        }
    }

    // ================= CONNECT (Ô NGHE NHẠC) =================

    private fun boxToMap(box: ListeningBox): Map<String, Any?> = mutableMapOf(
        "id" to box.id,
        "hostUid" to box.host.uid,
        "hostName" to box.host.displayName,
        "hostUsername" to box.host.username,
        "hostAvatarUrl" to publicAvatarOrBlank(box.host.avatarUrl),
        "guestUid" to (box.guest?.uid ?: ""),
        "guestName" to (box.guest?.displayName ?: ""),
        "guestUsername" to (box.guest?.username ?: ""),
        "guestAvatarUrl" to publicAvatarOrBlank(box.guest?.avatarUrl ?: ""),
        "track" to trackToMap(box.track),
        "vibeTag" to box.vibeTag,
        "inviteNote" to box.inviteNote,
        "syncRoomId" to box.syncRoomId,
        "floatingEmojis" to box.floatingEmojis,
        "createdAtEpochMs" to box.createdAtEpochMs
    )

    fun createListeningBox(
        host: UserProfile,
        track: MusicTrack,
        vibeTag: String,
        inviteNote: String
    ): ListeningBox {
        val now = System.currentTimeMillis() + _serverClockOffsetMs.value
        val boxId = "box_${now}_${UUID.randomUUID().toString().take(6)}"
        val syncRoomId = "sync_$boxId"
        val safeHost = host.copy(email = "")
        val newBox = ListeningBox(
            id = boxId,
            host = safeHost,
            guest = null,
            track = track,
            vibeTag = vibeTag,
            inviteNote = inviteNote.ifBlank { "Vào nghe cùng mình bài này nhé!" },
            syncRoomId = syncRoomId,
            createdAtEpochMs = now
        )
        _listeningBoxes.update { listOf(newBox) + it.filterNot { b -> b.id == boxId } }
        if (isCloudMode) {
            try {
                db?.getReference("listening_boxes/$boxId")
                    ?.setValue(boxToMap(newBox))
                    ?.addOnFailureListener { err -> reportSyncError("tạo ô nghe nhạc", err) }
            } catch (e: Exception) {
                reportSyncError("tạo ô nghe nhạc", e)
            }
        } else {
            persistDemoIfNeeded()
        }
        linkSyncRoomToBox(syncRoomId, boxId)
        joinSyncRoom(
            roomId = syncRoomId,
            roomLabel = "Ô nghe nhạc • ${safeHost.displayName}",
            user = safeHost,
            initialTrack = track,
            roomType = "CONNECT_BOX"
        )
        return newBox
    }

    fun enterListeningBox(
        boxId: String,
        user: UserProfile,
        autoJoinSync: Boolean = true
    ): ListeningBox? {
        val safeUser = user.copy(email = "")
        var entered: ListeningBox? = null
        var isFullForThirdUser = false
        val previousBoxIdsToUnlink = mutableListOf<String>()
        val targetBoxCheck = _listeningBoxes.value.find { it.id == boxId }
        if (targetBoxCheck != null &&
            targetBoxCheck.guest != null &&
            targetBoxCheck.host.uid != safeUser.uid &&
            targetBoxCheck.guest.uid != safeUser.uid
        ) {
            return null
        }

        _listeningBoxes.update { list ->
            list.map { box ->
                if (box.id != boxId) {
                    if (box.guest?.uid == safeUser.uid) {
                        previousBoxIdsToUnlink.add(box.id)
                        if (isCloudMode) {
                            try {
                                db?.getReference("listening_boxes/${box.id}")?.updateChildren(
                                    mapOf(
                                        "guestUid" to "",
                                        "guestName" to "",
                                        "guestUsername" to "",
                                        "guestAvatarUrl" to ""
                                    )
                                )
                            } catch (_: Exception) {
                            }
                        }
                        box.copy(guest = null)
                    } else box
                } else {
                    val isHost = box.host.uid == safeUser.uid
                    val isGuest = box.guest?.uid == safeUser.uid
                    when {
                        isHost || isGuest -> {
                            entered = box
                            box
                        }
                        box.guest == null -> {
                            val updatedBox = box.copy(guest = safeUser)
                            entered = updatedBox
                            if (isCloudMode) {
                                try {
                                    db?.getReference("listening_boxes/${box.id}")?.updateChildren(
                                        mapOf(
                                            "guestUid" to safeUser.uid,
                                            "guestName" to safeUser.displayName,
                                            "guestUsername" to safeUser.username,
                                            "guestAvatarUrl" to publicAvatarOrBlank(safeUser.avatarUrl)
                                        )
                                    )
                                } catch (_: Exception) {
                                }
                            }
                            updatedBox
                        }
                        else -> {
                            isFullForThirdUser = true
                            box
                        }
                    }
                }
            }
        }
        if (isFullForThirdUser) return null
        if (previousBoxIdsToUnlink.isNotEmpty()) {
            val stale = previousBoxIdsToUnlink.toSet()
            syncRoomToBoxId.entries.removeAll { it.value in stale }
        }
        if (!isCloudMode) persistDemoIfNeeded()
        if (autoJoinSync) {
            entered?.let { box ->
                linkSyncRoomToBox(box.syncRoomId, box.id)
                val label = if (box.guest != null) {
                    "Ô nghe nhạc • ${box.host.displayName} & ${box.guest.displayName}"
                } else {
                    "Ô nghe nhạc • ${box.host.displayName}"
                }
                joinSyncRoom(
                    roomId = box.syncRoomId,
                    roomLabel = label,
                    user = safeUser,
                    initialTrack = box.track,
                    roomType = "CONNECT_BOX"
                )
            }
        }
        return entered
    }

    fun leaveListeningBox(boxId: String, userUid: String): Boolean {
        val target = _listeningBoxes.value.find { it.id == boxId } ?: return false
        if (target.host.uid != userUid && target.guest?.uid != userUid) return false

        val activeId = _activeSyncRoomId.value
        val wasLinkedToActive = activeId != null && (
            activeId == target.syncRoomId || syncRoomToBoxId[activeId] == boxId
        )
        removeListeningBoxAndRoom(boxId)
        if (wasLinkedToActive && activeId != null) {
            _syncRooms.update { rooms ->
                val cur = rooms[activeId] ?: return@update rooms
                rooms + (activeId to cur.copy(
                    currentTrack = null,
                    queue = emptyList(),
                    isPlaying = false,
                    positionSeconds = 0f,
                    listenerProfiles = cur.listenerProfiles.filterNot { it.uid == userUid }
                ))
            }
            _activeSyncRoomId.value = null
        }
        return wasLinkedToActive
    }

    fun sendBoxReaction(boxId: String, emoji: String) {
        var nextEmojis: List<String> = emptyList()
        _listeningBoxes.update { list ->
            list.map { box ->
                if (box.id == boxId) {
                    nextEmojis = (box.floatingEmojis + emoji).takeLast(12)
                    box.copy(floatingEmojis = nextEmojis)
                } else box
            }
        }
        if (isCloudMode && nextEmojis.isNotEmpty()) {
            try {
                db?.getReference("listening_boxes/$boxId/floatingEmojis")?.setValue(nextEmojis)
            } catch (_: Exception) {
            }
        } else {
            persistDemoIfNeeded()
        }
    }

    fun sendBoxQuickMessage(boxId: String, sender: UserProfile, text: String) {
        if (text.isBlank()) return
        val now = System.currentTimeMillis() + _serverClockOffsetMs.value
        val msgId = "bmsg_${now}_${UUID.randomUUID().toString().take(6)}"
        val safeSender = sender.copy(email = "")
        val msg = ChatMessage(
            id = msgId,
            conversationId = boxId,
            sender = safeSender,
            type = MessageType.TEXT,
            text = text.trim(),
            createdAtEpochMs = now
        )
        _listeningBoxes.update { list ->
            list.map { box ->
                if (box.id == boxId) box.copy(roomMessages = box.roomMessages + msg) else box
            }
        }
        if (isCloudMode) {
            try {
                val map = mapOf(
                    "id" to msgId,
                    "conversationId" to boxId,
                    "senderUid" to safeSender.uid,
                    "senderName" to safeSender.displayName,
                    "senderUsername" to safeSender.username,
                    "senderAvatarUrl" to publicAvatarOrBlank(safeSender.avatarUrl),
                    "type" to MessageType.TEXT.name,
                    "text" to msg.text,
                    "createdAtEpochMs" to now
                )
                db?.getReference("listening_boxes/$boxId/roomMessages/$msgId")?.setValue(map)
            } catch (_: Exception) {
            }
        } else {
            persistDemoIfNeeded()
        }
    }

    fun changeBoxTrack(boxId: String, newTrack: MusicTrack, actor: UserProfile) {
        var syncId: String? = null
        var label = ""
        var prevTrackUrl = ""
        _listeningBoxes.update { list ->
            list.map { box ->
                if (box.id == boxId) {
                    syncId = box.syncRoomId
                    label = "Ô nghe nhạc • ${box.host.displayName}"
                    prevTrackUrl = box.track.originalUrl
                    box.copy(track = newTrack)
                } else box
            }
        }
        if (prevTrackUrl.isNotBlank() &&
            SharedAudioCloudSync.isSharedAudioUri(prevTrackUrl) &&
            prevTrackUrl != newTrack.originalUrl
        ) {
            SharedAudioCloudSync.deleteSharedAudio(appContext, prevTrackUrl)
        }
        if (isCloudMode) {
            try {
                db?.getReference("listening_boxes/$boxId/track")?.setValue(trackToMap(newTrack))
            } catch (_: Exception) {
            }
        } else {
            persistDemoIfNeeded()
        }
        syncId?.let { playTrackInSyncRoom(it, label, newTrack, actor, playImmediately = true) }
    }

    // ================= GROUP CHAT (MAX 10), NICKNAMES (1-1 & GROUP) & CHAT THEME =================

    fun getChatRecipientUids(conversationId: String, senderUid: String): List<String> {
        val conv = _conversations.value.find { it.id == conversationId } ?: return emptyList()
        return if (conv.isGroup) {
            val metaMembers = _convMetaById.value[conversationId]?.memberUids.orEmpty()
            (metaMembers + conv.memberUids)
                .filter { it.isNotBlank() && it != senderUid }
                .distinct()
        } else {
            listOfNotNull(conv.partner.uid.takeIf { it.isNotBlank() && it != senderUid })
        }
    }

    fun createGroupConversation(
        creator: UserProfile,
        rawGroupName: String,
        selectedMembers: List<UserProfile>
    ): Result<ChatConversation> {
        val cleanName = rawGroupName.trim().take(40)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Vui lòng nhập tên nhóm."))
        }
        val safeCreator = creator.copy(email = "")
        val uniqueOthers = selectedMembers
            .filter { it.uid.isNotBlank() && it.uid != safeCreator.uid }
            .distinctBy { it.uid }
        if (uniqueOthers.isEmpty()) {
            return Result.failure(IllegalArgumentException("Vui lòng chọn ít nhất 1 thành viên."))
        }
        if (uniqueOthers.size + 1 > MAX_GROUP_MEMBERS) {
            return Result.failure(IllegalArgumentException("Nhóm tối đa $MAX_GROUP_MEMBERS thành viên (gồm cả bạn)."))
        }

        val now = System.currentTimeMillis() + _serverClockOffsetMs.value
        val convId = "grp_${now}_${UUID.randomUUID().toString().take(6)}"
        val syncId = "sync_$convId"
        val allMemberUids = (listOf(safeCreator.uid) + uniqueOthers.map { it.uid }).distinct()
        val preview = "${safeCreator.displayName} đã tạo nhóm \"$cleanName\"."

        val conv = ChatConversation(
            id = convId,
            partner = UserProfile(uid = "", displayName = cleanName),
            lastMessagePreview = preview,
            lastUpdatedEpochMs = now,
            unreadCount = 0,
            syncRoomId = syncId,
            isGroup = true,
            groupName = cleanName,
            memberUids = allMemberUids,
            adminUid = safeCreator.uid,
            themeColorHex = 0L,
            nicknamesByUid = emptyMap()
        )
        confirmedConversations.add(convId)
        _conversations.update { listOf(conv) + it.filterNot { c -> c.id == convId } }
        _convMetaById.update { map ->
            map + (convId to ConversationMetaState(
                groupName = cleanName,
                memberUids = allMemberUids,
                adminUid = safeCreator.uid
            ))
        }

        if (isCloudMode) {
            val database = db
            if (database != null) {
                val convMap = mapOf(
                    "convId" to convId,
                    "syncRoomId" to syncId,
                    "isGroup" to true,
                    "groupName" to cleanName,
                    "adminUid" to safeCreator.uid,
                    "participants" to allMemberUids.associateWith { true },
                    "lastMessagePreview" to preview,
                    "lastUpdatedEpochMs" to now,
                    "themeColorHex" to 0L
                )
                database.getReference("conversations/$convId").setValue(convMap)
                    .addOnSuccessListener {
                        ensureMessageListener(convId)
                        ensureConversationMetaListener(convId)
                        ensureSyncRoomListener(syncId)
                        allMemberUids.forEach { mUid ->
                            database.getReference("user_conversations/$mUid/$convId").setValue(
                                mapOf(
                                    "convId" to convId,
                                    "isGroup" to true,
                                    "groupName" to cleanName,
                                    "partnerUid" to "",
                                    "syncRoomId" to syncId,
                                    "hidden" to false,
                                    "lastMessagePreview" to preview,
                                    "lastUpdatedEpochMs" to now,
                                    "unreadCount" to if (mUid == safeCreator.uid) 0 else 1
                                )
                            )
                        }
                        sendSystemNotice(
                            conversationId = convId,
                            sender = safeCreator,
                            text = preview,
                            bumpUnreadForPartner = false
                        )
                    }
                    .addOnFailureListener { err ->
                        _conversations.update { list -> list.filterNot { it.id == convId } }
                        reportSyncError("tạo nhóm trò chuyện", err)
                    }
            }
        } else {
            sendSystemNotice(convId, safeCreator, preview, bumpUnreadForPartner = false)
            persistDemoIfNeeded()
        }
        return Result.success(conv)
    }

    fun renameGroupConversation(conversationId: String, actor: UserProfile, rawNewName: String): Boolean {
        val conv = _conversations.value.find { it.id == conversationId && it.isGroup } ?: return false
        val cleanName = rawNewName.trim().take(40)
        if (cleanName.isBlank()) return false

        _conversations.update { list ->
            list.map { if (it.id == conversationId) it.copy(groupName = cleanName, partner = it.partner.copy(displayName = cleanName)) else it }
        }
        _convMetaById.update { map ->
            val cur = map[conversationId] ?: ConversationMetaState()
            map + (conversationId to cur.copy(groupName = cleanName))
        }

        if (isCloudMode) {
            try {
                val database = db ?: return true
                database.getReference("conversations/$conversationId/groupName").setValue(cleanName)
                val members = (_convMetaById.value[conversationId]?.memberUids.orEmpty() + conv.memberUids + actor.uid)
                    .filter { it.isNotBlank() }.distinct()
                members.forEach { mUid ->
                    database.getReference("user_conversations/$mUid/$conversationId/groupName").setValue(cleanName)
                }
            } catch (_: Exception) {
            }
        } else {
            persistDemoIfNeeded()
        }
        sendSystemNotice(
            conversationId = conversationId,
            sender = actor,
            text = "${actor.displayName} đã đổi tên nhóm thành \"$cleanName\".",
            bumpUnreadForPartner = false
        )
        return true
    }

    fun addMembersToGroup(conversationId: String, actor: UserProfile, newMembers: List<UserProfile>): Result<Int> {
        val conv = _conversations.value.find { it.id == conversationId && it.isGroup }
            ?: return Result.failure(IllegalArgumentException("Không tìm thấy nhóm."))
        val currentMembers = (_convMetaById.value[conversationId]?.memberUids.orEmpty() + conv.memberUids)
            .filter { it.isNotBlank() }.distinct()
        val toAdd = newMembers.filter { it.uid.isNotBlank() && it.uid !in currentMembers }.distinctBy { it.uid }
        if (toAdd.isEmpty()) {
            return Result.failure(IllegalArgumentException("Chưa chọn thành viên mới nào."))
        }
        if (currentMembers.size + toAdd.size > MAX_GROUP_MEMBERS) {
            return Result.failure(IllegalArgumentException("Nhóm tối đa $MAX_GROUP_MEMBERS thành viên (hiện có ${currentMembers.size})."))
        }

        val nextMembers = currentMembers + toAdd.map { it.uid }
        val effName = _convMetaById.value[conversationId]?.groupName?.takeIf { it.isNotBlank() } ?: conv.groupName
        val now = System.currentTimeMillis() + _serverClockOffsetMs.value
        val addedNames = toAdd.joinToString(", ") { it.displayName }

        _conversations.update { list ->
            list.map { if (it.id == conversationId) it.copy(memberUids = nextMembers) else it }
        }
        _convMetaById.update { map ->
            val cur = map[conversationId] ?: ConversationMetaState()
            map + (conversationId to cur.copy(memberUids = nextMembers))
        }

        if (isCloudMode) {
            try {
                val database = db ?: return Result.success(toAdd.size)
                val partUpdates = toAdd.associate { it.uid to true }
                // Ghi participants trước và chờ thành công rồi mới ghi user_conversations cho thành viên mới
                database.getReference("conversations/$conversationId/participants")
                    .updateChildren(partUpdates)
                    .addOnSuccessListener {
                        toAdd.forEach { m ->
                            database.getReference("user_conversations/${m.uid}/$conversationId").setValue(
                                mapOf(
                                    "convId" to conversationId,
                                    "isGroup" to true,
                                    "groupName" to effName,
                                    "partnerUid" to "",
                                    "syncRoomId" to conv.syncRoomId,
                                    "hidden" to false,
                                    "lastMessagePreview" to "${actor.displayName} đã thêm $addedNames vào nhóm.",
                                    "lastUpdatedEpochMs" to now,
                                    "unreadCount" to 1
                                )
                            )
                        }
                        sendSystemNotice(
                            conversationId = conversationId,
                            sender = actor,
                            text = "${actor.displayName} đã thêm $addedNames vào nhóm.",
                            bumpUnreadForPartner = false
                        )
                    }
                    .addOnFailureListener { err ->
                        reportSyncError("thêm thành viên nhóm", err)
                    }
            } catch (e: Exception) {
                reportSyncError("thêm thành viên nhóm", e)
            }
        } else {
            sendSystemNotice(
                conversationId = conversationId,
                sender = actor,
                text = "${actor.displayName} đã thêm $addedNames vào nhóm.",
                bumpUnreadForPartner = false
            )
            persistDemoIfNeeded()
        }
        return Result.success(toAdd.size)
    }

    fun leaveGroupConversation(conversationId: String, actor: UserProfile) {
        val conv = _conversations.value.find { it.id == conversationId && it.isGroup } ?: return
        val leaveText = "${actor.displayName} đã rời khỏi nhóm."
        if (isCloudMode) {
            val database = db
            if (database != null) {
                val now = System.currentTimeMillis() + _serverClockOffsetMs.value
                val msgId = "msg_${now}_${UUID.randomUUID().toString().take(6)}"
                val sysMsg = mapOf<String, Any?>(
                    "id" to msgId,
                    "conversationId" to conversationId,
                    "senderUid" to actor.uid,
                    "senderName" to actor.displayName,
                    "senderUsername" to actor.username,
                    "senderAvatarUrl" to publicAvatarOrBlank(actor.avatarUrl),
                    "type" to MessageType.SYSTEM.name,
                    "text" to leaveText,
                    "createdAtEpochMs" to now
                )
                val remaining = (_convMetaById.value[conversationId]?.memberUids.orEmpty() + conv.memberUids)
                    .filter { it.isNotBlank() && it != actor.uid }.distinct()
                // Ghi thông báo hệ thống khi còn quyền participant, xong mới gỡ participant và xoá khỏi danh sách
                database.getReference("messages/$conversationId/$msgId")
                    .setValue(sysMsg)
                    .addOnCompleteListener {
                        remaining.forEach { mUid ->
                            database.getReference("user_conversations/$mUid/$conversationId").updateChildren(
                                mapOf(
                                    "lastMessagePreview" to leaveText,
                                    "lastUpdatedEpochMs" to now
                                )
                            )
                        }
                        database.getReference("conversations/$conversationId/participants/${actor.uid}")
                            .removeValue()
                            .addOnCompleteListener {
                                deleteConversation(conversationId, actor.uid)
                            }
                    }
                return
            }
        }
        sendSystemNotice(conversationId, actor, leaveText, bumpUnreadForPartner = false)
        deleteConversation(conversationId, actor.uid)
        persistDemoIfNeeded()
    }

    fun setConversationNickname(
        conversationId: String,
        actor: UserProfile,
        targetUid: String,
        targetDisplayName: String,
        rawNickname: String
    ) {
        val conv = _conversations.value.find { it.id == conversationId } ?: return
        val cleanNick = rawNickname.trim().take(28)
        val currentMap = _convMetaById.value[conversationId]?.nicknamesByUid ?: conv.nicknamesByUid
        val nextMap = if (cleanNick.isBlank()) currentMap - targetUid else currentMap + (targetUid to cleanNick)

        _convMetaById.update { map ->
            val cur = map[conversationId] ?: ConversationMetaState()
            map + (conversationId to cur.copy(nicknamesByUid = nextMap))
        }
        _conversations.update { list ->
            list.map { if (it.id == conversationId) it.copy(nicknamesByUid = nextMap) else it }
        }

        val noticeText = if (cleanNick.isBlank()) {
            "${actor.displayName} đã xoá biệt danh của $targetDisplayName."
        } else {
            "${actor.displayName} đã đặt biệt danh cho $targetDisplayName là \"$cleanNick\"."
        }

        if (isCloudMode) {
            val database = db ?: return
            val writeAction = {
                try {
                    val ref = database.getReference("conversations/$conversationId/nicknames/$targetUid")
                    if (cleanNick.isBlank()) ref.removeValue() else ref.setValue(cleanNick)
                } catch (_: Exception) {
                }
                sendSystemNotice(conversationId, actor, noticeText, bumpUnreadForPartner = false)
            }
            if (!conv.isGroup && conv.partner.uid.isNotBlank() && conversationId !in confirmedConversations) {
                val now = System.currentTimeMillis() + _serverClockOffsetMs.value
                ensureCloudConversationExists(
                    convId = conversationId,
                    myUid = actor.uid,
                    partnerUid = conv.partner.uid,
                    syncRoomId = conv.syncRoomId.ifBlank { "sync_$conversationId" },
                    preview = noticeText,
                    now = now,
                    onReady = writeAction
                )
            } else {
                writeAction()
            }
        } else {
            sendSystemNotice(conversationId, actor, noticeText, bumpUnreadForPartner = false)
            persistDemoIfNeeded()
        }
    }

    fun setConversationThemeColor(
        conversationId: String,
        actor: UserProfile,
        colorHex: Long,
        colorLabel: String
    ) {
        val conv = _conversations.value.find { it.id == conversationId } ?: return
        _convMetaById.update { map ->
            val cur = map[conversationId] ?: ConversationMetaState()
            map + (conversationId to cur.copy(themeColorHex = colorHex))
        }
        _conversations.update { list ->
            list.map { if (it.id == conversationId) it.copy(themeColorHex = colorHex) else it }
        }

        val noticeText = "${actor.displayName} đã đổi màu cuộc trò chuyện sang $colorLabel."

        if (isCloudMode) {
            val database = db ?: return
            val writeAction = {
                try {
                    database.getReference("conversations/$conversationId/themeColorHex").setValue(colorHex)
                } catch (_: Exception) {
                }
                sendSystemNotice(conversationId, actor, noticeText, bumpUnreadForPartner = false)
            }
            if (!conv.isGroup && conv.partner.uid.isNotBlank() && conversationId !in confirmedConversations) {
                val now = System.currentTimeMillis() + _serverClockOffsetMs.value
                ensureCloudConversationExists(
                    convId = conversationId,
                    myUid = actor.uid,
                    partnerUid = conv.partner.uid,
                    syncRoomId = conv.syncRoomId.ifBlank { "sync_$conversationId" },
                    preview = noticeText,
                    now = now,
                    onReady = writeAction
                )
            } else {
                writeAction()
            }
        } else {
            sendSystemNotice(conversationId, actor, noticeText, bumpUnreadForPartner = false)
            persistDemoIfNeeded()
        }
    }

    companion object {
        const val MAX_GROUP_MEMBERS = 10
        const val LISTEN_INVITE_TIMEOUT_MS = 120_000L
        private const val DEFAULT_RTDB_URL =
            "https://latte-ad19f-default-rtdb.asia-southeast1.firebasedatabase.app"
    }
}
