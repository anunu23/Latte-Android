package com.google.samples.latte.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.google.samples.latte.ui.theme.LocalMotionProfile
import com.google.samples.latte.ui.theme.expressivePressScale
import com.google.samples.latte.ui.theme.stretchOverscroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.google.samples.latte.model.ChatConversation
import com.google.samples.latte.model.FeedPost
import com.google.samples.latte.model.MusicTrack
import com.google.samples.latte.model.PostComment
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.ui.components.ImageViewerDialog
import com.google.samples.latte.ui.components.LattePullToRefreshBox
import com.google.samples.latte.ui.components.ViewerImageItem
import com.google.samples.latte.ui.components.UserAvatar
import com.google.samples.latte.util.SearchUtils
import com.google.samples.latte.util.TimeFormatters
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    currentUser: UserProfile,
    posts: List<FeedPost>,
    allUsers: List<UserProfile> = emptyList(),
    conversations: List<ChatConversation>,
    isResolvingLink: Boolean,
    onCreatePost: (text: String, images: List<String>, youtubeUrl: String) -> Unit,
    onToggleLike: (String) -> Unit,
    onDeletePost: (String) -> Unit = {},
    onAddComment: (postId: String, commentText: String, parentCommentId: String?, replyToName: String?, replyToUid: String?) -> Unit,
    onDeleteComment: (postId: String, commentId: String) -> Unit = { _, _ -> },
    onShareToProfile: (post: FeedPost, caption: String) -> Unit = { _, _ -> },
    onShareToChat: (postId: String, conv: ChatConversation, summary: String, track: MusicTrack?) -> Unit,
    onIncrementExternalShare: (String) -> Unit,
    onOpenUserProfile: (UserProfile, Rect?) -> Unit = { _, _ -> },
    activeTrackVideoId: String? = null,
    isActiveTrackPlaying: Boolean = false,
    onPlayAttachedTrack: (MusicTrack) -> Unit,
    isRefreshingFeed: Boolean = false,
    feedRefreshTick: Long = 0L,
    onRefreshFeed: () -> Unit = {},
    bottomBarInset: Dp = 0.dp
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var showComposerSheet by remember { mutableStateOf(false) }
    var activeCommentPostId by remember { mutableStateOf<String?>(null) }
    var activeSharePost by remember { mutableStateOf<FeedPost?>(null) }
    var deleteTargetPost by remember { mutableStateOf<FeedPost?>(null) }
    var activeImageViewer by remember { mutableStateOf<Triple<List<ViewerImageItem>, Int, Rect?>?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        LattePullToRefreshBox(
            isRefreshing = isRefreshingFeed,
            onRefresh = onRefreshFeed,
            modifier = Modifier.fillMaxSize()
        ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = bottomBarInset + 82.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Ô tạo bài viết nhanh kiểu Google+ / Material You
            item(key = "quick_composer", contentType = "composer") {
                val composerInteraction = remember { MutableInteractionSource() }
                Card(
                    interactionSource = composerInteraction,
                    modifier = Modifier.expressivePressScale(composerInteraction, pressedScale = 0.982f),
                    onClick = { showComposerSheet = true },
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            UserAvatar(user = currentUser, size = 42.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Đăng suy nghĩ, hình ảnh hoặc nhạc...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(
                                onClick = { showComposerSheet = true },
                                label = { Text("Đăng ảnh") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.AddPhotoAlternate,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )
                            AssistChip(
                                onClick = { showComposerSheet = true },
                                label = { Text("Đính kèm nhạc YT") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            if (posts.isEmpty()) {
                item(key = "feed_empty_state", contentType = "empty") {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Chưa có bài viết nào. Hãy đăng bài đầu tiên hoặc sang tab Kết nối để tìm bạn bè!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            }

            itemsIndexed(
                items = posts,
                key = { _, it -> it.id },
                contentType = { _, _ -> "post" }
            ) { _, post ->
                Box(modifier = Modifier.animateItem()) {
                    FeedPostCard(
                        post = post,
                        isLiked = currentUser.uid in post.likedByUids,
                        currentUserUid = currentUser.uid,
                        onDeleteClick = { deleteTargetPost = post },
                        activeTrackVideoId = activeTrackVideoId,
                        isActiveTrackPlaying = isActiveTrackPlaying,
                        onLikeClick = { onToggleLike(post.id) },
                        onCommentClick = { activeCommentPostId = post.id },
                        onShareClick = { activeSharePost = post },
                        onPlayTrack = onPlayAttachedTrack,
                        onOpenUserProfile = onOpenUserProfile,
                        onOpenImage = { urls, index, authorName, timeLabel, origin ->
                            val viewerItems = urls.map { url ->
                                ViewerImageItem(
                                    url = url,
                                    senderName = authorName,
                                    subtitle = timeLabel
                                )
                            }
                            activeImageViewer = Triple(viewerItems, index, origin)
                        },
                        refreshTick = feedRefreshTick
                    )
                }
            }
        }

        }

        val topBtnInteraction = remember { MutableInteractionSource() }
        FloatingActionButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onRefreshFeed()
                coroutineScope.launch {
                    listState.animateScrollToItem(0)
                }
            },
            interactionSource = topBtnInteraction,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = bottomBarInset + 14.dp)
                .size(50.dp)
                .expressivePressScale(topBtnInteraction, pressedScale = 0.90f)
        ) {
            if (isRefreshingFeed) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = "Lên đầu trang và làm mới Bảng tin"
                )
            }
        }
    }

    // Trình xem ảnh toàn màn hình (vuốt ngang giữa các ảnh album, phóng to 2 ngón, vuốt xuống để đóng)
    activeImageViewer?.let { (items, startIndex, origin) ->
        ImageViewerDialog(
            items = items,
            initialIndex = startIndex,
            originBounds = origin,
            onDismiss = { activeImageViewer = null }
        )
    }

    // BottomSheet Tạo Bài Viết (Hỗ trợ chỉ chữ, chỉ ảnh, hoặc chữ + nhiều ảnh + nhạc YT)
    if (showComposerSheet) {
        CreatePostModalSheet(
            currentUser = currentUser,
            isResolvingLink = isResolvingLink,
            onDismiss = { showComposerSheet = false },
            onPublish = { text, images, ytUrl ->
                onCreatePost(text, images, ytUrl)
                showComposerSheet = false
            }
        )
    }

    // BottomSheet Bình Luận Bài Viết
    val commentTargetPost = posts.find { it.id == activeCommentPostId }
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

    // BottomSheet Chia Sẻ Bài Viết (hỗ trợ chia sẻ về trang cá nhân, gửi chat, hoặc ứng dụng khác)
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
}

