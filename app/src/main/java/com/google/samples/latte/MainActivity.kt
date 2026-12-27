package com.google.samples.latte

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.google.samples.latte.ui.components.BackgroundAudioController
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import androidx.compose.runtime.DisposableEffect
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.notification.ActivityNotificationHelper
import com.google.samples.latte.notification.MessageNotificationHelper
import com.google.samples.latte.service.MusicPlaybackService
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.google.samples.latte.ui.theme.CrispOutEasing
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlin.math.max
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Rect
import coil.compose.AsyncImage
import com.google.samples.latte.ui.theme.LocalMotionProfile
import com.google.samples.latte.ui.theme.MorphingContainerShape
import com.google.samples.latte.ui.theme.captureBounds
import com.google.samples.latte.ui.theme.expressivePressScale
import com.google.samples.latte.ui.theme.rememberBoundsHolder
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.samples.latte.ui.components.GlobalSyncedMusicBar
import com.google.samples.latte.ui.components.UserAvatar
import com.google.samples.latte.ui.screens.AuthScreen
import com.google.samples.latte.ui.screens.ChatScreen
import com.google.samples.latte.ui.screens.ConnectScreen
import com.google.samples.latte.ui.screens.FeedScreen
import com.google.samples.latte.ui.screens.NotificationsScreen
import com.google.samples.latte.ui.screens.ProfileScreen
import com.google.samples.latte.ui.screens.ProfileSettingsSheet
import com.google.samples.latte.ui.theme.GoogleWindowTransitions
import com.google.samples.latte.ui.theme.LatteTheme
import com.google.samples.latte.util.DisplayRefreshRateManager
import com.google.samples.latte.viewmodel.MainViewModel

