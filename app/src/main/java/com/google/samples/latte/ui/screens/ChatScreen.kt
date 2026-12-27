package com.google.samples.latte.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ContentInfoCompat
import androidx.core.view.ViewCompat
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import com.google.samples.latte.ui.components.rememberResolvedMediaState
import com.google.samples.latte.util.MediaExportHelper
import com.google.samples.latte.util.SharedMediaCloudSync
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import com.google.samples.latte.ui.theme.expressivePressScale
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.google.samples.latte.ui.theme.LocalMotionProfile
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import com.google.samples.latte.ui.theme.GoogleWindowTransitions
import com.google.samples.latte.ui.theme.stretchOverscroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Rect
import com.google.samples.latte.ui.components.ExpressiveModalBottomSheet
import com.google.samples.latte.ui.components.ExpressiveZoomAlertDialog
import com.google.samples.latte.ui.components.ExpressiveZoomDialog
import com.google.samples.latte.ui.components.ZoomVideoPlayerDialog
import com.google.samples.latte.ui.theme.captureBounds
import com.google.samples.latte.ui.theme.rememberBoundsHolder
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.samples.latte.data.MediaCatalog
import com.google.samples.latte.model.ChatConversation
import com.google.samples.latte.model.ChatMessage
import com.google.samples.latte.model.ConversationMetaState
import com.google.samples.latte.model.MessageType
import com.google.samples.latte.model.MusicTrack
import com.google.samples.latte.model.SyncPlaybackState
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.ui.components.GoogleEqualizerBars
import com.google.samples.latte.ui.components.ImageViewerDialog
import com.google.samples.latte.ui.components.LattePullToRefreshBox
import com.google.samples.latte.ui.components.MusicSourceBadge
import com.google.samples.latte.ui.components.ViewerImageItem
import com.google.samples.latte.ui.components.MusicTrackCover
import com.google.samples.latte.ui.components.UserAvatar
import com.google.samples.latte.util.SearchUtils
import com.google.samples.latte.util.TimeFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

private enum class MusicSyncSourceChoice {
    CHOOSER,
    YOUTUBE,
    AUDIO_FILE
}