@Composable
internal fun FeedPostCard(
    post: FeedPost,
    isLiked: Boolean,
    activeTrackVideoId: String?,
    isActiveTrackPlaying: Boolean,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    onPlayTrack: (MusicTrack) -> Unit,
    onOpenUserProfile: (UserProfile, Rect?) -> Unit = { _, _ -> },
    onOpenImage: (urls: List<String>, index: Int, authorName: String, timeLabel: String, origin: Rect?) -> Unit,
    currentUserUid: String = "",
    onDeleteClick: (() -> Unit)? = null,
    refreshTick: Long = 0L
) {
    val motion = LocalMotionProfile.current
    val haptics = LocalHapticFeedback.current
    var showPostMenu by remember(post.id) { mutableStateOf(false) }
    val canDeletePost = onDeleteClick != null && currentUserUid.isNotBlank() && (
        (post.sharedBy == null && post.author.uid == currentUserUid) ||
            (post.sharedBy?.uid == currentUserUid)
        )
    val heartScale by animateFloatAsState(
        targetValue = if (isLiked) 1.18f else 1.0f,
        animationSpec = motion.iconScaleSpring(),
        label = "heart_bounce"
    )
    val heartColor by animateColorAsState(
        targetValue = if (isLiked) Color(0xFFE11D48) else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "heart_color"
    )

    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 6.dp)
        ) {
            // Nếu là bài chia sẻ về trang cá nhân -> hiện dòng người chia sẻ và lời nhắn phía trên
            post.sharedBy?.let { sharer ->
                val shareTimeText = remember(post.sharedAtEpochMs, post.createdAtEpochMs, refreshTick) {
                    TimeFormatters.relativeTimeVi(post.sharedAtEpochMs ?: post.createdAtEpochMs)
                }
                val sharerAvatarBounds = rememberBoundsHolder()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenUserProfile(sharer, sharerAvatarBounds.rect) }
                        .padding(vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Repeat,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    UserAvatar(
                        user = sharer,
                        size = 22.dp,
                        modifier = Modifier.captureBounds(sharerAvatarBounds)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                                append(sharer.displayName)
                            }
                            append(" đã chia sẻ • $shareTimeText")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (canDeletePost && post.sharedBy != null) {
                        Box {
                            IconButton(
                                onClick = { showPostMenu = true },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Tuỳ chọn bài viết",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showPostMenu,
                                onDismissRequest = { showPostMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Xoá bài chia sẻ", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showPostMenu = false
                                        onDeleteClick?.invoke()
                                    }
                                )
                            }
                        }
                    }
                }
                if (post.shareCaption.isNotBlank()) {
                    Text(
                        text = post.shareCaption,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }

            // Header tác giả + nhạc đính kèm dạng tiêu đề chạy ngang hàng với tên hiển thị
            val authorAvatarBounds = rememberBoundsHolder()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val authorAvatarInteraction = remember { MutableInteractionSource() }
                UserAvatar(
                    user = post.author,
                    size = 42.dp,
                    showOnlineBadge = true,
                    modifier = Modifier
                        .captureBounds(authorAvatarBounds)
                        .expressivePressScale(authorAvatarInteraction, pressedScale = 0.92f)
                        .clickable(
                            interactionSource = authorAvatarInteraction,
                            indication = null
                        ) { onOpenUserProfile(post.author, authorAvatarBounds.rect) }
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(
                    modifier = (if (post.attachedTrack != null) {
                        Modifier.widthIn(max = 118.dp)
                    } else {
                        Modifier.weight(1f)
                    })
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onOpenUserProfile(post.author, authorAvatarBounds.rect) }
                        .padding(vertical = 2.dp)
                ) {
                    Text(
                        text = post.author.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val timeLabel = remember(post.createdAtEpochMs, refreshTick) {
                        TimeFormatters.relativeTimeVi(post.createdAtEpochMs)
                    }
                    Text(
                        text = if (post.author.username.isNotBlank()) "@${post.author.username} • $timeLabel" else timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                post.attachedTrack?.let { track ->
                    val isThisTrackPlaying = activeTrackVideoId == track.videoId && isActiveTrackPlaying
                    val marqueeLabel = remember(track.title, track.artist) {
                        if (track.artist.isNotBlank()) "${track.title} • ${track.artist}" else track.title
                    }
                    val playInteraction = remember { MutableInteractionSource() }

                    Spacer(modifier = Modifier.width(10.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isThisTrackPlaying)
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                        else
                            MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 9.dp, end = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = if (isThisTrackPlaying)
                                    MaterialTheme.colorScheme.primary
                                else
                                    MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = marqueeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isThisTrackPlaying) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isThisTrackPlaying)
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                else
                                    MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .weight(1f)
                                    .basicMarquee(
                                        iterations = Int.MAX_VALUE,
                                        velocity = 28.dp
                                    )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPlayTrack(track)
                                },
                                interactionSource = playInteraction,
                                shape = CircleShape,
                                color = if (isThisTrackPlaying)
                                    MaterialTheme.colorScheme.primary
                                else
                                    MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .size(28.dp)
                                    .expressivePressScale(playInteraction, pressedScale = 0.88f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isThisTrackPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isThisTrackPlaying) "Tạm dừng nhạc" else "Phát nhạc",
                                        tint = if (isThisTrackPlaying)
                                            MaterialTheme.colorScheme.onPrimary
                                        else
                                            MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (canDeletePost && post.sharedBy == null) {
                    Box {
                        IconButton(
                            onClick = { showPostMenu = true },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Tuỳ chọn bài viết",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showPostMenu,
                            onDismissRequest = { showPostMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Xoá bài viết", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    showPostMenu = false
                                    onDeleteClick?.invoke()
                                }
                            )
                        }
                    }
                }
            }

            // Nội dung bài viết (nếu có)
            if (post.text.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = post.text,
                    style = MaterialTheme.typography.bodyLarge
                )
            }

            // Hình ảnh đính kèm (1 ảnh hoặc nhiều ảnh bo góc chuẩn Google Photos)
            if (post.imageUrls.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                val postTimeLabel = remember(post.createdAtEpochMs, refreshTick) {
                    TimeFormatters.relativeTimeVi(post.createdAtEpochMs)
                }
                if (post.imageUrls.size == 1) {
                    val photoBounds = rememberBoundsHolder()
                    AsyncImage(
                        model = post.imageUrls.first(),
                        contentDescription = "Ảnh bài viết (chạm để phóng to)",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 190.dp, max = 280.dp)
                            .captureBounds(photoBounds)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable {
                                onOpenImage(post.imageUrls, 0, post.author.displayName, postTimeLabel, photoBounds.rect)
                            }
                    )
                } else {
                    LazyRow(
                        modifier = Modifier.stretchOverscroll(Orientation.Horizontal),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(post.imageUrls) { idx, imgUrl ->
                            val albumPhotoBounds = rememberBoundsHolder()
                            Box(
                                modifier = Modifier
                                    .size(width = 240.dp, height = 210.dp)
                                    .captureBounds(albumPhotoBounds)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable {
                                        onOpenImage(post.imageUrls, idx, post.author.displayName, postTimeLabel, albumPhotoBounds.rect)
                                    }
                            ) {
                                AsyncImage(
                                    model = imgUrl,
                                    contentDescription = "Album ảnh (chạm để phóng to)",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.Black.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = "${idx + 1}/${post.imageUrls.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val likeCount = post.likedByUids.size
            val commentCount = post.comments.size
            val shareCount = post.shareCount

            if (likeCount > 0 || commentCount > 0 || shareCount > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (likeCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE11D48)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                            Text(
                                text = likeCount.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (commentCount > 0) {
                            Text(
                                text = "$commentCount bình luận",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onCommentClick() }
                                    .padding(horizontal = 2.dp, vertical = 1.dp)
                            )
                        }
                        if (shareCount > 0) {
                            Text(
                                text = "$shareCount lượt chia sẻ",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onShareClick() }
                                    .padding(horizontal = 2.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            } else {
                Spacer(modifier = Modifier.height(10.dp))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            // 3 nút tương tác chia đều toàn chiều ngang giống bố cục Facebook
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val likeInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .expressivePressScale(likeInteraction, pressedScale = 0.94f)
                        .clickable(
                            interactionSource = likeInteraction,
                            indication = LocalIndication.current
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onLikeClick()
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Thích",
                        tint = heartColor,
                        modifier = Modifier
                            .size(19.dp)
                            .graphicsLayer { scaleX = heartScale; scaleY = heartScale }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Thích",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isLiked) FontWeight.SemiBold else FontWeight.Medium,
                        color = heartColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                val commentInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .expressivePressScale(commentInteraction, pressedScale = 0.94f)
                        .clickable(
                            interactionSource = commentInteraction,
                            indication = LocalIndication.current
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCommentClick()
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "Bình luận",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Bình luận",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                val shareInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .expressivePressScale(shareInteraction, pressedScale = 0.94f)
                        .clickable(
                            interactionSource = shareInteraction,
                            indication = LocalIndication.current
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onShareClick()
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = "Chia sẻ",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Chia sẻ",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreatePostModalSheet(
    currentUser: UserProfile,
    isResolvingLink: Boolean,
    onDismiss: () -> Unit,
    onPublish: (text: String, images: List<String>, youtubeUrl: String) -> Unit
) {
    var postText by remember { mutableStateOf("") }
    var youtubeLink by remember { mutableStateOf("") }
    val selectedImages = remember { mutableStateListOf<String>() }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris ->
        uris.forEach { uri -> selectedImages.add(uri.toString()) }
    }

    val sampleQuickPhotos = listOf(
        "https://images.unsplash.com/photo-1508700115892-45ecd05ae2ad?w=900",
        "https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=900",
        "https://images.unsplash.com/photo-1516280440614-37939bbacd81?w=900"
    )

    ExpressiveModalBottomSheet(
        onDismissRequest = onDismiss
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .stretchOverscroll()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Tạo bài viết mới", style = MaterialTheme.typography.titleLarge)
                Button(
                    enabled = !isResolvingLink && (postText.isNotBlank() || selectedImages.isNotEmpty() || youtubeLink.isNotBlank()),
                    onClick = { onPublish(postText, selectedImages.toList(), youtubeLink) },
                    shape = RoundedCornerShape(50)
                ) {
                    if (isResolvingLink) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Đăng ngay")
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(user = currentUser, size = 38.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(currentUser.displayName, style = MaterialTheme.typography.titleMedium)
            }

            OutlinedTextField(
                value = postText,
                onValueChange = { postText = it },
                placeholder = { Text("Chia sẻ câu chuyện hoặc cảm xúc của bạn (có thể để trống nếu chỉ đăng ảnh)...") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = youtubeLink,
                onValueChange = { youtubeLink = it },
                label = { Text("Đính kèm link YouTube / YouTube Music (tuỳ chọn)") },
                placeholder = { Text("https://music.youtube.com/watch?v=...") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.MusicNote, contentDescription = null) },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Chọn ảnh từ máy")
                }

                TextButton(
                    onClick = { selectedImages.add(sampleQuickPhotos.random()) }
                ) {
                    Text("+ Ảnh mẫu nhanh")
                }
            }

            if (selectedImages.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.stretchOverscroll(Orientation.Horizontal),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(selectedImages) { uriStr ->
                        Box(modifier = Modifier.size(100.dp)) {
                            AsyncImage(
                                model = uriStr,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(16.dp))
                            )
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(24.dp)
                                    .clickable { selectedImages.remove(uriStr) }
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Xoá ảnh",
                                    tint = Color.White,
                                    modifier = Modifier.padding(3.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

private data class CommentThreadRow(
    val comment: PostComment,
    val rootParentId: String,
    val isReply: Boolean
)

private data class ReplyTarget(
    val rootParentId: String,
    val displayName: String,
    val uid: String
)

private val commentMentionPattern = Regex("(?<![a-zA-Z0-9_])@([a-zA-Z0-9_]{3,24})")
private val trailingMentionQueryPattern = Regex("(?:^|\\s)@([a-zA-Z0-9_]{0,24})$")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CommentsModalSheet(
    post: FeedPost,
    onDismiss: () -> Unit,
    onSendComment: (text: String, parentCommentId: String?, replyToName: String?, replyToUid: String?) -> Unit,
    currentUserUid: String = "",
    allUsers: List<UserProfile> = emptyList(),
    onDeleteComment: (commentId: String) -> Unit = {}
) {
    val configuration = LocalConfiguration.current
    val halfScreenHeight = (configuration.screenHeightDp * 0.58f).dp
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }
    val haptics = LocalHapticFeedback.current
    val postOwnerUid = post.sharedBy?.uid ?: post.author.uid

    var commentInput by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<ReplyTarget?>(null) }
    var deleteTargetComment by remember { mutableStateOf<PostComment?>(null) }
    var pendingScrollParentId by remember { mutableStateOf<String?>(null) }
    var shouldScrollToBottom by remember { mutableStateOf(false) }

    // Gợi ý gắn tag @username khi người dùng gõ @ trong ô bình luận
    val mentionQuery = remember(commentInput) {
        trailingMentionQueryPattern.find(commentInput)?.groupValues?.get(1)
    }
    val mentionSuggestions = remember(mentionQuery, allUsers, currentUserUid) {
        if (mentionQuery == null) {
            emptyList()
        } else {
            allUsers
                .filter { it.uid != currentUserUid && it.username.isNotBlank() }
                .filter { u ->
                    mentionQuery.isBlank() ||
                        SearchUtils.matchesQuery(u.username, mentionQuery) ||
                        SearchUtils.matchesQuery(u.displayName, mentionQuery)
                }
                .take(4)
        }
    }

    // Gom nhóm bình luận cha và các phản hồi lồng bên dưới theo cấu trúc luồng 1 cấp gọn gàng
    val threadRows = remember(post.comments) {
        val commentIds = post.comments.map { it.id }.toSet()
        val topLevel = post.comments.filter { it.parentCommentId == null || it.parentCommentId !in commentIds }
        val repliesByParent = post.comments
            .filter { it.parentCommentId != null && it.parentCommentId in commentIds }
            .groupBy { it.parentCommentId!! }

        buildList {
            topLevel.forEach { parent ->
                add(CommentThreadRow(comment = parent, rootParentId = parent.id, isReply = false))
                repliesByParent[parent.id].orEmpty().forEach { reply ->
                    add(CommentThreadRow(comment = reply, rootParentId = parent.id, isReply = true))
                }
            }
        }
    }

    LaunchedEffect(threadRows.size) {
        val parentId = pendingScrollParentId
        if (parentId != null) {
            val targetIdx = threadRows.indexOfLast { it.rootParentId == parentId }
            if (targetIdx >= 0) {
                listState.animateScrollToItem(targetIdx)
            }
            pendingScrollParentId = null
        } else if (shouldScrollToBottom && threadRows.isNotEmpty()) {
            listState.animateScrollToItem(threadRows.lastIndex)
            shouldScrollToBottom = false
        }
    }

    ExpressiveModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) { dismissSheet ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(halfScreenHeight)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bình luận (${post.comments.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = dismissSheet,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Đóng bình luận",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            if (threadRows.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Chưa có bình luận nào. Hãy chia sẻ cảm nghĩ đầu tiên!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .stretchOverscroll(),
                    contentPadding = PaddingValues(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = threadRows,
                        key = { it.comment.id },
                        contentType = { if (it.isReply) "reply" else "comment" }
                    ) { row ->
                        val canDeleteThisComment = currentUserUid.isNotBlank() && (
                            row.comment.author.uid == currentUserUid || postOwnerUid == currentUserUid
                            )
                        CommentThreadItem(
                            row = row,
                            canDelete = canDeleteThisComment,
                            onReplyClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                replyTarget = ReplyTarget(
                                    rootParentId = row.rootParentId,
                                    displayName = row.comment.author.displayName,
                                    uid = row.comment.author.uid
                                )
                                try {
                                    focusRequester.requestFocus()
                                } catch (_: Exception) {
                                }
                            },
                            onDeleteClick = { deleteTargetComment = row.comment },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            AnimatedVisibility(
                visible = replyTarget != null,
                enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut()
            ) {
                replyTarget?.let { target ->
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Reply,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Đang trả lời ${target.displayName}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = { replyTarget = null },
                                modifier = Modifier.size(22.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Huỷ trả lời",
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = mentionSuggestions.isNotEmpty(),
                enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        mentionSuggestions.forEachIndexed { idx, suggestedUser ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val match = trailingMentionQueryPattern.find(commentInput)
                                        commentInput = if (match != null) {
                                            val prefix = commentInput.substring(0, match.range.first)
                                            val spacer = if (match.value.startsWith(" ")) " " else ""
                                            "$prefix$spacer@${suggestedUser.username} "
                                        } else {
                                            "${commentInput.trimEnd()} @${suggestedUser.username} "
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                UserAvatar(user = suggestedUser, size = 26.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = suggestedUser.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "@${suggestedUser.username}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (idx < mentionSuggestions.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                            }
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 10.dp)
            ) {
                OutlinedTextField(
                    value = commentInput,
                    onValueChange = { commentInput = it },
                    placeholder = {
                        Text(
                            text = replyTarget?.let { "Trả lời ${it.displayName}... (gõ @ để gắn tag)" }
                                ?: "Viết bình luận... (gõ @ để gắn tag)",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    shape = RoundedCornerShape(50),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                )
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(
                    enabled = commentInput.isNotBlank(),
                    onClick = {
                        val trimmed = commentInput.trim()
                        val target = replyTarget
                        onSendComment(
                            trimmed,
                            target?.rootParentId,
                            target?.displayName,
                            target?.uid
                        )
                        commentInput = ""
                        replyTarget = null
                        if (target != null) {
                            pendingScrollParentId = target.rootParentId
                        } else {
                            shouldScrollToBottom = true
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Gửi bình luận",
                        tint = if (commentInput.isNotBlank())
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                }
            }
        }
    }

    deleteTargetComment?.let { target ->
        val replyCount = post.comments.count { it.parentCommentId == target.id }
        ExpressiveZoomAlertDialog(
            title = "Xoá bình luận?",
            text = if (replyCount > 0) {
                "Bình luận này và $replyCount phản hồi bên dưới sẽ bị xoá vĩnh viễn cùng các thông báo nhắc đến liên quan."
            } else {
                "Bình luận này sẽ bị xoá vĩnh viễn cùng các thông báo nhắc đến / trả lời liên quan."
            },
            confirmText = "Xoá",
            confirmColor = MaterialTheme.colorScheme.error,
            onConfirm = { onDeleteComment(target.id) },
            onDismiss = { deleteTargetComment = null }
        )
    }
}

@Composable
private fun CommentThreadItem(
    row: CommentThreadRow,
    canDelete: Boolean = false,
    onReplyClick: () -> Unit,
    onDeleteClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val comment = row.comment
    val isReply = row.isReply
    val mentionColor = MaterialTheme.colorScheme.primary
    var showCommentMenu by remember(comment.id) { mutableStateOf(false) }

    val formattedBody = remember(comment.text, comment.replyToName, mentionColor) {
        buildAnnotatedString {
            val replyName = comment.replyToName?.takeIf { it.isNotBlank() }
            if (replyName != null && !comment.text.trimStart().startsWith("@")) {
                withStyle(SpanStyle(color = mentionColor, fontWeight = FontWeight.SemiBold)) {
                    append("@$replyName ")
                }
            }
            val body = comment.text
            var cursor = 0
            commentMentionPattern.findAll(body).forEach { match ->
                if (match.range.first > cursor) {
                    append(body.substring(cursor, match.range.first))
                }
                withStyle(SpanStyle(color = mentionColor, fontWeight = FontWeight.SemiBold)) {
                    append(match.value)
                }
                cursor = match.range.last + 1
            }
            if (cursor < body.length) {
                append(body.substring(cursor))
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = if (isReply) 38.dp else 0.dp),
        verticalAlignment = Alignment.Top
    ) {
        if (isReply) {
            Box(
                modifier = Modifier
                    .padding(end = 8.dp, top = 4.dp)
                    .width(2.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            )
        }

        UserAvatar(
            user = comment.author,
            size = if (isReply) 26.dp else 32.dp
        )
        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isReply)
                        MaterialTheme.colorScheme.surfaceContainer
                    else
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = comment.author.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = TimeFormatters.relativeTimeVi(comment.createdAtEpochMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = formattedBody,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                if (canDelete) {
                    Box(modifier = Modifier.padding(start = 2.dp)) {
                        IconButton(
                            onClick = { showCommentMenu = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Tuỳ chọn bình luận",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showCommentMenu,
                            onDismissRequest = { showCommentMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Xoá bình luận", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    showCommentMenu = false
                                    onDeleteClick()
                                }
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(start = 8.dp, top = 2.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onReplyClick)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Reply,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "Trả lời",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SharePostModalSheet(
    post: FeedPost,
    conversations: List<ChatConversation>,
    onDismiss: () -> Unit,
    onShareToProfile: (caption: String) -> Unit,
    onShareToChat: (conv: ChatConversation, summary: String) -> Unit,
    onExternalShare: () -> Unit
) {
    var shareCaption by remember { mutableStateOf("") }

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
                text = "Chia sẻ bài viết",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            // Lựa chọn chính: Chia sẻ về trang cá nhân
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Chia sẻ về trang cá nhân",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Lưu và hiển thị bài viết này trong mục Đã chia sẻ",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = shareCaption,
                        onValueChange = { shareCaption = it },
                        placeholder = { Text("Viết đôi dòng cảm nghĩ (tuỳ chọn)...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = { onShareToProfile(shareCaption) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Chia sẻ ngay về trang cá nhân")
                    }
                }
            }

            HorizontalDivider()

            Text(
                text = "Gửi nhanh vào cuộc Trò chuyện trên Latte:",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(
                modifier = Modifier.stretchOverscroll(Orientation.Horizontal),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(conversations) { conv ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                val summary = "📌 Chia sẻ bài viết của ${post.author.displayName}: \"${post.text.take(80)}\""
                                onShareToChat(conv, summary)
                            }
                            .padding(8.dp)
                    ) {
                        UserAvatar(user = conv.partner, size = 52.dp, showOnlineBadge = true)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = conv.partner.displayName,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            HorizontalDivider()

            FilledTonalButton(
                onClick = onExternalShare,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50)
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Chia sẻ qua ứng dụng khác (Messenger, Gmail, Copy...)")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
