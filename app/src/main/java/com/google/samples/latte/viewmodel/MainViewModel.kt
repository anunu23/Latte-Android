package com.google.samples.latte.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.samples.latte.LatteApp
import com.google.samples.latte.data.AuthRepository
import com.google.samples.latte.data.LatteRepository
import com.google.samples.latte.model.ChatConversation
import com.google.samples.latte.model.FeedPost
import com.google.samples.latte.model.ListeningBox
import com.google.samples.latte.model.MessageType
import com.google.samples.latte.model.NotificationType
import com.google.samples.latte.model.MusicTrack
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.util.AudioFileResolver
import com.google.samples.latte.util.DisplayRefreshRateManager
import com.google.samples.latte.util.YouTubeLinkParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val latteApp = application as LatteApp
    val authRepository: AuthRepository = latteApp.authRepository
    val repository: LatteRepository = latteApp.repository

    val currentUser = authRepository.currentUser
    val posts = repository.posts
    val conversations = repository.conversations
    val messagesByConv = repository.messagesByConv
    val listeningBoxes = repository.listeningBoxes
    val syncRooms = repository.syncRooms
    val activeSyncRoomId = repository.activeSyncRoomId
    val serverClockOffsetMs = repository.serverClockOffsetMs
    val friendshipsByUser = repository.friendshipsByUser
    val blockedByUser = repository.blockedByUser
    val outgoingFriendRequests = repository.outgoingFriendRequests
    val incomingFriendRequests = repository.incomingFriendRequests
    val notifications = repository.notifications

    val activeSyncState = combine(syncRooms, activeSyncRoomId) { rooms, activeId ->
        activeId?.let { rooms[it] }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _useDynamicColor = MutableStateFlow(true)
    val useDynamicColor: StateFlow<Boolean> = _useDynamicColor.asStateFlow()

    private val _darkThemeOverride = MutableStateFlow<Boolean?>(null)
    val darkThemeOverride: StateFlow<Boolean?> = _darkThemeOverride.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(true)
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    val refreshRateState = DisplayRefreshRateManager.state

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isResolvingLink = MutableStateFlow(false)
    val isResolvingLink: StateFlow<Boolean> = _isResolvingLink.asStateFlow()

    private val _isRefreshingFeed = MutableStateFlow(false)
    val isRefreshingFeed: StateFlow<Boolean> = _isRefreshingFeed.asStateFlow()

    private val _feedRefreshTick = MutableStateFlow(0L)
    val feedRefreshTick: StateFlow<Long> = _feedRefreshTick.asStateFlow()

    private val _isRefreshingChat = MutableStateFlow(false)
    val isRefreshingChat: StateFlow<Boolean> = _isRefreshingChat.asStateFlow()

    private val _chatRefreshTick = MutableStateFlow(0L)
    val chatRefreshTick: StateFlow<Long> = _chatRefreshTick.asStateFlow()

    private val _isRefreshingConnect = MutableStateFlow(false)
    val isRefreshingConnect: StateFlow<Boolean> = _isRefreshingConnect.asStateFlow()

    private val _isRefreshingNotifications = MutableStateFlow(false)
    val isRefreshingNotifications: StateFlow<Boolean> = _isRefreshingNotifications.asStateFlow()

    private val _notificationsRefreshTick = MutableStateFlow(0L)
    val notificationsRefreshTick: StateFlow<Long> = _notificationsRefreshTick.asStateFlow()

    init {
        authRepository.checkExistingSession(application)
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun toggleDynamicColor(enabled: Boolean) {
        _useDynamicColor.value = enabled
    }

    fun setDarkThemeOverride(dark: Boolean?) {
        _darkThemeOverride.value = dark
    }

    fun toggleNotifications(enabled: Boolean) {
        _notificationsEnabled.value = enabled
        latteApp.notificationsEnabled = enabled
        _snackbarMessage.value = if (enabled) {
            "Đã bật thông báo tin nhắn"
        } else {
            "Đã tắt thông báo tin nhắn"
        }
    }

    fun updateProfile(
        displayName: String,
        bio: String,
        hometown: String,
        birthDate: String,
        hobbies: List<String>,
        avatarUrl: String,
        coverUrl: String
    ) {
        val updated = authRepository.updateCurrentUserProfile(
            displayName = displayName,
            bio = bio,
            hometown = hometown,
            birthDate = birthDate,
            hobbies = hobbies,
            avatarUrl = avatarUrl,
            coverUrl = coverUrl
        ) ?: return
        repository.syncAuthorProfile(updated)
        _snackbarMessage.value = "Đã cập nhật thông tin cá nhân!"
    }

    fun resolveUserProfile(uid: String): UserProfile? {
        val me = currentUser.value
        if (me != null && me.uid == uid) return me
        return repository.getUserProfile(uid)
    }

    fun ensureInitialFriends(user: UserProfile) {
        repository.ensureInitialFriendsFor(user)
    }

    fun sendFriendRequest(targetUser: UserProfile) {
        val me = currentUser.value ?: return
        repository.sendFriendRequest(me, targetUser)
        _snackbarMessage.value = "Đã gửi lời mời kết bạn tới ${targetUser.displayName} (chờ xác nhận)!"
    }

    fun cancelFriendRequest(targetUser: UserProfile) {
        val me = currentUser.value ?: return
        repository.cancelFriendRequest(me.uid, targetUser.uid)
        _snackbarMessage.value = "Đã hủy lời mời kết bạn tới ${targetUser.displayName}"
    }

    fun acceptFriendRequest(requesterUser: UserProfile) {
        val me = currentUser.value ?: return
        repository.acceptFriendRequest(me, requesterUser)
        _snackbarMessage.value = "Bạn và ${requesterUser.displayName} đã trở thành bạn bè!"
    }

    fun declineFriendRequest(requesterUser: UserProfile) {
        val me = currentUser.value ?: return
        repository.declineFriendRequest(me.uid, requesterUser.uid)
        _snackbarMessage.value = "Đã xóa lời mời kết bạn từ ${requesterUser.displayName}"
    }

    fun markNotificationRead(notificationId: String) {
        repository.markNotificationRead(notificationId)
    }

    fun markAllNotificationsRead() {
        repository.markAllNotificationsRead()
        _snackbarMessage.value = "Đã đánh dấu đọc tất cả thông báo"
    }

    fun unfriend(targetUser: UserProfile) {
        val me = currentUser.value ?: return
        repository.unfriend(me.uid, targetUser.uid)
        _snackbarMessage.value = "Đã hủy kết bạn với ${targetUser.displayName}"
    }

    fun blockUser(targetUser: UserProfile) {
        val me = currentUser.value ?: return
        repository.blockUser(me.uid, targetUser.uid)
        _snackbarMessage.value = "Đã chặn ${targetUser.displayName}"
    }

    fun unblockUser(targetUser: UserProfile) {
        val me = currentUser.value ?: return
        repository.unblockUser(me.uid, targetUser.uid)
        _snackbarMessage.value = "Đã bỏ chặn ${targetUser.displayName}"
    }

    // AUTH
    fun signInWithGoogle(activityContext: Context) {
        viewModelScope.launch {
            val result = authRepository.signInWithGoogleGmail(activityContext)
            result.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Không thể đăng nhập Google"
            }
        }
    }

    fun signInDemoGmail(name: String, email: String) {
        authRepository.signInDemoGmail(name, email)
        _snackbarMessage.value = "Chào mừng $name đã đăng nhập!"
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            currentUser.value?.let { repository.leaveActiveSyncRoom(it) }
            authRepository.signOut(context)
        }
    }

    // FEED
    fun publishPost(text: String, imageUrls: List<String>, youtubeUrl: String) {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            var track: MusicTrack? = null
            if (youtubeUrl.isNotBlank()) {
                _isResolvingLink.value = true
                track = YouTubeLinkParser.resolveTrackFromUrl(
                    rawUrl = youtubeUrl,
                    addedByUid = user.uid,
                    addedByName = user.displayName
                ).getOrNull()
                _isResolvingLink.value = false
                if (track == null) {
                    _snackbarMessage.value = "Link YouTube / YT Music không hợp lệ!"
                    return@launch
                }
            }
            repository.createPost(user, text, imageUrls, track)
            _snackbarMessage.value = "Đã đăng lên Bảng tin!"
        }
    }

    fun refreshFeed() {
        if (_isRefreshingFeed.value) return
        viewModelScope.launch {
            _isRefreshingFeed.value = true
            repository.refreshPosts()
            delay(500L)
            _feedRefreshTick.value = System.currentTimeMillis()
            _isRefreshingFeed.value = false
            _snackbarMessage.value = "Đã làm mới Bảng tin!"
        }
    }

    fun refreshConversations() {
        if (_isRefreshingChat.value) return
        viewModelScope.launch {
            _isRefreshingChat.value = true
            repository.refreshConversations()
            delay(500L)
            _chatRefreshTick.value = System.currentTimeMillis()
            _isRefreshingChat.value = false
            _snackbarMessage.value = "Đã làm mới Trò chuyện!"
        }
    }

    fun refreshListeningBoxes() {
        if (_isRefreshingConnect.value) return
        viewModelScope.launch {
            _isRefreshingConnect.value = true
            repository.refreshListeningBoxes()
            delay(500L)
            _isRefreshingConnect.value = false
            _snackbarMessage.value = "Đã làm mới Kết nối!"
        }
    }

    fun refreshNotifications() {
        if (_isRefreshingNotifications.value) return
        viewModelScope.launch {
            _isRefreshingNotifications.value = true
            repository.refreshNotifications()
            delay(500L)
            _notificationsRefreshTick.value = System.currentTimeMillis()
            _isRefreshingNotifications.value = false
            _snackbarMessage.value = "Đã làm mới Thông báo!"
        }
    }

    fun toggleLike(postId: String) {
        val user = currentUser.value ?: return
        repository.toggleLikePost(postId, user.uid)
    }

    fun commentOnPost(
        postId: String,
        text: String,
        parentCommentId: String? = null,
        replyToName: String? = null
    ) {
        val user = currentUser.value ?: return
        repository.addComment(postId, user, text, parentCommentId, replyToName)
    }

    fun sharePostToProfile(post: FeedPost, caption: String) {
        val user = currentUser.value ?: return
        repository.sharePostToProfile(post, user, caption)
        _snackbarMessage.value = "Đã chia sẻ bài viết về trang cá nhân!"
    }

    fun sharePostToChat(postId: String, conversation: ChatConversation, summaryText: String, track: MusicTrack?) {
        val user = currentUser.value ?: return
        repository.incrementShareCount(postId)
        repository.sendMessage(
            conversationId = conversation.id,
            sender = user,
            type = if (track != null) MessageType.MUSIC_SYNC else MessageType.TEXT,
            text = summaryText,
            attachedTrack = track
        )
        _snackbarMessage.value = "Đã chia sẻ bài viết tới ${conversation.partner.displayName}"
    }

    // CHAT & SYNCED MUSIC
    fun addYoutubeTrackToChatSync(
        conversation: ChatConversation,
        rawUrl: String,
        playNow: Boolean = true
    ) {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            _isResolvingLink.value = true
            val res = YouTubeLinkParser.resolveTrackFromUrl(
                rawUrl = rawUrl,
                addedByUid = user.uid,
                addedByName = user.displayName
            )
            _isResolvingLink.value = false
            res.onSuccess { track ->
                repository.playTrackInSyncRoom(
                    roomId = conversation.syncRoomId,
                    roomLabel = "Nghe chung • ${conversation.partner.displayName}",
                    track = track,
                    actor = user,
                    playImmediately = playNow,
                    roomType = "CHAT_SHARED"
                )
                repository.sendMessage(
                    conversationId = conversation.id,
                    sender = user,
                    type = MessageType.MUSIC_SYNC,
                    text = "Đã phát đồng bộ bài hát mới",
                    attachedTrack = track
                )
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Link nhạc không hợp lệ"
            }
        }
    }

    fun addAudioFileFromUriToChatSync(
        context: Context,
        conversation: ChatConversation,
        uri: Uri
    ) {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            _isResolvingLink.value = true
            val res = AudioFileResolver.resolveFromUri(
                context = context,
                uri = uri,
                addedByUid = user.uid,
                addedByName = user.displayName
            )
            _isResolvingLink.value = false
            res.onSuccess { track ->
                repository.playTrackInSyncRoom(
                    roomId = conversation.syncRoomId,
                    roomLabel = "Nghe chung • ${conversation.partner.displayName}",
                    track = track,
                    actor = user,
                    playImmediately = true,
                    roomType = "CHAT_SHARED"
                )
                repository.sendMessage(
                    conversationId = conversation.id,
                    sender = user,
                    type = MessageType.MUSIC_SYNC,
                    text = "Đã phát file âm thanh (${track.audioFormat})",
                    attachedTrack = track
                )
                _snackbarMessage.value = "Đang phát Native (${track.audioFormat}): ${track.title}"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Không thể đọc tệp âm thanh"
            }
        }
    }

    fun addDirectAudioUrlToChatSync(
        conversation: ChatConversation,
        rawUrl: String
    ) {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            _isResolvingLink.value = true
            val res = AudioFileResolver.resolveFromDirectUrl(
                rawUrl = rawUrl,
                addedByUid = user.uid,
                addedByName = user.displayName
            )
            _isResolvingLink.value = false
            res.onSuccess { track ->
                repository.playTrackInSyncRoom(
                    roomId = conversation.syncRoomId,
                    roomLabel = "Nghe chung • ${conversation.partner.displayName}",
                    track = track,
                    actor = user,
                    playImmediately = true,
                    roomType = "CHAT_SHARED"
                )
                repository.sendMessage(
                    conversationId = conversation.id,
                    sender = user,
                    type = MessageType.MUSIC_SYNC,
                    text = "Đã phát luồng âm thanh (${track.audioFormat})",
                    attachedTrack = track
                )
                _snackbarMessage.value = "Đang phát Native (${track.audioFormat}): ${track.title}"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Link âm thanh không hợp lệ"
            }
        }
    }

    // CONNECT (Ô NGHE NHẠC)
    fun createNewListeningBox(
        rawYoutubeUrl: String,
        vibeTag: String,
        inviteNote: String,
        onCreated: (ListeningBox) -> Unit
    ) {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            _isResolvingLink.value = true
            val res = YouTubeLinkParser.resolveTrackFromUrl(
                rawUrl = rawYoutubeUrl,
                addedByUid = user.uid,
                addedByName = user.displayName
            )
            _isResolvingLink.value = false
            res.onSuccess { track ->
                val created = repository.createListeningBox(
                    host = user,
                    track = track,
                    vibeTag = vibeTag,
                    inviteNote = inviteNote
                )
                _snackbarMessage.value = "Đã tạo Ô nghe nhạc của bạn!"
                onCreated(created)
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Vui lòng nhập đúng link YouTube hoặc YouTube Music"
            }
        }
    }

    fun updateTrackInsideBox(boxId: String, rawUrl: String) {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            _isResolvingLink.value = true
            val res = YouTubeLinkParser.resolveTrackFromUrl(rawUrl, user.uid, user.displayName)
            _isResolvingLink.value = false
            res.onSuccess { track ->
                repository.changeBoxTrack(boxId, track, user)
                _snackbarMessage.value = "Đã đổi nhạc đồng bộ: ${track.title}"
            }.onFailure {
                _snackbarMessage.value = "Link YouTube / YT Music không hợp lệ"
            }
        }
    }

    private var demoIncomingCursor = 0
    private var demoActivityCursor = 0

    /**
     * Hẹn giờ gửi 1 thông báo hoạt động mẫu sau delayMs để test:
     * lần lượt xoay vòng Lời mời kết bạn, Thích bài viết, Thích ảnh, Bình luận và Chia sẻ bài viết.
     */
    fun scheduleDemoActivityNotification(delayMs: Long = 3000L) {
        viewModelScope.launch {
            delay(delayMs)
            val me = currentUser.value ?: return@launch
            val sampleUsers = repository.getAllSampleUsers()
            val samplePost = repository.posts.value.firstOrNull { it.imageUrls.isNotEmpty() }
                ?: repository.posts.value.firstOrNull()
            val sampleImage = samplePost?.imageUrls?.firstOrNull()
                ?: "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=900"

            val step = demoActivityCursor % 5
            demoActivityCursor++

            when (step) {
                0 -> {
                    val candidate = sampleUsers.firstOrNull {
                        !repository.isBlocked(me.uid, it.uid) &&
                            it.uid !in repository.friendshipsByUser.value[me.uid].orEmpty()
                    } ?: sampleUsers.firstOrNull { !repository.isBlocked(me.uid, it.uid) }
                    if (candidate != null && candidate.uid !in repository.friendshipsByUser.value[me.uid].orEmpty()) {
                        repository.receiveFriendRequest(fromUser = candidate, toUser = me)
                    } else if (candidate != null) {
                        repository.pushActivityNotification(
                            type = NotificationType.POST_LIKE,
                            actor = candidate,
                            targetPostId = samplePost?.id,
                            previewText = samplePost?.text?.take(70).orEmpty(),
                            previewImageUrl = sampleImage
                        )
                    }
                }
                1 -> {
                    val actor = sampleUsers.getOrNull(0) ?: return@launch
                    repository.pushActivityNotification(
                        type = NotificationType.POST_LIKE,
                        actor = actor,
                        targetPostId = samplePost?.id,
                        previewText = samplePost?.text?.take(70).orEmpty(),
                        previewImageUrl = sampleImage
                    )
                }
                2 -> {
                    val actor = sampleUsers.getOrNull(2) ?: return@launch
                    repository.pushActivityNotification(
                        type = NotificationType.PHOTO_LIKE,
                        actor = actor,
                        targetPostId = samplePost?.id,
                        previewText = "Ảnh nổi bật trong album của bạn",
                        previewImageUrl = sampleImage
                    )
                }
                3 -> {
                    val actor = sampleUsers.getOrNull(1) ?: return@launch
                    repository.pushActivityNotification(
                        type = NotificationType.COMMENT,
                        actor = actor,
                        targetPostId = samplePost?.id,
                        previewText = "Bài nhạc này nghe chill cực kỳ luôn cậu ơi! 🎧",
                        previewImageUrl = sampleImage
                    )
                }
                else -> {
                    val actor = sampleUsers.getOrNull(3) ?: return@launch
                    repository.pushActivityNotification(
                        type = NotificationType.POST_SHARE,
                        actor = actor,
                        targetPostId = samplePost?.id,
                        previewText = samplePost?.text?.take(70).orEmpty(),
                        previewImageUrl = sampleImage
                    )
                }
            }
        }
    }

    /**
     * Hẹn giờ gửi 1 tin nhắn mẫu đến sau delayMs để người dùng kiểm tra thực tế:
     * banner thông báo heads-up, tên người gửi, nội dung, nút Trả lời trực tiếp và Mở tin nhắn.
     */
    fun scheduleDemoIncomingNotification(delayMs: Long = 3000L) {
        viewModelScope.launch {
            delay(delayMs)
            val conversations = repository.conversations.value
            val targetConv = conversations.firstOrNull { it.id != latteApp.visibleConversationId }
                ?: conversations.firstOrNull()
                ?: return@launch

            val sampleStep = demoIncomingCursor % 2
            demoIncomingCursor++

            if (sampleStep == 0) {
                repository.receiveIncomingMessage(
                    conversationId = targetConv.id,
                    sender = targetConv.partner,
                    type = MessageType.TEXT,
                    text = "Ê cậu ơi, tối nay rảnh không? Vào Latte nghe nhạc chung nhé! 🎧",
                    suppressUnread = latteApp.isAppInForeground && latteApp.visibleConversationId == targetConv.id
                )
            } else {
                repository.receiveIncomingMessage(
                    conversationId = targetConv.id,
                    sender = targetConv.partner,
                    type = MessageType.IMAGE,
                    text = "Vừa chụp góc cà phê này đẹp quá, bấm vào xem thử đi!",
                    mediaUrl = "https://images.unsplash.com/photo-1509042239860-f550ce710b93?w=1080",
                    suppressUnread = latteApp.isAppInForeground && latteApp.visibleConversationId == targetConv.id
                )
            }
        }
    }

    fun playTrackQuickly(track: MusicTrack, label: String) {
        val user = currentUser.value ?: return
        repository.playTrackInSyncRoom(
            roomId = "personal_${user.uid}",
            roomLabel = label,
            track = track,
            actor = user,
            playImmediately = true
        )
    }

    fun togglePostTrack(track: MusicTrack, label: String) {
        val user = currentUser.value ?: return
        val activeId = activeSyncRoomId.value
        val activeRoom = activeId?.let { syncRooms.value[it] }
        if (activeId != null && activeRoom?.currentTrack?.videoId == track.videoId) {
            repository.updateSyncPlayback(
                roomId = activeId,
                isPlaying = !activeRoom.isPlaying,
                positionSeconds = activeRoom.expectedPositionNow(serverClockOffsetMs.value),
                actorUid = user.uid
            )
        } else {
            playTrackQuickly(track, label)
        }
    }
}
