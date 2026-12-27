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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import com.google.samples.latte.ui.theme.stretchOverscroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.luminance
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
import com.google.samples.latte.ui.screens.ChatInfoModalSheet
import com.google.samples.latte.ui.screens.ChatScreen
import com.google.samples.latte.ui.screens.ChatThemePalette
import com.google.samples.latte.ui.screens.ConnectScreen
import com.google.samples.latte.ui.screens.FeedScreen
import com.google.samples.latte.ui.screens.NotificationsScreen
import com.google.samples.latte.ui.screens.ProfileScreen
import com.google.samples.latte.ui.screens.ProfileSettingsSheet
import com.google.samples.latte.ui.screens.SetupProfileScreen
import androidx.compose.material3.CircularProgressIndicator
import com.google.samples.latte.ui.theme.GoogleWindowTransitions
import com.google.samples.latte.ui.theme.LatteTheme
import com.google.samples.latte.util.DisplayRefreshRateManager
import com.google.samples.latte.util.SearchUtils
import com.google.samples.latte.util.TimeFormatters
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
        (application as? LatteApp)?.let {
            it.isAppInForeground = true
            it.repository.isAppInForeground = true
            it.authRepository.currentUser.value?.uid?.let { uid ->
                it.repository.markUserPresence(uid, true)
            }
        }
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
            it.repository.isAppInForeground = false
            it.repository.activeVisibleConversationId = null
            it.authRepository.currentUser.value?.uid?.let { uid ->
                it.repository.clearAllTypingStatus(uid)
                it.repository.markUserPresence(uid, false)
            }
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
    val pendingSetupUser by vm.pendingSetupUser.collectAsStateWithLifecycle()
    val isCheckingSession by vm.isCheckingSession.collectAsStateWithLifecycle()
    val allUsers by vm.allUsers.collectAsStateWithLifecycle()
    val isSavingSetup by vm.isSavingSetup.collectAsStateWithLifecycle()
    val setupErrorMessage by vm.setupErrorMessage.collectAsStateWithLifecycle()
    val posts by vm.posts.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val messagesByConv by vm.messagesByConv.collectAsStateWithLifecycle()
    val convMetaById by vm.convMetaById.collectAsStateWithLifecycle()
    val sendingMessageIds by vm.sendingMessageIds.collectAsStateWithLifecycle()
    val listeningBoxes by vm.listeningBoxes.collectAsStateWithLifecycle()
    val syncRooms by vm.syncRooms.collectAsStateWithLifecycle()
    val activeSyncState by vm.activeSyncState.collectAsStateWithLifecycle()
    val serverOffsetMs by vm.serverClockOffsetMs.collectAsStateWithLifecycle()
    val isResolvingLink by vm.isResolvingLink.collectAsStateWithLifecycle()
    val isRefreshingFeed by vm.isRefreshingFeed.collectAsStateWithLifecycle()
    val feedRefreshTick by vm.feedRefreshTick.collectAsStateWithLifecycle()
    val isRefreshingChat by vm.isRefreshingChat.collectAsStateWithLifecycle()
    val chatRefreshTick by vm.chatRefreshTick.collectAsStateWithLifecycle()
    val isRefreshingConnect by vm.isRefreshingConnect.collectAsStateWithLifecycle()
    val isRefreshingNotifications by vm.isRefreshingNotifications.collectAsStateWithLifecycle()
    val notificationsRefreshTick by vm.notificationsRefreshTick.collectAsStateWithLifecycle()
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

    val rootStageKey = when {
        isCheckingSession -> "checking"
        currentUser != null -> "home"
        pendingSetupUser != null -> "setup"
        else -> "auth"
    }

    AnimatedContent(
        targetState = rootStageKey,
        transitionSpec = {
            GoogleWindowTransitions.authToHomeTransition(enteringHome = targetState == "home", motion = motion)
        },
        label = "auth_to_home_window"
    ) { stage ->
        val loggedInUser = currentUser
        val setupTarget = pendingSetupUser
        if (stage == "checking") {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Đang đồng bộ tài khoản Latte...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (stage == "setup" && setupTarget != null) {
            Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                        .imePadding()
                ) {
                    SetupProfileScreen(
                        pendingUser = setupTarget,
                        isSaving = isSavingSetup,
                        errorMessage = setupErrorMessage,
                        onCheckUsernameAvailability = { vm.checkUsernameAvailability(it) },
                        onSubmit = { name, uname -> vm.completeProfileSetup(name, uname) },
                        onSignOut = { vm.signOut(context) },
                        onClearError = { vm.clearSetupError() }
                    )
                }
            }
        } else if (loggedInUser == null) {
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
            var showChatInfoSheet by remember { mutableStateOf(false) }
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
            val myFriends = remember(loggedInUser.uid, allUsers, friendshipsByUser, blockedByUser) {
                vm.repository.getFriendsOf(loggedInUser.uid)
                    .distinctBy { it.uid }
                    .sortedBy { SearchUtils.normalizeForSearch(it.displayName) }
            }
            val inDetailChatRoom = currentTab == MainTab.CHAT && activeChatConv != null
            val totalUnreadChats = remember(conversations) { conversations.sumOf { it.unreadCount } }
            val totalUnreadNotifications = remember(notifications) { notifications.count { !it.isRead } }

            LaunchedEffect(currentTab, inDetailChatRoom, activeChatConv?.id, viewingProfileUid) {
                val app = context.applicationContext as? LatteApp
                val conv = activeChatConv
                val visibleConv = if (inDetailChatRoom && viewingProfileUid == null) conv?.id else null
                app?.visibleConversationId = visibleConv
                app?.repository?.isAppInForeground = app?.isAppInForeground ?: true
                app?.repository?.activeVisibleConversationId = visibleConv
                app?.isViewingNotificationsTab = currentTab == MainTab.NOTIFICATIONS && viewingProfileUid == null
                if (visibleConv != null && conv != null) {
                    MessageNotificationHelper.cancelForConversation(context, conv.id)
                    vm.repository.markConversationRead(conv.id)
                }
                if (inDetailChatRoom && conv != null && activeSyncState == null) {
                    val room = syncRooms[conv.syncRoomId]
                    if (room?.sessionActive == true &&
                        room.currentTrack != null &&
                        room.listenerProfiles.any { it.uid == loggedInUser.uid }
                    ) {
                        vm.repository.joinSyncRoom(
                            roomId = conv.syncRoomId,
                            roomLabel = "Trò chuyện • ${conv.partner.displayName}",
                            user = loggedInUser,
                            initialTrack = room.currentTrack
                        )
                    }
                }
            }

            // Tự động kiểm tra hết hạn 2 phút cho mọi lời mời nghe nhạc đang chờ
            val hasPendingListenInvite = remember(syncRooms, messagesByConv) {
                syncRooms.values.any { !it.pendingInviteId.isNullOrBlank() } ||
                    messagesByConv.values.any { list -> list.any { !it.inviteId.isNullOrBlank() && it.inviteStatus == "PENDING" } }
            }
            LaunchedEffect(hasPendingListenInvite) {
                while (hasPendingListenInvite) {
                    vm.checkAndExpireListenInvites()
                    delay(1000L)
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

            // Điều hướng chuyển Tab mượt bằng cả vuốt ngang màn hình (HorizontalPager) lẫn nhấn thanh dưới
            val haptics = LocalHapticFeedback.current
            val tabScope = rememberCoroutineScope()
            var tabAnimJob by remember { mutableStateOf<Job?>(null) }
            val pagerState = rememberPagerState(
                initialPage = currentTab.ordinal,
                pageCount = { MainTab.entries.size }
            )

            // Đồng bộ currentTab ngay khi người dùng vuốt ngang sang trang khác
            LaunchedEffect(pagerState.currentPage) {
                val swipedTab = MainTab.entries.getOrNull(pagerState.currentPage) ?: return@LaunchedEffect
                if (swipedTab != currentTab) {
                    currentTab = swipedTab
                }
            }

            val switchToTab: (MainTab) -> Unit = { target ->
                currentTab = target
                if (pagerState.currentPage != target.ordinal || pagerState.isScrollInProgress) {
                    tabAnimJob?.cancel()
                    tabAnimJob = tabScope.launch(start = CoroutineStart.UNDISPATCHED) {
                        pagerState.animateScrollToPage(
                            page = target.ordinal,
                            animationSpec = motion.tabTransitionSpec()
                        )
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
                    val topColorScheme = MaterialTheme.colorScheme
                    val topIsDark = topColorScheme.surface.luminance() < 0.5f
                    val activeDetailTheme = if (inDetailChatRoom && activeChatConv != null) {
                        val h = convMetaById[activeChatConv.id]?.themeColorHex ?: activeChatConv.themeColorHex
                        remember(h, topIsDark, topColorScheme) {
                            ChatThemePalette.resolveTheme(
                                hex = h,
                                isDark = topIsDark,
                                defaultAccent = topColorScheme.primary,
                                defaultOnAccent = topColorScheme.onPrimary,
                                defaultSurface = topColorScheme.surface,
                                defaultSurfaceLow = topColorScheme.surfaceContainerLow,
                                defaultSurfaceHigh = topColorScheme.surfaceContainerHigh,
                                defaultPrimaryContainer = topColorScheme.primaryContainer
                            )
                        }
                    } else null
                    val animatedTopBarColor by animateColorAsState(
                        targetValue = activeDetailTheme?.topBarColor ?: topColorScheme.surface,
                        animationSpec = tween(durationMillis = 240),
                        label = "chat_topbar_theme_color"
                    )
                    Surface(
                        color = animatedTopBarColor,
                        tonalElevation = if (inDetailChatRoom && activeDetailTheme?.isDefault == true) 2.dp else 0.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AnimatedContent(
                                targetState = if (inDetailChatRoom) activeChatConv else null,
                                contentKey = { it?.id },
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
                                        val detailMeta = convMetaById[detailConv.id]
                                        val detailAccent = ChatThemePalette.accentColor(detailMeta?.themeColorHex ?: detailConv.themeColorHex, MaterialTheme.colorScheme.primary)
                                        val detailTitle = detailConv.displayTitle(detailMeta)
                                        val partnerFresh = if (detailConv.isGroup) detailConv.partner else {
                                            allUsers.find { it.uid == detailConv.partner.uid } ?: detailConv.partner
                                        }
                                        val typingOtherCount = detailMeta?.typingByUid?.count { (u, isT) -> isT && u != loggedInUser.uid } ?: 0
                                        val detailSubtitle = when {
                                            typingOtherCount > 1 -> "$typingOtherCount người đang nhập..."
                                            typingOtherCount == 1 -> "Đang nhập..."
                                            detailConv.isGroup -> {
                                                val mUids = (detailMeta?.memberUids.orEmpty() + detailConv.memberUids + loggedInUser.uid).filter { it.isNotBlank() }.distinct()
                                                val onlineCnt = mUids.count { uid -> uid == loggedInUser.uid || allUsers.find { it.uid == uid }?.isOnline == true }
                                                "${mUids.size} thành viên • $onlineCnt online"
                                            }
                                            partnerFresh.isOnline -> "Đang hoạt động"
                                            else -> TimeFormatters.lastSeenVi(partnerFresh.lastSeenEpochMs, serverOffsetMs)
                                        }
                                        val chatPartnerAvatarBounds = rememberBoundsHolder()
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable {
                                                    if (detailConv.isGroup) showChatInfoSheet = true
                                                    else openProfile(partnerFresh, chatPartnerAvatarBounds.rect)
                                                }
                                                .padding(horizontal = 4.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (detailConv.isGroup) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = detailAccent.copy(alpha = 0.16f),
                                                    modifier = Modifier.size(40.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(Icons.Rounded.Groups, contentDescription = detailTitle, tint = detailAccent, modifier = Modifier.size(22.dp))
                                                    }
                                                }
                                            } else {
                                                UserAvatar(
                                                    user = partnerFresh,
                                                    size = 40.dp,
                                                    showOnlineBadge = true,
                                                    modifier = Modifier.captureBounds(chatPartnerAvatarBounds)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = detailTitle,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = detailSubtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (typingOtherCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = detailAccent,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        IconButton(onClick = { showChatInfoSheet = true }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Tune,
                                                contentDescription = "Tuỳ chỉnh hội thoại",
                                                tint = detailAccent
                                            )
                                        }
                                        FilledTonalButton(
                                            onClick = { openChatMusicSheetTrigger = true },
                                            shape = RoundedCornerShape(50),
                                            colors = if (activeDetailTheme != null && !activeDetailTheme.isDefault) {
                                                ButtonDefaults.filledTonalButtonColors(
                                                    containerColor = detailAccent.copy(alpha = if (topIsDark) 0.26f else 0.16f),
                                                    contentColor = detailAccent
                                                )
                                            } else {
                                                ButtonDefaults.filledTonalButtonColors()
                                            },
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
                    // Vuốt ngang chuyển qua lại cả 4 tab ở 120Hz (giữ sống các tab để không mất vị trí cuộn)
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = MainTab.entries.size - 1,
                        userScrollEnabled = !inDetailChatRoom && viewingProfileUid == null && !showSettingsSheet,
                        modifier = Modifier
                            .fillMaxSize()
                            .stretchOverscroll(Orientation.Horizontal)
                    ) { pageIndex ->
                        when (MainTab.entries[pageIndex]) {
                            MainTab.FEED -> {
                            FeedScreen(
                                currentUser = loggedInUser,
                                posts = posts,
                                allUsers = allUsers,
                                conversations = conversations,
                                isResolvingLink = isResolvingLink,
                                onCreatePost = { text, imgs, yt -> vm.publishPost(text, imgs, yt) },
                                onToggleLike = { postId -> vm.toggleLike(postId) },
                                onDeletePost = { postId -> vm.deletePost(postId) },
                                onAddComment = { postId, text, parentId, replyTo, replyToUid ->
                                    vm.commentOnPost(postId, text, parentId, replyTo, replyToUid)
                                },
                                onDeleteComment = { postId, commentId ->
                                    vm.deleteComment(postId, commentId)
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
                            MainTab.CHAT -> {
                            ChatScreen(
                                currentUser = loggedInUser,
                                allUsers = allUsers,
                                friendUsers = myFriends,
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
                                onSendMessage = { convId, type, text, mediaUrl, sEmoji, sLabel, track, replyTo ->
                                    vm.sendChatMessage(
                                        convId = convId,
                                        type = type,
                                        text = text,
                                        mediaUrl = mediaUrl,
                                        stickerEmoji = sEmoji,
                                        stickerLabel = sLabel,
                                        track = track,
                                        replyToMessage = replyTo
                                    )
                                },
                                onToggleReaction = { convId, msgId, emoji ->
                                    vm.repository.toggleMessageReaction(convId, msgId, loggedInUser.uid, emoji)
                                },
                                onSendKeyboardMedia = { convId, uri, mimeHint, replyTo, releasePerm ->
                                    vm.sendKeyboardMediaMessage(
                                        context = context,
                                        convId = convId,
                                        uri = uri,
                                        mimeHint = mimeHint,
                                        replyToMessage = replyTo,
                                        releasePermission = releasePerm
                                    )
                                },
                                onRecallMessage = { convId, msgId ->
                                    vm.recallMessage(convId, msgId)
                                },
                                onDeleteConversation = { conv ->
                                    MessageNotificationHelper.cancelForConversation(context, conv.id)
                                    if (activeChatConvId == conv.id) activeChatConvId = null
                                    vm.deleteConversation(conv)
                                },
                                onCreateGroup = { gName, members ->
                                    vm.createGroupConversation(gName, members) { created ->
                                        activeChatConvId = created.id
                                    }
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
                                onJoinConversationSync = { conv, _ ->
                                    val room = syncRooms[conv.syncRoomId]
                                    if (room?.sessionActive == true && room.currentTrack != null) {
                                        vm.repository.joinSyncRoom(
                                            roomId = conv.syncRoomId,
                                            roomLabel = "Nghe chung • ${conv.partner.displayName}",
                                            user = loggedInUser,
                                            initialTrack = room.currentTrack,
                                            roomType = "CHAT_SHARED"
                                        )
                                    }
                                },
                                serverClockOffsetMs = serverOffsetMs,
                                onAcceptListenInvite = { conv, inviteId ->
                                    vm.acceptListenInvite(conv, inviteId)
                                },
                                onDeclineListenInvite = { conv, inviteId ->
                                    vm.declineListenInvite(conv, inviteId)
                                },
                                onCancelListenInvite = { conv, inviteId ->
                                    vm.cancelListenInvite(conv, inviteId)
                                },
                                onExpireListenInvite = { _, _ ->
                                    vm.checkAndExpireListenInvites()
                                },
                                convMetaById = convMetaById,
                                sendingMessageIds = sendingMessageIds,
                                onTypingChanged = { convId, isTyping ->
                                    vm.setTypingStatus(convId, isTyping)
                                },
                                isCoveredByOverlay = viewingProfileUid != null || showSettingsSheet || showChatInfoSheet,
                                isRefreshingConversations = isRefreshingChat,
                                refreshTick = chatRefreshTick,
                                onRefreshConversations = { vm.refreshConversations() },
                                bottomBarInset = overlayBottomBarInset
                            )
                            }
                            MainTab.CONNECT -> {
                            ConnectScreen(
                                currentUser = loggedInUser,
                                allUsers = allUsers,
                                friendshipsByUser = friendshipsByUser,
                                blockedByUser = blockedByUser,
                                outgoingFriendRequests = outgoingFriendRequests,
                                incomingFriendRequests = incomingFriendRequests,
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
                                                    roomType = "CHAT_SHARED",
                                                    sessionActive = true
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
                                onOpenUserProfile = { target, origin -> openProfile(target, origin) },
                                onSendFriendRequest = { target -> vm.sendFriendRequest(target) },
                                onCancelFriendRequest = { target -> vm.cancelFriendRequest(target) },
                                onAcceptFriendRequest = { requester ->
                                    ActivityNotificationHelper.cancelByRequester(context, notifications, requester.uid)
                                    vm.acceptFriendRequest(requester)
                                },
                                isRefreshingBoxes = isRefreshingConnect,
                                onRefreshBoxes = { vm.refreshListeningBoxes() },
                                bottomBarInset = overlayBottomBarInset
                            )
                            }
                            MainTab.NOTIFICATIONS -> {
                            NotificationsScreen(
                                currentUser = loggedInUser,
                                notifications = notifications,
                                allPosts = posts,
                                allUsers = allUsers,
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
                                onDeletePost = { postId -> vm.deletePost(postId) },
                                onAddComment = { postId, text, parentId, replyTo, replyToUid ->
                                    vm.commentOnPost(postId, text, parentId, replyTo, replyToUid)
                                },
                                onDeleteComment = { postId, commentId ->
                                    vm.deleteComment(postId, commentId)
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
                                isRefreshingNotifications = isRefreshingNotifications,
                                refreshTick = notificationsRefreshTick,
                                onRefreshNotifications = { vm.refreshNotifications() },
                                bottomBarInset = overlayBottomBarInset
                            )
                            }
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
            val activeProfileUser = remember(activeProfileUid, loggedInUser, allUsers, posts, conversations, listeningBoxes, friendshipsByUser) {
                activeProfileUid?.let { uid ->
                    if (uid == loggedInUser.uid) loggedInUser else vm.resolveUserProfile(uid)
                }
            }
            val activeProfileFriends = remember(activeProfileUser?.uid, allUsers, friendshipsByUser, blockedByUser, loggedInUser, posts, conversations) {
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
                        allUsers = allUsers,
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
                        onUpdateProfile = { name, username, bio, hometown, birthDate, hobbies, avatarUrl, coverUrl ->
                            vm.updateProfile(name, username, bio, hometown, birthDate, hobbies, avatarUrl, coverUrl)
                        },
                        onCheckUsernameAvailability = { vm.checkUsernameAvailability(it) },
                        onToggleLike = { postId -> vm.toggleLike(postId) },
                        onDeletePost = { postId -> vm.deletePost(postId) },
                        onAddComment = { postId, text, parentId, replyTo, replyToUid ->
                            vm.commentOnPost(postId, text, parentId, replyTo, replyToUid)
                        },
                        onDeleteComment = { postId, commentId ->
                            vm.deleteComment(postId, commentId)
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

            if (showChatInfoSheet && activeChatConv != null) {
                ChatInfoModalSheet(
                    conversation = activeChatConv,
                    meta = convMetaById[activeChatConv.id],
                    currentUser = loggedInUser,
                    allUsers = allUsers,
                    friendUsers = myFriends,
                    serverClockOffsetMs = serverOffsetMs,
                    onOpenProfile = { target -> openProfile(target, null) },
                    onRenameGroup = { newName -> vm.renameGroup(activeChatConv.id, newName) },
                    onAddMembers = { members -> vm.addMembersToGroup(activeChatConv.id, members) },
                    onLeaveGroup = {
                        val cId = activeChatConv.id
                        showChatInfoSheet = false
                        activeChatConvId = null
                        vm.leaveGroup(cId)
                    },
                    onSetNickname = { targetUid, targetDisplayName, nickname ->
                        vm.setConversationNickname(activeChatConv.id, targetUid, targetDisplayName, nickname)
                    },
                    onSetThemeColor = { colorHex, colorLabel ->
                        vm.setConversationThemeColor(activeChatConv.id, colorHex, colorLabel)
                    },
                    onDismiss = { showChatInfoSheet = false }
                )
            }

            if (showSettingsSheet) {
                ProfileSettingsSheet(
                    notificationsEnabled = notificationsEnabled,
                    useDynamicColor = useDynamicColor,
                    darkThemeOverride = darkOverride,
                    currentUserUid = loggedInUser.uid,
                    onToggleNotifications = { enabled -> vm.toggleNotifications(enabled) },
                    onToggleDynamicColor = { vm.toggleDynamicColor(it) },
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
