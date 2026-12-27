package com.google.samples.latte.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Rect
import com.google.samples.latte.ui.components.ExpressiveModalBottomSheet
import com.google.samples.latte.ui.components.ExpressiveZoomAlertDialog
import com.google.samples.latte.ui.theme.captureBounds
import com.google.samples.latte.ui.theme.rememberBoundsHolder
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.google.samples.latte.model.AppNotification
import com.google.samples.latte.model.ChatConversation
import com.google.samples.latte.model.FeedPost
import com.google.samples.latte.model.FriendRequestState
import com.google.samples.latte.model.MusicTrack
import com.google.samples.latte.model.NotificationType
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.ui.components.ImageViewerDialog
import com.google.samples.latte.ui.components.LattePullToRefreshBox
import com.google.samples.latte.ui.components.UserAvatar
import com.google.samples.latte.ui.components.ViewerImageItem
import com.google.samples.latte.ui.theme.expressivePressScale
import com.google.samples.latte.util.TimeFormatters

private enum class NotificationFilter(val label: String) {
    ALL("Tất cả"),
    UNREAD("Chưa đọc"),
    FRIEND_REQUESTS("Kết bạn")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    currentUser: UserProfile,
    notifications: List<AppNotification>,
    allPosts: List<FeedPost>,
    allUsers: List<UserProfile> = emptyList(),
    conversations: List<ChatConversation>,
    activeTrackVideoId: String?,
    isActiveTrackPlaying: Boolean,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onAcceptFriendRequest: (UserProfile) -> Unit,
    onDeclineFriendRequest: (UserProfile) -> Unit,
    onOpenUserProfile: (UserProfile, Rect?) -> Unit,
    onToggleLike: (String) -> Unit,
    onDeletePost: (String) -> Unit = {},
    onAddComment: (postId: String, commentText: String, parentCommentId: String?, replyToName: String?, replyToUid: String?) -> Unit,
    onDeleteComment: (postId: String, commentId: String) -> Unit = { _, _ -> },
    onShareToProfile: (post: FeedPost, caption: String) -> Unit,
    onShareToChat: (postId: String, conv: ChatConversation, summary: String, track: MusicTrack?) -> Unit,
    onIncrementExternalShare: (String) -> Unit,
    onPlayAttachedTrack: (MusicTrack) -> Unit,
    isRefreshingNotifications: Boolean = false,
    refreshTick: Long = 0L,
    onRefreshNotifications: () -> Unit = {},
    bottomBarInset: Dp = 0.dp
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    var selectedFilter by remember { mutableStateOf(NotificationFilter.ALL) }
    var previewPostId by remember { mutableStateOf<String?>(null) }
    var activeCommentPostId by remember { mutableStateOf<String?>(null) }
    var activeSharePost by remember { mutableStateOf<FeedPost?>(null) }
    var deleteTargetPost by remember { mutableStateOf<FeedPost?>(null) }
    var activeImageViewer by remember { mutableStateOf<Triple<List<ViewerImageItem>, Int, Rect?>?>(null) }

    val unreadCount = remember(notifications) { notifications.count { !it.isRead } }
    val pendingRequestCount = remember(notifications) {
        notifications.count {
            it.type == NotificationType.FRIEND_REQUEST && it.requestState == FriendRequestState.PENDING
        }
    }

