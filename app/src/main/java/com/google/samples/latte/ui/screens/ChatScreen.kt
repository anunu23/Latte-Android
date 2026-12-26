package com.google.samples.latte.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import com.google.samples.latte.ui.theme.expressiveItemEntrance
import com.google.samples.latte.ui.theme.stretchOverscroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.samples.latte.data.MediaCatalog
import com.google.samples.latte.model.ChatConversation
import com.google.samples.latte.model.ChatMessage
import com.google.samples.latte.model.MessageType
import com.google.samples.latte.model.MusicTrack
import com.google.samples.latte.model.SyncPlaybackState
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.ui.components.GoogleEqualizerBars
import com.google.samples.latte.ui.components.MusicSourceBadge
import com.google.samples.latte.ui.components.MusicTrackCover
import com.google.samples.latte.ui.components.UserAvatar
import com.google.samples.latte.ui.components.VideoPlayerDialog
import com.google.samples.latte.util.TimeFormatters

private enum class MusicSyncSourceChoice {
    CHOOSER,
    YOUTUBE,
    AUDIO_FILE
}

@Composable
fun ChatScreen(
    currentUser: UserProfile,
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
        track: MusicTrack?
    ) -> Unit,
    onToggleReaction: (convId: String, msgId: String, emoji: String) -> Unit,
    onAddSyncedYoutubeTrack: (conv: ChatConversation, rawUrl: String, playNow: Boolean) -> Unit,
    onAddSyncedAudioFileUri: (conv: ChatConversation, uri: Uri) -> Unit,
    onAddSyncedDirectAudioUrl: (conv: ChatConversation, rawUrl: String) -> Unit,
    onJoinConversationSync: (ChatConversation, MusicTrack?) -> Unit
) {
    val selectedConv = conversations.find { it.id == activeConversationId }

    AnimatedContent(
        targetState = selectedConv,
        transitionSpec = {
            GoogleWindowTransitions.sharedAxisZ(drillingIn = targetState != null)
        },
        label = "chat_navigation"
    ) { targetConv ->
        if (targetConv == null) {
            ConversationListView(
                conversations = conversations,
                syncRooms = syncRooms,
                onOpenConversation = { onSelectConversation(it) }
            )
        } else {
            ChatRoomView(
                currentUser = currentUser,
                conversation = targetConv,
                messages = messagesByConv[targetConv.id].orEmpty(),
                roomSyncState = syncRooms[targetConv.syncRoomId],
                isPlayerAlreadyShowingRoom = activeSyncRoomId == targetConv.syncRoomId,
                openMusicSheetExternalTrigger = openMusicSheetExternalTrigger,
                onConsumedMusicSheetTrigger = onConsumedMusicSheetTrigger,
                isResolvingLink = isResolvingLink,
                onBack = { onSelectConversation(null) },
                onSendMessage = { type, text, mediaUrl, sEmoji, sLabel, track ->
                    onSendMessage(targetConv.id, type, text, mediaUrl, sEmoji, sLabel, track)
                },
                onToggleReaction = { msgId, emoji ->
                    onToggleReaction(targetConv.id, msgId, emoji)
                },
                onAddYoutubeMusic = { url, playNow ->
                    onAddSyncedYoutubeTrack(targetConv, url, playNow)
                },
                onAddAudioFileUri = { uri ->
                    onAddSyncedAudioFileUri(targetConv, uri)
                },
                onAddDirectAudioUrl = { url ->
                    onAddSyncedDirectAudioUrl(targetConv, url)
                },
                onConnectSyncBar = { clickedTrack ->
                    onJoinConversationSync(targetConv, clickedTrack)
                }
            )
        }
    }
}

