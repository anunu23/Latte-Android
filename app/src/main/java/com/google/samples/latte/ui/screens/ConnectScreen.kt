package com.google.samples.latte.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.samples.latte.data.MediaCatalog
import com.google.samples.latte.model.FriendshipStatus
import com.google.samples.latte.model.ListeningBox
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.ui.components.ExpressiveModalBottomSheet
import com.google.samples.latte.ui.components.GoogleEqualizerBars
import com.google.samples.latte.ui.components.LattePullToRefreshBox
import com.google.samples.latte.ui.components.MusicSourceBadge
import com.google.samples.latte.ui.components.MusicTrackCover
import com.google.samples.latte.ui.components.PairedMusicBoxAvatars
import com.google.samples.latte.ui.components.UserAvatar
import com.google.samples.latte.ui.theme.captureBounds
import com.google.samples.latte.ui.theme.expressivePressScale
import com.google.samples.latte.ui.theme.rememberBoundsHolder
import com.google.samples.latte.ui.theme.stretchOverscroll
import com.google.samples.latte.util.SearchUtils

private enum class ConnectSubTab {
    BOXES,
    PEOPLE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectScreen(
    currentUser: UserProfile,
    allUsers: List<UserProfile> = emptyList(),
    friendshipsByUser: Map<String, Set<String>> = emptyMap(),
    blockedByUser: Map<String, Set<String>> = emptyMap(),
    outgoingFriendRequests: Map<String, Set<String>> = emptyMap(),
    incomingFriendRequests: Map<String, Set<String>> = emptyMap(),
    listeningBoxes: List<ListeningBox>,
    isResolvingLink: Boolean,
    onCreateBox: (youtubeUrl: String, vibeTag: String, inviteNote: String, onCreated: (ListeningBox) -> Unit) -> Unit,
    onEnterBox: (ListeningBox) -> Boolean,
    onLeaveBox: (ListeningBox) -> Unit,
    onSendBoxEmoji: (boxId: String, emoji: String) -> Unit,
    onSendBoxMessage: (boxId: String, text: String) -> Unit,
    onChangeBoxTrack: (boxId: String, newUrl: String) -> Unit,
    onStartDirectChatWithStranger: (UserProfile) -> Unit,
    onOpenUserProfile: (UserProfile, Rect?) -> Unit = { _, _ -> },
    onSendFriendRequest: (UserProfile) -> Unit = {},
    onCancelFriendRequest: (UserProfile) -> Unit = {},
    onAcceptFriendRequest: (UserProfile) -> Unit = {},
    isRefreshingBoxes: Boolean = false,
    onRefreshBoxes: () -> Unit = {},
    bottomBarInset: Dp = 0.dp
) {
    var showCreateBoxSheet by remember { mutableStateOf(false) }
    var openedBoxId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var activeSubTab by remember { mutableStateOf(ConnectSubTab.BOXES) }

    val blockedSet = blockedByUser[currentUser.uid].orEmpty()
    val friendsSet = friendshipsByUser[currentUser.uid].orEmpty()
    val outgoingSet = outgoingFriendRequests[currentUser.uid].orEmpty()
    val incomingSet = incomingFriendRequests[currentUser.uid].orEmpty()

    val discoverableUsers = remember(allUsers, currentUser.uid, blockedSet) {
        allUsers.filter { it.uid != currentUser.uid && it.uid !in blockedSet }
    }

    val filteredUsers = remember(discoverableUsers, searchQuery) {
        if (searchQuery.isBlank()) discoverableUsers
        else discoverableUsers.filter { u ->
            SearchUtils.matchesQuery(u.displayName, searchQuery) ||
                SearchUtils.matchesQuery(u.username, searchQuery) ||
                SearchUtils.matchesQuery(u.hometown, searchQuery) ||
                SearchUtils.matchesQuery(u.bio, searchQuery)
        }
    }

    val filteredBoxes = remember(listeningBoxes, searchQuery, blockedSet) {
        val visible = listeningBoxes.filter { it.host.uid !in blockedSet }
        if (searchQuery.isBlank()) visible
        else visible.filter { box ->
            SearchUtils.matchesQuery(box.host.displayName, searchQuery) ||
                SearchUtils.matchesQuery(box.host.username, searchQuery) ||
                SearchUtils.matchesQuery(box.guest?.displayName.orEmpty(), searchQuery) ||
                SearchUtils.matchesQuery(box.guest?.username.orEmpty(), searchQuery) ||
                SearchUtils.matchesQuery(box.track.title, searchQuery) ||
                SearchUtils.matchesQuery(box.track.artist, searchQuery) ||
                SearchUtils.matchesQuery(box.vibeTag, searchQuery) ||
                SearchUtils.matchesQuery(box.inviteNote, searchQuery)
        }
    }

    fun statusOf(targetUid: String): FriendshipStatus = when {
        targetUid in blockedSet -> FriendshipStatus.BLOCKED
        targetUid in friendsSet -> FriendshipStatus.FRIENDS
        targetUid in incomingSet -> FriendshipStatus.REQUEST_RECEIVED
        targetUid in outgoingSet -> FriendshipStatus.REQUEST_SENT
        else -> FriendshipStatus.NONE
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Tìm người dùng theo tên hoặc @username...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Xoá tìm kiếm")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeSubTab == ConnectSubTab.BOXES,
                    onClick = { activeSubTab = ConnectSubTab.BOXES },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Ô nghe nhạc (${filteredBoxes.size})") }
                )
                FilterChip(
                    selected = activeSubTab == ConnectSubTab.PEOPLE,
                    onClick = { activeSubTab = ConnectSubTab.PEOPLE },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.People,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Người dùng (${filteredUsers.size})") }
                )
            }

