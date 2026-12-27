package com.google.samples.latte.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.google.samples.latte.model.ChatConversation
import com.google.samples.latte.model.FeedPost
import com.google.samples.latte.model.MusicTrack
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.ui.components.MusicSourceBadge
import com.google.samples.latte.ui.components.MusicTrackCover
import com.google.samples.latte.ui.components.UserAvatar
import com.google.samples.latte.util.TimeFormatters
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    currentUser: UserProfile,
    posts: List<FeedPost>,
    conversations: List<ChatConversation>,
    isResolvingLink: Boolean,
    onCreatePost: (text: String, images: List<String>, youtubeUrl: String) -> Unit,
    onToggleLike: (String) -> Unit,
    onAddComment: (postId: String, commentText: String) -> Unit,
    onShareToChat: (postId: String, conv: ChatConversation, summary: String, track: MusicTrack?) -> Unit,
    onIncrementExternalShare: (String) -> Unit,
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

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .stretchOverscroll(),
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

            itemsIndexed(
                items = posts,
                key = { _, it -> it.id },
                contentType = { _, _ -> "post" }
            ) { _, post ->
                Box(modifier = Modifier.animateItem()) {
                    FeedPostCard(
                        post = post,
                        isLiked = currentUser.uid in post.likedByUids,
                        onLikeClick = { onToggleLike(post.id) },
                        onCommentClick = { activeCommentPostId = post.id },
                        onShareClick = { activeSharePost = post },
                        onPlayTrack = onPlayAttachedTrack,
                        refreshTick = feedRefreshTick
                    )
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
            onDismiss = { activeCommentPostId = null },
            onSendComment = { text -> onAddComment(commentTargetPost.id, text) }
        )
    }

    // BottomSheet Chia Sẻ Bài Viết
    activeSharePost?.let { targetPost ->
        ModalBottomSheet(
            onDismissRequest = { activeSharePost = null },
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Chia sẻ bài viết",
                    style = MaterialTheme.typography.titleLarge
                )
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
                                    val summary = "📌 Chia sẻ bài viết của ${targetPost.author.displayName}: \"${targetPost.text.take(80)}\""
                                    onShareToChat(targetPost.id, conv, summary, targetPost.attachedTrack)
                                    activeSharePost = null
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
                    onClick = {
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
                    },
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
}

@Composable
private fun FeedPostCard(
    post: FeedPost,
    isLiked: Boolean,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    onPlayTrack: (MusicTrack) -> Unit,
    refreshTick: Long = 0L
) {
    val motion = LocalMotionProfile.current
    val haptics = LocalHapticFeedback.current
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
        Column(modifier = Modifier.padding(16.dp)) {
            // Header tác giả
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(user = post.author, size = 44.dp, showOnlineBadge = true)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = post.author.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = remember(post.createdAtEpochMs, refreshTick) { TimeFormatters.relativeTimeVi(post.createdAtEpochMs) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                if (post.imageUrls.size == 1) {
                    AsyncImage(
                        model = post.imageUrls.first(),
                        contentDescription = "Ảnh bài viết",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 190.dp, max = 280.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                } else {
                    LazyRow(
                        modifier = Modifier.stretchOverscroll(Orientation.Horizontal),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(post.imageUrls) { imgUrl ->
                            AsyncImage(
                                model = imgUrl,
                                contentDescription = "Album ảnh",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 240.dp, height = 210.dp)
                                    .clip(RoundedCornerShape(20.dp))
                            )
                        }
                    }
                }
            }

            // Thẻ bài hát YouTube / YouTube Music đính kèm (nếu có)
            post.attachedTrack?.let { track ->
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    onClick = { onPlayTrack(track) },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MusicTrackCover(
                            track = track,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            MusicSourceBadge(sourceType = track.sourceType, audioFormat = track.audioFormat)
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Phát nhạc",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Spacer(modifier = Modifier.height(4.dp))

            // 3 NÚT TƯƠNG TÁC BÊN DƯỚI BÀI VIẾT: YÊU THÍCH • BÌNH LUẬN • CHIA SẺ
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onLikeClick() }) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Yêu thích",
                        tint = heartColor,
                        modifier = Modifier.graphicsLayer { scaleX = heartScale; scaleY = heartScale }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Yêu thích (${post.likedByUids.size})",
                        color = heartColor
                    )
                }

                TextButton(onClick = onCommentClick) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "Bình luận",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Bình luận (${post.comments.size})",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                TextButton(onClick = onShareClick) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = "Chia sẻ",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Chia sẻ (${post.shareCount})",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommentsModalSheet(
    post: FeedPost,
    onDismiss: () -> Unit,
    onSendComment: (String) -> Unit
) {
    var commentInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp)
        ) {
            Text(
                text = "Bình luận (${post.comments.size})",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (post.comments.isEmpty()) {
                Text(
                    text = "Chưa có bình luận nào. Hãy là người đầu tiên chia sẻ cảm nghĩ!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .stretchOverscroll(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(post.comments, key = { it.id }) { comment ->
                        Row(verticalAlignment = Alignment.Top) {
                            UserAvatar(user = comment.author, size = 34.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = comment.author.displayName,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = TimeFormatters.relativeTimeVi(comment.createdAtEpochMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = comment.text,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = commentInput,
                    onValueChange = { commentInput = it },
                    placeholder = { Text("Viết bình luận...") },
                    shape = RoundedCornerShape(50),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    enabled = commentInput.isNotBlank(),
                    onClick = {
                        onSendComment(commentInput)
                        commentInput = ""
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Gửi bình luận",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
