package com.google.samples.latte.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import com.google.samples.latte.ui.theme.expressivePressScale
import com.google.samples.latte.ui.theme.stretchOverscroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.google.samples.latte.ui.components.ExpressiveModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.samples.latte.data.MediaCatalog
import com.google.samples.latte.model.ListeningBox
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.ui.components.GoogleEqualizerBars
import com.google.samples.latte.ui.components.MusicSourceBadge
import com.google.samples.latte.ui.components.MusicTrackCover
import com.google.samples.latte.ui.components.PairedMusicBoxAvatars

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectScreen(
    currentUser: UserProfile,
    listeningBoxes: List<ListeningBox>,
    isResolvingLink: Boolean,
    onCreateBox: (youtubeUrl: String, vibeTag: String, inviteNote: String, onCreated: (ListeningBox) -> Unit) -> Unit,
    onEnterBox: (ListeningBox) -> Unit,
    onLeaveBox: (ListeningBox) -> Unit,
    onSendBoxEmoji: (boxId: String, emoji: String) -> Unit,
    onSendBoxMessage: (boxId: String, text: String) -> Unit,
    onChangeBoxTrack: (boxId: String, newUrl: String) -> Unit,
    onStartDirectChatWithStranger: (UserProfile) -> Unit,
    bottomBarInset: Dp = 0.dp
) {
    var selectedCategory by remember { mutableStateOf("Tất cả") }
    var showCreateBoxSheet by remember { mutableStateOf(false) }
    var openedBoxId by remember { mutableStateOf<String?>(null) }

    val filteredBoxes = remember(listeningBoxes, selectedCategory) {
        when (selectedCategory) {
            "Tất cả" -> listeningBoxes
            "Đang chờ người lạ" -> listeningBoxes.filter { it.guest == null }
            else -> listeningBoxes.filter { it.vibeTag.equals(selectedCategory, ignoreCase = true) }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Banner giới thiệu ngắn gọn chuẩn Material You
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Chạm vào một Ô nghe nhạc có dấu (?) bí ẩn để ghép đôi nghe nhạc đồng bộ cùng người lạ!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            // Hàng bộ lọc tâm trạng
            LazyRow(
                modifier = Modifier.stretchOverscroll(Orientation.Horizontal),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(MediaCatalog.vibeCategories) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category) }
                    )
                }
            }

            // LƯỚI 2 CỘT DỌC CÁC Ô NGHE NHẠC (2-COLUMN VERTICAL GRID)
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxSize()
                    .stretchOverscroll(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = bottomBarInset + 92.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(
                    items = filteredBoxes,
                    key = { _, it -> it.id },
                    contentType = { _, _ -> "listening_box" }
                ) { _, box ->
                    Box(modifier = Modifier.animateItem()) {
                        ListeningBoxGridCard(
                            box = box,
                            currentUserUid = currentUser.uid,
                            onClick = {
                                onEnterBox(box)
                                openedBoxId = box.id
                            }
                        )
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showCreateBoxSheet = true },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Tạo ô nghe nhạc") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = bottomBarInset + 18.dp)
        )
    }

    // BottomSheet Tạo Ô Nghe Nhạc từ link YouTube / YouTube Music
    if (showCreateBoxSheet) {
        CreateListeningBoxSheet(
            isResolvingLink = isResolvingLink,
            onDismiss = { showCreateBoxSheet = false },
            onCreate = { ytUrl, vibe, note ->
                onCreateBox(ytUrl, vibe, note) { created ->
                    showCreateBoxSheet = false
                    openedBoxId = created.id
                }
            }
        )
    }

    // BottomSheet Phòng Nghe Nhạc Chung Khi Bấm Vào Một Ô Nghe Nhạc
    val activeOpenedBox = listeningBoxes.find { it.id == openedBoxId }
    if (activeOpenedBox != null) {
        LiveListeningBoxRoomSheet(
            box = activeOpenedBox,
            currentUser = currentUser,
            isResolvingLink = isResolvingLink,
            onDismissKeepListening = { openedBoxId = null },
            onLeaveSeat = {
                onLeaveBox(activeOpenedBox)
                openedBoxId = null
            },
            onSendEmoji = { emoji -> onSendBoxEmoji(activeOpenedBox.id, emoji) },
            onSendMessage = { text -> onSendBoxMessage(activeOpenedBox.id, text) },
            onChangeTrack = { newUrl -> onChangeBoxTrack(activeOpenedBox.id, newUrl) },
            onConnectDirectChat = { partner ->
                openedBoxId = null
                onStartDirectChatWithStranger(partner)
            }
        )
    }
}

