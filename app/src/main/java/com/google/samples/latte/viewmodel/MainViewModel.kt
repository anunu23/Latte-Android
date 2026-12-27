package com.google.samples.latte.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.samples.latte.LatteApp
import com.google.samples.latte.data.AuthRepository
import com.google.samples.latte.data.LatteRepository
import com.google.samples.latte.data.LocalStateStorage
import com.google.samples.latte.model.ChatConversation
import com.google.samples.latte.model.ChatMessage
import com.google.samples.latte.model.FeedPost
import com.google.samples.latte.model.ListeningBox
import com.google.samples.latte.model.MessageType
import com.google.samples.latte.model.MusicTrack
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.util.AudioFileResolver
import com.google.samples.latte.util.DisplayRefreshRateManager
import com.google.samples.latte.util.ImageUploadEncoder
import com.google.samples.latte.util.SearchUtils
import com.google.samples.latte.util.SharedAudioCloudSync
import com.google.samples.latte.util.SharedMediaCloudSync
import com.google.samples.latte.util.VaultCategory
import com.google.samples.latte.util.YouTubeLinkParser
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val latteApp = application as LatteApp
    val authRepository: AuthRepository = latteApp.authRepository
    val repository: LatteRepository = latteApp.repository

    val currentUser = authRepository.currentUser
    val pendingSetupUser = authRepository.pendingSetupUser
    val isCheckingSession = authRepository.isCheckingSession
    val allUsers = repository.allUsers
    val posts = repository.posts
    val conversations = repository.conversations
    val messagesByConv = repository.messagesByConv
    val convMetaById = repository.convMetaById
    val sendingMessageIds = repository.sendingMessageIds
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

    private val _isSavingSetup = MutableStateFlow(false)
    val isSavingSetup: StateFlow<Boolean> = _isSavingSetup.asStateFlow()

    private val _setupErrorMessage = MutableStateFlow<String?>(null)
    val setupErrorMessage: StateFlow<String?> = _setupErrorMessage.asStateFlow()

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
        repository.onSyncErrorListener = { msg ->
            _snackbarMessage.value = msg
        }
        restoreExistingSession(application)
    }

    private fun restoreExistingSession(context: Context) {
        val fbBase = authRepository.getExistingFirebaseUserBase(context) ?: return
        val cached = LocalStateStorage.loadCachedCloudProfile(context, fbBase.uid)
        if (cached != null) {
            // Vào thẳng Home ngay bằng hồ sơ đệm cục bộ + SQLite RTDB cache (tránh văng ra màn hình Setup khi mở offline)
            val merged = cached.copy(email = fbBase.email, isOnline = true)
            authRepository.completeAuthenticatedSession(merged, isDemo = false)
            repository.attachCloudSession(merged)
            viewModelScope.launch {
                val res = repository.fetchCloudUserProfile(fbBase.uid)
                res.onSuccess { remote ->
                    if (remote != null && remote.username.isNotBlank()) {
                        val latest = remote.copy(email = fbBase.email, isOnline = true)
                        authRepository.completeAuthenticatedSession(latest, isDemo = false)
                        LocalStateStorage.saveCachedCloudProfile(context, latest)
                    } else if (remote == null || remote.username.isBlank()) {
                        // Chỉ đẩy về Setup nếu server xác nhận tài khoản này chưa có username
                        repository.detachCloudSession(null)
                        LocalStateStorage.clearCachedCloudProfile(context)
                        authRepository.requireProfileSetup(fbBase)
                    }
                }
            }
            return
        }

        viewModelScope.launch {
            authRepository.setCheckingSession(true)
            handleFirebaseBaseUser(fbBase)
            authRepository.setCheckingSession(false)
        }
    }

    private suspend fun handleFirebaseBaseUser(fbBase: UserProfile) {
        _setupErrorMessage.value = null
        val fetchRes = repository.fetchCloudUserProfile(fbBase.uid)
        fetchRes.onSuccess { existing ->
            if (existing != null && existing.username.isNotBlank()) {
                val merged = existing.copy(email = fbBase.email, isOnline = true)
                LocalStateStorage.saveCachedCloudProfile(getApplication(), merged)
                authRepository.completeAuthenticatedSession(merged, isDemo = false)
                repository.attachCloudSession(merged)
            } else {
                val prefill = if (existing != null) {
                    existing.copy(email = fbBase.email)
                } else {
                    fbBase
                }
                authRepository.requireProfileSetup(prefill)
            }
        }.onFailure { err ->
            val cached = LocalStateStorage.loadCachedCloudProfile(getApplication(), fbBase.uid)
            if (cached != null) {
                val merged = cached.copy(email = fbBase.email, isOnline = true)
                authRepository.completeAuthenticatedSession(merged, isDemo = false)
                repository.attachCloudSession(merged)
                _snackbarMessage.value = "Đang dùng dữ liệu đệm ngoại tuyến — sẽ tự đồng bộ khi có mạng."
            } else {
                authRepository.requireProfileSetup(fbBase)
                _setupErrorMessage.value =
                    "Không đọc được hồ sơ từ Firebase (${err.message ?: "kiểm tra mạng hoặc Rules"}). Hãy thử lại sau khi Publish Rules."
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun clearSetupError() {
        _setupErrorMessage.value = null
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

    suspend fun checkUsernameAvailability(rawUsername: String): Result<Boolean> {
        val activeUid = currentUser.value?.uid ?: pendingSetupUser.value?.uid ?: ""
        if (authRepository.isDemoMode) {
            val normalized = SearchUtils.normalizeUsername(rawUsername)
            val err = SearchUtils.validateUsername(normalized)
            if (err != null) return Result.failure(IllegalArgumentException(err))
            val taken = allUsers.value.any {
                it.uid != activeUid && SearchUtils.normalizeUsername(it.username) == normalized
            }
            return Result.success(!taken)
        }
        return repository.isUsernameAvailable(rawUsername, activeUid)
    }

    fun completeProfileSetup(displayName: String, rawUsername: String) {
        val base = pendingSetupUser.value ?: return
        val cleanName = displayName.trim()
        val cleanUsername = SearchUtils.normalizeUsername(rawUsername)
        if (cleanName.isBlank()) {
            _setupErrorMessage.value = "Vui lòng nhập tên hiển thị"
            return
        }
        val err = SearchUtils.validateUsername(cleanUsername)
        if (err != null) {
            _setupErrorMessage.value = err
            return
        }
        viewModelScope.launch {
            _isSavingSetup.value = true
            _setupErrorMessage.value = null
            val candidate = base.copy(
                displayName = cleanName,
                username = cleanUsername,
                isOnline = true
            )
            val res = repository.saveCloudUserProfile(candidate, previousUsername = base.username)
            _isSavingSetup.value = false
            res.onSuccess { saved ->
                LocalStateStorage.saveCachedCloudProfile(getApplication(), saved)
                authRepository.completeAuthenticatedSession(saved, isDemo = false)
                repository.attachCloudSession(saved)
                _snackbarMessage.value = "Chào mừng ${saved.displayName} (@${saved.username})!"
            }.onFailure { saveErr ->
                _setupErrorMessage.value = saveErr.message ?: "Không lưu được hồ sơ, vui lòng thử lại."
            }
        }
    }

    fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        hometown: String,
        birthDate: String,
        hobbies: List<String>,
        avatarUrl: String,
        coverUrl: String
    ) {
        val current = currentUser.value ?: return
        viewModelScope.launch {
            val encodedAvatar = ImageUploadEncoder.encodeAvatarUri(getApplication(), avatarUrl)
                .ifBlank { current.avatarUrl }
            val encodedCover = ImageUploadEncoder.encodeCoverUri(getApplication(), coverUrl)

            if (!authRepository.isDemoMode && repository.isCloudMode) {
                val candidate = current.copy(
                    displayName = displayName.trim().ifBlank { current.displayName },
                    username = SearchUtils.normalizeUsername(username).ifBlank { current.username },
                    bio = bio.trim(),
                    hometown = hometown.trim(),
                    birthDate = birthDate.trim(),
                    hobbies = hobbies.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                    avatarUrl = encodedAvatar,
                    coverUrl = encodedCover
                )
                val res = repository.saveCloudUserProfile(candidate, previousUsername = current.username)
                res.onSuccess { saved ->
                    val updated = authRepository.updateCurrentUserProfile(
                        displayName = saved.displayName,
                        username = saved.username,
                        bio = saved.bio,
                        hometown = saved.hometown,
                        birthDate = saved.birthDate,
                        hobbies = saved.hobbies,
                        avatarUrl = saved.avatarUrl,
                        coverUrl = saved.coverUrl
                    ) ?: return@onSuccess
                    repository.syncAuthorProfile(updated)
                    _snackbarMessage.value = "Đã cập nhật trang cá nhân!"
                }.onFailure { err ->
                    _snackbarMessage.value = err.message ?: "Không cập nhật được trang cá nhân"
                }
            } else {
                val updated = authRepository.updateCurrentUserProfile(
                    displayName = displayName,
                    username = username,
                    bio = bio,
                    hometown = hometown,
                    birthDate = birthDate,
                    hobbies = hobbies,
                    avatarUrl = encodedAvatar,
                    coverUrl = encodedCover
                ) ?: return@launch
                repository.syncAuthorProfile(updated)
                _snackbarMessage.value = "Đã cập nhật thông tin cá nhân!"
            }
        }
    }

    fun resolveUserProfile(uid: String): UserProfile? {
        val me = currentUser.value
        if (me != null && me.uid == uid) return me
        return repository.getUserProfile(uid)
    }

    fun ensureInitialFriends(user: UserProfile) {
        if (authRepository.isDemoMode) {
            repository.ensureInitialFriendsFor(user)
        }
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
            result.onSuccess { fbBase ->
                authRepository.setCheckingSession(true)
                handleFirebaseBaseUser(fbBase)
                authRepository.setCheckingSession(false)
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Không thể đăng nhập Google"
            }
        }
    }

    fun signInDemoGmail(name: String, email: String) {
        val profile = authRepository.signInDemoGmail(name, email)
        val restored = repository.attachDemoSession(profile)
        authRepository.completeAuthenticatedSession(restored, isDemo = true)
        _snackbarMessage.value = "Chào mừng ${restored.displayName} (@${restored.username})!"
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            val uid = currentUser.value?.uid ?: pendingSetupUser.value?.uid
            currentUser.value?.let { repository.leaveActiveSyncRoom(it) }
            repository.detachCloudSession(uid)
            authRepository.signOut(context)
            _setupErrorMessage.value = null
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
                if (track == null) {
                    _isResolvingLink.value = false
                    _snackbarMessage.value = "Link YouTube / YT Music không hợp lệ!"
                    return@launch
                }
            }
            val encodedImages = if (imageUrls.isNotEmpty() && repository.isCloudMode) {
                _isResolvingLink.value = true
                imageUrls.mapNotNull { raw ->
                    ImageUploadEncoder.encodePostImageUri(getApplication(), raw).takeIf { it.isNotBlank() }
                }
            } else if (imageUrls.isNotEmpty()) {
                _isResolvingLink.value = true
                imageUrls.mapNotNull { raw ->
                    ImageUploadEncoder.encodePostImageUri(getApplication(), raw).takeIf { it.isNotBlank() }
                }
            } else {
                imageUrls
            }
            _isResolvingLink.value = false

            repository.createPost(user, text, encodedImages, track)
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
        replyToName: String? = null,
        replyToUid: String? = null
    ) {
        val user = currentUser.value ?: return
        repository.addComment(postId, user, text, parentCommentId, replyToName, replyToUid)
    }

    fun deleteComment(postId: String, commentId: String) {
        val user = currentUser.value ?: return
        if (repository.deleteComment(postId, commentId, user.uid)) {
            _snackbarMessage.value = "Đã xoá bình luận"
        }
    }

    fun deletePost(postId: String) {
        val user = currentUser.value ?: return
        if (repository.deletePost(postId, user.uid)) {
            _snackbarMessage.value = "Đã xoá bài viết"
        }
    }

    fun deleteConversation(conversation: ChatConversation) {
        val user = currentUser.value ?: return
        if (repository.deleteConversation(conversation.id, user.uid)) {
            _snackbarMessage.value = "Đã xoá cuộc trò chuyện với ${conversation.partner.displayName}"
        }
    }

    fun setTypingStatus(conversationId: String, isTyping: Boolean) {
        val user = currentUser.value ?: return
        repository.setTypingStatus(conversationId, user.uid, isTyping)
    }

    fun markPresence(isOnline: Boolean) {
        val user = currentUser.value ?: return
        repository.markUserPresence(user.uid, isOnline)
    }

    fun createGroupConversation(
        groupName: String,
        selectedMembers: List<UserProfile>,
        onCreated: (ChatConversation) -> Unit
    ) {
        val user = currentUser.value ?: return
        val res = repository.createGroupConversation(user, groupName, selectedMembers)
        res.onSuccess { conv ->
            _snackbarMessage.value = "Đã tạo nhóm \"${conv.groupName}\"!"
            onCreated(conv)
        }.onFailure { err ->
            _snackbarMessage.value = err.message ?: "Không tạo được nhóm."
        }
    }

    fun renameGroup(conversationId: String, newName: String) {
        val user = currentUser.value ?: return
        if (repository.renameGroupConversation(conversationId, user, newName)) {
            _snackbarMessage.value = "Đã đổi tên nhóm thành \"${newName.trim()}\""
        }
    }

    fun addMembersToGroup(conversationId: String, members: List<UserProfile>) {
        val user = currentUser.value ?: return
        val res = repository.addMembersToGroup(conversationId, user, members)
        res.onSuccess { count ->
            _snackbarMessage.value = "Đã thêm $count thành viên vào nhóm!"
        }.onFailure { err ->
            _snackbarMessage.value = err.message ?: "Không thêm được thành viên."
        }
    }

    fun leaveGroup(conversationId: String) {
        val user = currentUser.value ?: return
        repository.leaveGroupConversation(conversationId, user)
        _snackbarMessage.value = "Đã rời khỏi nhóm trò chuyện."
    }

    fun setConversationNickname(conversationId: String, targetUid: String, targetDisplayName: String, nickname: String) {
        val user = currentUser.value ?: return
        repository.setConversationNickname(conversationId, user, targetUid, targetDisplayName, nickname)
    }

    fun setConversationThemeColor(conversationId: String, colorHex: Long, colorLabel: String) {
        val user = currentUser.value ?: return
        repository.setConversationThemeColor(conversationId, user, colorHex, colorLabel)
    }

    fun recallMessage(conversationId: String, messageId: String) {
        val user = currentUser.value ?: return
        if (repository.recallMessage(conversationId, messageId, user.uid)) {
            _snackbarMessage.value = "Đã thu hồi tin nhắn"
        }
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
    fun sendChatMessage(
        convId: String,
        type: MessageType,
        text: String,
        mediaUrl: String,
        stickerEmoji: String,
        stickerLabel: String,
        track: MusicTrack?,
        replyToMessage: ChatMessage? = null
    ) {
        val user = currentUser.value ?: return
        val isLocalUri = mediaUrl.startsWith("content://") || mediaUrl.startsWith("file://")
        val isDataUriSticker = type == MessageType.STICKER && mediaUrl.startsWith("data:image/", ignoreCase = true)
        if ((type == MessageType.IMAGE || type == MessageType.STICKER) && (isLocalUri || isDataUriSticker)) {
            viewModelScope.launch {
                val appCtx = getApplication<Application>()
                val recipients = repository.getChatRecipientUids(convId, user.uid)
                val bytesPair: Pair<ByteArray, String>? = when {
                    isDataUriSticker -> {
                        val comma = mediaUrl.indexOf("base64,")
                        if (comma != -1) {
                            val header = mediaUrl.substring(0, comma).lowercase()
                            val ext = when {
                                header.contains("gif") -> "gif"
                                header.contains("webp") -> "webp"
                                header.contains("png") -> "png"
                                else -> "jpg"
                            }
                            try {
                                android.util.Base64.decode(mediaUrl.substring(comma + 7), android.util.Base64.DEFAULT) to ext
                            } catch (_: Exception) { null }
                        } else null
                    }
                    type == MessageType.STICKER -> {
                        val b = SharedMediaCloudSync.compressChatImageToWebpBytes(appCtx, Uri.parse(mediaUrl), maxDimPx = 280, quality = 78)
                        b?.let { it to "webp" }
                    }
                    else -> {
                        val b = SharedMediaCloudSync.compressChatImageToWebpBytes(appCtx, Uri.parse(mediaUrl), maxDimPx = 1600, quality = 80)
                        b?.let { it to "webp" }
                    }
                }
                if (bytesPair == null || bytesPair.first.isEmpty()) {
                    _snackbarMessage.value = "Không đọc được ảnh/sticker đã chọn"
                    return@launch
                }
                val (plainBytes, ext) = bytesPair
                val cat = if (type == MessageType.STICKER) VaultCategory.STICKERS else VaultCategory.IMAGES
                val mime = "image/$ext"
                val relayRes = SharedMediaCloudSync.saveAndRelayBytes(
                    context = appCtx,
                    plainBytes = plainBytes,
                    ext = ext,
                    mimeType = mime,
                    category = cat,
                    uploaderUid = user.uid,
                    recipientUids = recipients,
                    uploadToCloud = repository.isCloudMode,
                    onLargeUploadStart = { _snackbarMessage.value = "Đang gửi ảnh lên trung chuyển..." }
                )
                relayRes.onSuccess { vaultRelayUrl ->
                    repository.sendMessage(
                        conversationId = convId,
                        sender = user,
                        type = type,
                        text = text,
                        mediaUrl = vaultRelayUrl,
                        stickerEmoji = stickerEmoji,
                        stickerLabel = stickerLabel,
                        attachedTrack = track,
                        replyToMessage = replyToMessage
                    )
                }.onFailure { err ->
                    _snackbarMessage.value = err.message ?: "Không gửi được ảnh/sticker"
                }
            }
        } else {
            repository.sendMessage(
                conversationId = convId,
                sender = user,
                type = type,
                text = text,
                mediaUrl = mediaUrl,
                stickerEmoji = stickerEmoji,
                stickerLabel = stickerLabel,
                attachedTrack = track,
                replyToMessage = replyToMessage
            )
            if (type == MessageType.VIDEO && repository.isCloudMode && mediaUrl.startsWith("content://")) {
                _snackbarMessage.value = "Video từ máy hiện chỉ xem được trên thiết bị của bạn (cần Firebase Storage để gửi qua mạng)."
            }
        }
    }

    fun sendKeyboardMediaMessage(
        context: Context,
        convId: String,
        uri: Uri,
        mimeHint: String?,
        replyToMessage: ChatMessage? = null,
        releasePermission: () -> Unit = {}
    ) {
        val user = currentUser.value ?: run {
            releasePermission()
            return
        }
        viewModelScope.launch {
            val capturedRes = try {
                SharedMediaCloudSync.captureUriToTempFileAsync(context, uri, mimeHint)
            } finally {
                try {
                    releasePermission()
                } catch (_: Exception) {
                }
            }
            val captured = capturedRes.getOrElse { err ->
                _snackbarMessage.value = err.message ?: "Không đọc được GIF/Sticker từ bàn phím"
                return@launch
            }
            val recipients = repository.getChatRecipientUids(convId, user.uid)
            val uploadRes = SharedMediaCloudSync.prepareAndUploadMedia(
                context = context,
                captured = captured,
                uploaderUid = user.uid,
                recipientUids = recipients,
                uploadToCloud = repository.isCloudMode,
                onLargeUploadStart = {
                    _snackbarMessage.value = "Đang gửi GIF/Sticker lên trung chuyển..."
                }
            )
            uploadRes.onSuccess { readyUrl ->
                val msgType = when {
                    captured.ext == "gif" -> MessageType.GIF
                    captured.ext == "webp" && captured.isAnimated -> MessageType.GIF
                    captured.ext == "webp" || captured.ext == "png" -> MessageType.STICKER
                    else -> MessageType.IMAGE
                }
                repository.sendMessage(
                    conversationId = convId,
                    sender = user,
                    type = msgType,
                    text = if (msgType == MessageType.GIF) "GIF" else "",
                    mediaUrl = readyUrl,
                    stickerEmoji = "",
                    stickerLabel = if (msgType == MessageType.STICKER) "Sticker" else "",
                    attachedTrack = null,
                    replyToMessage = replyToMessage
                )
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Không thể gửi GIF/Sticker từ bàn phím"
            }
        }
    }

    private fun submitChatTrackOrInvite(
        conversation: ChatConversation,
        user: UserProfile,
        track: MusicTrack,
        playNow: Boolean
    ) {
        val room = repository.syncRooms.value[conversation.syncRoomId]
        val isSessionAlreadyActive = room?.sessionActive == true && room.currentTrack != null
        if (isSessionAlreadyActive) {
            repository.playTrackInSyncRoom(
                roomId = conversation.syncRoomId,
                roomLabel = "Nghe chung • ${conversation.partner.displayName}",
                track = track,
                actor = user,
                playImmediately = playNow,
                roomType = "CHAT_SHARED",
                sessionActive = true
            )
            repository.sendSystemNotice(
                conversationId = conversation.id,
                sender = user,
                text = "${user.displayName} đã đổi bài hát: ${track.title}",
                bumpUnreadForPartner = false
            )
            repository.sendMessage(
                conversationId = conversation.id,
                sender = user,
                type = MessageType.MUSIC_SYNC,
                text = "Đã đổi bài hát",
                attachedTrack = track,
                bumpUnreadForPartner = false
            )
            _snackbarMessage.value = "Đã đổi bài nghe chung: ${track.title}"
        } else {
            repository.sendListenInvite(
                conversation = conversation,
                inviter = user,
                track = track
            )
            _snackbarMessage.value = "Đã gửi lời mời nghe chung tới ${conversation.partner.displayName} (hiệu lực 2 phút)"
        }
    }

    fun acceptListenInvite(conversation: ChatConversation, inviteId: String) {
        val user = currentUser.value ?: return
        val ok = repository.acceptListenInvite(conversation, user, inviteId)
        if (!ok) {
            _snackbarMessage.value = "Lời mời nghe nhạc đã hết hạn hoặc bị huỷ."
        }
    }

    fun declineListenInvite(conversation: ChatConversation, inviteId: String) {
        val user = currentUser.value ?: return
        repository.declineListenInvite(conversation, user, inviteId)
    }

    fun cancelListenInvite(conversation: ChatConversation, inviteId: String) {
        val user = currentUser.value ?: return
        repository.cancelListenInvite(conversation, user, inviteId)
        _snackbarMessage.value = "Đã huỷ lời mời nghe chung"
    }

    fun checkAndExpireListenInvites() {
        val convs = repository.conversations.value
        val rooms = repository.syncRooms.value
        convs.forEach { conv ->
            val room = rooms[conv.syncRoomId]
            val pId = room?.pendingInviteId
            if (!pId.isNullOrBlank()) {
                repository.expireListenInviteIfNeeded(conv, pId)
            }
            repository.messagesByConv.value[conv.id].orEmpty()
                .filter { !it.inviteId.isNullOrBlank() && it.inviteStatus == "PENDING" }
                .forEach { msg ->
                    msg.inviteId?.let { repository.expireListenInviteIfNeeded(conv, it) }
                }
        }
    }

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
                submitChatTrackOrInvite(conversation, user, track, playNow)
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
            val resolvedRes = AudioFileResolver.resolveFromUri(
                context = context,
                uri = uri,
                addedByUid = user.uid,
                addedByName = user.displayName
            )
            val rawTrack = resolvedRes.getOrElse { err ->
                _isResolvingLink.value = false
                _snackbarMessage.value = err.message ?: "Không thể đọc tệp âm thanh"
                return@launch
            }

            if (repository.isCloudMode) {
                _snackbarMessage.value = "Đang tải tệp nhạc (${rawTrack.audioFormat}) lên đồng bộ..."
            }
            val uploadRes = SharedAudioCloudSync.prepareAndUploadAudio(
                context = context,
                track = rawTrack,
                uploaderUid = user.uid,
                uploadToCloud = repository.isCloudMode
            )
            _isResolvingLink.value = false

            uploadRes.onSuccess { syncedTrack ->
                submitChatTrackOrInvite(conversation, user, syncedTrack, playNow = true)
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Không thể tải tệp âm thanh lên đồng bộ"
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
                submitChatTrackOrInvite(conversation, user, track, playNow = true)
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