enum class MainTab(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    FEED("Bảng tin", Icons.Rounded.DynamicFeed, Icons.Outlined.DynamicFeed),
    CHAT("Trò chuyện", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    CONNECT("Kết nối", Icons.Rounded.GridView, Icons.Outlined.GridView),
    NOTIFICATIONS("Thông báo", Icons.Rounded.Notifications, Icons.Outlined.Notifications)
}

class MainActivity : ComponentActivity() {

    private val pendingOpenConvId = MutableStateFlow<String?>(null)
    private val pendingOpenNotifications = MutableStateFlow(false)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Kết quả cấp quyền thông báo nền */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        // Tự động nhận diện tần số quét tối đa của tấm nền (60/90/120/144Hz) và áp dụng ngay cho Window của app
        DisplayRefreshRateManager.attachAndApply(this)
        handleNotificationIntent(intent)

        setContent {
            val vm: MainViewModel = viewModel()
            val dynamicColor by vm.useDynamicColor.collectAsStateWithLifecycle()
            val darkOverride by vm.darkThemeOverride.collectAsStateWithLifecycle()
            val openConvFromNotif by pendingOpenConvId.collectAsStateWithLifecycle()
            val openNotifTabFlag by pendingOpenNotifications.collectAsStateWithLifecycle()

            LatteTheme(
                darkThemeOverride = darkOverride,
                dynamicColor = dynamicColor
            ) {
                LatteAppRoot(
                    vm = vm,
                    pendingOpenConvId = openConvFromNotif,
                    onConsumedOpenConvId = { pendingOpenConvId.value = null },
                    pendingOpenNotifications = openNotifTabFlag,
                    onConsumedOpenNotifications = { pendingOpenNotifications.value = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        if (intent == null) return
        val shouldOpenChat = intent.getBooleanExtra(MessageNotificationHelper.EXTRA_OPEN_CHAT_TAB, false)
        val convId = intent.getStringExtra(MessageNotificationHelper.EXTRA_OPEN_CONVERSATION_ID)
        if (shouldOpenChat && !convId.isNullOrBlank()) {
            pendingOpenConvId.value = convId
        }
        val shouldOpenNotifications = intent.getBooleanExtra(
            ActivityNotificationHelper.EXTRA_OPEN_NOTIFICATIONS_TAB,
            false
        )
        if (shouldOpenNotifications) {
            pendingOpenNotifications.value = true
        }
    }

    override fun onResume() {
        super.onResume()
        (application as? LatteApp)?.isAppInForeground = true
        // Đảm bảo giữ nguyên tần số quét cao sau khi người dùng quay lại ứng dụng từ đa nhiệm
        DisplayRefreshRateManager.applyOptimalRefreshRate(
            this,
            DisplayRefreshRateManager.state.value.autoHighRateEnabled
        )
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            DisplayRefreshRateManager.applyOptimalRefreshRate(
                this,
                DisplayRefreshRateManager.state.value.autoHighRateEnabled
            )
        }
    }

    override fun onPause() {
        super.onPause()
        (application as? LatteApp)?.let {
            it.isAppInForeground = false
            it.visibleConversationId = null
            it.isViewingNotificationsTab = false
        }
        BackgroundAudioController.ensureBackgroundAudioAlive()
    }

    override fun onStop() {
        super.onStop()
        BackgroundAudioController.ensureBackgroundAudioAlive()
    }

    override fun onDestroy() {
        DisplayRefreshRateManager.detach(this)
        if (isFinishing) {
            MusicPlaybackService.stop(this)
        }
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LatteAppRoot(
    vm: MainViewModel,
    pendingOpenConvId: String? = null,
    onConsumedOpenConvId: () -> Unit = {},
    pendingOpenNotifications: Boolean = false,
    onConsumedOpenNotifications: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val posts by vm.posts.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val messagesByConv by vm.messagesByConv.collectAsStateWithLifecycle()
    val listeningBoxes by vm.listeningBoxes.collectAsStateWithLifecycle()
    val syncRooms by vm.syncRooms.collectAsStateWithLifecycle()
    val activeSyncState by vm.activeSyncState.collectAsStateWithLifecycle()
    val serverOffsetMs by vm.serverClockOffsetMs.collectAsStateWithLifecycle()
    val isResolvingLink by vm.isResolvingLink.collectAsStateWithLifecycle()
    val isRefreshingFeed by vm.isRefreshingFeed.collectAsStateWithLifecycle()
    val feedRefreshTick by vm.feedRefreshTick.collectAsStateWithLifecycle()
    val snackbarMsg by vm.snackbarMessage.collectAsStateWithLifecycle()
    val useDynamicColor by vm.useDynamicColor.collectAsStateWithLifecycle()
    val darkOverride by vm.darkThemeOverride.collectAsStateWithLifecycle()
    val notificationsEnabled by vm.notificationsEnabled.collectAsStateWithLifecycle()
    val friendshipsByUser by vm.friendshipsByUser.collectAsStateWithLifecycle()
    val blockedByUser by vm.blockedByUser.collectAsStateWithLifecycle()
    val outgoingFriendRequests by vm.outgoingFriendRequests.collectAsStateWithLifecycle()
    val incomingFriendRequests by vm.incomingFriendRequests.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val motion = LocalMotionProfile.current

    LaunchedEffect(snackbarMsg) {
        snackbarMsg?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearSnackbar()
        }
    }

    val latestSyncState by rememberUpdatedState(activeSyncState)
    val latestCurrentUser by rememberUpdatedState(currentUser)
    val latestServerOffsetMs by rememberUpdatedState(serverOffsetMs)
    var wasMusicServiceStarted by remember { mutableStateOf(false) }

    // Cập nhật thông báo phát nhạc nền Foreground Service khi đổi bài hoặc Play/Pause
    LaunchedEffect(
        activeSyncState?.currentTrack?.videoId,
        activeSyncState?.currentTrack?.originalUrl,
        activeSyncState?.isPlaying
    ) {
        val cur = activeSyncState
        val track = cur?.currentTrack
        if (track != null) {
            wasMusicServiceStarted = true
            MusicPlaybackService.syncState(
                context = context,
                title = track.title,
                artist = track.artist,
                isPlaying = cur.isPlaying
            )
        } else if (wasMusicServiceStarted) {
            wasMusicServiceStarted = false
            MusicPlaybackService.stop(context)
        }
    }

    // Đăng ký BroadcastReceiver 1 lần duy nhất để nhận nút Play/Pause/Tắt từ thanh thông báo
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val cur = latestSyncState
                val activeUser = latestCurrentUser
                if (intent?.action == MusicPlaybackService.BROADCAST_CONTROL && cur != null && activeUser != null) {
                    val shouldStopRoom = intent.getBooleanExtra(MusicPlaybackService.EXTRA_STOP_ROOM, false)
                    if (shouldStopRoom) {
                        vm.repository.leaveActiveSyncRoom(activeUser)
                    } else {
                        val nextPlay = intent.getBooleanExtra(MusicPlaybackService.EXTRA_IS_PLAYING, true)
                        vm.repository.updateSyncPlayback(
                            roomId = cur.roomId,
                            isPlaying = nextPlay,
                            positionSeconds = cur.expectedPositionNow(latestServerOffsetMs),
                            actorUid = activeUser.uid
                        )
                    }
                }
            }
        }
        val filter = IntentFilter(MusicPlaybackService.BROADCAST_CONTROL)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
    }

    AnimatedContent(
        targetState = currentUser,
        contentKey = { it != null },
        transitionSpec = {
            GoogleWindowTransitions.authToHomeTransition(enteringHome = targetState != null, motion = motion)
        },
        label = "auth_to_home_window"
    ) { loggedInUser ->
        if (loggedInUser == null) {
            Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                        .imePadding()
                ) {
                    AuthScreen(
                        onGoogleSignInClick = { activityCtx -> vm.signInWithGoogle(activityCtx) },
                        onDemoGmailSignIn = { name, email -> vm.signInDemoGmail(name, email) }
                    )
                }
            }
        } else {
            var currentTab by rememberSaveable { mutableStateOf(MainTab.FEED) }
            var activeChatConvId by rememberSaveable { mutableStateOf<String?>(null) }
            var showSettingsSheet by remember { mutableStateOf(false) }
            var viewingProfileUid by rememberSaveable { mutableStateOf<String?>(null) }
            var retainedProfileUid by remember { mutableStateOf<String?>(null) }
            val profileProgress = remember { Animatable(if (viewingProfileUid != null) 1f else 0f, visibilityThreshold = 0.001f) }
            var profileAnimJob by remember { mutableStateOf<Job?>(null) }
            var profileOriginRect by remember { mutableStateOf<Rect?>(null) }
            var profileOriginAvatarUrl by remember { mutableStateOf("") }
            var openChatMusicSheetTrigger by remember { mutableStateOf(false) }

            val activeChatConv = remember(conversations, activeChatConvId) {
                conversations.find { it.id == activeChatConvId }
            }
            LaunchedEffect(loggedInUser.uid) {
                vm.ensureInitialFriends(loggedInUser)
            }
            val inDetailChatRoom = currentTab == MainTab.CHAT && activeChatConv != null
            val totalUnreadChats = remember(conversations) { conversations.sumOf { it.unreadCount } }
            val totalUnreadNotifications = remember(notifications) { notifications.count { !it.isRead } }

            LaunchedEffect(currentTab, inDetailChatRoom, activeChatConv?.id, viewingProfileUid) {
                val app = context.applicationContext as? LatteApp
                val conv = activeChatConv
                app?.visibleConversationId = if (inDetailChatRoom) conv?.id else null
                app?.isViewingNotificationsTab = currentTab == MainTab.NOTIFICATIONS && viewingProfileUid == null
                if (inDetailChatRoom && conv != null) {
                    MessageNotificationHelper.cancelForConversation(context, conv.id)
                }
                if (inDetailChatRoom && conv != null && activeSyncState == null) {
                    val room = syncRooms[conv.syncRoomId]
                    if (room?.currentTrack != null) {
                        vm.repository.joinSyncRoom(
                            roomId = conv.syncRoomId,
                            roomLabel = "Trò chuyện • ${conv.partner.displayName}",
                            user = loggedInUser,
                            initialTrack = room.currentTrack
                        )
                    }
                }
            }

            val navBarSystemBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val overlayBottomBarInset = navBarSystemBottom + 80.dp

            // Chỉ tạo animation 1 lần trên GPU cho thanh điều hướng dưới (không đổi chiều cao Scaffold!)
            val bottomBarHideProgress = remember { Animatable(if (inDetailChatRoom) 1f else 0f, visibilityThreshold = 0.003f) }
            LaunchedEffect(inDetailChatRoom) {
                bottomBarHideProgress.animateTo(
                    targetValue = if (inDetailChatRoom) 1f else 0f,
                    animationSpec = motion.bottomBarSpec()
                )
            }

            // Giữ lại các tab đã mở + khởi động sớm tab còn lại lúc rảnh để ngay cả lần bấm đầu cũng phản hồi tức thì
            val haptics = LocalHapticFeedback.current
            val tabScope = rememberCoroutineScope()
            var tabAnimJob by remember { mutableStateOf<Job?>(null) }
            var previousTab by remember { mutableStateOf<MainTab?>(null) }
            var lastSettledTab by remember { mutableStateOf(currentTab) }
            var tabDirection by remember { mutableIntStateOf(1) }
            val tabProgress = remember { Animatable(1f, visibilityThreshold = 0.002f) }
            var visitedFeed by rememberSaveable { mutableStateOf(currentTab == MainTab.FEED) }
            var visitedChat by rememberSaveable { mutableStateOf(currentTab == MainTab.CHAT) }
            var visitedConnect by rememberSaveable { mutableStateOf(currentTab == MainTab.CONNECT) }
            var visitedNotifications by rememberSaveable { mutableStateOf(currentTab == MainTab.NOTIFICATIONS) }

            // Làm ấm cây Compose của 2 tab còn lại sau khung hình đầu (unplaced -> không vẽ, không tốn mạng tải ảnh)
            LaunchedEffect(Unit) {
                withFrameNanos { }
                delay(180L)
                visitedFeed = true
                visitedChat = true
                visitedConnect = true
                visitedNotifications = true
            }

            // Chuyển tab đồng bộ ngay trong callback nhấn (UNDISPATCHED) để bỏ hẳn độ trễ 1-2 frame qua LaunchedEffect
            val switchToTab: (MainTab) -> Unit = { target ->
                when (target) {
                    MainTab.FEED -> visitedFeed = true
                    MainTab.CHAT -> visitedChat = true
                    MainTab.CONNECT -> visitedConnect = true
                    MainTab.NOTIFICATIONS -> visitedNotifications = true
                }
                if (target != currentTab) {
                    val prev = currentTab
                    previousTab = prev
                    tabDirection = if (target.ordinal >= prev.ordinal) 1 else -1
                    lastSettledTab = target
                    currentTab = target
                    tabAnimJob?.cancel()
                    tabAnimJob = tabScope.launch(start = CoroutineStart.UNDISPATCHED) {
                        tabProgress.snapTo(0f)
                        tabProgress.animateTo(1f, motion.tabTransitionSpec())
                        previousTab = null
                    }
                }
            }

            // Mở thẳng đúng cuộc trò chuyện khi người dùng chạm thông báo hoặc nút "Mở tin nhắn"
            LaunchedEffect(pendingOpenConvId, conversations.size) {
                val targetId = pendingOpenConvId ?: return@LaunchedEffect
                val targetConv = conversations.find { it.id == targetId }
                if (targetConv != null) {
                    viewingProfileUid = null
                    retainedProfileUid = null
                    activeChatConvId = targetConv.id
                    vm.repository.markConversationRead(targetConv.id)
                    MessageNotificationHelper.cancelForConversation(context, targetConv.id)
                    switchToTab(MainTab.CHAT)
                    onConsumedOpenConvId()
                }
            }

            // Mở thẳng tab Thông báo khi chạm vào thông báo đẩy hoạt động (thích, bình luận, chia sẻ, lời mời kết bạn)
            LaunchedEffect(pendingOpenNotifications) {
                if (pendingOpenNotifications) {
                    viewingProfileUid = null
                    retainedProfileUid = null
                    activeChatConvId = null
                    switchToTab(MainTab.NOTIFICATIONS)
                    onConsumedOpenNotifications()
                }
            }

            val openProfile: (UserProfile, Rect?) -> Unit = { user, originRect ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                retainedProfileUid = user.uid
                viewingProfileUid = user.uid
                profileOriginRect = originRect?.takeIf { it.width > 1f && it.height > 1f }
                profileOriginAvatarUrl = user.avatarUrl.ifBlank {
                    "https://i.pravatar.cc/200?u=${user.uid}"
                }
                profileAnimJob?.cancel()
                profileAnimJob = tabScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    profileProgress.snapTo(0f)
                    profileProgress.animateTo(1f, motion.containerExpandSpec())
                }
            }

            val closeProfile: () -> Unit = {
                viewingProfileUid = null
                profileAnimJob?.cancel()
                profileAnimJob = tabScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    profileProgress.animateTo(0f, motion.containerCollapseSpec())
                    retainedProfileUid = null
                    profileOriginRect = null
                }
            }

            var rootSizePx by remember { mutableStateOf(IntSize.Zero) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { rootSizePx = it }
            ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = profileProgress.value.coerceIn(0f, 1f)
                        if (p > 0.002f) {
                            val bgScale = 1f - 0.055f * p
                            scaleX = bgScale
                            scaleY = bgScale
                        } else {
                            scaleX = 1f
                            scaleY = 1f
                        }
                    }
            ) {
            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(
                            bottom = if (inDetailChatRoom) navBarSystemBottom else overlayBottomBarInset
                        )
                    )
                },
                topBar = {
                    Surface(
                        color = if (inDetailChatRoom)
                            MaterialTheme.colorScheme.surfaceContainerLow
                        else
                            MaterialTheme.colorScheme.surface,
                        tonalElevation = if (inDetailChatRoom) 2.dp else 0.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AnimatedContent(
                                targetState = if (inDetailChatRoom) activeChatConv else null,
                                transitionSpec = {
                                    GoogleWindowTransitions.topBarTransition(
                                        drillingIn = targetState != null,
                                        motion = motion
                                    )
                                },
                                label = "topbar_window_transition"
                            ) { detailConv ->
                                if (detailConv != null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .statusBarsPadding()
                                            .height(64.dp)
                                            .padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); activeChatConvId = null }) {
                                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại")
                                        }
                                        val chatPartnerAvatarBounds = rememberBoundsHolder()
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { openProfile(detailConv.partner, chatPartnerAvatarBounds.rect) }
                                                .padding(horizontal = 4.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            UserAvatar(
                                                user = detailConv.partner,
                                                size = 40.dp,
                                                showOnlineBadge = true,
                                                modifier = Modifier.captureBounds(chatPartnerAvatarBounds)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = detailConv.partner.displayName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (detailConv.partner.isOnline) "Đang hoạt động" else "Ngoại tuyến",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        FilledTonalButton(
                                            onClick = { openChatMusicSheetTrigger = true },
                                            shape = RoundedCornerShape(50),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Rounded.Headphones, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Nghe chung")
                                        }
                                    }
                                } else {
                                    CenterAlignedTopAppBar(
                                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        navigationIcon = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(start = 14.dp)
                                            ) {
                                                Image(
                                                    painter = painterResource(id = R.drawable.ic_latte_brand),
                                                    contentDescription = "Latte",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Latte",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        },
                                        title = {
                                            AnimatedContent(
                                                targetState = currentTab,
                                                transitionSpec = {
                                                    GoogleWindowTransitions.titleTransition(
                                                        forward = targetState.ordinal >= initialState.ordinal,
                                                        motion = motion
                                                    )
                                                },
                                                label = "tab_title_anim"
                                            ) { tab ->
                                                Text(
                                                    text = tab.title,
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        },
                                        actions = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(end = 12.dp)
                                            ) {
                                                IconButton(
                                                    onClick = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        showSettingsSheet = true
                                                    },
                                                    modifier = Modifier.size(38.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Settings,
                                                        contentDescription = "Cài đặt",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(23.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(6.dp))
                                                val topAvatarBounds = rememberBoundsHolder()
                                                val topAvatarInteraction = remember { MutableInteractionSource() }
                                                UserAvatar(
                                                    user = loggedInUser,
                                                    size = 36.dp,
                                                    showOnlineBadge = true,
                                                    modifier = Modifier
                                                        .captureBounds(topAvatarBounds)
                                                        .expressivePressScale(topAvatarInteraction, pressedScale = 0.90f)
                                                        .clickable(
                                                            interactionSource = topAvatarInteraction,
                                                            indication = null
                                                        ) { openProfile(loggedInUser, topAvatarBounds.rect) }
                                                )
                                            }
                                        }
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = activeSyncState != null,
                                enter = GoogleWindowTransitions.topPlayerEnter(motion),
                                exit = GoogleWindowTransitions.topPlayerExit(motion)
                            ) {
                                activeSyncState?.let { syncState ->
                                    GlobalSyncedMusicBar(
                                        syncState = syncState,
                                        currentUserUid = loggedInUser.uid,
                                        serverClockOffsetMs = serverOffsetMs,
                                        onTogglePlayPause = { nextPlay, currentSec ->
                                            vm.repository.updateSyncPlayback(
                                                roomId = syncState.roomId,
                                                isPlaying = nextPlay,
                                                positionSeconds = currentSec,
                                                actorUid = loggedInUser.uid
                                            )
                                        },
                                        onReSyncNow = { sec ->
                                            vm.repository.updateSyncPlayback(
                                                roomId = syncState.roomId,
                                                isPlaying = syncState.isPlaying,
                                                positionSeconds = sec,
                                                actorUid = loggedInUser.uid
                                            )
                                            vm.showMessage("Đã đồng bộ lại thời gian phát cho cả phòng!")
                                        },
                                        onCloseRoom = {
                                            val removedBox = vm.repository.leaveActiveSyncRoom(loggedInUser)
                                            MusicPlaybackService.stop(context)
                                            if (removedBox != null) {
                                                vm.showMessage("Đã thoát nghe nhạc và xoá lời mời trên Kết nối")
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                ) {
                    // Render các tab đã mở chỉ qua GPU graphicsLayer (chặn flash khung đầu trước LaunchedEffect)
                    val isPendingTabSwitch = currentTab != lastSettledTab
                    val activePreviousTab = if (isPendingTabSwitch) lastSettledTab else previousTab
                    val activeDirection = if (isPendingTabSwitch) {
                        if (currentTab.ordinal >= lastSettledTab.ordinal) 1 else -1
                    } else {
                        tabDirection
                    }

                    val tabLayerModifier: (MainTab) -> Modifier = { tab ->
                        val isCurrent = tab == currentTab
                        val isPrevious = tab == activePreviousTab && tab != currentTab
                        val shouldPlace = isCurrent || isPrevious
                        Modifier
                            .fillMaxSize()
                            .zIndex(if (isCurrent) 1f else 0f)
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                layout(placeable.width, placeable.height) {
                                    if (shouldPlace) placeable.placeRelative(0, 0)
                                }
                            }
                            .graphicsLayer {
                                val p = if (isPendingTabSwitch) 0f else tabProgress.value
                                val shiftPx = size.width * motion.tabSlideFraction
                                if (isCurrent) {
                                    val inv = 1f - p
                                    translationX = activeDirection * shiftPx * inv
                                    alpha = (0.78f + 0.22f * p).coerceIn(0f, 1f)
                                    val s = 1f - motion.tabScaleDelta * inv
                                    scaleX = s
                                    scaleY = s
                                } else if (isPrevious) {
                                    translationX = -activeDirection * shiftPx * 0.6f * p
                                    alpha = (1f - p * 1.25f).coerceIn(0f, 1f)
                                    val s = 1f - motion.tabScaleDelta * p
                                    scaleX = s
                                    scaleY = s
                                } else {
                                    translationX = 0f
                                    alpha = 0f
                                }
                            }
                    }

                    if (visitedFeed || currentTab == MainTab.FEED) {
                        Box(modifier = tabLayerModifier(MainTab.FEED)) {
                            FeedScreen(
                                currentUser = loggedInUser,
                                posts = posts,
                                conversations = conversations,
                                isResolvingLink = isResolvingLink,
                                onCreatePost = { text, imgs, yt -> vm.publishPost(text, imgs, yt) },
                                onToggleLike = { postId -> vm.toggleLike(postId) },
                                onAddComment = { postId, text, parentId, replyTo -> vm.commentOnPost(postId, text, parentId, replyTo) },
                                onShareToProfile = { post, caption ->
                                    vm.sharePostToProfile(post, caption)
                                },
                                onShareToChat = { postId, conv, summary, track ->
                                    vm.sharePostToChat(postId, conv, summary, track)
                                },
                                onIncrementExternalShare = { postId ->
                                    vm.repository.incrementShareCount(postId)
                                },
                                onOpenUserProfile = { user, origin -> openProfile(user, origin) },
                                activeTrackVideoId = activeSyncState?.currentTrack?.videoId,
                                isActiveTrackPlaying = activeSyncState?.isPlaying == true,
                                onPlayAttachedTrack = { track ->
                                    vm.togglePostTrack(track, "Bảng tin • ${track.artist}")
                                },
                                isRefreshingFeed = isRefreshingFeed,
                                feedRefreshTick = feedRefreshTick,
                                onRefreshFeed = { vm.refreshFeed() },
                                bottomBarInset = overlayBottomBarInset
                            )
                        }
                    }

                    if (visitedChat || currentTab == MainTab.CHAT) {
                        Box(modifier = tabLayerModifier(MainTab.CHAT)) {
                            ChatScreen(
                                currentUser = loggedInUser,
                                conversations = conversations,
                                messagesByConv = messagesByConv,
                                syncRooms = syncRooms,
                                activeConversationId = activeChatConvId,
                                activeSyncRoomId = activeSyncState?.roomId,
                                openMusicSheetExternalTrigger = openChatMusicSheetTrigger,
                                onConsumedMusicSheetTrigger = { openChatMusicSheetTrigger = false },
                                isResolvingLink = isResolvingLink,
                                onSelectConversation = { conv ->
                                    activeChatConvId = conv?.id
                                    conv?.let { vm.repository.markConversationRead(it.id) }
                                },
                                onSendMessage = { convId, type, text, mediaUrl, sEmoji, sLabel, track ->
                                    vm.repository.sendMessage(
                                        conversationId = convId,
                                        sender = loggedInUser,
                                        type = type,
                                        text = text,
                                        mediaUrl = mediaUrl,
                                        stickerEmoji = sEmoji,
                                        stickerLabel = sLabel,
                                        attachedTrack = track
                                    )
                                },
                                onToggleReaction = { convId, msgId, emoji ->
                                    vm.repository.toggleMessageReaction(convId, msgId, loggedInUser.uid, emoji)
                                },
                                onAddSyncedYoutubeTrack = { conv, rawUrl, playNow ->
                                    vm.addYoutubeTrackToChatSync(conv, rawUrl, playNow)
                                },
                                onAddSyncedAudioFileUri = { conv, uri ->
                                    vm.addAudioFileFromUriToChatSync(context, conv, uri)
                                },
                                onAddSyncedDirectAudioUrl = { conv, rawUrl ->
                                    vm.addDirectAudioUrlToChatSync(conv, rawUrl)
                                },
                                onJoinConversationSync = { conv, clickedTrack ->
                                    if (clickedTrack != null) {
                                        vm.repository.playTrackInSyncRoom(
                                            roomId = conv.syncRoomId,
                                            roomLabel = "Nghe chung • ${conv.partner.displayName}",
                                            track = clickedTrack,
                                            actor = loggedInUser,
                                            playImmediately = true,
                                            roomType = "CHAT_SHARED"
                                        )
                                    } else {
                                        val existingTrack = syncRooms[conv.syncRoomId]?.currentTrack
                                        vm.repository.joinSyncRoom(
                                            roomId = conv.syncRoomId,
                                            roomLabel = "Nghe chung • ${conv.partner.displayName}",
                                            user = loggedInUser,
                                            initialTrack = existingTrack,
                                            roomType = "CHAT_SHARED"
                                        )
                                    }
                                },
                                isCoveredByOverlay = viewingProfileUid != null || showSettingsSheet,
                                bottomBarInset = overlayBottomBarInset
                            )
                        }
                    }

                    if (visitedConnect || currentTab == MainTab.CONNECT) {
                        Box(modifier = tabLayerModifier(MainTab.CONNECT)) {
                            ConnectScreen(
                                currentUser = loggedInUser,
                                listeningBoxes = listeningBoxes,
                                isResolvingLink = isResolvingLink,
                                onCreateBox = { url, vibe, note, onCreated ->
                                    vm.createNewListeningBox(url, vibe, note, onCreated)
                                },
                                onEnterBox = { box ->
                                    val prePartner = when {
                                        box.host.uid != loggedInUser.uid -> box.host
                                        box.guest != null && box.guest.uid != loggedInUser.uid -> box.guest
                                        else -> null
                                    }
                                    if (prePartner != null && vm.repository.isBlocked(loggedInUser.uid, prePartner.uid)) {
                                        vm.showMessage("Bạn đã chặn ${prePartner.displayName}. Hãy bỏ chặn để nghe chung và nhắn tin.")
                                        false
                                    } else {
                                        val entered = vm.repository.enterListeningBox(
                                            boxId = box.id,
                                            user = loggedInUser,
                                            autoJoinSync = false
                                        )
                                        if (entered == null) {
                                            false
                                        } else if (prePartner != null) {
                                            val conv = vm.repository.startOrOpenDirectChat(prePartner)
                                            vm.repository.markConversationRead(conv.id)
                                            MessageNotificationHelper.cancelForConversation(context, conv.id)
                                            val existingRoom = syncRooms[conv.syncRoomId]
                                            val isSameTrackLoaded = existingRoom?.currentTrack?.videoId == entered.track.videoId &&
                                                activeSyncState?.roomId == conv.syncRoomId
                                            if (isSameTrackLoaded && existingRoom != null) {
                                                if (!existingRoom.isPlaying) {
                                                    vm.repository.updateSyncPlayback(
                                                        roomId = conv.syncRoomId,
                                                        isPlaying = true,
                                                        positionSeconds = existingRoom.expectedPositionNow(serverOffsetMs),
                                                        actorUid = loggedInUser.uid
                                                    )
                                                }
                                            } else {
                                                vm.repository.playTrackInSyncRoom(
                                                    roomId = conv.syncRoomId,
                                                    roomLabel = "Nghe chung • ${prePartner.displayName}",
                                                    track = entered.track,
                                                    actor = loggedInUser,
                                                    playImmediately = true,
                                                    roomType = "CHAT_SHARED"
                                                )
                                            }
                                            vm.repository.linkSyncRoomToBox(conv.syncRoomId, entered.id)
                                            activeChatConvId = conv.id
                                            switchToTab(MainTab.CHAT)
                                            false
                                        } else {
                                            // Chủ ô tự mở lại ô nghe nhạc đang chờ người lạ tham gia
                                            vm.repository.linkSyncRoomToBox(entered.syncRoomId, entered.id)
                                            vm.repository.playTrackInSyncRoom(
                                                roomId = entered.syncRoomId,
                                                roomLabel = "Ô nghe nhạc • ${entered.host.displayName}",
                                                track = entered.track,
                                                actor = loggedInUser,
                                                playImmediately = true,
                                                roomType = "CONNECT_BOX"
                                            )
                                            true
                                        }
                                    }
                                },
                                onLeaveBox = { box ->
                                    val stoppedActive = vm.repository.leaveListeningBox(box.id, loggedInUser.uid)
                                    if (stoppedActive) {
                                        MusicPlaybackService.stop(context)
                                    }
                                    vm.showMessage("Đã xoá lời mời nghe nhạc trên Kết nối")
                                },
                                onSendBoxEmoji = { boxId, emoji ->
                                    vm.repository.sendBoxReaction(boxId, emoji)
                                },
                                onSendBoxMessage = { boxId, text ->
                                    vm.repository.sendBoxQuickMessage(boxId, loggedInUser, text)
                                },
                                onChangeBoxTrack = { boxId, newUrl ->
                                    vm.updateTrackInsideBox(boxId, newUrl)
                                },
                                onStartDirectChatWithStranger = { partner ->
                                    val conv = vm.repository.startOrOpenDirectChat(partner)
                                    activeChatConvId = conv.id
                                    switchToTab(MainTab.CHAT)
                                },
                                bottomBarInset = overlayBottomBarInset
                            )
                        }
                    }

                    if (visitedNotifications || currentTab == MainTab.NOTIFICATIONS) {
                        Box(modifier = tabLayerModifier(MainTab.NOTIFICATIONS)) {
                            NotificationsScreen(
                                currentUser = loggedInUser,
                                notifications = notifications,
                                allPosts = posts,
                                conversations = conversations,
                                activeTrackVideoId = activeSyncState?.currentTrack?.videoId,
                                isActiveTrackPlaying = activeSyncState?.isPlaying == true,
                                onMarkRead = { notifId ->
                                    vm.markNotificationRead(notifId)
                                    ActivityNotificationHelper.cancelNotification(context, notifId)
                                },
                                onMarkAllRead = {
                                    notifications.forEach { item ->
                                        if (!item.isRead) {
                                            ActivityNotificationHelper.cancelNotification(context, item.id)
                                        }
                                    }
                                    vm.markAllNotificationsRead()
                                },
                                onAcceptFriendRequest = { requester ->
                                    ActivityNotificationHelper.cancelByRequester(context, notifications, requester.uid)
                                    vm.acceptFriendRequest(requester)
                                },
                                onDeclineFriendRequest = { requester ->
                                    ActivityNotificationHelper.cancelByRequester(context, notifications, requester.uid)
                                    vm.declineFriendRequest(requester)
                                },
                                onOpenUserProfile = { user, origin -> openProfile(user, origin) },
                                onToggleLike = { postId -> vm.toggleLike(postId) },
                                onAddComment = { postId, text, parentId, replyTo ->
                                    vm.commentOnPost(postId, text, parentId, replyTo)
                                },
                                onShareToProfile = { post, caption ->
                                    vm.sharePostToProfile(post, caption)
                                },
                                onShareToChat = { postId, conv, summary, track ->
                                    vm.sharePostToChat(postId, conv, summary, track)
                                },
                                onIncrementExternalShare = { postId ->
                                    vm.repository.incrementShareCount(postId)
                                },
                                onPlayAttachedTrack = { track ->
                                    vm.togglePostTrack(track, "Thông báo • ${track.artist}")
                                },
                                bottomBarInset = overlayBottomBarInset
                            )
                        }
                    }

                    // Overlay NavigationBar trượt bằng GPU (zero re-measure màn hình khi mở/đóng phòng chat)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .zIndex(2f)
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                layout(placeable.width, placeable.height) {
                                    if (bottomBarHideProgress.value < 0.995f) {
                                        placeable.placeRelative(0, 0)
                                    }
                                }
                            }
                            .graphicsLayer {
                                val p = bottomBarHideProgress.value
                                translationY = size.height * p
                                alpha = (1f - p * 0.85f).coerceIn(0f, 1f)
                            }
                    ) {
                        NavigationBar {
                            MainTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                val itemInteraction = remember { MutableInteractionSource() }
                                val isPressed by itemInteraction.collectIsPressedAsState()
                                val targetScale = when {
                                    isPressed -> 0.90f
                                    selected -> 1.07f
                                    else -> 1.0f
                                }
                                val iconScale by animateFloatAsState(
                                    targetValue = targetScale,
                                    animationSpec = if (isPressed) {
                                        tween(durationMillis = 45, easing = CrispOutEasing)
                                    } else {
                                        motion.iconScaleSpring()
                                    },
                                    label = "nav_icon_bounce"
                                )
                                NavigationBarItem(
                                    selected = selected,
                                    interactionSource = itemInteraction,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (tab != MainTab.CHAT) activeChatConvId = null
                                        switchToTab(tab)
                                    },
                                    icon = {
                                        Box(
                                            modifier = Modifier.graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            }
                                        ) {
                                            val badgeCount = when (tab) {
                                                MainTab.CHAT -> totalUnreadChats
                                                MainTab.NOTIFICATIONS -> totalUnreadNotifications
                                                else -> 0
                                            }
                                            if (badgeCount > 0) {
                                                BadgedBox(badge = { Badge { Text(badgeCount.toString()) } }) {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.title
                                                    )
                                                }
                                            } else {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.title
                                                )
                                            }
                                        }
                                    },
                                    label = { Text(tab.title) }
                                )
                            }
                        }
                    }
                }
            }

            } // đóng Box nền mờ lùi nhẹ khi phóng to trang cá nhân

            val activeProfileUid = viewingProfileUid ?: retainedProfileUid
            val activeProfileUser = remember(activeProfileUid, loggedInUser, posts, conversations, listeningBoxes, friendshipsByUser) {
                activeProfileUid?.let { uid ->
                    if (uid == loggedInUser.uid) loggedInUser else vm.resolveUserProfile(uid)
                }
            }
            val activeProfileFriends = remember(activeProfileUser?.uid, friendshipsByUser, blockedByUser, loggedInUser, posts, conversations) {
                activeProfileUser?.let { vm.repository.getFriendsOf(it.uid) }.orEmpty()
            }
            val activeFriendshipStatus = remember(activeProfileUser?.uid, loggedInUser.uid, friendshipsByUser, blockedByUser, outgoingFriendRequests, incomingFriendRequests) {
                activeProfileUser?.let {
                    vm.repository.getFriendshipStatus(loggedInUser.uid, it.uid)
                } ?: com.google.samples.latte.model.FriendshipStatus.NONE
            }

            if (activeProfileUser != null) {
                // Đặt BackHandler sau Scaffold để ưu tiên đóng Trang cá nhân trước phòng chat bên dưới,
                // đồng thời chạy đúng hiệu ứng thu gọn về avatar như khi nhấn nút mũi tên quay lại
                BackHandler(enabled = viewingProfileUid != null && !showSettingsSheet) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    closeProfile()
                }
                val originRect = profileOriginRect?.takeIf { it.width > 1f && it.height > 1f }
                // Lớp nền mờ nhẹ phía sau tạo chiều sâu như màn hình chính lùi xuống khi mở app
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(9f)
                        .graphicsLayer {
                            alpha = (profileProgress.value * 0.34f).coerceIn(0f, 0.34f)
                        }
                        .background(Color.Black)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(10f)
                        .graphicsLayer {
                            val p = profileProgress.value.coerceIn(0f, 1f)
                            val inv = 1f - p
                            if (originRect != null && p < 0.998f) {
                                // Phóng to tròn từ đúng tọa độ Avatar ra tràn màn hình (giống nhấn icon app trên launcher!)
                                shape = MorphingContainerShape(
                                    progress = p,
                                    origin = originRect,
                                    endCornerPx = 0f
                                )
                                clip = true
                                translationX = 0f
                                scaleX = 1f
                                scaleY = 1f
                                shadowElevation = 20.dp.toPx() * p
                                alpha = 1f
                            } else if (originRect == null && p < 0.998f) {
                                val s = 0.84f + 0.16f * p
                                scaleX = s
                                scaleY = s
                                val cornerDp = (inv * 28f).coerceIn(0f, 28f).dp
                                shape = RoundedCornerShape(cornerDp)
                                clip = cornerDp > 0.5.dp
                                shadowElevation = 20.dp.toPx() * p
                                alpha = (p / 0.50f).coerceIn(0f, 1f)
                            } else {
                                translationX = 0f
                                scaleX = 1f
                                scaleY = 1f
                                shape = RectangleShape
                                clip = false
                                shadowElevation = 0f
                                alpha = 1f
                            }
                        }
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val p = profileProgress.value.coerceIn(0f, 1f)
                                if (originRect != null && p < 0.998f) {
                                    val innerScale = 0.86f + 0.14f * p
                                    scaleX = innerScale
                                    scaleY = innerScale
                                    alpha = ((p - 0.12f) / 0.45f).coerceIn(0f, 1f)
                                } else {
                                    scaleX = 1f
                                    scaleY = 1f
                                    alpha = 1f
                                }
                            }
                    ) {
                    ProfileScreen(
                        profileUser = activeProfileUser,
                        currentUser = loggedInUser,
                        allPosts = posts,
                        conversations = conversations,
                        friendsList = activeProfileFriends,
                        friendshipStatus = activeFriendshipStatus,
                        activeTrackVideoId = activeSyncState?.currentTrack?.videoId,
                        isActiveTrackPlaying = activeSyncState?.isPlaying == true,
                        onBack = { closeProfile() },
                        onOpenSettings = { showSettingsSheet = true },
                        onMessageUser = { targetUser ->
                            if (vm.repository.isBlocked(loggedInUser.uid, targetUser.uid)) {
                                vm.showMessage("Bạn đã chặn ${targetUser.displayName}. Hãy bỏ chặn để nhắn tin.")
                            } else {
                                val conv = vm.repository.startOrOpenDirectChat(targetUser)
                                closeProfile()
                                activeChatConvId = conv.id
                                switchToTab(MainTab.CHAT)
                            }
                        },
                        onSendFriendRequest = { targetUser -> vm.sendFriendRequest(targetUser) },
                        onCancelFriendRequest = { targetUser -> vm.cancelFriendRequest(targetUser) },
                        onAcceptFriendRequest = { requester ->
                            ActivityNotificationHelper.cancelByRequester(context, notifications, requester.uid)
                            vm.acceptFriendRequest(requester)
                        },
                        onDeclineFriendRequest = { requester ->
                            ActivityNotificationHelper.cancelByRequester(context, notifications, requester.uid)
                            vm.declineFriendRequest(requester)
                        },
                        onUnfriend = { targetUser -> vm.unfriend(targetUser) },
                        onBlockUser = { targetUser -> vm.blockUser(targetUser) },
                        onUnblockUser = { targetUser -> vm.unblockUser(targetUser) },
                        onUpdateProfile = { name, bio, hometown, birthDate, hobbies, avatarUrl, coverUrl ->
                            vm.updateProfile(name, bio, hometown, birthDate, hobbies, avatarUrl, coverUrl)
                        },
                        onToggleLike = { postId -> vm.toggleLike(postId) },
                        onAddComment = { postId, text, parentId, replyTo ->
                            vm.commentOnPost(postId, text, parentId, replyTo)
                        },
                        onShareToProfile = { post, caption ->
                            vm.sharePostToProfile(post, caption)
                        },
                        onShareToChat = { postId, conv, summary, track ->
                            vm.sharePostToChat(postId, conv, summary, track)
                        },
                        onIncrementExternalShare = { postId ->
                            vm.repository.incrementShareCount(postId)
                        },
                        onPlayAttachedTrack = { track ->
                            vm.togglePostTrack(track, "Trang cá nhân • ${track.artist}")
                        },
                        onOpenUserProfile = { target, origin -> openProfile(target, origin) }
                    )
                    }
                    // Lớp icon Avatar phóng to đồng tâm đúng từ tọa độ gốc rồi mờ dần nhường chỗ cho Trang cá nhân (zero recomposition per frame)
                    if (originRect != null) {
                        val density = LocalDensity.current
                        val origW = originRect.width.coerceAtLeast(1f)
                        val origH = originRect.height.coerceAtLeast(1f)
                        val origWDp = with(density) { origW.toDp() }
                        val origHDp = with(density) { origH.toDp() }
                        val origMax = max(origW, origH)
                        val fullWPx = rootSizePx.width.toFloat().coerceAtLeast(origW)
                        val fullHPx = rootSizePx.height.toFloat().coerceAtLeast(origH)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val p = profileProgress.value.coerceIn(0f, 1f)
                                    alpha = (1f - p / 0.38f).coerceIn(0f, 1f)
                                }
                                .background(MaterialTheme.colorScheme.background)
                        )
                        AsyncImage(
                            model = profileOriginAvatarUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = origWDp, height = origHDp)
                                .graphicsLayer {
                                    val p = profileProgress.value.coerceIn(0f, 1f)
                                    val curL = originRect.left * (1f - p)
                                    val curT = originRect.top * (1f - p)
                                    val curR = originRect.right + (fullWPx - originRect.right) * p
                                    val curB = originRect.bottom + (fullHPx - originRect.bottom) * p
                                    val curCx = (curL + curR) * 0.5f
                                    val curCy = (curT + curB) * 0.5f
                                    val s = (max(curR - curL, curB - curT) / origMax).coerceAtLeast(1f)
                                    scaleX = s
                                    scaleY = s
                                    translationX = curCx - origW * 0.5f
                                    translationY = curCy - origH * 0.5f
                                    alpha = (1f - p / 0.36f).coerceIn(0f, 1f)
                                }
                        )
                    }
                }
            }
            } // đóng Box bao ngoài Scaffold + ProfileScreen toàn màn hình

            if (showSettingsSheet) {
                ProfileSettingsSheet(
                    notificationsEnabled = notificationsEnabled,
                    useDynamicColor = useDynamicColor,
                    darkThemeOverride = darkOverride,
                    onToggleNotifications = { enabled -> vm.toggleNotifications(enabled) },
                    onToggleDynamicColor = { vm.toggleDynamicColor(it) },
                    onTestIncomingNotification = {
                        showSettingsSheet = false
                        if (!notificationsEnabled) {
                            vm.showMessage("Bạn đang tắt Thông báo tin nhắn — hãy bật lại trong Cài đặt để thử!")
                        } else if (!MessageNotificationHelper.hasNotificationPermission(context)) {
                            vm.showMessage("Bạn hãy cấp quyền Thông báo cho Latte trong Cài đặt ứng dụng để thấy banner!")
                        } else {
                            vm.showMessage("Tin nhắn mẫu sẽ đến sau 3 giây — bạn có thể về màn hình chính để thử!")
                            vm.scheduleDemoIncomingNotification(3000L)
                        }
                    },
                    onTestActivityNotification = {
                        showSettingsSheet = false
                        if (!notificationsEnabled) {
                            vm.showMessage("Bạn đang tắt Thông báo — hãy bật lại trong Cài đặt để thử!")
                        } else if (!ActivityNotificationHelper.hasNotificationPermission(context)) {
                            vm.showMessage("Bạn hãy cấp quyền Thông báo cho Latte trong Cài đặt ứng dụng để thấy banner!")
                        } else {
                            vm.showMessage("Thông báo hoạt động mẫu sẽ đến sau 3 giây — bạn có thể về màn hình chính để thử!")
                            vm.scheduleDemoActivityNotification(3000L)
                        }
                    },
                    onChangeDarkTheme = { vm.setDarkThemeOverride(it) },
                    onSignOut = {
                        showSettingsSheet = false
                        viewingProfileUid = null
                        retainedProfileUid = null
                        vm.signOut(context)
                    },
                    onDismiss = { showSettingsSheet = false }
                )
            }
        }
    }
}
