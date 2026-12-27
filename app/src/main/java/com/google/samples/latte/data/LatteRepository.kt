package com.google.samples.latte.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.samples.latte.model.AppNotification
import com.google.samples.latte.model.ChatConversation
import com.google.samples.latte.model.ChatMessage
import com.google.samples.latte.model.FeedPost
import com.google.samples.latte.model.FriendRequestState
import com.google.samples.latte.model.FriendshipStatus
import com.google.samples.latte.model.NotificationType
import com.google.samples.latte.model.ListeningBox
import com.google.samples.latte.model.MessageType
import com.google.samples.latte.model.MusicSourceType
import com.google.samples.latte.model.MusicTrack
import com.google.samples.latte.model.PostComment
import com.google.samples.latte.model.SyncPlaybackState
import com.google.samples.latte.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * Kho dữ liệu trung tâm hỗ trợ đồng bộ Thời gian thực (Firebase Realtime DB cho phòng nhạc +
 * Reactive StateFlows cho UI mượt mà chuẩn 120Hz của Google).
 */
class LatteRepository(context: Context) {

    private val hasFirebase = FirebaseApp.getApps(context).isNotEmpty()
    private val _serverClockOffsetMs = MutableStateFlow(0L)
    val serverClockOffsetMs: StateFlow<Long> = _serverClockOffsetMs.asStateFlow()

    var onIncomingMessageListener: ((ChatConversation, ChatMessage) -> Unit)? = null
    var onIncomingActivityNotificationListener: ((AppNotification) -> Unit)? = null