@Composable
private fun ConversationListView(
    conversations: List<ChatConversation>,
    syncRooms: Map<String, SyncPlaybackState>,
    onOpenConversation: (ChatConversation) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(conversations, query) {
        if (query.isBlank()) conversations
        else conversations.filter {
            it.partner.displayName.contains(query, ignoreCase = true) ||
                it.lastMessagePreview.contains(query, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Tìm cuộc trò chuyện hoặc bạn bè...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .stretchOverscroll(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 90.dp)
        ) {
            itemsIndexed(filtered, key = { _, it -> it.id }) { idx, conv ->
                val activeRoom = syncRooms[conv.syncRoomId]
                Card(
                    modifier = Modifier
                        .animateItem()
                        .expressiveItemEntrance(idx),
                    onClick = { onOpenConversation(conv) },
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
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(user = conv.partner, size = 52.dp, showOnlineBadge = true)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = conv.partner.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (conv.unreadCount > 0) FontWeight.Bold else FontWeight.SemiBold
                                )
                                Text(
                                    text = TimeFormatters.relativeTimeVi(conv.lastUpdatedEpochMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = conv.lastMessagePreview,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            Spacer(modifier = Modifier.width(8.dp))
                            Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                Text(
                                    text = conv.unreadCount.toString(),
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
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
    onBack: () -> Unit,
    onSendMessage: (
        type: MessageType,
        text: String,
        mediaUrl: String,
        stickerEmoji: String,
        stickerLabel: String,
        track: MusicTrack?
    ) -> Unit,
    onToggleReaction: (msgId: String, emoji: String) -> Unit,
    onAddYoutubeMusic: (url: String, playNow: Boolean) -> Unit,
    onAddAudioFileUri: (uri: Uri) -> Unit,
    onAddDirectAudioUrl: (url: String) -> Unit,
    onConnectSyncBar: (MusicTrack?) -> Unit
) {
    BackHandler(onBack = onBack)

    var inputText by remember { mutableStateOf("") }
    var showStickerSheet by remember { mutableStateOf(false) }
    var showGifSheet by remember { mutableStateOf(false) }
    var showMusicSyncSheet by remember { mutableStateOf(false) }
    var activeVideoUrl by remember { mutableStateOf<String?>(null) }
    var reactionTargetMsgId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(openMusicSheetExternalTrigger) {
        if (openMusicSheetExternalTrigger) {
            showMusicSyncSheet = true
            onConsumedMusicSheetTrigger()
        }
    }

    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)

    LaunchedEffect(messages.size, imeBottomPx > 0) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { onSendMessage(MessageType.IMAGE, "", it.toString(), "", "", null) }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { onSendMessage(MessageType.VIDEO, "Video chia sẻ", it.toString(), "", "", null) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
    ) {
        if (roomSyncState?.currentTrack != null && !isPlayerAlreadyShowingRoom) {
            Surface(
                onClick = { onConnectSyncBar(null) },
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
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
            items(messages, key = { it.id }) { msg ->
                val isMe = msg.sender.uid == currentUser.uid
                Box(modifier = Modifier.animateItem()) {
                    ChatMessageBubble(
                    message = msg,
                    isMe = isMe,
                    onLongPress = { reactionTargetMsgId = msg.id },
                    onOpenVideo = { url -> activeVideoUrl = url },
                    onJoinSyncedTrack = { onConnectSyncBar(msg.attachedTrack) }
                    )
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 3.dp
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssistChip(
                        onClick = {
                            imagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        label = { Text("Ảnh") },
                        leadingIcon = { Icon(Icons.Rounded.Image, null, Modifier.size(16.dp)) }
                    )
                    AssistChip(
                        onClick = {
                            videoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        label = { Text("Video") },
                        leadingIcon = { Icon(Icons.Rounded.Videocam, null, Modifier.size(16.dp)) }
                    )
                    AssistChip(
                        onClick = { showStickerSheet = true },
                        label = { Text("Sticker") },
                        leadingIcon = { Icon(Icons.Rounded.EmojiEmotions, null, Modifier.size(16.dp)) }
                    )
                    AssistChip(
                        onClick = { showGifSheet = true },
                        label = { Text("GIF") },
                        leadingIcon = { Icon(Icons.Rounded.GifBox, null, Modifier.size(16.dp)) }
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Nhắn tin (chạm giữ tin nhắn để thả cảm xúc)...") },
                        shape = RoundedCornerShape(26.dp),
                        maxLines = 4,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalIconButton(
                        enabled = inputText.isNotBlank(),
                        onClick = {
                            onSendMessage(MessageType.TEXT, inputText.trim(), "", "", "", null)
                            inputText = ""
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Gửi")
                    }
                }
            }
        }
    }

    reactionTargetMsgId?.let { targetId ->
        ModalBottomSheet(onDismissRequest = { reactionTargetMsgId = null }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf("❤️", "😂", "😮", "🥹", "🔥", "🎧").forEach { emoji ->
                    Surface(
                        onClick = {
                            onToggleReaction(targetId, emoji)
                            reactionTargetMsgId = null
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = emoji, fontSize = 22.sp)
                        }
                    }
                }
            }
        }
    }

    if (showStickerSheet) {
        ModalBottomSheet(onDismissRequest = { showStickerSheet = false }) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Bộ nhãn dán cảm xúc Google", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(12.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.height(230.dp).stretchOverscroll()
                ) {
                    items(MediaCatalog.googleExpressiveStickers) { sticker ->
                        Surface(
                            onClick = {
                                onSendMessage(MessageType.STICKER, "", "", sticker.emoji, sticker.label, null)
                                showStickerSheet = false
                            },
                            shape = RoundedCornerShape(20.dp),
                            color = Color(sticker.bgHex)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(text = sticker.emoji, fontSize = 32.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = sticker.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF1F1F1F)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showGifSheet) {
        var gifSearch by remember { mutableStateOf("") }
        var customGifUrl by remember { mutableStateOf("") }
        val gifs = remember(gifSearch) {
            if (gifSearch.isBlank()) MediaCatalog.trendingGifs
            else MediaCatalog.trendingGifs.filter { it.title.contains(gifSearch, ignoreCase = true) }
        }

        ModalBottomSheet(onDismissRequest = { showGifSheet = false }) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Kho ảnh GIF động", style = MaterialTheme.typography.titleLarge)
                    TextButton(
                        onClick = {
                            onSendMessage(MessageType.VIDEO, "Video âm nhạc mẫu HD", MediaCatalog.sampleVideoUrl, "", "", null)
                            showGifSheet = false
                        }
                    ) {
                        Text("+ Gửi Video mẫu")
                    }
                }

                OutlinedTextField(
                    value = gifSearch,
                    onValueChange = { gifSearch = it },
                    placeholder = { Text("Tìm GIF (mèo, chill, nhảy, tim...)") },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth()
                )

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.height(260.dp).stretchOverscroll()
                ) {
                    items(gifs) { gif ->
                        Card(
                            onClick = {
                                onSendMessage(MessageType.GIF, gif.title, gif.url, "", "", null)
                                showGifSheet = false
                            },
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Box(modifier = Modifier.height(120.dp)) {
                                AsyncImage(
                                    model = gif.url,
                                    contentDescription = gif.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    color = Color.Black.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                ) {
                                    Text(
                                        text = gif.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = customGifUrl,
                        onValueChange = { customGifUrl = it },
                        placeholder = { Text("Hoặc dán link .gif bất kỳ...") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = customGifUrl.isNotBlank(),
                        onClick = {
                            onSendMessage(MessageType.GIF, "Ảnh GIF", customGifUrl.trim(), "", "", null)
                            showGifSheet = false
                        }
                    ) {
                        Text("Gửi")
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showMusicSyncSheet) {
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

        ModalBottomSheet(onDismissRequest = { showMusicSyncSheet = false }) {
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
                        GoogleWindowTransitions.sharedAxisZ(
                            drillingIn = targetState != MusicSyncSourceChoice.CHOOSER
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
                                    text = "Lưu ý: tệp chọn từ bộ nhớ máy sẽ phát trực tiếp trên thiết bị của bạn; để người bên kia nghe cùng tệp nội bộ, sau này cần bật Firebase Storage tải tệp lên đám mây.",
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

    activeVideoUrl?.let { url ->
        VideoPlayerDialog(videoUrl = url, onDismiss = { activeVideoUrl = null })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    isMe: Boolean,
    onLongPress: () -> Unit,
    onOpenVideo: (String) -> Unit,
    onJoinSyncedTrack: () -> Unit
) {
    val bubbleShape = if (isMe) {
        RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 6.dp)
    } else {
        RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 6.dp, bottomEnd = 22.dp)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
    ) {
        when (message.type) {
            MessageType.STICKER -> {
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

            MessageType.IMAGE, MessageType.GIF -> {
                Card(
                    shape = bubbleShape,
                    modifier = Modifier
                        .widthIn(max = 260.dp)
                        .combinedClickable(onClick = {}, onLongClick = onLongPress)
                ) {
                    Box {
                        AsyncImage(
                            model = message.mediaUrl,
                            contentDescription = message.text,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(190.dp)
                        )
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
                Card(
                    onClick = onJoinSyncedTrack,
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier.widthIn(max = 300.dp)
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
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Chạm để phát bài này trên trình phát đồng bộ",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            MessageType.TEXT -> {
                Surface(
                    shape = bubbleShape,
                    color = if (isMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .widthIn(max = 285.dp)
                        .combinedClickable(onClick = {}, onLongClick = onLongPress)
                ) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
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
    }
}