@Composable
fun ChatScreen(
    currentUser: UserProfile,
    allUsers: List<UserProfile> = emptyList(),
    friendUsers: List<UserProfile> = emptyList(),
    conversations: List<ChatConversation>,
    messagesByConv: Map<String, List<ChatMessage>>,
    syncRooms: Map<String, SyncPlaybackState>,
    activeConversationId: String?,
    activeSyncRoomId: String? = null,
    openMusicSheetExternalTrigger: Boolean = false,
    onConsumedMusicSheetTrigger: () -> Unit = {},
    isResolvingLink: Boolean,
    onSelectConversation: (ChatConversation?) -> Unit,
    onSendMessage: (
        convId: String,
        type: MessageType,
        text: String,
        mediaUrl: String,
        stickerEmoji: String,
        stickerLabel: String,
        track: MusicTrack?,
        replyTo: ChatMessage?
    ) -> Unit,
    onToggleReaction: (convId: String, msgId: String, emoji: String) -> Unit,
    onSendKeyboardMedia: (
        convId: String,
        uri: Uri,
        mimeHint: String?,
        replyTo: ChatMessage?,
        releasePermission: () -> Unit
    ) -> Unit = { _, _, _, _, rel -> rel() },
    onRecallMessage: (convId: String, msgId: String) -> Unit = { _, _ -> },
    onDeleteConversation: (ChatConversation) -> Unit = {},
    onCreateGroup: (groupName: String, members: List<UserProfile>) -> Unit = { _, _ -> },
    onAddSyncedYoutubeTrack: (conv: ChatConversation, rawUrl: String, playNow: Boolean) -> Unit,
    onAddSyncedAudioFileUri: (conv: ChatConversation, uri: Uri) -> Unit,
    onAddSyncedDirectAudioUrl: (conv: ChatConversation, rawUrl: String) -> Unit,
    onJoinConversationSync: (ChatConversation, MusicTrack?) -> Unit,
    serverClockOffsetMs: Long = 0L,
    onAcceptListenInvite: (ChatConversation, String) -> Unit = { _, _ -> },
    onDeclineListenInvite: (ChatConversation, String) -> Unit = { _, _ -> },
    onCancelListenInvite: (ChatConversation, String) -> Unit = { _, _ -> },
    onExpireListenInvite: (ChatConversation, String) -> Unit = { _, _ -> },
    convMetaById: Map<String, ConversationMetaState> = emptyMap(),
    sendingMessageIds: Set<String> = emptySet(),
    onTypingChanged: (convId: String, isTyping: Boolean) -> Unit = { _, _ -> },
    isCoveredByOverlay: Boolean = false,
    isRefreshingConversations: Boolean = false,
    refreshTick: Long = 0L,
    onRefreshConversations: () -> Unit = {},
    bottomBarInset: Dp = 0.dp
) {
    val selectedConv = remember(conversations, activeConversationId) {
        conversations.find { it.id == activeConversationId }
    }
    val motion = LocalMotionProfile.current
    val haptics = LocalHapticFeedback.current
    val roomScope = rememberCoroutineScope()
    var roomAnimJob by remember { mutableStateOf<Job?>(null) }
    var animTargetConvId by remember { mutableStateOf(selectedConv?.id) }
    val roomProgress = remember { Animatable(if (selectedConv != null) 1f else 0f, visibilityThreshold = 0.002f) }
    var retainedConv by remember { mutableStateOf(selectedConv) }
    var roomOriginBounds by remember { mutableStateOf<Rect?>(null) }

    LaunchedEffect(selectedConv?.id) {
        val nextId = selectedConv?.id
        if (nextId != null) {
            if (nextId != animTargetConvId) {
                animTargetConvId = nextId
                retainedConv = selectedConv
                roomAnimJob?.cancel()
                roomAnimJob = roomScope.launch {
                    if (roomProgress.value <= 0.05f) roomProgress.snapTo(0f)
                    roomProgress.animateTo(1f, motion.drillInSpec())
                }
            }
        } else if (retainedConv != null && animTargetConvId != null) {
            animTargetConvId = null
            roomAnimJob?.cancel()
            roomAnimJob = roomScope.launch {
                roomProgress.animateTo(0f, motion.drillOutSpec())
                retainedConv = null
            }
        }
    }

    // Đồng bộ cử chỉ vuốt cạnh quay lại chạy đúng cùng 1 hiệu ứng với nút mũi tên quay lại trong phòng chat
    BackHandler(enabled = selectedConv != null && !isCoveredByOverlay) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onSelectConversation(null)
    }

    val latestDisplayConv = selectedConv ?: retainedConv
    val isRoomVisible = latestDisplayConv != null
    val isListInteractive = selectedConv == null

    Box(modifier = Modifier.fillMaxSize()) {
        // Giữ nguyên ConversationListView bên dưới để khi quay lại không phải khởi tạo/đo lại danh sách
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(0f)
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    layout(placeable.width, placeable.height) {
                        // Đọc roomProgress.value ở pha placement để không re-measure ConversationListView mỗi frame 120Hz
                        if (selectedConv == null || roomProgress.value < 0.995f) {
                            placeable.placeRelative(0, 0)
                        }
                    }
                }
                .graphicsLayer {
                    val p = roomProgress.value
                    translationX = -size.width * motion.drillParallaxFraction * p
                    alpha = (1f - 0.18f * p).coerceIn(0f, 1f)
                }
        ) {
            ConversationListView(
                currentUser = currentUser,
                friendUsers = friendUsers,
                conversations = conversations,
                messagesByConv = messagesByConv,
                convMetaById = convMetaById,
                syncRooms = syncRooms,
                isRefreshing = isRefreshingConversations,
                refreshTick = refreshTick,
                onRefresh = onRefreshConversations,
                bottomBarInset = bottomBarInset,
                onDeleteConversation = onDeleteConversation,
                onCreateGroup = onCreateGroup,
                onOpenConversation = { conv, origin ->
                    if (isListInteractive) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        roomOriginBounds = origin
                        animTargetConvId = conv.id
                        retainedConv = conv
                        roomAnimJob?.cancel()
                        roomAnimJob = roomScope.launch(start = CoroutineStart.UNDISPATCHED) {
                            if (roomProgress.value <= 0.05f) roomProgress.snapTo(0f)
                            roomProgress.animateTo(1f, motion.drillInSpec())
                        }
                        onSelectConversation(conv)
                    }
                }
            )
        }

        if (isRoomVisible && latestDisplayConv != null) {
            val containerColorScheme = MaterialTheme.colorScheme
            val containerIsDark = containerColorScheme.surface.luminance() < 0.5f
            val containerThemeHex = convMetaById[latestDisplayConv.id]?.themeColorHex ?: latestDisplayConv.themeColorHex
            val containerTheme = remember(containerThemeHex, containerIsDark, containerColorScheme) {
                ChatThemePalette.resolveTheme(
                    hex = containerThemeHex,
                    isDark = containerIsDark,
                    defaultAccent = containerColorScheme.primary,
                    defaultOnAccent = containerColorScheme.onPrimary,
                    defaultSurface = containerColorScheme.surface,
                    defaultSurfaceLow = containerColorScheme.surfaceContainerLow,
                    defaultSurfaceHigh = containerColorScheme.surfaceContainerHigh,
                    defaultPrimaryContainer = containerColorScheme.primaryContainer
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f)
                    .graphicsLayer {
                        val p = roomProgress.value.coerceIn(0f, 1f)
                        val inv = 1f - p
                        val startX = if (roomOriginBounds != null) size.width * 0.16f else size.width * motion.drillSlideFraction
                        translationX = if (selectedConv == null) size.width * inv else startX * inv
                        val s = 0.955f + 0.045f * p
                        scaleX = s
                        scaleY = s
                        val cornerDp = (inv * 24f).coerceIn(0f, 20f).dp
                        shape = RoundedCornerShape(cornerDp)
                        clip = cornerDp > 0.5.dp
                        alpha = if (selectedConv != null) {
                            (0.72f + 0.28f * p).coerceIn(0f, 1f)
                        } else {
                            (p / 0.55f).coerceIn(0f, 1f)
                        }
                    }
                    .chatThemeBackdrop(containerTheme)
            ) {
                ChatRoomView(
                    currentUser = currentUser,
                    conversation = latestDisplayConv,
                    messages = messagesByConv[latestDisplayConv.id].orEmpty(),
                    roomSyncState = syncRooms[latestDisplayConv.syncRoomId],
                    isPlayerAlreadyShowingRoom = activeSyncRoomId == latestDisplayConv.syncRoomId,
                    openMusicSheetExternalTrigger = openMusicSheetExternalTrigger,
                    onConsumedMusicSheetTrigger = onConsumedMusicSheetTrigger,
                    isResolvingLink = isResolvingLink,
                    onSendMessage = { type, text, mediaUrl, sEmoji, sLabel, track, replyTo ->
                        onSendMessage(latestDisplayConv.id, type, text, mediaUrl, sEmoji, sLabel, track, replyTo)
                    },
                    onSendKeyboardMedia = { uri, mimeHint, replyTo, releasePerm ->
                        onSendKeyboardMedia(latestDisplayConv.id, uri, mimeHint, replyTo, releasePerm)
                    },
                    onToggleReaction = { msgId, emoji ->
                        onToggleReaction(latestDisplayConv.id, msgId, emoji)
                    },
                    onRecallMessage = { msgId ->
                        onRecallMessage(latestDisplayConv.id, msgId)
                    },
                    onAddYoutubeMusic = { url, playNow ->
                        onAddSyncedYoutubeTrack(latestDisplayConv, url, playNow)
                    },
                    onAddAudioFileUri = { uri ->
                        onAddSyncedAudioFileUri(latestDisplayConv, uri)
                    },
                    onAddDirectAudioUrl = { url ->
                        onAddSyncedDirectAudioUrl(latestDisplayConv, url)
                    },
                    onConnectSyncBar = { clickedTrack ->
                        onJoinConversationSync(latestDisplayConv, clickedTrack)
                    },
                    serverClockOffsetMs = serverClockOffsetMs,
                    onAcceptListenInvite = { inviteId -> onAcceptListenInvite(latestDisplayConv, inviteId) },
                    onDeclineListenInvite = { inviteId -> onDeclineListenInvite(latestDisplayConv, inviteId) },
                    onCancelListenInvite = { inviteId -> onCancelListenInvite(latestDisplayConv, inviteId) },
                    onExpireListenInvite = { inviteId -> onExpireListenInvite(latestDisplayConv, inviteId) },
                    convMeta = convMetaById[latestDisplayConv.id],
                    sendingMessageIds = sendingMessageIds,
                    onTypingChanged = { isTyping -> onTypingChanged(latestDisplayConv.id, isTyping) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationListView(
    currentUser: UserProfile = UserProfile(),
    friendUsers: List<UserProfile> = emptyList(),
    conversations: List<ChatConversation>,
    messagesByConv: Map<String, List<ChatMessage>>,
    convMetaById: Map<String, ConversationMetaState> = emptyMap(),
    syncRooms: Map<String, SyncPlaybackState>,
    isRefreshing: Boolean = false,
    refreshTick: Long = 0L,
    onRefresh: () -> Unit = {},
    bottomBarInset: Dp = 0.dp,
    onDeleteConversation: (ChatConversation) -> Unit = {},
    onCreateGroup: (groupName: String, members: List<UserProfile>) -> Unit = { _, _ -> },
    onOpenConversation: (ChatConversation, Rect?) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var query by remember { mutableStateOf("") }
    var deleteTargetConv by remember { mutableStateOf<ChatConversation?>(null) }
    var showCreateGroupSheet by remember { mutableStateOf(false) }
    val filtered = remember(conversations, messagesByConv, convMetaById, query) {
        if (query.isBlank()) {
            conversations.map { it to null as String? }
        } else {
            conversations.mapNotNull { conv ->
                val meta = convMetaById[conv.id]
                val titleStr = conv.displayTitle(meta)
                val matchPartner = SearchUtils.matchesQuery(titleStr, query) ||
                    SearchUtils.matchesQuery(conv.partner.displayName, query) ||
                    SearchUtils.matchesQuery(conv.partner.username, query)
                val matchPreview = SearchUtils.matchesQuery(conv.lastMessagePreview, query)
                val matchedMsg = messagesByConv[conv.id].orEmpty()
                    .asReversed()
                    .firstOrNull { msg ->
                        msg.type != MessageType.SYSTEM && (
                            SearchUtils.matchesQuery(msg.text, query) ||
                            SearchUtils.matchesQuery(msg.stickerLabel, query) ||
                            SearchUtils.matchesQuery(msg.attachedTrack?.title.orEmpty(), query) ||
                            SearchUtils.matchesQuery(msg.attachedTrack?.artist.orEmpty(), query)
                        )
                    }
                if (matchPartner || matchPreview || matchedMsg != null) {
                    val snippet = if (!matchPartner && !matchPreview && matchedMsg != null) {
                        matchedMsg.text.ifBlank {
                            matchedMsg.attachedTrack?.title ?: matchedMsg.stickerLabel
                        }.takeIf { it.isNotBlank() }
                    } else null
                    conv to snippet
                } else {
                    null
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Tìm hội thoại, tin nhắn...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Xoá từ khoá")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(50),
                modifier = Modifier.weight(1f)
            )
            FilledTonalIconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showCreateGroupSheet = true
                },
                modifier = Modifier.size(50.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GroupAdd,
                    contentDescription = "Tạo nhóm trò chuyện"
                )
            }
        }

        LattePullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 48.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Text(
                    text = if (query.isBlank()) {
                        "Chưa có cuộc trò chuyện nào. Hãy sang tab Kết nối để tìm người dùng và bắt đầu nhắn tin!"
                    } else {
                        "Không tìm thấy cuộc trò chuyện hay tin nhắn khớp \"$query\". Để tìm người dùng mới, hãy chuyển sang tab Kết nối."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = bottomBarInset + 20.dp)
        ) {
            itemsIndexed(
                items = filtered,
                key = { _, pair -> pair.first.id },
                contentType = { _, _ -> "conversation" }
            ) { _, (conv, matchedSnippet) ->
                val activeRoom = syncRooms[conv.syncRoomId]
                val cardInteraction = remember { MutableInteractionSource() }
                val cardBounds = rememberBoundsHolder()
                var showConvMenu by remember(conv.id) { mutableStateOf(false) }
                Card(
                    modifier = Modifier
                        .animateItem()
                        .captureBounds(cardBounds)
                        .expressivePressScale(cardInteraction, pressedScale = 0.972f)
                        .clip(RoundedCornerShape(22.dp))
                        .combinedClickable(
                            interactionSource = cardInteraction,
                            indication = androidx.compose.foundation.LocalIndication.current,
                            onClick = { onOpenConversation(conv, cardBounds.rect) },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                deleteTargetConv = conv
                            }
                        ),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (conv.unreadCount > 0)
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        else
                            MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val convMeta = convMetaById[conv.id]
                        val convThemeHex = convMeta?.themeColorHex ?: conv.themeColorHex
                        val convAccent = ChatThemePalette.accentColor(convThemeHex, MaterialTheme.colorScheme.primary)
                        val convTitle = conv.displayTitle(convMeta)
                        if (conv.isGroup) {
                            Surface(
                                shape = CircleShape,
                                color = convAccent.copy(alpha = 0.16f),
                                modifier = Modifier.size(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Groups,
                                        contentDescription = convTitle,
                                        tint = convAccent,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        } else {
                            UserAvatar(user = conv.partner, size = 52.dp, showOnlineBadge = true)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = convTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (conv.unreadCount > 0) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = remember(conv.lastUpdatedEpochMs, refreshTick) { TimeFormatters.relativeTimeVi(conv.lastUpdatedEpochMs) },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            val typingOtherCount = convMeta?.typingByUid?.count { (u, isT) -> isT && u != currentUser.uid } ?: 0
                            val isPartnerTypingInList = typingOtherCount > 0
                            Text(
                                text = when {
                                    isPartnerTypingInList -> if (typingOtherCount > 1) "$typingOtherCount người đang nhập..." else "Đang nhập..."
                                    matchedSnippet != null -> "Khớp tin nhắn: $matchedSnippet"
                                    else -> conv.lastMessagePreview
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = if (isPartnerTypingInList) FontStyle.Italic else FontStyle.Normal,
                                fontWeight = if (isPartnerTypingInList) FontWeight.Medium else FontWeight.Normal,
                                color = if (isPartnerTypingInList || matchedSnippet != null) {
                                    convAccent
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (activeRoom?.isPlaying == true && activeRoom.currentTrack != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        GoogleEqualizerBars(isPlaying = activeRoom.isPlaying)
                                        Text(
                                            text = "Phòng nhạc: ${activeRoom.currentTrack.title}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        if (conv.unreadCount > 0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Badge(containerColor = convAccent, contentColor = ChatThemePalette.onAccentColor(convAccent)) {
                                Text(
                                    text = conv.unreadCount.toString(),
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                            }
                        }
                        Box {
                            IconButton(
                                onClick = { showConvMenu = true },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Tuỳ chọn hội thoại",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showConvMenu,
                                onDismissRequest = { showConvMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Xoá hội thoại", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showConvMenu = false
                                        deleteTargetConv = conv
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        }
        }
    }

    deleteTargetConv?.let { target ->
        ExpressiveZoomAlertDialog(
            title = if (target.isGroup) "Xoá nhóm \"${target.displayTitle(convMetaById[target.id])}\" khỏi danh sách?" else "Xoá hội thoại với ${target.displayTitle(convMetaById[target.id])}?",
            text = "Cuộc trò chuyện sẽ bị xoá khỏi danh sách tin nhắn của bạn. Bạn vẫn có thể mở lại sau này.",
            confirmText = "Xoá",
            confirmColor = MaterialTheme.colorScheme.error,
            onConfirm = { onDeleteConversation(target) },
            onDismiss = { deleteTargetConv = null }
        )
    }

    if (showCreateGroupSheet) {
        CreateGroupModalSheet(
            currentUser = currentUser,
            friendUsers = friendUsers,
            onCreateGroup = onCreateGroup,
            onDismiss = { showCreateGroupSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun ChatRoomView(
    currentUser: UserProfile,
    conversation: ChatConversation,
    messages: List<ChatMessage>,
    roomSyncState: SyncPlaybackState?,
    isPlayerAlreadyShowingRoom: Boolean,
    openMusicSheetExternalTrigger: Boolean,
    onConsumedMusicSheetTrigger: () -> Unit,
    isResolvingLink: Boolean,
    onSendMessage: (
        type: MessageType,
        text: String,
        mediaUrl: String,
        stickerEmoji: String,
        stickerLabel: String,
        track: MusicTrack?,
        replyTo: ChatMessage?
    ) -> Unit,
    onToggleReaction: (msgId: String, emoji: String) -> Unit,
    onSendKeyboardMedia: (
        uri: Uri,
        mimeHint: String?,
        replyTo: ChatMessage?,
        releasePermission: () -> Unit
    ) -> Unit = { _, _, _, rel -> rel() },
    onRecallMessage: (msgId: String) -> Unit = {},
    onAddYoutubeMusic: (url: String, playNow: Boolean) -> Unit,
    onAddAudioFileUri: (uri: Uri) -> Unit,
    onAddDirectAudioUrl: (url: String) -> Unit,
    onConnectSyncBar: (MusicTrack?) -> Unit,
    serverClockOffsetMs: Long = 0L,
    onAcceptListenInvite: (String) -> Unit = {},
    onDeclineListenInvite: (String) -> Unit = {},
    onCancelListenInvite: (String) -> Unit = {},
    onExpireListenInvite: (String) -> Unit = {},
    convMeta: ConversationMetaState? = null,
    sendingMessageIds: Set<String> = emptySet(),
    onTypingChanged: (Boolean) -> Unit = {}
) {
    var inputText by remember(conversation.id) { mutableStateOf("") }
    val haptics = LocalHapticFeedback.current
    var showAttachMenu by remember { mutableStateOf(false) }
    var showStickerSheet by remember { mutableStateOf(false) }
    var showGifSheet by remember { mutableStateOf(false) }
    var showMusicSyncSheet by remember { mutableStateOf(false) }
    var activeVideoUrl by remember { mutableStateOf<String?>(null) }
    var activeImageViewer by remember { mutableStateOf<Triple<List<ViewerImageItem>, Int, Rect?>?>(null) }
    val context = LocalContext.current
    val chatScope = rememberCoroutineScope()
    var focusRequestTick by remember { mutableIntStateOf(0) }
    var menuTargetMsgId by remember { mutableStateOf<String?>(null) }
    var recallConfirmMsgId by remember { mutableStateOf<String?>(null) }
    var replyTargetMsg by remember(conversation.id) { mutableStateOf<ChatMessage?>(null) }
    var infoTargetMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var highlightedMsgId by remember { mutableStateOf<String?>(null) }
    var mediaConfigVersion by remember { mutableIntStateOf(0) }
    var pendingSaveMsg by remember { mutableStateOf<ChatMessage?>(null) }

    val triggerSaveChatMedia: (ChatMessage) -> Unit = { targetMsg ->
        chatScope.launch {
            val isGif = targetMsg.type == MessageType.GIF
            val res = MediaExportHelper.saveToGallery(
                context = context,
                rawUrl = targetMsg.mediaUrl,
                isGifHint = isGif
            )
            res.onSuccess { msg ->
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Lưu về máy thất bại.", Toast.LENGTH_LONG).show()
            }
        }
    }

    val legacyStoragePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingSaveMsg
        pendingSaveMsg = null
        if (granted && pending != null) {
            triggerSaveChatMedia(pending)
        } else if (!granted) {
            Toast.makeText(context, "Bạn cần cấp quyền lưu trữ để lưu ảnh về máy.", Toast.LENGTH_SHORT).show()
        }
    }

    val startReplyingTo: (ChatMessage) -> Unit = { target ->
        replyTargetMsg = target
        focusRequestTick++
    }

    LaunchedEffect(highlightedMsgId) {
        if (highlightedMsgId != null) {
            delay(1400L)
            highlightedMsgId = null
        }
    }
    val chatThemeHex = convMeta?.themeColorHex ?: conversation.themeColorHex
    val colorScheme = MaterialTheme.colorScheme
    val isDarkTheme = colorScheme.surface.luminance() < 0.5f
    val roomTheme = remember(chatThemeHex, isDarkTheme, colorScheme) {
        ChatThemePalette.resolveTheme(
            hex = chatThemeHex,
            isDark = isDarkTheme,
            defaultAccent = colorScheme.primary,
            defaultOnAccent = colorScheme.onPrimary,
            defaultSurface = colorScheme.surface,
            defaultSurfaceLow = colorScheme.surfaceContainerLow,
            defaultSurfaceHigh = colorScheme.surfaceContainerHigh,
            defaultPrimaryContainer = colorScheme.primaryContainer
        )
    }
    val chatAccent = roomTheme.accent
    val chatOnAccent = roomTheme.onAccent
    val typingOthersUids = convMeta?.typingByUid?.filter { (u, v) -> v && u != currentUser.uid }?.keys.orEmpty()
    val isPartnerTyping = typingOthersUids.isNotEmpty()
    val typingLabelText = when {
        typingOthersUids.size > 1 -> "${typingOthersUids.size} người đang nhập..."
        typingOthersUids.size == 1 && conversation.isGroup -> {
            val tUid = typingOthersUids.first()
            val tName = messages.lastOrNull { it.sender.uid == tUid }?.sender?.displayName
                ?.let { conversation.effectiveNameFor(tUid, it, convMeta) } ?: "Ai đó"
            "$tName đang nhập..."
        }
        else -> "Đang nhập..."
    }
    val partnerDeliveredAt = convMeta?.deliveredAtByUid?.get(conversation.partner.uid) ?: 0L
    val partnerSeenAt = convMeta?.seenAtByUid?.get(conversation.partner.uid) ?: 0L
    val lastMyMsgId = remember(messages, currentUser.uid) {
        messages.lastOrNull {
            it.sender.uid == currentUser.uid &&
                it.type != MessageType.SYSTEM &&
                it.inviteId.isNullOrBlank()
        }?.id
    }

    // Đồng bộ trạng thái "Đang nhập..." (tự tắt sau 2,8 giây ngừng gõ hoặc khi rời phòng chat)
    LaunchedEffect(conversation.id, inputText) {
        if (inputText.isNotBlank()) {
            onTypingChanged(true)
            delay(2800L)
            onTypingChanged(false)
        } else {
            onTypingChanged(false)
        }
    }
    DisposableEffect(conversation.id) {
        onDispose {
            onTypingChanged(false)
        }
    }

    LaunchedEffect(openMusicSheetExternalTrigger) {
        if (openMusicSheetExternalTrigger) {
            showMusicSyncSheet = true
            onConsumedMusicSheetTrigger()
        }
    }

    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val latestMessagesSize by rememberUpdatedState(messages.size)

    var didInitialScroll by remember(conversation.id) { mutableStateOf(false) }

    LaunchedEffect(conversation.id, messages.size, isPartnerTyping) {
        val totalItems = messages.size + (if (isPartnerTyping) 1 else 0)
        if (totalItems > 0) {
            val targetIdx = totalItems - 1
            if (!didInitialScroll) {
                didInitialScroll = true
                listState.scrollToItem(targetIdx)
            } else {
                listState.animateScrollToItem(targetIdx)
            }
        }
    }

    // Theo dõi trạng thái bàn phím qua snapshotFlow để KHÔNG recompose toàn bộ ChatRoomView mỗi frame bàn phím trượt
    LaunchedEffect(conversation.id, imeInsets, density) {
        snapshotFlow { imeInsets.getBottom(density) > 0 }
            .distinctUntilChanged()
            .collect { isOpen ->
                if (isOpen && latestMessagesSize > 0) {
                    listState.scrollToItem(latestMessagesSize - 1)
                }
            }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { onSendMessage(MessageType.IMAGE, "", it.toString(), "", "", null, replyTargetMsg); replyTargetMsg = null }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { onSendMessage(MessageType.VIDEO, "Video chia sẻ", it.toString(), "", "", null, replyTargetMsg); replyTargetMsg = null }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
    ) {
        if (roomSyncState?.sessionActive == true && roomSyncState.currentTrack != null && !isPlayerAlreadyShowingRoom) {
            Surface(
                onClick = { onConnectSyncBar(null) },
                color = if (roomTheme.isDefault) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else roomTheme.musicCardColor,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GoogleEqualizerBars(isPlaying = roomSyncState.isPlaying)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Phòng đang có nhạc • ${roomSyncState.currentTrack.title}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Chạm để bật trình phát đồng bộ phía trên",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    MusicSourceBadge(roomSyncState.currentTrack.sourceType, roomSyncState.currentTrack.audioFormat)
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .stretchOverscroll(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }, contentType = { it.type }) { msg ->
                val isMe = msg.sender.uid == currentUser.uid
                val isSending = msg.id in sendingMessageIds
                val groupSeenCount = if (conversation.isGroup && isMe) {
                    convMeta?.seenAtByUid?.count { (u, ts) -> u != currentUser.uid && ts >= msg.createdAtEpochMs && ts > 0L } ?: 0
                } else 0
                val groupDeliveredCount = if (conversation.isGroup && isMe) {
                    convMeta?.deliveredAtByUid?.count { (u, ts) -> u != currentUser.uid && ts >= msg.createdAtEpochMs && ts > 0L } ?: 0
                } else 0
                val receiptStatus: MessageReceiptStatus? = if (
                    isMe &&
                    msg.type != MessageType.SYSTEM &&
                    msg.inviteId.isNullOrBlank() &&
                    (msg.id == lastMyMsgId || isSending)
                ) {
                    when {
                        isSending -> MessageReceiptStatus.SENDING
                        conversation.isGroup && groupSeenCount > 0 -> MessageReceiptStatus.SEEN
                        conversation.isGroup && groupDeliveredCount > 0 -> MessageReceiptStatus.DELIVERED
                        !conversation.isGroup && partnerSeenAt >= msg.createdAtEpochMs && partnerSeenAt > 0L -> MessageReceiptStatus.SEEN
                        !conversation.isGroup && partnerDeliveredAt >= msg.createdAtEpochMs && partnerDeliveredAt > 0L -> MessageReceiptStatus.DELIVERED
                        else -> MessageReceiptStatus.SENT
                    }
                } else null
                val senderEffectiveName = conversation.effectiveNameFor(msg.sender.uid, msg.sender.displayName, convMeta)
                Box(modifier = Modifier.animateItem()) {
                    ChatMessageBubble(
                    message = msg,
                    isMe = isMe,
                    isGroup = conversation.isGroup,
                    senderEffectiveName = senderEffectiveName,
                    chatAccent = chatAccent,
                    chatOnAccent = chatOnAccent,
                    themeSpec = roomTheme,
                    groupSeenCount = groupSeenCount,
                    convMeta = convMeta,
                    conversation = conversation,
                    currentUserUid = currentUser.uid,
                    partner = conversation.partner,
                    receiptStatus = receiptStatus,
                    allMessages = messages,
                    isHighlighted = highlightedMsgId == msg.id,
                    isMenuExpanded = menuTargetMsgId == msg.id,
                    onDismissMenu = {
                        if (menuTargetMsgId == msg.id) menuTargetMsgId = null
                    },
                    onLongPress = {
                        if (!msg.isRecalled && msg.type != MessageType.SYSTEM) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            menuTargetMsgId = msg.id
                        }
                    },
                    onToggleReaction = { emoji ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleReaction(msg.id, emoji)
                        menuTargetMsgId = null
                    },
                    onReplyAction = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        menuTargetMsgId = null
                        startReplyingTo(msg)
                    },
                    onSwipeReply = {
                        startReplyingTo(msg)
                    },
                    onCopyAction = { copyText ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Latte", copyText))
                        Toast.makeText(context, "Đã sao chép tin nhắn", Toast.LENGTH_SHORT).show()
                        menuTargetMsgId = null
                    },
                    onRecallAction = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        menuTargetMsgId = null
                        recallConfirmMsgId = msg.id
                    },
                    onSaveMediaAction = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        menuTargetMsgId = null
                        if (MediaExportHelper.needsLegacyStoragePermission(context)) {
                            pendingSaveMsg = msg
                            legacyStoragePermLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        } else {
                            triggerSaveChatMedia(msg)
                        }
                    },
                    onInfoAction = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        menuTargetMsgId = null
                        infoTargetMsg = msg
                    },
                    onReplyQuoteClick = { originalId ->
                        val idx = messages.indexOfFirst { it.id == originalId }
                        if (idx >= 0) {
                            chatScope.launch {
                                listState.animateScrollToItem(idx)
                                highlightedMsgId = originalId
                            }
                        } else {
                            Toast.makeText(context, "Không tìm thấy tin nhắn gốc", Toast.LENGTH_SHORT).show()
                        }
                    },
                    serverClockOffsetMs = serverClockOffsetMs,
                    onAcceptListenInvite = onAcceptListenInvite,
                    onDeclineListenInvite = onDeclineListenInvite,
                    onCancelListenInvite = onCancelListenInvite,
                    onExpireListenInvite = onExpireListenInvite,
                    onOpenImage = { clickedMsg, origin ->
                        val mediaMessages = messages.filter {
                            (it.type == MessageType.IMAGE || it.type == MessageType.GIF) && it.mediaUrl.isNotBlank()
                        }
                        val items = mediaMessages.map { m ->
                            ViewerImageItem(
                                url = m.mediaUrl,
                                senderName = conversation.effectiveNameFor(m.sender.uid, m.sender.displayName, convMeta),
                                subtitle = TimeFormatters.relativeTimeVi(m.createdAtEpochMs),
                                isGif = m.type == MessageType.GIF
                            )
                        }
                        val startIdx = mediaMessages.indexOfFirst { it.id == clickedMsg.id }.coerceAtLeast(0)
                        if (items.isNotEmpty()) {
                            activeImageViewer = Triple(items, startIdx, origin)
                        }
                    },
                    onOpenVideo = { url -> activeVideoUrl = url }
                    )
                }
            }

            if (isPartnerTyping) {
                item(key = "partner_typing_indicator", contentType = "typing") {
                    TypingIndicatorBubble(
                        partner = conversation.partner,
                        labelText = typingLabelText,
                        isGroup = conversation.isGroup,
                        accentColor = chatAccent,
                        bubbleColor = roomTheme.incomingBubbleColor,
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }

        Surface(
            color = roomTheme.inputBarColor,
            tonalElevation = if (roomTheme.isDefault) 3.dp else 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedVisibility(
                    visible = replyTargetMsg != null,
                    enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                    exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut()
                ) {
                    replyTargetMsg?.let { target ->
                        val targetLabel = if (target.sender.uid == currentUser.uid) {
                            "Đang trả lời chính bạn"
                        } else {
                            "Đang trả lời ${conversation.effectiveNameFor(target.sender.uid, target.sender.displayName, convMeta)}"
                        }
                        val targetPreview = formatChatReplySnippet(target)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = roomTheme.quoteBubbleColor,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(chatAccent)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                if (!target.isRecalled && target.mediaUrl.isNotBlank() &&
                                    (target.type == MessageType.IMAGE || target.type == MessageType.GIF || target.type == MessageType.STICKER)
                                ) {
                                    val previewMedia = rememberResolvedMediaState(target.mediaUrl, maxSizePx = 128)
                                    if (previewMedia.model != null) {
                                        AsyncImage(
                                            model = previewMedia.model,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                } else if (!target.isRecalled && target.type == MessageType.MUSIC_SYNC && target.attachedTrack != null) {
                                    MusicTrackCover(
                                        track = target.attachedTrack,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = targetLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = chatAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = targetPreview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { replyTargetMsg = null },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Huỷ trả lời",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Nút dấu cộng gom Ảnh, Video, Sticker, GIF đặt gọn bên trái khung chat
                    Box {
                        val plusRotation by animateFloatAsState(
                            targetValue = if (showAttachMenu) 45f else 0f,
                            animationSpec = tween(durationMillis = 180),
                            label = "attach_plus_rotation"
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .then(
                                    if (showAttachMenu) {
                                        Modifier.background(roomTheme.bubbleBrush)
                                    } else {
                                        Modifier.background(chatAccent.copy(alpha = if (isDarkTheme) 0.24f else 0.15f))
                                    }
                                )
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showAttachMenu = !showAttachMenu
                                }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Đính kèm Ảnh, Video, Sticker, GIF",
                                tint = if (showAttachMenu) chatOnAccent else chatAccent,
                                modifier = Modifier
                                    .size(24.dp)
                                    .graphicsLayer { rotationZ = plusRotation }
                            )
                        }

                        DropdownMenu(
                            expanded = showAttachMenu,
                            onDismissRequest = { showAttachMenu = false },
                            offset = DpOffset(0.dp, (-6).dp),
                            shape = RoundedCornerShape(22.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 6.dp,
                            shadowElevation = 8.dp
                        ) {
                            DropdownMenuItem(
                                text = { Text("Ảnh", fontWeight = FontWeight.Medium) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Image,
                                        contentDescription = null,
                                        tint = chatAccent
                                    )
                                },
                                onClick = {
                                    showAttachMenu = false
                                    imagePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Video", fontWeight = FontWeight.Medium) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = null,
                                        tint = chatAccent
                                    )
                                },
                                onClick = {
                                    showAttachMenu = false
                                    videoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Sticker", fontWeight = FontWeight.Medium) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.EmojiEmotions,
                                        contentDescription = null,
                                        tint = chatAccent
                                    )
                                },
                                onClick = {
                                    showAttachMenu = false
                                    showStickerSheet = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("GIF", fontWeight = FontWeight.Medium) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.GifBox,
                                        contentDescription = null,
                                        tint = chatAccent
                                    )
                                },
                                onClick = {
                                    showAttachMenu = false
                                    showGifSheet = true
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    KeyboardAwareChatInput(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = replyTargetMsg?.let {
                            if (it.sender.uid == currentUser.uid) "Trả lời chính bạn..."
                            else "Trả lời ${conversation.effectiveNameFor(it.sender.uid, it.sender.displayName, convMeta)}..."
                        } ?: "Nhắn tin hoặc dán GIF/Sticker từ bàn phím...",
                        focusAccent = chatAccent,
                        fieldBackgroundColor = roomTheme.inputFieldColor,
                        focusRequestTick = focusRequestTick,
                        onMediaReceived = { uri, mimeHint, releasePerm ->
                            val currentReply = replyTargetMsg
                            replyTargetMsg = null
                            onSendKeyboardMedia(uri, mimeHint, currentReply, releasePerm)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val canSend = inputText.isNotBlank()
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .then(
                                if (canSend) {
                                    Modifier.background(roomTheme.bubbleBrush)
                                } else {
                                    Modifier.background(
                                        if (roomTheme.isDefault) MaterialTheme.colorScheme.surfaceContainerHighest
                                        else roomTheme.quoteBubbleColor
                                    )
                                }
                            )
                            .clickable(enabled = canSend) {
                                val textToSend = inputText.trim()
                                val currentReply = replyTargetMsg
                                onTypingChanged(false)
                                inputText = ""
                                replyTargetMsg = null
                                onSendMessage(MessageType.TEXT, textToSend, "", "", "", null, currentReply)
                            }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Gửi",
                            tint = if (canSend) chatOnAccent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    recallConfirmMsgId?.let { targetId ->
        ExpressiveZoomAlertDialog(
            title = "Thu hồi tin nhắn?",
            text = "Tin nhắn này sẽ bị thu hồi đối với cả hai người trong cuộc trò chuyện.",
            confirmText = "Thu hồi",
            confirmColor = MaterialTheme.colorScheme.error,
            onConfirm = { onRecallMessage(targetId) },
            onDismiss = { recallConfirmMsgId = null }
        )
    }

    infoTargetMsg?.let { msg ->
        val isMine = msg.sender.uid == currentUser.uid
        val typeLabel = when (msg.type) {
            MessageType.TEXT -> "Tin nhắn văn bản"
            MessageType.IMAGE -> "Hình ảnh"
            MessageType.VIDEO -> "Video"
            MessageType.STICKER -> "Nhãn dán"
            MessageType.GIF -> "Ảnh GIF"
            MessageType.MUSIC_SYNC -> "Nhạc nghe chung"
            MessageType.SYSTEM -> "Thông báo hệ thống"
        }
        val statusLine = if (isMine && msg.type != MessageType.SYSTEM) {
            when {
                msg.id in sendingMessageIds -> "\nTrạng thái: Đang gửi"
                partnerSeenAt >= msg.createdAtEpochMs && partnerSeenAt > 0L -> "\nTrạng thái: Đã xem"
                partnerDeliveredAt >= msg.createdAtEpochMs && partnerDeliveredAt > 0L -> "\nTrạng thái: Đã nhận"
                else -> "\nTrạng thái: Đã gửi"
            }
        } else ""
        ExpressiveZoomAlertDialog(
            title = "Thông tin tin nhắn",
            text = "Người gửi: ${if (isMine) "Bạn" else conversation.effectiveNameFor(msg.sender.uid, msg.sender.displayName, convMeta)}\nLoại: $typeLabel\nThời gian: ${TimeFormatters.fullDateTimeVi(msg.createdAtEpochMs)}$statusLine",
            confirmText = "Đóng",
            dismissText = "",
            onConfirm = {},
            onDismiss = { infoTargetMsg = null }
        )
    }

    if (showStickerSheet) {
        CommunityStickerModalSheet(
            configVersion = mediaConfigVersion,
            onConfigUpdated = { mediaConfigVersion++ },
            onSendEmojiSticker = { emoji, label ->
                onSendMessage(MessageType.STICKER, "", "", emoji, label, null, replyTargetMsg)
                replyTargetMsg = null
            },
            onSendImageSticker = { imageUrl, label ->
                onSendMessage(MessageType.STICKER, label, imageUrl, "", label, null, replyTargetMsg)
                replyTargetMsg = null
            },
            onDismiss = { showStickerSheet = false }
        )
    }

    if (showGifSheet) {
        CommunityGifModalSheet(
            configVersion = mediaConfigVersion,
            onConfigUpdated = { mediaConfigVersion++ },
            onSendGif = { title, url ->
                onSendMessage(MessageType.GIF, title, url, "", "", null, replyTargetMsg)
                replyTargetMsg = null
            },
            onSendSampleVideo = {
                onSendMessage(MessageType.VIDEO, "Video âm nhạc mẫu HD", MediaCatalog.sampleVideoUrl, "", "", null, replyTargetMsg)
                replyTargetMsg = null
            },
            onDismiss = { showGifSheet = false }
        )
    }

    if (showMusicSyncSheet) {
        val motion = LocalMotionProfile.current
        var sourceMode by remember { mutableStateOf(MusicSyncSourceChoice.CHOOSER) }
        var ytUrl by remember { mutableStateOf("") }
        var directAudioUrl by remember { mutableStateOf("") }

        val audioFilePicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                onAddAudioFileUri(uri)
                showMusicSyncSheet = false
            }
        }

        ExpressiveModalBottomSheet(onDismissRequest = { showMusicSyncSheet = false }) { _ ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (sourceMode != MusicSyncSourceChoice.CHOOSER) {
                        FilledTonalIconButton(
                            onClick = { sourceMode = MusicSyncSourceChoice.CHOOSER },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Chọn lại nguồn",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(
                            Icons.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = when (sourceMode) {
                            MusicSyncSourceChoice.CHOOSER -> "Chọn nguồn nghe chung"
                            MusicSyncSourceChoice.YOUTUBE -> "Link YouTube / YT Music"
                            MusicSyncSourceChoice.AUDIO_FILE -> "File MP3 / AAC / OPUS / OGG"
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                }

                AnimatedContent(
                    targetState = sourceMode,
                    transitionSpec = {
                        GoogleWindowTransitions.modalStepTransition(
                            drillingIn = targetState != MusicSyncSourceChoice.CHOOSER,
                            motion = motion
                        )
                    },
                    label = "music_source_mode"
                ) { mode ->
                    when (mode) {
                        MusicSyncSourceChoice.CHOOSER -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Chọn cách phát nhạc chung với ${conversation.partner.displayName}:",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                // Lựa chọn 1: Link YouTube / YouTube Music
                                Card(
                                    onClick = { sourceMode = MusicSyncSourceChoice.YOUTUBE },
                                    shape = RoundedCornerShape(22.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = Color(0xFFFF0033).copy(alpha = 0.14f),
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    Icons.Rounded.PlayCircle,
                                                    contentDescription = null,
                                                    tint = Color(0xFFD90429),
                                                    modifier = Modifier.size(26.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Link YouTube / YouTube Music",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "Dán link bài hát từ YouTube hoặc YT Music (phát qua trình phát IFrame)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                // Lựa chọn 2: File MP3 / AAC / OPUS / OGG (100% Native ExoPlayer)
                                Card(
                                    onClick = { sourceMode = MusicSyncSourceChoice.AUDIO_FILE },
                                    shape = RoundedCornerShape(22.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = Color(0xFF00796B).copy(alpha = 0.16f),
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    Icons.Rounded.AudioFile,
                                                    contentDescription = null,
                                                    tint = Color(0xFF00695C),
                                                    modifier = Modifier.size(26.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "File MP3 / AAC / OPUS / OGG",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "Chọn tệp từ máy hoặc dán link trực tiếp • Phát 100% Native ExoPlayer, chạy nền ổn định",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        MusicSyncSourceChoice.YOUTUBE -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Dán link từ YouTube hoặc YouTube Music. Bài vừa thêm sẽ phát ngay và thay thế bài trước đó.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                OutlinedTextField(
                                    value = ytUrl,
                                    onValueChange = { ytUrl = it },
                                    label = { Text("Link YouTube hoặc YouTube Music") },
                                    placeholder = { Text("https://music.youtube.com/watch?v=...") },
                                    leadingIcon = { Icon(Icons.Rounded.MusicNote, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AssistChip(
                                        onClick = { ytUrl = "https://music.youtube.com/watch?v=jfKfPfyJRdk" },
                                        label = { Text("Mẫu YT Music Lofi") }
                                    )
                                    AssistChip(
                                        onClick = { ytUrl = "https://www.youtube.com/watch?v=4xDzrJKXOOY" },
                                        label = { Text("Mẫu YouTube Synth") }
                                    )
                                }

                                Button(
                                    enabled = !isResolvingLink && ytUrl.isNotBlank(),
                                    onClick = {
                                        onAddYoutubeMusic(ytUrl, true)
                                        showMusicSyncSheet = false
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    if (isResolvingLink) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text("Thêm & phát ngay")
                                    }
                                }
                            }
                        }

                        MusicSyncSourceChoice.AUDIO_FILE -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Hỗ trợ định dạng MP3, AAC, M4A, OPUS, OGG. Phát bằng Media3 ExoPlayer thuần Native giúp chạy nền và tắt màn hình mượt mà.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Button(
                                    enabled = !isResolvingLink,
                                    onClick = {
                                        // Truyền thêm ogg và octet-stream vì một số trình quản lý tệp Android gán MIME khác nhau cho .opus / .aac
                                        audioFilePicker.launch(
                                            arrayOf("audio/*", "application/ogg", "application/octet-stream")
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Chọn file từ máy (MP3/AAC/OPUS/OGG)")
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    HorizontalDivider(modifier = Modifier.weight(1f))
                                    Text(
                                        text = "  Hoặc dán link trực tiếp  ",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    HorizontalDivider(modifier = Modifier.weight(1f))
                                }

                                OutlinedTextField(
                                    value = directAudioUrl,
                                    onValueChange = { directAudioUrl = it },
                                    label = { Text("Link trực tiếp (.mp3, .aac, .opus, .ogg)") },
                                    placeholder = { Text("https://example.com/music.mp3") },
                                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                FilledTonalButton(
                                    enabled = !isResolvingLink && directAudioUrl.isNotBlank(),
                                    onClick = {
                                        onAddDirectAudioUrl(directAudioUrl)
                                        showMusicSyncSheet = false
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    if (isResolvingLink) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text("Phát ngay (Native ExoPlayer)")
                                    }
                                }

                                Text(
                                    text = "Hỗ trợ tệp MP3/AAC/M4A/OPUS/OGG tối đa 12 MB. Tệp được tải lên đồng bộ qua Firebase Realtime Database để cả hai người cùng nghe.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }

    activeImageViewer?.let { (items, startIndex, origin) ->
        ImageViewerDialog(
            items = items,
            initialIndex = startIndex,
            originBounds = origin,
            onDismiss = { activeImageViewer = null }
        )
    }

    activeVideoUrl?.let { url ->
        ZoomVideoPlayerDialog(videoUrl = url, onDismiss = { activeVideoUrl = null })
    }
}

private enum class MessageReceiptStatus {
    SENDING,
    SENT,
    DELIVERED,
    SEEN
}

private fun formatChatReplySnippet(msg: ChatMessage): String {
    if (msg.isRecalled) return "Tin nhắn đã được thu hồi"
    return when (msg.type) {
        MessageType.TEXT -> msg.text.replace('\n', ' ').trim().ifBlank { "Tin nhắn" }
        MessageType.IMAGE -> if (msg.text.isNotBlank()) "📷 ${msg.text}" else "📷 Hình ảnh"
        MessageType.VIDEO -> "🎬 Video"
        MessageType.STICKER -> if (msg.stickerEmoji.isNotBlank()) "${msg.stickerEmoji} Nhãn dán: ${msg.stickerLabel}" else "🧩 Sticker: ${msg.stickerLabel.ifBlank { "Nhãn dán" }}"
        MessageType.GIF -> "GIF • ${msg.text.ifBlank { "Ảnh động" }}"
        MessageType.MUSIC_SYNC -> "🎵 ${msg.attachedTrack?.title ?: msg.text.ifBlank { "Bài hát" }}"
        MessageType.SYSTEM -> msg.text
    }
}

private fun getCopyableMessageText(msg: ChatMessage): String {
    if (msg.isRecalled) return ""
    return when (msg.type) {
        MessageType.TEXT -> msg.text
        MessageType.IMAGE -> msg.text
        MessageType.VIDEO -> msg.text
        MessageType.STICKER -> "${msg.stickerEmoji} ${msg.stickerLabel}".trim()
        MessageType.GIF -> msg.mediaUrl.ifBlank { msg.text }
        MessageType.MUSIC_SYNC -> msg.attachedTrack?.let {
            if (it.originalUrl.startsWith("http", ignoreCase = true)) "${it.title}\n${it.originalUrl}" else it.title
        } ?: msg.text
        MessageType.SYSTEM -> msg.text
    }.trim()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    isMe: Boolean,
    isGroup: Boolean = false,
    senderEffectiveName: String = "",
    chatAccent: Color = MaterialTheme.colorScheme.primary,
    chatOnAccent: Color = MaterialTheme.colorScheme.onPrimary,
    themeSpec: ChatThemeSpec? = null,
    groupSeenCount: Int = 0,
    convMeta: ConversationMetaState? = null,
    conversation: ChatConversation? = null,
    currentUserUid: String = "",
    partner: UserProfile = UserProfile(),
    receiptStatus: MessageReceiptStatus? = null,
    allMessages: List<ChatMessage> = emptyList(),
    isHighlighted: Boolean = false,
    isMenuExpanded: Boolean = false,
    onDismissMenu: () -> Unit = {},
    onLongPress: () -> Unit,
    onToggleReaction: (String) -> Unit = {},
    onReplyAction: () -> Unit = {},
    onSwipeReply: () -> Unit = {},
    onCopyAction: (String) -> Unit = {},
    onRecallAction: () -> Unit = {},
    onSaveMediaAction: () -> Unit = {},
    onInfoAction: () -> Unit = {},
    onReplyQuoteClick: (String) -> Unit = {},
    onOpenImage: (ChatMessage, Rect?) -> Unit,
    onOpenVideo: (String) -> Unit,
    serverClockOffsetMs: Long = 0L,
    onAcceptListenInvite: (String) -> Unit = {},
    onDeclineListenInvite: (String) -> Unit = {},
    onCancelListenInvite: (String) -> Unit = {},
    onExpireListenInvite: (String) -> Unit = {}
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val swipeScope = rememberCoroutineScope()

    val canInteract = !message.isRecalled && message.type != MessageType.SYSTEM
    val canRecall = canInteract && message.sender.uid == currentUserUid
    val copyableText = remember(message) { getCopyableMessageText(message) }

    // Cử chỉ vuốt sang để trả lời giống Messenger (tin đối phương vuốt phải, tin mình vuốt trái)
    val swipeOffsetX = remember(message.id) { Animatable(0f) }
    val thresholdPx = with(density) { 56.dp.toPx() }
    val maxDragPx = with(density) { 78.dp.toPx() }
    var didTriggerThresholdHaptic by remember(message.id) { mutableStateOf(false) }

    val highlightBg by animateColorAsState(
        targetValue = if (isHighlighted) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 280),
        label = "reply_highlight"
    )

    val bubbleShape = if (isMe) {
        RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 6.dp)
    } else {
        RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 6.dp, bottomEnd = 22.dp)
    }

    // Thông báo hệ thống căn giữa (thêm viên thuốc mờ nhẹ khi đổi nền gradient để luôn dễ đọc)
    if (message.type == MessageType.SYSTEM) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 4.dp)
        ) {
            if (themeSpec != null && !themeSpec.isDefault) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = themeSpec.systemChipColor
                ) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            } else {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val dragAbs = abs(swipeOffsetX.value)
    val dragProgress = (dragAbs / thresholdPx).coerceIn(0f, 1f)
    val pastThreshold = dragAbs >= thresholdPx

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(highlightBg)
            .padding(vertical = if (isHighlighted) 3.dp else 0.dp)
            .then(
                if (canInteract) {
                    Modifier.pointerInput(message.id, isMe, thresholdPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { didTriggerThresholdHaptic = false },
                            onDragEnd = {
                                val triggered = abs(swipeOffsetX.value) >= thresholdPx
                                swipeScope.launch {
                                    swipeOffsetX.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.72f, stiffness = 500f)
                                    )
                                }
                                if (triggered) onSwipeReply()
                            },
                            onDragCancel = {
                                swipeScope.launch {
                                    swipeOffsetX.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.72f, stiffness = 500f)
                                    )
                                }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                val target = swipeOffsetX.value + dragAmount
                                // Tin của mình chỉ vuốt sang trái (<= 0), tin người kia chỉ vuốt sang phải (>= 0)
                                val clamped = if (isMe) {
                                    target.coerceIn(-maxDragPx, 0f)
                                } else {
                                    target.coerceIn(0f, maxDragPx)
                                }
                                if (clamped != swipeOffsetX.value) {
                                    change.consume()
                                    val nowPast = abs(clamped) >= thresholdPx
                                    if (nowPast && !didTriggerThresholdHaptic) {
                                        didTriggerThresholdHaptic = true
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    } else if (!nowPast) {
                                        didTriggerThresholdHaptic = false
                                    }
                                    swipeScope.launch { swipeOffsetX.snapTo(clamped) }
                                }
                            }
                        )
                    }
                } else {
                    Modifier
                }
            )
    ) {
        // Biểu tượng Trả lời ẩn phía sau tin nhắn khi người dùng vuốt sang
        if (canInteract && dragProgress > 0.04f) {
            Surface(
                shape = CircleShape,
                color = if (pastThreshold) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                modifier = Modifier
                    .align(if (isMe) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 10.dp)
                    .size(34.dp)
                    .graphicsLayer {
                        val s = 0.62f + 0.42f * dragProgress
                        scaleX = s
                        scaleY = s
                        alpha = dragProgress
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Reply,
                        contentDescription = "Vuốt để trả lời",
                        tint = if (pastThreshold) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(swipeOffsetX.value.roundToInt(), 0) },
            horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
        ) {
            if (message.isRecalled) {
                Surface(
                    shape = bubbleShape,
                    color = themeSpec?.quoteBubbleColor ?: MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
                    modifier = Modifier.widthIn(max = 285.dp)
                ) {
                    Text(
                        text = if (isMe) "Bạn đã thu hồi một tin nhắn" else "${message.sender.displayName} đã thu hồi một tin nhắn",
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
                return@Column
            }

            // Trích dẫn tin nhắn đang được trả lời (chạm vào để cuộn tới tin nhắn gốc)
            val replyId = message.replyToMessageId
            if (!replyId.isNullOrBlank()) {
                val originalMsg = remember(allMessages, replyId) {
                    allMessages.find { it.id == replyId }
                }
                val isOriginalRecalled = originalMsg?.isRecalled == true
                val quoteText = if (isOriginalRecalled) {
                    "Tin nhắn đã được thu hồi"
                } else {
                    originalMsg?.let { formatChatReplySnippet(it) }
                        ?: message.replyToPreview.ifBlank { "Tin nhắn" }
                }
                val effSender = senderEffectiveName.ifBlank { message.sender.displayName }
                val effReplyTarget = if (conversation != null) {
                    conversation.effectiveNameFor(message.replyToSenderUid, message.replyToSenderName.ifBlank { partner.displayName }, convMeta)
                } else {
                    message.replyToSenderName.ifBlank { partner.displayName }
                }
                val repliedLabel = when {
                    isMe && message.replyToSenderUid == message.sender.uid -> "Bạn đã trả lời chính mình"
                    isMe -> "Bạn đã trả lời $effReplyTarget"
                    message.replyToSenderUid == message.sender.uid -> "$effSender đã trả lời chính mình"
                    message.replyToSenderUid == currentUserUid -> "$effSender đã trả lời bạn"
                    else -> "$effSender đã trả lời $effReplyTarget"
                }
                Column(
                    horizontalAlignment = if (isMe) Alignment.End else Alignment.Start,
                    modifier = Modifier
                        .padding(bottom = 2.dp)
                        .widthIn(max = 260.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Reply,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = repliedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = themeSpec?.quoteBubbleColor ?: MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.68f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onReplyQuoteClick(replyId) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isOriginalRecalled && originalMsg != null &&
                                originalMsg.mediaUrl.isNotBlank() &&
                                (originalMsg.type == MessageType.IMAGE || originalMsg.type == MessageType.GIF || originalMsg.type == MessageType.STICKER)
                            ) {
                                val quoteThumb = rememberResolvedMediaState(originalMsg.mediaUrl, maxSizePx = 128)
                                if (quoteThumb.model != null) {
                                    AsyncImage(
                                        model = quoteThumb.model,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                            }
                            Text(
                                text = quoteText,
                                style = MaterialTheme.typography.bodySmall,
                                fontStyle = if (isOriginalRecalled) FontStyle.Italic else FontStyle.Normal,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (isGroup && !isMe) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(start = 4.dp, bottom = 3.dp)
                ) {
                    UserAvatar(user = message.sender, size = 18.dp, showOnlineBadge = false)
                    Text(
                        text = senderEffectiveName.ifBlank { message.sender.displayName },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = chatAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Box neo Menu nhấn giữ xếp dọc ngay bên cạnh bong bóng tin nhắn
            Box(contentAlignment = if (isMe) Alignment.TopEnd else Alignment.TopStart) {
                when (message.type) {
                    MessageType.STICKER -> {
                        if (message.mediaUrl.isNotBlank()) {
                            val stickerMedia = rememberResolvedMediaState(message.mediaUrl, maxSizePx = 420)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(136.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .combinedClickable(onClick = {}, onLongClick = onLongPress)
                            ) {
                                when {
                                    stickerMedia.isLoading -> CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    stickerMedia.model != null -> AsyncImage(
                                        model = stickerMedia.model,
                                        contentDescription = message.stickerLabel.ifBlank { "Sticker" },
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    stickerMedia.isCleared -> Text(
                                        text = "Đã dọn khỏi bộ nhớ máy",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontStyle = FontStyle.Italic,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                    else -> Text(
                                        text = "Không tải được Sticker",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                modifier = Modifier.combinedClickable(onClick = {}, onLongClick = onLongPress)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(text = message.stickerEmoji, fontSize = 44.sp)
                                    Text(text = message.stickerLabel, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    MessageType.IMAGE, MessageType.GIF -> {
                        val configuration = LocalConfiguration.current
                        val previewHeight = (configuration.screenHeightDp / 6f).dp.coerceIn(116.dp, 160.dp)
                        val previewWidth = (configuration.screenWidthDp * 0.46f).dp.coerceIn(150.dp, 200.dp)
                        val imgBounds = rememberBoundsHolder()
                        Card(
                            shape = bubbleShape,
                            modifier = Modifier
                                .width(previewWidth)
                                .captureBounds(imgBounds)
                                .combinedClickable(
                                    onClick = { onOpenImage(message, imgBounds.rect) },
                                    onLongClick = onLongPress
                                )
                        ) {
                            val imgMedia = rememberResolvedMediaState(message.mediaUrl, maxSizePx = 720)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(previewHeight)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            ) {
                                when {
                                    imgMedia.isLoading -> CircularProgressIndicator(
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    imgMedia.model != null -> AsyncImage(
                                        model = imgMedia.model,
                                        contentDescription = message.text,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    else -> Text(
                                        text = imgMedia.errorText ?: "Không tải được ảnh",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                                if (message.type == MessageType.GIF) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color.Black.copy(alpha = 0.6f),
                                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                                    ) {
                                        Text(
                                            text = "GIF",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    MessageType.VIDEO -> {
                        Card(
                            shape = bubbleShape,
                            modifier = Modifier
                                .widthIn(max = 270.dp)
                                .combinedClickable(
                                    onClick = { onOpenVideo(message.mediaUrl) },
                                    onLongClick = onLongPress
                                )
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(170.dp).background(Color(0xFF1A1C1E)),
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = message.mediaUrl,
                                    contentDescription = "Video",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.6f),
                                    modifier = Modifier.size(54.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.PlayCircle,
                                        contentDescription = "Xem video",
                                        tint = Color.White,
                                        modifier = Modifier.fillMaxSize().padding(6.dp)
                                    )
                                }
                            }
                        }
                    }

                    MessageType.MUSIC_SYNC -> {
                        val track = message.attachedTrack
                        val inviteId = message.inviteId
                        val inviteStatus = message.inviteStatus
                        val isPendingInvite = !inviteId.isNullOrBlank() && inviteStatus == "PENDING"

                        var remainingSec by remember(inviteId, message.inviteExpiresAtEpochMs, inviteStatus) {
                            val nowMs = System.currentTimeMillis() + serverClockOffsetMs
                            mutableStateOf(
                                if (isPendingInvite && message.inviteExpiresAtEpochMs > 0L) {
                                    ((message.inviteExpiresAtEpochMs - nowMs) / 1000L).coerceAtLeast(0L)
                                } else 0L
                            )
                        }
                        LaunchedEffect(inviteId, inviteStatus, message.inviteExpiresAtEpochMs) {
                            if (!isPendingInvite || inviteId.isNullOrBlank() || message.inviteExpiresAtEpochMs <= 0L) {
                                return@LaunchedEffect
                            }
                            while (true) {
                                val nowMs = System.currentTimeMillis() + serverClockOffsetMs
                                val left = ((message.inviteExpiresAtEpochMs - nowMs) / 1000L).coerceAtLeast(0L)
                                remainingSec = left
                                if (left <= 0L) {
                                    onExpireListenInvite(inviteId)
                                    break
                                }
                                delay(1000L)
                            }
                        }

                        if (!inviteId.isNullOrBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val countdownText = TimeFormatters.formatDurationSeconds(remainingSec.toFloat())
                                val headerText = when (inviteStatus) {
                                    "PENDING" -> if (isMe) {
                                        "Bạn đã mời nghe chung: ${track?.title ?: ""} • Chờ phản hồi ($countdownText)"
                                    } else {
                                        "${message.sender.displayName} đã mời bạn nghe chung ($countdownText)"
                                    }
                                    "ACCEPTED" -> "${message.sender.displayName} đã mời nghe chung: ${track?.title ?: ""}"
                                    "DECLINED" -> if (isMe) {
                                        "Lời mời nghe chung đã bị từ chối."
                                    } else {
                                        "Bạn đã từ chối lời mời nghe nhạc."
                                    }
                                    "EXPIRED" -> "Lời mời nghe nhạc đã hết hạn."
                                    "CANCELLED" -> "${message.sender.displayName} đã huỷ lời mời nghe nhạc."
                                    else -> message.text
                                }
                                Text(
                                    text = headerText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f),
                                    textAlign = TextAlign.Center
                                )

                                if (isPendingInvite && track != null) {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = themeSpec?.musicCardColor ?: MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.widthIn(max = 270.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            MusicTrackCover(
                                                track = track,
                                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                MusicSourceBadge(track.sourceType, track.audioFormat)
                                                Text(
                                                    text = track.title,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    if (!isMe) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Button(
                                                onClick = { onAcceptListenInvite(inviteId) },
                                                shape = RoundedCornerShape(50),
                                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                                                modifier = Modifier.height(36.dp)
                                            ) {
                                                Text("Đồng ý", style = MaterialTheme.typography.labelLarge)
                                            }
                                            FilledTonalButton(
                                                onClick = { onDeclineListenInvite(inviteId) },
                                                shape = RoundedCornerShape(50),
                                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                                                modifier = Modifier.height(36.dp)
                                            ) {
                                                Text("Từ chối", style = MaterialTheme.typography.labelLarge)
                                            }
                                        }
                                    } else {
                                        TextButton(
                                            onClick = { onCancelListenInvite(inviteId) },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                            modifier = Modifier.height(30.dp)
                                        ) {
                                            Text(
                                                text = "Huỷ lời mời",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = if (themeSpec != null && !themeSpec.isDefault) themeSpec.musicCardColor else MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .widthIn(max = 300.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .combinedClickable(onClick = {}, onLongClick = onLongPress)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (track != null) {
                                        MusicTrackCover(
                                            track = track,
                                            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(14.dp))
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        track?.let { MusicSourceBadge(it.sourceType, it.audioFormat) }
                                        Text(
                                            text = track?.title ?: message.text,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (themeSpec != null && !themeSpec.isDefault) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    MessageType.TEXT -> {
                        val textBubbleModifier = if (isMe) {
                            Modifier
                                .widthIn(max = 285.dp)
                                .clip(bubbleShape)
                                .then(
                                    if (themeSpec != null) Modifier.background(themeSpec.bubbleBrush)
                                    else Modifier.background(chatAccent)
                                )
                                .combinedClickable(onClick = {}, onLongClick = onLongPress)
                        } else {
                            Modifier
                                .widthIn(max = 285.dp)
                                .clip(bubbleShape)
                                .background(themeSpec?.incomingBubbleColor ?: MaterialTheme.colorScheme.surfaceContainerHigh)
                                .combinedClickable(onClick = {}, onLongClick = onLongPress)
                        }
                        Box(modifier = textBubbleModifier) {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isMe) chatOnAccent else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }

                    MessageType.SYSTEM -> Unit
                }

                // Popup Menu xếp dọc ngay bên cạnh tin nhắn (hàng biểu cảm gọn ở trên + 4 nút xếp dọc bên dưới)
                DropdownMenu(
                    expanded = isMenuExpanded,
                    onDismissRequest = onDismissMenu,
                    offset = DpOffset(0.dp, 4.dp),
                    shape = RoundedCornerShape(22.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("❤️", "😂", "😮", "🥹", "🔥", "🎧").forEach { emoji ->
                            val emojiInteraction = remember { MutableInteractionSource() }
                            Surface(
                                onClick = { onToggleReaction(emoji) },
                                interactionSource = emojiInteraction,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .size(34.dp)
                                    .expressivePressScale(emojiInteraction, pressedScale = 0.84f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = emoji, fontSize = 17.sp)
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    DropdownMenuItem(
                        text = { Text("Trả lời", fontWeight = FontWeight.Medium) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Reply,
                                contentDescription = null,
                                tint = chatAccent
                            )
                        },
                        onClick = onReplyAction
                    )

                    DropdownMenuItem(
                        text = { Text("Sao chép", fontWeight = FontWeight.Medium) },
                        enabled = copyableText.isNotBlank(),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = if (copyableText.isNotBlank()) {
                                    chatAccent
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                }
                            )
                        },
                        onClick = { onCopyAction(copyableText) }
                    )

                    if ((message.type == MessageType.IMAGE || message.type == MessageType.GIF) && message.mediaUrl.isNotBlank()) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (message.type == MessageType.GIF) "Lưu GIF (.gif)" else "Lưu ảnh (.jpg)",
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = chatAccent
                                )
                            },
                            onClick = onSaveMediaAction
                        )
                    }

                    if (canRecall) {
                        DropdownMenuItem(
                            text = { Text("Thu hồi", fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = onRecallAction
                        )
                    }

                    DropdownMenuItem(
                        text = { Text("Khác", fontWeight = FontWeight.Medium) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = null,
                                tint = chatAccent
                            )
                        },
                        onClick = onInfoAction
                    )
                }
            }

            if (message.reactions.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    tonalElevation = 2.dp,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Text(
                        text = message.reactions.values.joinToString(" "),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            if (isMe && receiptStatus != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 3.dp, end = 4.dp)
                ) {
                    when (receiptStatus) {
                        MessageReceiptStatus.SENDING -> {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = "Đang gửi",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Đang gửi",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                        MessageReceiptStatus.SENT -> {
                            Icon(
                                imageVector = Icons.Rounded.Done,
                                contentDescription = "Đã gửi",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Đã gửi",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }
                        MessageReceiptStatus.DELIVERED -> {
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = "Đã nhận",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Đã nhận",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                            )
                        }
                        MessageReceiptStatus.SEEN -> {
                            if (!isGroup) {
                                UserAvatar(user = partner, size = 14.dp, showOnlineBadge = false)
                            }
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = "Đã xem",
                                tint = chatAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isGroup) "Đã xem ($groupSeenCount)" else "Đã xem",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = chatAccent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TypingIndicatorBubble(
    partner: UserProfile,
    labelText: String = "Đang nhập...",
    isGroup: Boolean = false,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    bubbleColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "typing_dots")
    val dot1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = -4f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "d1"
    )
    val dot2 by transition.animateFloat(
        initialValue = -2f,
        targetValue = -4f,
        animationSpec = infiniteRepeatable(tween(420, delayMillis = 120), RepeatMode.Reverse),
        label = "d2"
    )
    val dot3 by transition.animateFloat(
        initialValue = -4f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(420, delayMillis = 240), RepeatMode.Reverse),
        label = "d3"
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        if (isGroup) {
            Surface(shape = CircleShape, color = accentColor.copy(alpha = 0.16f), modifier = Modifier.size(26.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                }
            }
        } else {
            UserAvatar(user = partner, size = 26.dp, showOnlineBadge = false)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp),
            color = bubbleColor
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                listOf(dot1, dot2, dot3).forEach { yOffset ->
                    Box(
                        modifier = Modifier
                            .offset(y = yOffset.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f))
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = labelText,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor
                )
            }
        }
    }
}

private val KEYBOARD_MEDIA_MIME_TYPES = arrayOf(
    "image/gif",
    "image/webp",
    "image/png",
    "image/jpeg",
    "image/*"
)

/**
 * Ô nhập tin nhắn hỗ trợ nhận GIF, Sticker, Emoji Kitchen và ảnh trực tiếp từ bàn phím
 * (Gboard, bàn phím Samsung, OPPO/ColorOS, SwiftKey...) cũng như dán từ Clipboard và kéo thả.
 * Không cần thêm bất kỳ API key hay thư viện Gradle ngoài nào.
 */
@Composable
private fun KeyboardAwareChatInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    focusAccent: Color = MaterialTheme.colorScheme.primary,
    fieldBackgroundColor: Color = MaterialTheme.colorScheme.surface,
    focusRequestTick: Int,
    onMediaReceived: (uri: Uri, mimeHint: String?, releasePermission: () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnValueChange = rememberUpdatedState(onValueChange)
    val latestOnMediaReceived = rememberUpdatedState(onMediaReceived)
    val latestValue = rememberUpdatedState(value)
    val receiveScope = rememberCoroutineScope()
    val latestReceiveScope = rememberUpdatedState(receiveScope)
    val density = LocalDensity.current

    var isFocused by remember { mutableStateOf(false) }
    var editTextRef by remember { mutableStateOf<EditText?>(null) }
    val syncingFromCompose = remember { booleanArrayOf(false) }
    // Ghi nhớ chuỗi mới nhất do chính EditText phát ra để tránh setText() đè lên IME composing span (Telex tiếng Việt)
    val lastEmittedText = remember { arrayOf(value) }

    val textColorArgb = MaterialTheme.colorScheme.onSurface.toArgb()
    val borderColor = if (isFocused) focusAccent else MaterialTheme.colorScheme.outline
    val borderWidth = if (isFocused) 1.5.dp else 1.dp
    val padHPx = remember(density) { with(density) { 16.dp.roundToPx() } }
    val padVPx = remember(density) { with(density) { 12.dp.roundToPx() } }
    val minHeightPx = remember(density) { with(density) { 48.dp.roundToPx() } }

    LaunchedEffect(focusRequestTick) {
        if (focusRequestTick > 0) {
            val et = editTextRef ?: return@LaunchedEffect
            et.post {
                et.requestFocus()
                try {
                    val imm = et.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.showSoftInput(et, InputMethodManager.SHOW_IMPLICIT)
                } catch (_: Exception) {
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = fieldBackgroundColor,
        border = BorderStroke(borderWidth, borderColor),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
            AndroidView(
                modifier = Modifier.fillMaxWidth(),
                factory = { ctx ->
                    var lastHandledUri: Uri? = null
                    var lastHandledAtMs = 0L

                    val editText = object : EditText(ctx) {
                        override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
                            val ic = super.onCreateInputConnection(outAttrs) ?: return null
                            EditorInfoCompat.setContentMimeTypes(outAttrs, KEYBOARD_MEDIA_MIME_TYPES)
                            // Chỉ dùng 1 lớp wrapper chuẩn gắn trực tiếp vào ViewCompat.setOnReceiveContentListener
                            return InputConnectionCompat.createWrapper(this, ic, outAttrs)
                        }
                    }.apply {
                        background = null
                        // Đặt padding & minHeight trực tiếp trên EditText để toàn bộ viên thuốc đều bắt chạm & mở bàn phím ngay
                        setPadding(padHPx, padVPx, padHPx, padVPx)
                        minHeight = minHeightPx
                        maxLines = 4
                        isFocusable = true
                        isFocusableInTouchMode = true
                        isClickable = true
                        isVerticalScrollBarEnabled = true
                        gravity = Gravity.CENTER_VERTICAL or Gravity.START
                        inputType = InputType.TYPE_CLASS_TEXT or
                            InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                            InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                        imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                        setTextColor(textColorArgb)
                        includeFontPadding = false
                        setText(latestValue.value)
                        setSelection(text.length)

                        setOnFocusChangeListener { _, hasFocus ->
                            isFocused = hasFocus
                        }

                        addTextChangedListener(object : TextWatcher {
                            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                            override fun afterTextChanged(s: Editable?) {
                                if (!syncingFromCompose[0]) {
                                    val next = s?.toString().orEmpty()
                                    if (next != lastEmittedText[0]) {
                                        lastEmittedText[0] = next
                                        latestOnValueChange.value(next)
                                    }
                                }
                            }
                        })

                        // Hợp nhất nhận GIF / Sticker / Emoji Kitchen từ Gboard, Samsung, OPPO & dán Clipboard trên luồng nền IO
                        ViewCompat.setOnReceiveContentListener(this, KEYBOARD_MEDIA_MIME_TYPES) { _, payload ->
                            val clip = payload.clip
                            var foundUri: Uri? = null
                            var foundMime: String? = null
                            for (idx in 0 until clip.itemCount) {
                                val itemUri = clip.getItemAt(idx)?.uri ?: continue
                                val descMime = if (clip.description.mimeTypeCount > 0) {
                                    clip.description.getMimeType(0)
                                } else null
                                val realMime = descMime?.takeIf { it != "image/*" }
                                    ?: try { ctx.contentResolver.getType(itemUri) } catch (_: Exception) { null }
                                if (realMime == null ||
                                    realMime.startsWith("image/", ignoreCase = true) ||
                                    realMime == "application/octet-stream"
                                ) {
                                    foundUri = itemUri
                                    foundMime = realMime
                                    break
                                }
                            }
                            if (foundUri != null) {
                                val now = System.currentTimeMillis()
                                if (foundUri != lastHandledUri || now - lastHandledAtMs >= 600L) {
                                    lastHandledUri = foundUri
                                    lastHandledAtMs = now
                                    val uriCopy = foundUri
                                    val mimeCopy = foundMime
                                    // Giữ tham chiếu payload trong lúc đọc ở Dispatchers.IO để không mất quyền đọc tạm của bàn phím
                                    val keptPayload = payload
                                    val appCtx = ctx.applicationContext
                                    latestReceiveScope.value.launch(Dispatchers.IO) {
                                        val captured = SharedMediaCloudSync.captureUriToTempFile(appCtx, uriCopy, mimeCopy)
                                        // Tham chiếu tường minh đảm bảo keptPayload không bị GC trước khi đọc xong
                                        @Suppress("UNUSED_VARIABLE")
                                        val holdRef = keptPayload
                                        withContext(Dispatchers.Main) {
                                            captured.onSuccess { media ->
                                                latestOnMediaReceived.value(
                                                    Uri.fromFile(media.tempFile),
                                                    media.mimeType
                                                ) {
                                                    try {
                                                        media.tempFile.delete()
                                                    } catch (_: Exception) {
                                                    }
                                                }
                                            }.onFailure { err ->
                                                Toast.makeText(
                                                    appCtx,
                                                    err.message ?: "Không nhận được GIF/Sticker.",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    }
                                }
                                null
                            } else {
                                payload
                            }
                        }
                    }

                    editTextRef = editText
                    editText
                },
                update = { et ->
                    if (et.currentTextColor != textColorArgb) {
                        et.setTextColor(textColorArgb)
                    }
                    // Chỉ ghi đè ngược khi giá trị thay đổi từ bên ngoài (vd: bấm Gửi xoá về rỗng hoặc đổi hội thoại)
                    if (value != lastEmittedText[0]) {
                        val cur = et.text?.toString().orEmpty()
                        lastEmittedText[0] = value
                        if (cur != value) {
                            syncingFromCompose[0] = true
                            et.setText(value)
                            et.setSelection(value.length)
                            syncingFromCompose[0] = false
                        }
                    }
                }
            )
        }
    }
}