    val filteredNotifications = remember(notifications, selectedFilter) {
        when (selectedFilter) {
            NotificationFilter.ALL -> notifications
            NotificationFilter.UNREAD -> notifications.filter { !it.isRead }
            NotificationFilter.FRIEND_REQUESTS -> notifications.filter {
                it.type == NotificationType.FRIEND_REQUEST || it.type == NotificationType.FRIEND_ACCEPTED
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Thanh tóm tắt & nút Đánh dấu đã đọc tất cả
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 10.dp, top = 6.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Hoạt động mới",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (unreadCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "$unreadCount chưa đọc",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (unreadCount > 0) {
                TextButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onMarkAllRead()
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DoneAll,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Đọc tất cả",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Thanh lọc dạng viên thuốc đồng bộ với trang cá nhân & bảng tin
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NotificationFilter.entries.forEach { filter ->
                val selected = selectedFilter == filter
                val chipLabel = when (filter) {
                    NotificationFilter.ALL -> filter.label
                    NotificationFilter.UNREAD -> if (unreadCount > 0) "Chưa đọc ($unreadCount)" else filter.label
                    NotificationFilter.FRIEND_REQUESTS -> if (pendingRequestCount > 0) "Kết bạn ($pendingRequestCount)" else filter.label
                }
                val chipInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedFilter = filter
                    },
                    interactionSource = chipInteraction,
                    shape = RoundedCornerShape(50),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .expressivePressScale(chipInteraction, pressedScale = 0.94f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = chipLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Danh sách thẻ thông báo bo tròn giống Bảng tin kèm kéo xuống làm mới
        LattePullToRefreshBox(
            isRefreshing = isRefreshingNotifications,
            onRefresh = onRefreshNotifications,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
        if (filteredNotifications.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = bottomBarInset),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 34.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsNone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = when (selectedFilter) {
                                NotificationFilter.ALL -> "Chưa có thông báo nào."
                                NotificationFilter.UNREAD -> "Bạn đã đọc hết tất cả thông báo!"
                                NotificationFilter.FRIEND_REQUESTS -> "Chưa có lời mời kết bạn nào."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 6.dp,
                    bottom = bottomBarInset + 20.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = filteredNotifications,
                    key = { it.id },
                    contentType = { it.type }
                ) { item ->
                    NotificationRoundedCard(
                        item = item,
                        onCardClick = { avatarOrigin, thumbOrigin ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (!item.isRead) onMarkRead(item.id)
                            when (item.type) {
                                NotificationType.FRIEND_REQUEST,
                                NotificationType.FRIEND_ACCEPTED -> onOpenUserProfile(item.actor, avatarOrigin)
                                NotificationType.PHOTO_LIKE -> {
                                    if (item.previewImageUrl.isNotBlank()) {
                                        activeImageViewer = Triple(
                                            listOf(
                                                ViewerImageItem(
                                                    url = item.previewImageUrl,
                                                    senderName = item.actor.displayName,
                                                    subtitle = "Đã thích ảnh • ${TimeFormatters.relativeTimeVi(item.createdAtEpochMs)}"
                                                )
                                            ),
                                            0,
                                            thumbOrigin
                                        )
                                    } else if (item.targetPostId != null && allPosts.any { it.id == item.targetPostId }) {
                                        previewPostId = item.targetPostId
                                    } else {
                                        onOpenUserProfile(item.actor, avatarOrigin)
                                    }
                                }
                                NotificationType.COMMENT,
                                NotificationType.COMMENT_REPLY,
                                NotificationType.COMMENT_MENTION -> {
                                    if (item.targetPostId != null && allPosts.any { it.id == item.targetPostId }) {
                                        activeCommentPostId = item.targetPostId
                                    } else {
                                        onOpenUserProfile(item.actor, avatarOrigin)
                                    }
                                }
                                NotificationType.POST_LIKE,
                                NotificationType.POST_SHARE -> {
                                    if (item.targetPostId != null && allPosts.any { it.id == item.targetPostId }) {
                                        previewPostId = item.targetPostId
                                    } else {
                                        onOpenUserProfile(item.actor, avatarOrigin)
                                    }
                                }
                            }
                        },
                        onAvatarClick = { avatarOrigin ->
                            if (!item.isRead) onMarkRead(item.id)
                            onOpenUserProfile(item.actor, avatarOrigin)
                        },
                        onAcceptFriend = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAcceptFriendRequest(item.actor)
                        },
                        onDeclineFriend = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDeclineFriendRequest(item.actor)
                        },
                        refreshTick = refreshTick,
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
        }
    }

    // Xem nhanh bài viết liên quan khi bấm vào thông báo lượt thích / chia sẻ
    val targetPreviewPost = allPosts.find { it.id == previewPostId }
    if (targetPreviewPost != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ExpressiveModalBottomSheet(
            onDismissRequest = { previewPostId = null },
            sheetState = sheetState
        ) { dismissSheet ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 22.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Bài viết liên quan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(
                        onClick = dismissSheet,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Đóng",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                FeedPostCard(
                    post = targetPreviewPost,
                    isLiked = currentUser.uid in targetPreviewPost.likedByUids,
                    currentUserUid = currentUser.uid,
                    onDeleteClick = {
                        previewPostId = null
                        deleteTargetPost = targetPreviewPost
                    },
                    activeTrackVideoId = activeTrackVideoId,
                    isActiveTrackPlaying = isActiveTrackPlaying,
                    onLikeClick = { onToggleLike(targetPreviewPost.id) },
                    onCommentClick = {
                        previewPostId = null
                        activeCommentPostId = targetPreviewPost.id
                    },
                    onShareClick = {
                        previewPostId = null
                        activeSharePost = targetPreviewPost
                    },
                    onPlayTrack = onPlayAttachedTrack,
                    onOpenUserProfile = { user, _ ->
                        previewPostId = null
                        onOpenUserProfile(user, null)
                    },
                    onOpenImage = { urls, index, authorName, timeLabel, origin ->
                        activeImageViewer = Triple(
                            urls.map { url ->
                                ViewerImageItem(url = url, senderName = authorName, subtitle = timeLabel)
                            },
                            index,
                            origin
                        )
                    }
                )
            }
        }
    }

    deleteTargetPost?.let { target ->
        val isSharedCopy = target.sharedBy != null
        ExpressiveZoomAlertDialog(
            title = if (isSharedCopy) "Xoá bài chia sẻ?" else "Xoá bài viết?",
            text = if (isSharedCopy) {
                "Bài chia sẻ này sẽ bị xoá khỏi bảng tin và trang cá nhân của bạn."
            } else {
                "Bài viết sẽ bị xoá vĩnh viễn đối với mọi người dùng trên Latte."
            },
            confirmText = "Xoá",
            confirmColor = MaterialTheme.colorScheme.error,
            onConfirm = { onDeletePost(target.id) },
            onDismiss = { deleteTargetPost = null }
        )
    }

    // Trình xem ảnh khi bấm vào thông báo thích ảnh
    activeImageViewer?.let { (items, startIndex, origin) ->
        ImageViewerDialog(
            items = items,
            initialIndex = startIndex,
            originBounds = origin,
            onDismiss = { activeImageViewer = null }
        )
    }

    // Bình luận bài viết khi bấm vào thông báo bình luận
    val commentTargetPost = allPosts.find { it.id == activeCommentPostId }
    if (commentTargetPost != null) {
        CommentsModalSheet(
            post = commentTargetPost,
            currentUserUid = currentUser.uid,
            allUsers = allUsers,
            onDismiss = { activeCommentPostId = null },
            onSendComment = { text, parentCommentId, replyToName, replyToUid ->
                onAddComment(commentTargetPost.id, text, parentCommentId, replyToName, replyToUid)
            },
            onDeleteComment = { commentId ->
                onDeleteComment(commentTargetPost.id, commentId)
            }
        )
    }

    // Chia sẻ bài viết tái sử dụng từ FeedScreen
    activeSharePost?.let { targetPost ->
        SharePostModalSheet(
            post = targetPost,
            conversations = conversations,
            onDismiss = { activeSharePost = null },
            onShareToProfile = { caption ->
                onShareToProfile(targetPost, caption)
                activeSharePost = null
            },
            onShareToChat = { conv, summary ->
                onShareToChat(targetPost.id, conv, summary, targetPost.attachedTrack)
                activeSharePost = null
            },
            onExternalShare = {
                onIncrementExternalShare(targetPost.id)
                val shareText = buildString {
                    append("${targetPost.author.displayName} trên Latte:\n")
                    if (targetPost.text.isNotBlank()) append(targetPost.text).append("\n")
                    targetPost.attachedTrack?.let { append("🎧 Nghe nhạc: ${it.originalUrl}") }
                }
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(Intent.createChooser(sendIntent, "Chia sẻ bài viết qua"))
                activeSharePost = null
            }
        )
    }
}

@Composable
private fun NotificationRoundedCard(
    item: AppNotification,
    onCardClick: (avatarOrigin: Rect?, thumbOrigin: Rect?) -> Unit,
    onAvatarClick: (avatarOrigin: Rect?) -> Unit,
    onAcceptFriend: () -> Unit,
    onDeclineFriend: () -> Unit,
    refreshTick: Long = 0L,
    modifier: Modifier = Modifier
) {
    val cardInteraction = remember { MutableInteractionSource() }
    val avatarBounds = rememberBoundsHolder()
    val thumbBounds = rememberBoundsHolder()
    val cardBg = if (!item.isRead) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    val badgeIcon: ImageVector
    val badgeColor: Color
    val actionVerb: String
    when (item.type) {
        NotificationType.POST_LIKE -> {
            badgeIcon = Icons.Rounded.Favorite
            badgeColor = Color(0xFFE11D48)
            actionVerb = " đã thích bài viết của bạn."
        }
        NotificationType.PHOTO_LIKE -> {
            badgeIcon = Icons.Rounded.Image
            badgeColor = Color(0xFFDB2777)
            actionVerb = " đã thích ảnh của bạn."
        }
        NotificationType.COMMENT -> {
            badgeIcon = Icons.Rounded.ChatBubble
            badgeColor = Color(0xFF0B57D0)
            actionVerb = " đã bình luận về bài viết của bạn."
        }
        NotificationType.COMMENT_REPLY -> {
            badgeIcon = Icons.AutoMirrored.Rounded.Reply
            badgeColor = Color(0xFF0B57D0)
            actionVerb = " đã trả lời bình luận của bạn."
        }
        NotificationType.COMMENT_MENTION -> {
            badgeIcon = Icons.Rounded.AlternateEmail
            badgeColor = Color(0xFF7C3AED)
            actionVerb = " đã nhắc đến bạn trong một bình luận."
        }
        NotificationType.POST_SHARE -> {
            badgeIcon = Icons.Rounded.Repeat
            badgeColor = Color(0xFF00796B)
            actionVerb = " đã chia sẻ bài viết của bạn."
        }
        NotificationType.FRIEND_REQUEST -> {
            badgeIcon = Icons.Rounded.PersonAdd
            badgeColor = Color(0xFF6750A4)
            actionVerb = " đã gửi lời mời kết bạn cho bạn."
        }
        NotificationType.FRIEND_ACCEPTED -> {
            badgeIcon = Icons.Rounded.HowToReg
            badgeColor = Color(0xFF1E8E3E)
            actionVerb = " đã chấp nhận lời mời kết bạn."
        }
    }

    Card(
        interactionSource = cardInteraction,
        onClick = { onCardClick(avatarBounds.rect, thumbBounds.rect) },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        modifier = modifier
            .fillMaxWidth()
            .expressivePressScale(cardInteraction, pressedScale = 0.98f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Không clip(CircleShape) ở Box cha để icon chủ đề (tim, ảnh, bình luận, chia sẻ, kết bạn) hiển thị trọn vẹn không bị cắt
                val avatarInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .expressivePressScale(avatarInteraction, pressedScale = 0.93f)
                        .clickable(
                            interactionSource = avatarInteraction,
                            indication = null
                        ) { onAvatarClick(avatarBounds.rect) }
                ) {
                    UserAvatar(
                        user = item.actor,
                        size = 46.dp,
                        showOnlineBadge = false,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .captureBounds(avatarBounds)
                    )
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .align(Alignment.BottomEnd)
                            .clip(CircleShape)
                            .background(cardBg)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(badgeColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                append(item.actor.displayName.ifBlank { "Người dùng Latte" })
                            }
                            append(actionVerb)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (item.previewText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = if (item.type == NotificationType.COMMENT || item.type == NotificationType.COMMENT_REPLY || item.type == NotificationType.COMMENT_MENTION) {
                                "\"${item.previewText}\""
                            } else {
                                item.previewText
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = remember(item.createdAtEpochMs, refreshTick) { TimeFormatters.relativeTimeVi(item.createdAtEpochMs) },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (!item.isRead) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (!item.isRead) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        if (item.type == NotificationType.FRIEND_REQUEST) {
                            when (item.requestState) {
                                FriendRequestState.ACCEPTED -> {
                                    Text(
                                        text = "• Đã là bạn bè",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF1E8E3E)
                                    )
                                }
                                FriendRequestState.DECLINED -> {
                                    Text(
                                        text = "• Đã xóa lời mời",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                FriendRequestState.PENDING -> Unit
                            }
                        }
                    }
                }

                if (item.previewImageUrl.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    AsyncImage(
                        model = item.previewImageUrl,
                        contentDescription = "Ảnh xem trước",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .captureBounds(thumbBounds)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }

                if (!item.isRead) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }

            // Hai nút Xác nhận / Xóa ngay trong thẻ lời mời kết bạn
            if (item.type == NotificationType.FRIEND_REQUEST && item.requestState == FriendRequestState.PENDING) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 64.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onAcceptFriend,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Xác nhận", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }

                    FilledTonalButton(
                        onClick = onDeclineFriend,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Xóa", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }
        }
    }
}
