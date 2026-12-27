package com.google.samples.latte.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Interests
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Rect
import com.google.samples.latte.ui.components.ExpressiveModalBottomSheet
import com.google.samples.latte.ui.components.ExpressiveZoomAlertDialog
import com.google.samples.latte.ui.components.ExpressiveZoomDialog
import com.google.samples.latte.ui.theme.captureBounds
import com.google.samples.latte.ui.theme.rememberBoundsHolder
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.google.samples.latte.model.ChatConversation
import com.google.samples.latte.model.FeedPost
import com.google.samples.latte.model.FriendshipStatus
import com.google.samples.latte.model.MusicTrack
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.ui.components.ImageViewerDialog
import com.google.samples.latte.ui.components.UserAvatar
import com.google.samples.latte.ui.components.ViewerImageItem
import com.google.samples.latte.ui.theme.expressivePressScale
import com.google.samples.latte.ui.theme.stretchOverscroll
import com.google.samples.latte.util.SearchUtils
import com.google.samples.latte.util.TimeFormatters
import kotlinx.coroutines.delay

private enum class ProfilePostFilter(val label: String) {
    ALL("Tất cả"),
    ORIGINAL("Đã đăng"),
    SHARED("Đã chia sẻ")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profileUser: UserProfile,
    currentUser: UserProfile,
    allPosts: List<FeedPost>,
    allUsers: List<UserProfile> = emptyList(),
    conversations: List<ChatConversation>,
    friendsList: List<UserProfile> = emptyList(),
    friendshipStatus: FriendshipStatus = FriendshipStatus.NONE,
    activeTrackVideoId: String?,
    isActiveTrackPlaying: Boolean,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onMessageUser: (UserProfile) -> Unit,
    onSendFriendRequest: (UserProfile) -> Unit = {},
    onCancelFriendRequest: (UserProfile) -> Unit = {},
    onAcceptFriendRequest: (UserProfile) -> Unit = {},
    onDeclineFriendRequest: (UserProfile) -> Unit = {},
    onUnfriend: (UserProfile) -> Unit = {},
    onBlockUser: (UserProfile) -> Unit = {},
    onUnblockUser: (UserProfile) -> Unit = {},
    onUpdateProfile: (
        displayName: String,
        username: String,
        bio: String,
        hometown: String,
        birthDate: String,
        hobbies: List<String>,
        avatarUrl: String,
        coverUrl: String
    ) -> Unit,
    onCheckUsernameAvailability: suspend (String) -> Result<Boolean> = { Result.success(true) },
    onToggleLike: (String) -> Unit,
    onDeletePost: (String) -> Unit = {},
    onAddComment: (postId: String, commentText: String, parentCommentId: String?, replyToName: String?, replyToUid: String?) -> Unit,
    onDeleteComment: (postId: String, commentId: String) -> Unit = { _, _ -> },
    onShareToProfile: (post: FeedPost, caption: String) -> Unit,
    onShareToChat: (postId: String, conv: ChatConversation, summary: String, track: MusicTrack?) -> Unit,
    onIncrementExternalShare: (String) -> Unit,
    onPlayAttachedTrack: (MusicTrack) -> Unit,
    onOpenUserProfile: (UserProfile, Rect?) -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val isOwnProfile = profileUser.uid == currentUser.uid

