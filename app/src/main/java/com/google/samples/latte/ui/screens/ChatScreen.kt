package com.google.samples.latte.ui.screens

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.google.samples.latte.ui.components.UserAvatar
import com.google.samples.latte.ui.components.VideoPlayerDialog
import com.google.samples.latte.util.TimeFormatters

@Composable
fun ChatScreen(
    currentUser: UserProfile,
    conversations: List<ChatConversation>,
    messagesByConv: Map<String, List<ChatMessage>>,
    syncRooms: Map<String, SyncPlaybackState>,
    activeConversationId: String?,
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
    onJoinConversationSync: (ChatConversation) -> Unit
) {
    val selectedConv = conversations.find { it.id == activeConversationId }

    AnimatedContent(
        targetState = selectedConv,
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { -it / 4 } + fadeOut())
            } else {
                (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { it / 3 } + fadeOut())
            }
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
                onConnectSyncBar = { onJoinConversationSync(targetConv) }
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
        // Thanh tìm kiếm dạng viên thuốc chuẩn Google Messages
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 90.dp)
        ) {
            items(filtered, key = { it.id }) { conv ->
                val activeRoom = syncRooms[conv.syncRoomId]
                Card(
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
                            if (activeRoom?.currentTrack != null) {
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
    onConnectSyncBar: () -> Unit
) {
    BackHandler(onBack = onBack)

    var inputText by remember { mutableStateOf("") }
    var showStickerSheet by remember { mutableStateOf(false) }
    var showGifSheet by remember { mutableStateOf(false) }
    var showMusicSyncSheet by remember { mutableStateOf(false) }
    var activeVideoUrl by remember { mutableStateOf<String?>(null) }
    var reactionTargetMsgId by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let {
            onSendMessage(MessageType.IMAGE, "", it.toString(), "", "", null)
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let {
            onSendMessage(MessageType.VIDEO, "Video chia sẻ", it.toString(), "", "", null)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Thanh tiêu đề phòng trò chuyện + Nút Nghe Nhạc Chung Đồng Bộ
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại")
                    }
                    UserAvatar(user = conversation.partner, size = 40.dp, showOnlineBadge = true)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = conversation.partner.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (conversation.partner.isOnline) "Đang hoạt động" else "Ngoại tuyến",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    FilledTonalButton(
                        onClick = { showMusicSyncSheet = true },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Headphones,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Nghe chung")
                    }
                }

                // Bảng hiển thị trạng thái Đồng Bộ Nhạc Thời Gian Thực ngay trong cuộc trò chuyện
                if (roomSyncState?.currentTrack != null) {
                    Surface(
                        onClick = onConnectSyncBar,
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
                                    text = "Đang nghe chung đồng bộ • ${roomSyncState.currentTrack.title}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Chạm để mở trình phát đồng bộ (${roomSyncState.queue.size} bài trong hàng chờ)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                            MusicSourceBadge(roomSyncState.currentTrack.sourceType)
                        }
                    }
                }
            }
        }

        // Danh sách tin nhắn
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val isMe = msg.sender.uid == currentUser.uid
                ChatMessageBubble(
                    message = msg,
                    isMe = isMe,
                    onLongPress = { reactionTargetMsgId = msg.id },
                    onOpenVideo = { url -> activeVideoUrl = url },
                    onJoinSyncedTrack = { onConnectSyncBar() }
                )
            }
        }

        // Thanh công cụ Đa Phương Tiện: Ảnh, Video, Sticker, GIF, Nhạc YT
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

    // Hộp thoại thả cảm xúc nhanh khi nhấn giữ tin nhắn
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

    // BottomSheet Gửi Sticker Biểu Cảm
    if (showStickerSheet) {
        ModalBottomSheet(onDismissRequest = { showStickerSheet = false }) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Bộ nhãn dán cảm xúc Google", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(12.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.height(230.dp)
                ) {
                    items(MediaCatalog.googleExpressiveStickers) { sticker ->
                        Surface(
                            onClick = {
                                onSendMessage(
                                    MessageType.STICKER,
                                    "",
                                    "",
                                    sticker.emoji,
                                    sticker.label,
                                    null
                                )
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

    // BottomSheet Chọn & Gửi Ảnh Động GIF + Gửi mẫu Video nhanh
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
                            onSendMessage(
                                MessageType.VIDEO,
                                "Video âm nhạc mẫu HD",
                                MediaCatalog.sampleVideoUrl,
                                "",
                                "",
                                null
                            )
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
                    modifier = Modifier.height(260.dp)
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

    // BottomSheet Nghe Nhạc Chung Đồng Bộ Thời Gian (Thêm từ link YouTube & YouTube Music)
    if (showMusicSyncSheet) {
        var ytUrl by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { showMusicSyncSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.QueueMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Nghe nhạc chung đồng bộ thời gian",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                Text(
                    text = "Dán link từ YouTube hoặc YouTube Music. Cả bạn và ${conversation.partner.displayName} sẽ nghe khớp từng giây (tự động bù độ trễ mạng).",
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

                // Gợi ý link nhanh để test tức thì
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        enabled = !isResolvingLink && ytUrl.isNotBlank(),
                        onClick = {
                            onAddYoutubeMusic(ytUrl, false)
                            showMusicSyncSheet = false
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Thêm vào hàng chờ")
                    }
                    Button(
                        enabled = !isResolvingLink && ytUrl.isNotBlank(),
                        onClick = {
                            onAddYoutubeMusic(ytUrl, true)
                            showMusicSyncSheet = false
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(50)
                    ) {
                        if (isResolvingLink) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Phát đồng bộ ngay")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }

    // Trình phát Video tin nhắn bằng ExoPlayer
    activeVideoUrl?.let { url ->
        VideoPlayerDialog(
            videoUrl = url,
            onDismiss = { activeVideoUrl = null }
        )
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
                    modifier = Modifier.combinedClickable(
                        onClick = {},
                        onLongClick = onLongPress
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(text = message.stickerEmoji, fontSize = 44.sp)
                        Text(
                            text = message.stickerLabel,
                            style = MaterialTheme.typography.labelSmall
                        )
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                        )
                        if (message.type == MessageType.GIF) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .background(Color(0xFF1A1C1E)),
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
                            AsyncImage(
                                model = track.thumbnailUrl,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            track?.let { MusicSourceBadge(it.sourceType) }
                            Text(
                                text = track?.title ?: message.text,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Chạm để đồng bộ thời gian nghe",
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

        // Hiển thị biểu cảm đã thả trên tin nhắn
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