            LattePullToRefreshBox(
                isRefreshing = isRefreshingBoxes,
                onRefresh = onRefreshBoxes,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (activeSubTab == ConnectSubTab.PEOPLE) {
                    if (filteredUsers.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp, vertical = 48.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Text(
                                text = if (searchQuery.isBlank()) {
                                    "Chưa có người dùng khác đăng ký trên hệ thống."
                                } else {
                                    "Không tìm thấy người dùng nào khớp \"$searchQuery\"."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = bottomBarInset + 28.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredUsers, key = { it.uid }, contentType = { "connect_user" }) { user ->
                                ConnectUserCard(
                                    user = user,
                                    friendshipStatus = statusOf(user.uid),
                                    onOpenProfile = { origin -> onOpenUserProfile(user, origin) },
                                    onSendFriendRequest = { onSendFriendRequest(user) },
                                    onCancelFriendRequest = { onCancelFriendRequest(user) },
                                    onAcceptFriendRequest = { onAcceptFriendRequest(user) },
                                    onMessageClick = { onStartDirectChatWithStranger(user) }
                                )
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = bottomBarInset + 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (searchQuery.isNotBlank() && filteredUsers.isNotEmpty()) {
                            item(key = "inline_users_header", span = { GridItemSpan(2) }) {
                                Text(
                                    text = "Người dùng phù hợp (${filteredUsers.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                                )
                            }
                            items(
                                count = filteredUsers.size,
                                key = { idx -> "inline_u_${filteredUsers[idx].uid}" },
                                span = { GridItemSpan(2) }
                            ) { idx ->
                                val user = filteredUsers[idx]
                                ConnectUserCard(
                                    user = user,
                                    friendshipStatus = statusOf(user.uid),
                                    onOpenProfile = { origin -> onOpenUserProfile(user, origin) },
                                    onSendFriendRequest = { onSendFriendRequest(user) },
                                    onCancelFriendRequest = { onCancelFriendRequest(user) },
                                    onAcceptFriendRequest = { onAcceptFriendRequest(user) },
                                    onMessageClick = { onStartDirectChatWithStranger(user) }
                                )
                            }
                            if (filteredBoxes.isNotEmpty()) {
                                item(key = "inline_boxes_header", span = { GridItemSpan(2) }) {
                                    Text(
                                        text = "Ô nghe nhạc phù hợp (${filteredBoxes.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                                    )
                                }
                            }
                        }

                        if (filteredBoxes.isEmpty()) {
                            item(key = "empty_boxes", span = { GridItemSpan(2) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (searchQuery.isBlank()) {
                                            "Chưa có ô nghe nhạc nào đang mở. Bấm \"Tạo ô nghe nhạc\" để rủ mọi người nghe chung!"
                                        } else {
                                            "Không có ô nghe nhạc nào khớp \"$searchQuery\"."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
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
                                            if (onEnterBox(box)) {
                                                openedBoxId = box.id
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeSubTab == ConnectSubTab.BOXES) {
            ExtendedFloatingActionButton(
                onClick = { showCreateBoxSheet = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Tạo ô nghe nhạc") },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = bottomBarInset + 18.dp)
            )
        }
    }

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

@Composable
private fun ConnectUserCard(
    user: UserProfile,
    friendshipStatus: FriendshipStatus,
    onOpenProfile: (Rect?) -> Unit,
    onSendFriendRequest: () -> Unit,
    onCancelFriendRequest: () -> Unit,
    onAcceptFriendRequest: () -> Unit,
    onMessageClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val avatarBounds = rememberBoundsHolder()
    val cardInteraction = remember { MutableInteractionSource() }

    Card(
        interactionSource = cardInteraction,
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onOpenProfile(avatarBounds.rect)
        },
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier
            .fillMaxWidth()
            .expressivePressScale(cardInteraction, pressedScale = 0.978f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                user = user,
                size = 50.dp,
                showOnlineBadge = true,
                modifier = Modifier
                    .captureBounds(avatarBounds)
                    .clickable { onOpenProfile(avatarBounds.rect) }
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (user.username.isNotBlank()) {
                    Text(
                        text = "@${user.username}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val subtitle = user.hometown.ifBlank { user.bio }
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                when (friendshipStatus) {
                    FriendshipStatus.FRIENDS -> {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Bạn bè",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                    FriendshipStatus.REQUEST_SENT -> {
                        OutlinedButton(
                            onClick = onCancelFriendRequest,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Rounded.HourglassTop, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Đã gửi", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    FriendshipStatus.REQUEST_RECEIVED -> {
                        Button(
                            onClick = onAcceptFriendRequest,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text("Chấp nhận", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    FriendshipStatus.NONE -> {
                        FilledTonalButton(
                            onClick = onSendFriendRequest,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Kết bạn", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    FriendshipStatus.BLOCKED -> Unit
                }

                IconButton(
                    onClick = onMessageClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                        contentDescription = "Nhắn tin",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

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
                MaterialTheme.colorScheme.primaryContainer
                    .copy(alpha = 0.45f)
                    .compositeOver(MaterialTheme.colorScheme.surfaceContainerLow)
            else
                MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            disabledContentColor = MaterialTheme.colorScheme.onSurface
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MusicSourceBadge(sourceType = box.track.sourceType, audioFormat = box.track.audioFormat)
                GoogleEqualizerBars(isPlaying = true)
            }

            Spacer(modifier = Modifier.height(14.dp))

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
            } else {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.75f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Đã đủ 2 người",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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

    ExpressiveModalBottomSheet(onDismissRequest = onDismiss) { _ ->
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
                if (box.guest?.uid == currentUser.uid || box.host.uid == currentUser.uid) {
                    FilledTonalButton(
                        onClick = onLeaveSeat,
                        shape = RoundedCornerShape(50),
                        modifier = if (partnerProfile == null) Modifier.fillMaxWidth() else Modifier
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (box.host.uid == currentUser.uid) "Xoá lời mời" else "Rời ô")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