/**
 * Khung bo góc nhỏ hiển thị Ô Nghe Nhạc trong lưới 2 cột dọc:
 * - Hiển thị Avatar của người mời nghe nhạc (Host)
 * - Ghép cùng Avatar Bí Ẩn (?) khi chưa có ai bấm vào nghe cùng,
 *   hoặc chuyển sang Avatar của người nghe cùng (Guest) khi đã bấm vào!
 */
@Composable
private fun ListeningBoxGridCard(
    box: ListeningBox,
    currentUserUid: String,
    onClick: () -> Unit
) {
    val isWaitingForStranger = box.guest == null
    val isUserInside = box.host.uid == currentUserUid || box.guest?.uid == currentUserUid
    val isFullForOthers = !isWaitingForStranger && !isUserInside
    val haptics = LocalHapticFeedback.current
    val cardInteraction = remember { MutableInteractionSource() }

    Card(
        enabled = !isFullForOthers,
        interactionSource = cardInteraction,
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isUserInside)
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else
                MaterialTheme.colorScheme.surfaceContainerLow,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = if (!isFullForOthers) {
            Modifier
                .fillMaxWidth()
                .expressivePressScale(cardInteraction, pressedScale = 0.968f)
        } else {
            Modifier.fillMaxWidth()
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
                            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.0f)
                        )
                    )
                )
                .padding(14.dp)
        ) {
            // Hàng trên cùng: Nhãn nguồn YT Music/YouTube + Sóng nhạc động
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MusicSourceBadge(sourceType = box.track.sourceType, audioFormat = box.track.audioFormat)
                GoogleEqualizerBars(isPlaying = true)
            }

            Spacer(modifier = Modifier.height(14.dp))

            // TRUNG TÂM Ô NGHE NHẠC: Avatar người mời + Avatar Bí Ẩn (?) hoặc Avatar người nghe cùng
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                PairedMusicBoxAvatars(
                    host = box.host,
                    guest = box.guest,
                    avatarSize = 50.dp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Tên người mời & trạng thái ghế bí ẩn
            Text(
                text = if (box.guest == null) {
                    "${box.host.displayName} • Đang chờ 1 người"
                } else {
                    "${box.host.displayName} & ${box.guest.displayName}"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isWaitingForStranger)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Thông tin bài hát YouTube / YT Music
            Row(verticalAlignment = Alignment.CenterVertically) {
                MusicTrackCover(
                    track = box.track,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = box.track.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = box.track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "“${box.inviteNote}”",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Chỉ hiển thị nút "Bấm nghe cùng" khi còn chỗ; khi đã đủ 2 người thì ẩn hẳn nút
            if (!isFullForOthers) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isWaitingForStranger)
                        MaterialTheme.colorScheme.primary
                    else
                        MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = null,
                            tint = if (isWaitingForStranger)
                                MaterialTheme.colorScheme.onPrimary
                            else
                                MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isWaitingForStranger) "Bấm nghe cùng" else "Đang nghe cùng",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isWaitingForStranger)
                                MaterialTheme.colorScheme.onPrimary
                            else
                                MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateListeningBoxSheet(
    isResolvingLink: Boolean,
    onDismiss: () -> Unit,
    onCreate: (youtubeUrl: String, vibeTag: String, inviteNote: String) -> Unit
) {
    var youtubeUrl by remember { mutableStateOf("") }
    var selectedVibe by remember { mutableStateOf("Chill đêm khuya") }
    var inviteNote by remember { mutableStateOf("") }

    val selectableVibes = MediaCatalog.vibeCategories.drop(2)

    ExpressiveModalBottomSheet(
        onDismissRequest = onDismiss
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .stretchOverscroll()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Tạo Ô nghe nhạc với người lạ",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Ô của bạn sẽ xuất hiện trên lưới 2 cột cùng một Avatar Bí Ẩn (?) cho đến khi có người chạm vào nghe cùng.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = youtubeUrl,
                onValueChange = { youtubeUrl = it },
                label = { Text("Dán link YouTube hoặc YouTube Music") },
                placeholder = { Text("https://music.youtube.com/watch?v=...") },
                leadingIcon = { Icon(Icons.Rounded.MusicNote, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { youtubeUrl = "https://music.youtube.com/watch?v=jfKfPfyJRdk" },
                    label = { Text("Dùng mẫu YT Music") }
                )
                AssistChip(
                    onClick = { youtubeUrl = "https://www.youtube.com/watch?v=Dx5qFachd3A" },
                    label = { Text("Dùng mẫu Jazz Piano") }
                )
            }

            Text("Chọn tâm trạng (Vibe):", style = MaterialTheme.typography.labelLarge)
            LazyRow(
                modifier = Modifier.stretchOverscroll(Orientation.Horizontal),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(selectableVibes) { vibe ->
                    FilterChip(
                        selected = selectedVibe == vibe,
                        onClick = { selectedVibe = vibe },
                        label = { Text(vibe) }
                    )
                }
            }

            OutlinedTextField(
                value = inviteNote,
                onValueChange = { inviteNote = it },
                label = { Text("Lời nhắn mời nghe chung") },
                placeholder = { Text("VD: Tìm người nghe chung bài này tâm sự cuối ngày...") },
                maxLines = 2,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                enabled = !isResolvingLink && youtubeUrl.isNotBlank(),
                onClick = { onCreate(youtubeUrl, selectedVibe, inviteNote) },
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (isResolvingLink) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.Headphones, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mở Ô nghe nhạc ngay")
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiveListeningBoxRoomSheet(
    box: ListeningBox,
    currentUser: UserProfile,
    isResolvingLink: Boolean,
    onDismissKeepListening: () -> Unit,
    onLeaveSeat: () -> Unit,
    onSendEmoji: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onChangeTrack: (String) -> Unit,
    onConnectDirectChat: (UserProfile) -> Unit
) {
    var quickChatInput by remember { mutableStateOf("") }
    var newTrackUrl by remember { mutableStateOf("") }
    var showChangeTrackField by remember { mutableStateOf(false) }

    val partnerProfile = when {
        box.host.uid != currentUser.uid -> box.host
        box.guest != null && box.guest.uid != currentUser.uid -> box.guest
        else -> null
    }

    ExpressiveModalBottomSheet(
        onDismissRequest = onDismissKeepListening,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hiển thị cặp Avatar lớn trong phòng nghe chung
            PairedMusicBoxAvatars(
                host = box.host,
                guest = box.guest,
                avatarSize = 68.dp
            )

            Text(
                text = if (box.guest == null)
                    "${box.host.displayName} đang chờ người lạ bấm vào..."
                else
                    "${box.host.displayName} & ${box.guest.displayName} đang nghe đồng bộ",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            // Thông tin bài nhạc đang phát đồng bộ
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MusicTrackCover(
                        track = box.track,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        MusicSourceBadge(box.track.sourceType, box.track.audioFormat)
                        Text(
                            text = box.track.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = box.track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = { showChangeTrackField = !showChangeTrackField },
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Đổi bài")
                    }
                }
            }

            if (showChangeTrackField) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = newTrackUrl,
                        onValueChange = { newTrackUrl = it },
                        placeholder = { Text("Dán link YouTube / YT Music mới...") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = !isResolvingLink && newTrackUrl.isNotBlank(),
                        onClick = {
                            onChangeTrack(newTrackUrl)
                            newTrackUrl = ""
                            showChangeTrackField = false
                        }
                    ) {
                        Text("Phát")
                    }
                }
            }

            // Dải cảm xúc bay tương tác nhanh với người lạ
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("💖", "🔥", "🎶", "✨", "☕", "🌙").forEach { emoji ->
                    Surface(
                        onClick = { onSendEmoji(emoji) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = emoji, fontSize = 20.sp)
                        }
                    }
                }
            }

            if (box.floatingEmojis.isNotEmpty()) {
                Text(
                    text = "Cảm xúc vừa thả: " + box.floatingEmojis.joinToString(" "),
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            HorizontalDivider()

            // Khung làm quen nhanh trong Ô nghe nhạc
            if (box.roomMessages.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 130.dp)
                        .stretchOverscroll(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(box.roomMessages, key = { it.id }) { m ->
                        Text(
                            text = "${m.sender.displayName}: ${m.text}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = quickChatInput,
                    onValueChange = { quickChatInput = it },
                    placeholder = { Text("Gửi lời chào làm quen...") },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    enabled = quickChatInput.isNotBlank(),
                    onClick = {
                        onSendMessage(quickChatInput)
                        quickChatInput = ""
                    }
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Gửi")
                }
            }

            // Hàng nút Kết bạn nhắn tin riêng & Rời ghế nghe cùng
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (partnerProfile != null) {
                    Button(
                        onClick = { onConnectDirectChat(partnerProfile) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Nhắn tin riêng với ${partnerProfile.displayName}")
                    }
                }
                if (box.guest?.uid == currentUser.uid) {
                    FilledTonalButton(
                        onClick = onLeaveSeat,
                        shape = RoundedCornerShape(50)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Rời ô")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