    // Người dùng mẫu cho không gian mạng xã hội sống động
    private val userLanAnh = UserProfile(
        uid = "u_lananh",
        displayName = "Lan Anh",
        email = "lananh.music@gmail.com",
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
        email = "nam.dev@gmail.com",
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
        email = "thaovy.art@gmail.com",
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
        email = "quocanh.hn@gmail.com",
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

    // 1. BẢNG TIN (FEED)
    private val _posts = MutableStateFlow(
        listOf(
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
    )
    val posts: StateFlow<List<FeedPost>> = _posts.asStateFlow()

    // 2. TRÒ CHUYỆN (CONVERSATIONS & MESSAGES)
    private val _conversations = MutableStateFlow(
        listOf(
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
    )
    val conversations: StateFlow<List<ChatConversation>> = _conversations.asStateFlow()

    private val _messagesByConv = MutableStateFlow<Map<String, List<ChatMessage>>>(
        mapOf(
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
    )
    val messagesByConv: StateFlow<Map<String, List<ChatMessage>>> = _messagesByConv.asStateFlow()

    // 3. KẾT NỐI - Ô NGHE NHẠC (2-COLUMN GRID WITH MYSTERY / GUEST AVATAR)
    private val _listeningBoxes = MutableStateFlow(
        listOf(
            ListeningBox(
                id = "box_1",
                host = userLanAnh,
                guest = null, // Chưa có ai bấm vào -> Hiển thị Avatar Bí Ẩn (?)
                track = sampleTrackLofi,
                vibeTag = "Lofi học bài",
                inviteNote = "Tìm một bạn lạ cùng học bài & chạy deadline tối nay 📚",
                syncRoomId = "sync_box_1",
                createdAtEpochMs = System.currentTimeMillis() - 300_000L
            ),
            ListeningBox(
                id = "box_2",
                host = userHoangNam,
                guest = null, // Chưa có ai bấm vào -> Hiển thị Avatar Bí Ẩn (?)
                track = sampleTrackIndie,
                vibeTag = "Indie Việt",
                inviteNote = "Fan của Vũ. vào nghe cùng mình nhé!",
                syncRoomId = "sync_box_2",
                createdAtEpochMs = System.currentTimeMillis() - 650_000L
            ),
            ListeningBox(
                id = "box_3",
                host = userThaoVy,
                guest = userQuocanh, // Đã có người bấm vào -> Hiển thị Avatar của người nghe cùng!
                track = sampleTrackJazz,
                vibeTag = "Chill đêm khuya",
                inviteNote = "Jazz piano nhẹ nhàng thư giãn đầu óc ☕",
                syncRoomId = "sync_box_3",
                createdAtEpochMs = System.currentTimeMillis() - 1_200_000L
            ),
            ListeningBox(
                id = "box_4",
                host = userQuocanh,
                guest = null, // Chưa có ai bấm vào -> Hiển thị Avatar Bí Ẩn (?)
                track = sampleTrackSynth,
                vibeTag = "US-UK",
                inviteNote = "Synthwave xuyên màn đêm 🌌 Bấm vào nghe cùng!",
                syncRoomId = "sync_box_4",
                createdAtEpochMs = System.currentTimeMillis() - 2_400_000L
            )
        )
    )
    val listeningBoxes: StateFlow<List<ListeningBox>> = _listeningBoxes.asStateFlow()

    // 4. TRẠNG THÁI ĐỒNG BỘ NHẠC THỜI GIAN THỰC (SYNC ROOMS)
    private val _syncRooms = MutableStateFlow<Map<String, SyncPlaybackState>>(
        mapOf(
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
    )
    val syncRooms: StateFlow<Map<String, SyncPlaybackState>> = _syncRooms.asStateFlow()

    private val _activeSyncRoomId = MutableStateFlow<String?>(null)
    val activeSyncRoomId: StateFlow<String?> = _activeSyncRoomId.asStateFlow()

    // Ánh xạ phòng đồng bộ đang phát <-> ID lời mời Ô nghe nhạc để tự động xoá lời mời khi thoát nghe nhạc
    private val syncRoomToBoxId = mutableMapOf<String, String>()

    // 5. HỆ THỐNG BẠN BÈ & CHẶN (Reciprocal Friendships + Block list)
    private val knownUsersByUid = mutableMapOf<String, UserProfile>(
        userLanAnh.uid to userLanAnh,
        userHoangNam.uid to userHoangNam,
        userThaoVy.uid to userThaoVy,
        userQuocanh.uid to userQuocanh
    )
    private val seededFriendUsers = mutableSetOf<String>(
        userLanAnh.uid,
        userHoangNam.uid,
        userThaoVy.uid,
        userQuocanh.uid
    )
    private val _friendshipsByUser = MutableStateFlow<Map<String, Set<String>>>(
        mapOf(
            userLanAnh.uid to setOf(userHoangNam.uid, userThaoVy.uid, userQuocanh.uid),
            userHoangNam.uid to setOf(userLanAnh.uid, userThaoVy.uid, userQuocanh.uid),
            userThaoVy.uid to setOf(userLanAnh.uid, userHoangNam.uid, userQuocanh.uid),
            userQuocanh.uid to setOf(userLanAnh.uid, userHoangNam.uid, userThaoVy.uid)
        )
    )
    val friendshipsByUser: StateFlow<Map<String, Set<String>>> = _friendshipsByUser.asStateFlow()

    private val _blockedByUser = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val blockedByUser: StateFlow<Map<String, Set<String>>> = _blockedByUser.asStateFlow()

    // Hàng chờ lời mời kết bạn 2 chiều (cần người nhận bấm Xác nhận mới trở thành bạn bè)
    private val _outgoingFriendRequests = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val outgoingFriendRequests: StateFlow<Map<String, Set<String>>> = _outgoingFriendRequests.asStateFlow()

    private val _incomingFriendRequests = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val incomingFriendRequests: StateFlow<Map<String, Set<String>>> = _incomingFriendRequests.asStateFlow()

    // 6. THÔNG BÁO HOẠT ĐỘNG (thích bài viết, thích ảnh, bình luận, chia sẻ, lời mời kết bạn)
    private val _notifications = MutableStateFlow(
        listOf(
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
    )
    val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

    init {
        if (hasFirebase) {
            observeFirebaseClockOffset()
        }
    }

    private fun observeFirebaseClockOffset() {
        try {
            val offsetRef = FirebaseDatabase.getInstance().getReference(".info/serverTimeOffset")
            offsetRef.addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val offset = snapshot.getValue(Long::class.java) ?: 0L
                    _serverClockOffsetMs.value = offset
                }

                override fun onCancelled(error: DatabaseError) = Unit
            })
        } catch (_: Exception) {
        }
    }

    // ================= FEED ACTIONS =================

    fun createPost(
        author: UserProfile,
        text: String,
        imageUrls: List<String>,
        attachedTrack: MusicTrack?
    ) {
        val newPost = FeedPost(
            id = "post_${UUID.randomUUID().toString().take(8)}",
            author = author,
            text = text.trim(),
            imageUrls = imageUrls,
            attachedTrack = attachedTrack,
            createdAtEpochMs = System.currentTimeMillis()
        )
        _posts.update { listOf(newPost) + it }
    }

    fun toggleLikePost(postId: String, userUid: String) {
        _posts.update { current ->
            current.map { post ->
                if (post.id != postId) post
                else {
                    val updatedLikes = if (userUid in post.likedByUids) {
                        post.likedByUids - userUid
                    } else {
                        post.likedByUids + userUid
                    }
                    post.copy(likedByUids = updatedLikes)
                }
            }
        }
    }

    fun addComment(
        postId: String,
        author: UserProfile,
        text: String,
        parentCommentId: String? = null,
        replyToName: String? = null
    ) {
        if (text.isBlank()) return
        val comment = PostComment(
            id = "cmt_${UUID.randomUUID().toString().take(8)}",
            postId = postId,
            author = author,
            text = text.trim(),
            createdAtEpochMs = System.currentTimeMillis(),
            parentCommentId = parentCommentId,
            replyToName = replyToName
        )
        _posts.update { current ->
            current.map { post ->
                if (post.id == postId) post.copy(comments = post.comments + comment) else post
            }
        }
    }

    fun incrementShareCount(postId: String) {
        _posts.update { current ->
            current.map { post ->
                if (post.id == postId) post.copy(shareCount = post.shareCount + 1) else post
            }
        }
    }

    fun refreshPosts() {
        // Sắp xếp lại bài mới nhất lên đầu (khi gắn Firebase Firestore sẽ đồng bộ tải lại tại đây)
        _posts.update { current ->
            current.sortedByDescending { it.createdAtEpochMs }.toList()
        }
    }

    fun refreshConversations() {
        // Sắp xếp lại cuộc trò chuyện có tin mới nhất lên đầu (sẵn sàng đồng bộ Firestore)
        _conversations.update { current ->
            current.sortedByDescending { it.lastUpdatedEpochMs }.toList()
        }
    }

    fun refreshListeningBoxes() {
        // Ưu tiên ô nghe nhạc còn trống ghế chờ và mới tạo nhất (sẵn sàng đồng bộ Firestore)
        _listeningBoxes.update { current ->
            current.sortedWith(
                compareBy<ListeningBox> { if (it.guest == null) 0 else 1 }
                    .thenByDescending { it.createdAtEpochMs }
            )
        }
    }

    fun refreshNotifications() {
        // Sắp xếp lại thông báo mới nhất lên đầu (sẵn sàng đồng bộ Firestore)
        _notifications.update { current ->
            current.sortedByDescending { it.createdAtEpochMs }.toList()
        }
    }

    fun getUserProfile(uid: String): UserProfile? {
        knownUsersByUid[uid]?.let { return it }
        val sampleUsers = listOf(userLanAnh, userHoangNam, userThaoVy, userQuocanh)
        sampleUsers.find { it.uid == uid }?.let { return it }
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
        knownUsersByUid[updatedUser.uid] = updatedUser
        _posts.update { list ->
            list.map { post ->
                val newAuthor = if (post.author.uid == updatedUser.uid) updatedUser else post.author
                val newSharedBy = if (post.sharedBy?.uid == updatedUser.uid) updatedUser else post.sharedBy
                val newComments = post.comments.map { c ->
                    if (c.author.uid == updatedUser.uid) c.copy(author = updatedUser) else c
                }
                post.copy(author = newAuthor, sharedBy = newSharedBy, comments = newComments)
            }
        }
        _listeningBoxes.update { list ->
            list.map { box ->
                box.copy(
                    host = if (box.host.uid == updatedUser.uid) updatedUser else box.host,
                    guest = if (box.guest?.uid == updatedUser.uid) updatedUser else box.guest
                )
            }
        }
    }

    fun sharePostToProfile(originalPost: FeedPost, sharer: UserProfile, caption: String): FeedPost {
        val now = System.currentTimeMillis()
        // Giữ thông tin bài gốc kể cả khi người dùng chia sẻ lại một bài đã được chia sẻ trước đó
        val sharedEntry = FeedPost(
            id = "share_${UUID.randomUUID().toString().take(8)}",
            author = originalPost.author,
            text = originalPost.text,
            imageUrls = originalPost.imageUrls,
            attachedTrack = originalPost.attachedTrack,
            likedByUids = emptyList(),
            comments = emptyList(),
            shareCount = 0,
            createdAtEpochMs = now,
            sharedBy = sharer,
            shareCaption = caption.trim(),
            sharedAtEpochMs = now
        )
        _posts.update { current ->
            val bumped = current.map { post ->
                if (post.id == originalPost.id) post.copy(shareCount = post.shareCount + 1) else post
            }
            listOf(sharedEntry) + bumped
        }
        return sharedEntry
    }

    // ================= FRIENDSHIP & BLOCK ACTIONS =================

    fun ensureInitialFriendsFor(user: UserProfile) {
        if (user.uid.isBlank()) return
        knownUsersByUid[user.uid] = user
        if (user.uid !in seededFriendUsers) {
            seededFriendUsers.add(user.uid)
            // Mặc định kết bạn với Hoàng Nam, Thảo Vy, Quốc Anh (giữ Lan Anh ở trạng thái Kết bạn để tiện kiểm thử)
            val initialFriends = setOf(userHoangNam.uid, userThaoVy.uid, userQuocanh.uid)
            _friendshipsByUser.update { map ->
                val mutable = map.toMutableMap()
                val mySet = mutable[user.uid].orEmpty() + initialFriends
                mutable[user.uid] = mySet
                initialFriends.forEach { fUid ->
                    mutable[fUid] = mutable[fUid].orEmpty() + user.uid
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

    /**
     * Gửi lời mời kết bạn (KHÔNG tự trở thành bạn bè ngay — phải chờ người nhận xác nhận).
     */
    fun sendFriendRequest(currentUser: UserProfile, targetUser: UserProfile) {
        if (currentUser.uid == targetUser.uid) return
        if (isBlocked(currentUser.uid, targetUser.uid)) return
        if (targetUser.uid in _friendshipsByUser.value[currentUser.uid].orEmpty()) return
        if (targetUser.uid in _incomingFriendRequests.value[currentUser.uid].orEmpty()) return
        knownUsersByUid[currentUser.uid] = currentUser
        knownUsersByUid[targetUser.uid] = targetUser
        _outgoingFriendRequests.update { map ->
            val mutable = map.toMutableMap()
            mutable[currentUser.uid] = mutable[currentUser.uid].orEmpty() + targetUser.uid
            mutable
        }
        _incomingFriendRequests.update { map ->
            val mutable = map.toMutableMap()
            mutable[targetUser.uid] = mutable[targetUser.uid].orEmpty() + currentUser.uid
            mutable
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
    }

    /**
     * Nhận lời mời kết bạn mới từ người khác (từ Firebase sau này hoặc giả lập test thông báo).
     */
    fun receiveFriendRequest(fromUser: UserProfile, toUser: UserProfile): AppNotification? {
        if (fromUser.uid == toUser.uid) return null
        if (isBlocked(toUser.uid, fromUser.uid)) return null
        if (fromUser.uid in _friendshipsByUser.value[toUser.uid].orEmpty()) return null
        knownUsersByUid[fromUser.uid] = fromUser
        knownUsersByUid[toUser.uid] = toUser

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

        return pushActivityNotification(
            type = NotificationType.FRIEND_REQUEST,
            actor = fromUser,
            targetPostId = null,
            previewText = if (fromUser.hometown.isNotBlank()) "Sống tại ${fromUser.hometown}" else fromUser.bio,
            previewImageUrl = ""
        )
    }

    fun acceptFriendRequest(currentUser: UserProfile, requesterUser: UserProfile) {
        if (currentUser.uid == requesterUser.uid) return
        if (isBlocked(currentUser.uid, requesterUser.uid)) return
        knownUsersByUid[currentUser.uid] = currentUser
        knownUsersByUid[requesterUser.uid] = requesterUser

        cancelFriendRequest(requesterUser.uid, currentUser.uid)
        cancelFriendRequest(currentUser.uid, requesterUser.uid)

        _friendshipsByUser.update { map ->
            val mutable = map.toMutableMap()
            mutable[currentUser.uid] = mutable[currentUser.uid].orEmpty() + requesterUser.uid
            mutable[requesterUser.uid] = mutable[requesterUser.uid].orEmpty() + currentUser.uid
            mutable
        }

        _notifications.update { list ->
            list.map { item ->
                if (item.type == NotificationType.FRIEND_REQUEST &&
                    item.actor.uid == requesterUser.uid &&
                    item.requestState == FriendRequestState.PENDING
                ) {
                    item.copy(isRead = true, requestState = FriendRequestState.ACCEPTED)
                } else {
                    item
                }
            }
        }
    }

    fun declineFriendRequest(currentUid: String, requesterUid: String) {
        cancelFriendRequest(requesterUid, currentUid)
        cancelFriendRequest(currentUid, requesterUid)

        _notifications.update { list ->
            list.map { item ->
                if (item.type == NotificationType.FRIEND_REQUEST &&
                    item.actor.uid == requesterUid &&
                    item.requestState == FriendRequestState.PENDING
                ) {
                    item.copy(isRead = true, requestState = FriendRequestState.DECLINED)
                } else {
                    item
                }
            }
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
                } else {
                    item
                }
            }
        }
    }

    fun unblockUser(currentUid: String, targetUid: String) {
        _blockedByUser.update { map ->
            val mutable = map.toMutableMap()
            mutable[currentUid] = mutable[currentUid].orEmpty() - targetUid
            mutable
        }
    }

    // ================= ACTIVITY NOTIFICATIONS ACTIONS =================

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
            actor = actor,
            targetPostId = targetPostId,
            previewText = previewText.trim(),
            previewImageUrl = previewImageUrl,
            isRead = false,
            requestState = FriendRequestState.PENDING,
            createdAtEpochMs = System.currentTimeMillis()
        )
        _notifications.update { list -> listOf(item) + list }
        onIncomingActivityNotificationListener?.invoke(item)
        return item
    }

    fun markNotificationRead(notificationId: String) {
        _notifications.update { list ->
            list.map { if (it.id == notificationId) it.copy(isRead = true) else it }
        }
    }

    fun markAllNotificationsRead() {
        _notifications.update { list ->
            list.map { if (!it.isRead) it.copy(isRead = true) else it }
        }
    }

    fun getAllSampleUsers(): List<UserProfile> =
        listOf(userLanAnh, userHoangNam, userThaoVy, userQuocanh)

    // ================= CHAT & SYNCED MUSIC ACTIONS =================

    fun sendMessage(
        conversationId: String,
        sender: UserProfile,
        type: MessageType,
        text: String = "",
        mediaUrl: String = "",
        stickerEmoji: String = "",
        stickerLabel: String = "",
        attachedTrack: MusicTrack? = null
    ) {
        val message = ChatMessage(
            id = "msg_${UUID.randomUUID().toString().take(8)}",
            conversationId = conversationId,
            sender = sender,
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
            MessageType.IMAGE -> "📷 Đã gửi một hình ảnh"
            MessageType.VIDEO -> "🎬 Đã gửi một video"
            MessageType.STICKER -> "$stickerEmoji Nhãn dán: $stickerLabel"
            MessageType.GIF -> "GIF • " + text.ifBlank { "Ảnh động" }
            MessageType.MUSIC_SYNC -> "🎧 Nghe chung: ${attachedTrack?.title.orEmpty()}"
        }
        _conversations.update { list ->
            list.map { conv ->
                if (conv.id == conversationId) {
                    conv.copy(
                        lastMessagePreview = preview,
                        lastUpdatedEpochMs = System.currentTimeMillis(),
                        unreadCount = 0
                    )
                } else conv
            }.sortedByDescending { it.lastUpdatedEpochMs }
        }
    }

    fun toggleMessageReaction(conversationId: String, messageId: String, userUid: String, emoji: String) {
        _messagesByConv.update { map ->
            val msgs = map[conversationId].orEmpty().map { msg ->
                if (msg.id != messageId) msg
                else {
                    val nextReactions = msg.reactions.toMutableMap()
                    if (nextReactions[userUid] == emoji) nextReactions.remove(userUid)
                    else nextReactions[userUid] = emoji
                    msg.copy(reactions = nextReactions)
                }
            }
            map + (conversationId to msgs)
        }
    }

    fun markConversationRead(conversationId: String) {
        _conversations.update { list ->
            list.map { if (it.id == conversationId) it.copy(unreadCount = 0) else it }
        }
    }

    fun getConversation(conversationId: String): ChatConversation? =
        _conversations.value.find { it.id == conversationId }

    fun getRecentMessages(conversationId: String, limit: Int = 5): List<ChatMessage> =
        _messagesByConv.value[conversationId].orEmpty().takeLast(limit)

    /**
     * Tiếp nhận tin nhắn mới đến từ người khác (từ Firebase sau này hoặc giả lập test thông báo):
     * - Ghi tin nhắn vào hội thoại, tăng unreadCount (nếu không đang mở trực tiếp hội thoại đó).
     * - Kích hoạt onIncomingMessageListener để bật thông báo hệ thống kèm trả lời trực tiếp.
     */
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
            sender = sender,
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
            MessageType.STICKER -> "$stickerEmoji Nhãn dán: $stickerLabel"
            MessageType.GIF -> "GIF • " + text.ifBlank { "Ảnh động" }
            MessageType.MUSIC_SYNC -> "🎧 Nghe chung: ${attachedTrack?.title.orEmpty()}"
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
        return message
    }

    fun startOrOpenDirectChat(partner: UserProfile): ChatConversation {
        val existing = _conversations.value.find { it.partner.uid == partner.uid }
        if (existing != null) return existing

        val convId = "conv_${partner.uid}"
        val syncId = "sync_$convId"
        val newConv = ChatConversation(
            id = convId,
            partner = partner,
            lastMessagePreview = "Đã kết nối từ Ô nghe nhạc ✨",
            lastUpdatedEpochMs = System.currentTimeMillis(),
            unreadCount = 0,
            syncRoomId = syncId
        )
        _conversations.update { listOf(newConv) + it }
        return newConv
    }

    // ================= MUSIC TIME-SYNC ENGINE =================

    fun joinSyncRoom(roomId: String, roomLabel: String, user: UserProfile, initialTrack: MusicTrack? = null, roomType: String = "CHAT_SHARED") {
        _syncRooms.update { rooms ->
            val existing = rooms[roomId]
            val updated = if (existing != null) {
                val listeners = (existing.listenerProfiles.filterNot { it.uid == user.uid } + user)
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
                    updatedByUid = user.uid,
                    roomType = roomType,
                    listenerProfiles = listOf(user)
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
        roomType: String = "CHAT_SHARED"
    ) {
        _syncRooms.update { rooms ->
            val existing = rooms[roomId]
            // Bỏ hàng chờ: thay thế hoàn toàn bài trước bằng bài vừa thêm và phát ngay từ 0s
            val nextState = SyncPlaybackState(
                roomId = roomId,
                roomLabel = existing?.roomLabel?.ifBlank { roomLabel } ?: roomLabel,
                currentTrack = track,
                queue = listOf(track),
                isPlaying = true,
                positionSeconds = 0f,
                lastUpdatedEpochMs = System.currentTimeMillis() + _serverClockOffsetMs.value,
                updatedByUid = actor.uid,
                roomType = existing?.roomType ?: roomType,
                listenerProfiles = (existing?.listenerProfiles.orEmpty().filterNot { it.uid == actor.uid } + actor)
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
            _syncRooms.update { rooms -> rooms - box.syncRoomId }
            if (hasFirebase) {
                try {
                    FirebaseDatabase.getInstance().getReference("sync_rooms/${box.syncRoomId}").removeValue()
                } catch (_: Exception) {
                }
            }
        }
        return removed
    }

    fun leaveActiveSyncRoom(user: UserProfile): ListeningBox? {
        val roomId = _activeSyncRoomId.value ?: return null
        val existing = _syncRooms.value[roomId]
        val linkedBoxId = syncRoomToBoxId.remove(roomId)
            ?: _listeningBoxes.value.find { it.syncRoomId == roomId }?.id

        _syncRooms.update { rooms ->
            val cur = rooms[roomId] ?: return@update rooms
            // Thoát trình nghe nhạc = tắt nhạc hoàn toàn (xoá bài đang phát, hàng chờ & trạng thái phát)
            rooms + (roomId to cur.copy(
                currentTrack = null,
                queue = emptyList(),
                isPlaying = false,
                positionSeconds = 0f,
                listenerProfiles = cur.listenerProfiles.filterNot { it.uid == user.uid }
            ))
        }
        _activeSyncRoomId.value = null

        // Tự động xoá lời mời trên tab Kết nối nếu 1 người thoát nghe nhạc từ lời mời đó
        val removedBox = linkedBoxId?.let { removeListeningBoxAndRoom(it) }

        // Nếu thoát trình nghe nhạc chung trong đoạn hội thoại -> gửi thông báo cho bên kia biết
        if (existing?.roomType == "CHAT_SHARED") {
            val matchedConv = _conversations.value.find { it.syncRoomId == roomId }
            if (matchedConv != null) {
                val noticeMsg = ChatMessage(
                    id = "msg_leave_${UUID.randomUUID().toString().take(8)}",
                    conversationId = matchedConv.id,
                    sender = user,
                    type = MessageType.TEXT,
                    text = "🔔 ${user.displayName} đã rời nghe nhạc chung",
                    createdAtEpochMs = System.currentTimeMillis()
                )
                _messagesByConv.update { map ->
                    val list = map[matchedConv.id].orEmpty()
                    map + (matchedConv.id to (list + noticeMsg))
                }
                _conversations.update { list ->
                    list.map { conv ->
                        if (conv.id == matchedConv.id) {
                            conv.copy(
                                lastMessagePreview = "🔔 ${user.displayName} đã rời nghe nhạc chung",
                                lastUpdatedEpochMs = System.currentTimeMillis()
                            )
                        } else conv
                    }
                }
            }
        }
        return removedBox
    }

    private fun pushRoomToFirebaseIfConfigured(state: SyncPlaybackState) {
        if (!hasFirebase) return
        try {
            val ref = FirebaseDatabase.getInstance().getReference("sync_rooms/${state.roomId}")
            ref.setValue(
                mapOf(
                    "roomId" to state.roomId,
                    "videoId" to (state.currentTrack?.videoId ?: ""),
                    "title" to (state.currentTrack?.title ?: ""),
                    "artist" to (state.currentTrack?.artist ?: ""),
                    "isPlaying" to state.isPlaying,
                    "positionSeconds" to state.positionSeconds,
                    "lastUpdatedEpochMs" to state.lastUpdatedEpochMs,
                    "updatedByUid" to state.updatedByUid
                )
            )
        } catch (_: Exception) {
        }
    }

    // ================= CONNECT (Ô NGHE NHẠC VỚI NGƯỜI LẠ) =================

    fun createListeningBox(
        host: UserProfile,
        track: MusicTrack,
        vibeTag: String,
        inviteNote: String
    ): ListeningBox {
        val boxId = "box_${UUID.randomUUID().toString().take(8)}"
        val syncRoomId = "sync_$boxId"
        val newBox = ListeningBox(
            id = boxId,
            host = host,
            guest = null, // Khởi tạo với Avatar Bí Ẩn (?) chờ người lạ bấm vào
            track = track,
            vibeTag = vibeTag,
            inviteNote = inviteNote.ifBlank { "Vào nghe cùng mình bài này nhé!" },
            syncRoomId = syncRoomId,
            createdAtEpochMs = System.currentTimeMillis()
        )
        _listeningBoxes.update { listOf(newBox) + it }
        linkSyncRoomToBox(syncRoomId, boxId)
        joinSyncRoom(
            roomId = syncRoomId,
            roomLabel = "Ô nghe nhạc • ${host.displayName}",
            user = host,
            initialTrack = track,
            roomType = "CONNECT_BOX"
        )
        return newBox
    }

    /**
     * Khi người dùng bấm vào Ô nghe nhạc của người lạ:
     * - Nếu chưa có người nghe cùng (guest == null) và người bấm không phải chủ phòng -> cập nhật Avatar người nghe cùng!
     * - Đồng bộ hóa thời gian phát nhạc của cả 2 người.
     */
    fun enterListeningBox(
        boxId: String,
        user: UserProfile,
        autoJoinSync: Boolean = true
    ): ListeningBox? {
        var entered: ListeningBox? = null
        var isFullForThirdUser = false
        val previousBoxIdsToUnlink = mutableListOf<String>()
        val targetBoxCheck = _listeningBoxes.value.find { it.id == boxId }
        if (targetBoxCheck != null && targetBoxCheck.guest != null && targetBoxCheck.host.uid != user.uid && targetBoxCheck.guest.uid != user.uid) {
            return null
        }

        _listeningBoxes.update { list ->
            list.map { box ->
                if (box.id != boxId) {
                    // Giải phóng ghế cũ nếu người dùng chuyển sang một Ô nghe nhạc khác (tránh trùng tên ở 2 ô)
                    if (box.guest?.uid == user.uid) {
                        previousBoxIdsToUnlink.add(box.id)
                        box.copy(guest = null)
                    } else {
                        box
                    }
                } else {
                    val isHost = box.host.uid == user.uid
                    val isGuest = box.guest?.uid == user.uid
                    when {
                        isHost || isGuest -> {
                            entered = box
                            box
                        }
                        box.guest == null -> {
                            val updatedBox = box.copy(guest = user)
                            entered = updatedBox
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
                    user = user,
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
        _listeningBoxes.update { list ->
            list.map { box ->
                if (box.id == boxId) {
                    box.copy(floatingEmojis = (box.floatingEmojis + emoji).takeLast(12))
                } else box
            }
        }
    }

    fun sendBoxQuickMessage(boxId: String, sender: UserProfile, text: String) {
        if (text.isBlank()) return
        val msg = ChatMessage(
            id = "bmsg_${UUID.randomUUID().toString().take(8)}",
            conversationId = boxId,
            sender = sender,
            type = MessageType.TEXT,
            text = text.trim(),
            createdAtEpochMs = System.currentTimeMillis()
        )
        _listeningBoxes.update { list ->
            list.map { box ->
                if (box.id == boxId) box.copy(roomMessages = box.roomMessages + msg) else box
            }
        }
    }

    fun changeBoxTrack(boxId: String, newTrack: MusicTrack, actor: UserProfile) {
        var syncId: String? = null
        var label = ""
        _listeningBoxes.update { list ->
            list.map { box ->
                if (box.id == boxId) {
                    syncId = box.syncRoomId
                    label = "Ô nghe nhạc • ${box.host.displayName}"
                    box.copy(track = newTrack)
                } else box
            }
        }
        syncId?.let { playTrackInSyncRoom(it, label, newTrack, actor, playImmediately = true) }
    }
}