    var selectedFilter by remember(profileUser.uid) { mutableStateOf(ProfilePostFilter.ALL) }
    var showEditSheet by remember(profileUser.uid) { mutableStateOf(false) }
    var showFriendsSheet by remember(profileUser.uid) { mutableStateOf(false) }
    var showFriendActionDialog by remember(profileUser.uid) { mutableStateOf(false) }
    var showUnblockDialog by remember(profileUser.uid) { mutableStateOf(false) }
    var showCancelRequestDialog by remember(profileUser.uid) { mutableStateOf(false) }
    var activeCommentPostId by remember { mutableStateOf<String?>(null) }
    var activeSharePost by remember { mutableStateOf<FeedPost?>(null) }
    var deleteTargetPost by remember { mutableStateOf<FeedPost?>(null) }
    var activeImageViewer by remember { mutableStateOf<Triple<List<ViewerImageItem>, Int, Rect?>?>(null) }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && isOwnProfile) {
            onUpdateProfile(
                profileUser.displayName,
                profileUser.username,
                profileUser.bio,
                profileUser.hometown,
                profileUser.birthDate,
                profileUser.hobbies,
                profileUser.avatarUrl,
                uri.toString()
            )
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && isOwnProfile) {
            onUpdateProfile(
                profileUser.displayName,
                profileUser.username,
                profileUser.bio,
                profileUser.hometown,
                profileUser.birthDate,
                profileUser.hobbies,
                uri.toString(),
                profileUser.coverUrl
            )
        }
    }

    val originalPosts = remember(allPosts, profileUser.uid) {
        allPosts.filter { it.sharedBy == null && it.author.uid == profileUser.uid }
    }
    val sharedPosts = remember(allPosts, profileUser.uid) {
        allPosts.filter { it.sharedBy?.uid == profileUser.uid }
    }
    val displayedPosts = remember(originalPosts, sharedPosts, selectedFilter) {
        when (selectedFilter) {
            ProfilePostFilter.ALL -> (originalPosts + sharedPosts).sortedByDescending {
                it.sharedAtEpochMs ?: it.createdAtEpochMs
            }
            ProfilePostFilter.ORIGINAL -> originalPosts
            ProfilePostFilter.SHARED -> sharedPosts
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .stretchOverscroll(),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // 1. Ảnh bìa + Avatar chồng biên + Nút điều hướng
            item(key = "profile_header", contentType = "header") {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Ảnh bìa (edge-to-edge sau thanh trạng thái)
                        val coverBounds = rememberBoundsHolder()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .captureBounds(coverBounds)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primaryContainer,
                                            MaterialTheme.colorScheme.secondaryContainer,
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        )
                                    )
                                )
                                .clickable(enabled = profileUser.coverUrl.isNotBlank()) {
                                    activeImageViewer = Triple(
                                        listOf(
                                            ViewerImageItem(
                                                url = profileUser.coverUrl,
                                                senderName = profileUser.displayName,
                                                subtitle = "Ảnh bìa"
                                            )
                                        ),
                                        0,
                                        coverBounds.rect
                                    )
                                }
                        ) {
                            if (profileUser.coverUrl.isNotBlank()) {
                                AsyncImage(
                                    model = profileUser.coverUrl,
                                    contentDescription = "Ảnh bìa của ${profileUser.displayName}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            // Lớp phủ tối nhẹ để các nút góc trên luôn dễ nhìn
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(92.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Black.copy(alpha = 0.48f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )

                            // Hàng nút trên cùng: Quay lại & Cài đặt (nếu là trang cá nhân của mình)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onBack()
                                    },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.38f))
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Quay lại",
                                        tint = Color.White
                                    )
                                }

                                if (isOwnProfile) {
                                    IconButton(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onOpenSettings()
                                        },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.38f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Settings,
                                            contentDescription = "Cài đặt",
                                            tint = Color.White
                                        )
                                    }
                                }
                            }

                            if (isOwnProfile) {
                                Surface(
                                    onClick = {
                                        coverPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = Color.Black.copy(alpha = 0.48f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CameraAlt,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Đổi ảnh bìa",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        // Hàng chứa nút Chỉnh sửa (trang cá nhân của mình) hoặc Kết bạn / Bạn bè + Nhắn tin (trang người khác)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 116.dp, end = 14.dp, top = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isOwnProfile) {
                                FilledTonalButton(
                                    onClick = { showEditSheet = true },
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Chỉnh sửa", maxLines = 1, softWrap = false)
                                }
                            } else {
                                when (friendshipStatus) {
                                    FriendshipStatus.NONE -> {
                                        FilledTonalButton(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onSendFriendRequest(profileUser)
                                            },
                                            shape = RoundedCornerShape(50),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PersonAdd,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Kết bạn", maxLines = 1, softWrap = false)
                                        }
                                    }
                                    FriendshipStatus.REQUEST_SENT -> {
                                        FilledTonalButton(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                showCancelRequestDialog = true
                                            },
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                            ),
                                            shape = RoundedCornerShape(50),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.HourglassTop,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Đã gửi", maxLines = 1, softWrap = false)
                                        }
                                    }
                                    FriendshipStatus.REQUEST_RECEIVED -> {
                                        // Hiển thị banner xác nhận / từ chối nổi bật ngay bên dưới tiểu sử để tránh chật hàng nút
                                    }
                                    FriendshipStatus.FRIENDS -> {
                                        FilledTonalButton(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                showFriendActionDialog = true
                                            },
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                contentColor = MaterialTheme.colorScheme.onSurface
                                            ),
                                            shape = RoundedCornerShape(50),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.People,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Bạn bè", maxLines = 1, softWrap = false)
                                        }
                                    }
                                    FriendshipStatus.BLOCKED -> {
                                        FilledTonalButton(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                showUnblockDialog = true
                                            },
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                                            ),
                                            shape = RoundedCornerShape(50),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Block,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Đã chặn", maxLines = 1, softWrap = false)
                                        }
                                    }
                                }

                                Button(
                                    onClick = { onMessageUser(profileUser) },
                                    enabled = friendshipStatus != FriendshipStatus.BLOCKED,
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Nhắn tin", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }

                    // Avatar chồng lên cạnh dưới bên trái của ảnh bìa
                    Box(
                        modifier = Modifier
                            .offset(x = 16.dp, y = 152.dp)
                            .size(96.dp)
                    ) {
                        val avatarBounds = rememberBoundsHolder()
                        val avatarInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .captureBounds(avatarBounds)
                                .background(MaterialTheme.colorScheme.background, CircleShape)
                                .padding(4.dp)
                                .expressivePressScale(avatarInteraction, pressedScale = 0.94f)
                                .clickable(
                                    interactionSource = avatarInteraction,
                                    indication = null
                                ) {
                                    val avUrl = profileUser.avatarUrl.ifBlank {
                                        "https://i.pravatar.cc/200?u=${profileUser.uid}"
                                    }
                                    activeImageViewer = Triple(
                                        listOf(
                                            ViewerImageItem(
                                                url = avUrl,
                                                senderName = profileUser.displayName,
                                                subtitle = "Ảnh đại diện"
                                            )
                                        ),
                                        0,
                                        avatarBounds.rect
                                    )
                                }
                        ) {
                            UserAvatar(
                                user = profileUser,
                                size = 88.dp,
                                showOnlineBadge = !isOwnProfile
                            )
                        }
                        if (isOwnProfile) {
                            Surface(
                                onClick = {
                                    avatarPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                tonalElevation = 2.dp,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = (-2).dp, y = (-2).dp)
                                    .size(30.dp)
                                    .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.CameraAlt,
                                        contentDescription = "Đổi ảnh đại diện",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Tên hiển thị, @username (ẩn email) & Bio
            item(key = "profile_identity", contentType = "identity") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, top = 8.dp)
                ) {
                    Text(
                        text = profileUser.displayName.ifBlank { "Người dùng Latte" },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (profileUser.username.isNotBlank()) {
                        Text(
                            text = "@${profileUser.username}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (!isOwnProfile) {
                        Text(
                            text = if (profileUser.isOnline) {
                                "Đang hoạt động"
                            } else {
                                TimeFormatters.lastSeenVi(profileUser.lastSeenEpochMs)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (profileUser.isOnline) Color(0xFF1E8E3E) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (profileUser.bio.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = profileUser.bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${originalPosts.size} bài đã đăng",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { selectedFilter = ProfilePostFilter.ORIGINAL }
                        )
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Text(
                            text = "${sharedPosts.size} bài chia sẻ",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { selectedFilter = ProfilePostFilter.SHARED }
                        )
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Text(
                            text = "${friendsList.size} bạn bè",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showFriendsSheet = true
                                }
                        )
                    }
                }
            }

            // 2b. Banner xác nhận khi đối phương đã gửi lời mời kết bạn
            if (!isOwnProfile && friendshipStatus == FriendshipStatus.REQUEST_RECEIVED) {
                item(key = "profile_incoming_request", contentType = "friend_request_banner") {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, top = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PersonAdd,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "${profileUser.displayName} đã gửi lời mời kết bạn",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onAcceptFriendRequest(profileUser)
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Xác nhận", maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDeclineFriendRequest(profileUser)
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Xóa lời mời", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Thẻ thông tin cá nhân: Quê quán, Ngày sinh, Sở thích
            item(key = "profile_info_card", contentType = "info") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Thông tin cá nhân",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        ProfileInfoRow(
                            icon = Icons.Rounded.LocationOn,
                            label = "Quê quán",
                            value = profileUser.hometown.ifBlank { "Chưa cập nhật" },
                            isMuted = profileUser.hometown.isBlank()
                        )

                        ProfileInfoRow(
                            icon = Icons.Rounded.Cake,
                            label = "Ngày sinh",
                            value = profileUser.birthDate.ifBlank { "Chưa cập nhật" },
                            isMuted = profileUser.birthDate.isBlank()
                        )

                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Interests,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Sở thích",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                if (profileUser.hobbies.isEmpty()) {
                                    Text(
                                        text = "Chưa cập nhật",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                } else {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        profileUser.hobbies.forEach { hobby ->
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                                            ) {
                                                Text(
                                                    text = hobby,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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

            // 3b. Danh sách bạn bè (3 avatar + tên nick + nút Xem thêm mở cửa sổ 1/2 màn hình)
            item(key = "profile_friends_preview", contentType = "friends") {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Bạn bè",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${friendsList.size} bạn bè",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (friendsList.isEmpty()) {
                            Text(
                                text = "Chưa có bạn bè nào.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        } else {
                            val previewFriends = friendsList.take(3)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                previewFriends.forEach { friend ->
                                    val friendAvatarBounds = rememberBoundsHolder()
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                if (friend.uid != profileUser.uid) {
                                                    onOpenUserProfile(friend, friendAvatarBounds.rect)
                                                }
                                            }
                                            .padding(vertical = 4.dp, horizontal = 2.dp)
                                    ) {
                                        UserAvatar(
                                            user = friend,
                                            size = 54.dp,
                                            showOnlineBadge = true,
                                            modifier = Modifier.captureBounds(friendAvatarBounds)
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = friend.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }

                                repeat((3 - previewFriends.size).coerceAtLeast(0)) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            showFriendsSheet = true
                                        }
                                        .padding(vertical = 4.dp, horizontal = 2.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(54.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.MoreHoriz,
                                                contentDescription = "Xem thêm bạn bè",
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Xem thêm",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Thanh chuyển lọc: Tất cả / Đã đăng / Đã chia sẻ
            item(key = "profile_filter_tabs", contentType = "tabs") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProfilePostFilter.entries.forEach { filter ->
                        val selected = selectedFilter == filter
                        val tabInteraction = remember { MutableInteractionSource() }
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedFilter = filter
                            },
                            interactionSource = tabInteraction,
                            shape = RoundedCornerShape(50),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .expressivePressScale(tabInteraction, pressedScale = 0.94f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelLarge,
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
                Spacer(modifier = Modifier.height(10.dp))
            }

            // 5. Danh sách bài đã đăng & chia sẻ (tái sử dụng FeedPostCard giống hệt Bảng tin)
            if (displayedPosts.isEmpty()) {
                item(key = "profile_empty_posts", contentType = "empty") {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (selectedFilter == ProfilePostFilter.SHARED) {
                                    Icons.Rounded.FavoriteBorder
                                } else {
                                    Icons.Rounded.Person
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = when (selectedFilter) {
                                    ProfilePostFilter.ALL -> "Chưa có bài viết hay chia sẻ nào."
                                    ProfilePostFilter.ORIGINAL -> "Chưa có bài viết nào được đăng."
                                    ProfilePostFilter.SHARED -> "Chưa có bài viết nào được chia sẻ về trang cá nhân."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(
                    items = displayedPosts,
                    key = { it.id },
                    contentType = { "post" }
                ) { post ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .animateItem()
                    ) {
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
                            onOpenUserProfile = { target, origin ->
                                if (target.uid != profileUser.uid) {
                                    onOpenUserProfile(target, origin)
                                }
                            },
                            onOpenImage = { urls, index, authorName, timeLabel, origin ->
                                val items = urls.map { url ->
                                    ViewerImageItem(
                                        url = url,
                                        senderName = authorName,
                                        subtitle = timeLabel
                                    )
                                }
                                activeImageViewer = Triple(items, index, origin)
                            }
                        )
                    }
                }
            }

            item(key = "profile_nav_spacer") {
                Spacer(modifier = Modifier.navigationBarsPadding())
            }
        }
    }

    // Trình xem ảnh toàn màn hình (ảnh bìa, ảnh đại diện, ảnh bài viết)
    activeImageViewer?.let { (items, startIndex, origin) ->
        ImageViewerDialog(
            items = items,
            initialIndex = startIndex,
            originBounds = origin,
            onDismiss = { activeImageViewer = null }
        )
    }

    // BottomSheet Bình luận tái sử dụng từ FeedScreen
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

    // BottomSheet Chia sẻ tái sử dụng từ FeedScreen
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

    // BottomSheet Chỉnh sửa thông tin cá nhân
    if (showEditSheet && isOwnProfile) {
        EditProfileModalSheet(
            user = profileUser,
            onCheckUsernameAvailability = onCheckUsernameAvailability,
            onDismiss = { showEditSheet = false },
            onSave = { name, username, bio, hometown, birthDate, hobbies, avatarUrl, coverUrl ->
                onUpdateProfile(name, username, bio, hometown, birthDate, hobbies, avatarUrl, coverUrl)
                showEditSheet = false
            }
        )
    }

    // Cửa sổ nhỏ khi bấm vào nút "Bạn bè": Hủy kết bạn hoặc Chặn
    if (showFriendActionDialog && !isOwnProfile) {
        ExpressiveZoomDialog(onDismissRequest = { showFriendActionDialog = false }) { dismiss ->
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(user = profileUser, size = 36.dp, showOnlineBadge = true)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profileUser.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Tùy chọn bạn bè",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = dismiss,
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
                        modifier = Modifier.padding(vertical = 6.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onUnfriend(profileUser)
                                dismiss()
                            }
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonRemove,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "Hủy kết bạn",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Xóa khỏi danh sách bạn bè",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onBlockUser(profileUser)
                                dismiss()
                            }
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Block,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "Chặn",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "Ngừng nhắn tin và ẩn thông báo từ người này",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    // Xác nhận hủy lời mời kết bạn khi bấm vào nút "Đã gửi"
    if (showCancelRequestDialog && !isOwnProfile) {
        ExpressiveZoomAlertDialog(
            title = "Hủy lời mời kết bạn?",
            text = "Lời mời kết bạn đã gửi tới ${profileUser.displayName} đang chờ xác nhận. Bạn muốn thu hồi không?",
            confirmText = "Hủy lời mời",
            dismissText = "Giữ lại",
            confirmColor = MaterialTheme.colorScheme.error,
            onConfirm = { onCancelFriendRequest(profileUser) },
            onDismiss = { showCancelRequestDialog = false }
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

    // Xác nhận bỏ chặn khi bấm vào nút "Đã chặn"
    if (showUnblockDialog && !isOwnProfile) {
        ExpressiveZoomAlertDialog(
            title = "Bỏ chặn ${profileUser.displayName}?",
            text = "Sau khi bỏ chặn, bạn có thể nhắn tin và gửi lời mời kết bạn lại.",
            confirmText = "Bỏ chặn",
            dismissText = "Hủy",
            onConfirm = { onUnblockUser(profileUser) },
            onDismiss = { showUnblockDialog = false }
        )
    }

    // Cửa sổ 1/2 màn hình hiển thị toàn bộ danh sách bạn bè
    if (showFriendsSheet) {
        FriendsListModalSheet(
            ownerName = profileUser.displayName,
            friends = friendsList,
            currentUserUid = currentUser.uid,
            onDismiss = { showFriendsSheet = false },
            onSelectFriend = { friend ->
                showFriendsSheet = false
                if (friend.uid != profileUser.uid) {
                    onOpenUserProfile(friend, null)
                }
            },
            onMessageFriend = { friend ->
                showFriendsSheet = false
                onMessageUser(friend)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FriendsListModalSheet(
    ownerName: String,
    friends: List<UserProfile>,
    currentUserUid: String,
    onDismiss: () -> Unit,
    onSelectFriend: (UserProfile) -> Unit,
    onMessageFriend: (UserProfile) -> Unit
) {
    val configuration = LocalConfiguration.current
    val halfScreenHeight = (configuration.screenHeightDp * 0.5f).dp
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bạn bè (${friends.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Danh sách bạn bè của $ownerName",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = dismissSheet,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Đóng danh sách bạn bè",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            if (friends.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Chưa có bạn bè nào.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .stretchOverscroll(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(
                        items = friends,
                        key = { it.uid },
                        contentType = { "friend_row" }
                    ) { friend ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectFriend(friend) }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(
                                user = friend,
                                size = 46.dp,
                                showOnlineBadge = true
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = friend.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitle = buildString {
                                    if (friend.username.isNotBlank()) append("@${friend.username}")
                                    val extra = friend.hometown.ifBlank { friend.bio }
                                    if (extra.isNotBlank()) {
                                        if (isNotEmpty()) append(" • ")
                                        append(extra)
                                    }
                                }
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
                            if (friend.uid != currentUserUid) {
                                IconButton(
                                    onClick = { onMessageFriend(friend) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                                        contentDescription = "Nhắn tin với ${friend.displayName}",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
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

@Composable
private fun ProfileInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    isMuted: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isMuted) FontWeight.Normal else FontWeight.Medium,
                color = if (isMuted) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditProfileModalSheet(
    user: UserProfile,
    onCheckUsernameAvailability: suspend (String) -> Result<Boolean>,
    onDismiss: () -> Unit,
    onSave: (
        displayName: String,
        username: String,
        bio: String,
        hometown: String,
        birthDate: String,
        hobbies: List<String>,
        avatarUrl: String,
        coverUrl: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var displayName by remember { mutableStateOf(user.displayName) }
    var username by remember { mutableStateOf(user.username) }
    var usernameStatus by remember { mutableStateOf("unchanged") }
    var usernameHint by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf(user.bio) }

    val normalizedNew = remember(username) { SearchUtils.normalizeUsername(username) }
    val originalNormalized = remember(user.username) { SearchUtils.normalizeUsername(user.username) }

    LaunchedEffect(normalizedNew, originalNormalized) {
        if (normalizedNew == originalNormalized && normalizedNew.isNotBlank()) {
            usernameStatus = "unchanged"
            usernameHint = ""
            return@LaunchedEffect
        }
        val err = SearchUtils.validateUsername(normalizedNew)
        if (err != null) {
            usernameStatus = "invalid"
            usernameHint = err
            return@LaunchedEffect
        }
        usernameStatus = "checking"
        usernameHint = "Đang kiểm tra @$normalizedNew..."
        delay(380L)
        val res = onCheckUsernameAvailability(normalizedNew)
        res.onSuccess { ok ->
            if (ok) {
                usernameStatus = "ok"
                usernameHint = "Có thể sử dụng @$normalizedNew"
            } else {
                usernameStatus = "taken"
                usernameHint = "Username @$normalizedNew đã có người dùng"
            }
        }.onFailure { e ->
            usernameStatus = "invalid"
            usernameHint = e.message ?: "Không kiểm tra được username"
        }
    }
    var hometown by remember { mutableStateOf(user.hometown) }
    var birthDate by remember { mutableStateOf(user.birthDate) }
    var hobbiesInput by remember { mutableStateOf(user.hobbies.joinToString(", ")) }
    var avatarUrl by remember { mutableStateOf(user.avatarUrl) }
    var coverUrl by remember { mutableStateOf(user.coverUrl) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let { avatarUrl = it.toString() } }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let { coverUrl = it.toString() } }

    val parsedHobbies = remember(hobbiesInput) {
        hobbiesInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    ExpressiveModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) { dismissSheet ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .stretchOverscroll()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Chỉnh sửa trang cá nhân",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = dismissSheet, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Đóng")
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        avatarPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Đổi avatar")
                }
                FilledTonalButton(
                    onClick = {
                        coverPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Đổi ảnh bìa")
                }
            }

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(40) },
                label = { Text("Tên hiển thị (cho phép trùng lặp)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = username,
                onValueChange = { username = SearchUtils.sanitizeUsernameInput(it) },
                label = { Text("Username (không trùng lặp)") },
                leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null) },
                isError = usernameStatus == "invalid" || usernameStatus == "taken",
                supportingText = {
                    if (usernameHint.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            when (usernameStatus) {
                                "checking" -> CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.8.dp)
                                "ok" -> Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF1E8E3E), modifier = Modifier.size(14.dp))
                                "invalid", "taken" -> Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                            }
                            Text(
                                text = usernameHint,
                                color = if (usernameStatus == "ok") Color(0xFF1E8E3E)
                                else if (usernameStatus == "invalid" || usernameStatus == "taken") MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Text("3–24 ký tự: chữ thường (a-z), số (0-9) hoặc _")
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it },
                label = { Text("Tiểu sử ngắn") },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = hometown,
                onValueChange = { hometown = it },
                label = { Text("Quê quán") },
                placeholder = { Text("VD: Hà Nội, Việt Nam") },
                leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = birthDate,
                onValueChange = { birthDate = it },
                label = { Text("Ngày tháng năm sinh") },
                placeholder = { Text("DD/MM/YYYY") },
                leadingIcon = { Icon(Icons.Rounded.Cake, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = hobbiesInput,
                onValueChange = { hobbiesInput = it },
                label = { Text("Sở thích (ngăn cách bằng dấu phẩy)") },
                placeholder = { Text("VD: Lofi, Cà phê, Chụp ảnh") },
                leadingIcon = { Icon(Icons.Rounded.Interests, contentDescription = null) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (parsedHobbies.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    parsedHobbies.forEach { h ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = h,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            val canSave = displayName.isNotBlank() &&
                (usernameStatus == "unchanged" || usernameStatus == "ok")
            Button(
                enabled = canSave,
                onClick = {
                    onSave(displayName, normalizedNew, bio, hometown, birthDate, parsedHobbies, avatarUrl, coverUrl)
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Lưu thay đổi")
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
