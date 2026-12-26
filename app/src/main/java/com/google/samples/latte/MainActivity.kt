package com.google.samples.latte

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.samples.latte.ui.components.GlobalSyncedMusicBar
import com.google.samples.latte.ui.components.UserAvatar
import com.google.samples.latte.ui.screens.AuthScreen
import com.google.samples.latte.ui.screens.ChatScreen
import com.google.samples.latte.ui.screens.ConnectScreen
import com.google.samples.latte.ui.screens.FeedScreen
import com.google.samples.latte.ui.screens.ProfileSettingsSheet
import com.google.samples.latte.ui.theme.LatteTheme
import com.google.samples.latte.viewmodel.MainViewModel

enum class MainTab(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    FEED("Bảng tin", Icons.Rounded.DynamicFeed, Icons.Outlined.DynamicFeed),
    CHAT("Trò chuyện", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    CONNECT("Kết nối", Icons.Rounded.GridView, Icons.Outlined.GridView)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val dynamicColor by vm.useDynamicColor.collectAsStateWithLifecycle()
            val darkOverride by vm.darkThemeOverride.collectAsStateWithLifecycle()

            LatteTheme(
                darkThemeOverride = darkOverride,
                dynamicColor = dynamicColor
            ) {
                LatteAppRoot(vm = vm)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LatteAppRoot(vm: MainViewModel) {
    val context = LocalContext.current
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val posts by vm.posts.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val messagesByConv by vm.messagesByConv.collectAsStateWithLifecycle()
    val listeningBoxes by vm.listeningBoxes.collectAsStateWithLifecycle()
    val syncRooms by vm.syncRooms.collectAsStateWithLifecycle()
    val activeSyncState by vm.activeSyncState.collectAsStateWithLifecycle()
    val serverOffsetMs by vm.serverClockOffsetMs.collectAsStateWithLifecycle()
    val isResolvingLink by vm.isResolvingLink.collectAsStateWithLifecycle()
    val snackbarMsg by vm.snackbarMessage.collectAsStateWithLifecycle()
    val useDynamicColor by vm.useDynamicColor.collectAsStateWithLifecycle()
    val darkOverride by vm.darkThemeOverride.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMsg) {
        snackbarMsg?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearSnackbar()
        }
    }

    val loggedInUser = currentUser
    if (loggedInUser == null) {
        Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                AuthScreen(
                    onGoogleSignInClick = { activityCtx -> vm.signInWithGoogle(activityCtx) },
                    onDemoGmailSignIn = { name, email -> vm.signInDemoGmail(name, email) }
                )
            }
        }
        return
    }

    var currentTab by rememberSaveable { mutableStateOf(MainTab.FEED) }
    var activeChatConvId by rememberSaveable { mutableStateOf<String?>(null) }
    var showProfileSheet by remember { mutableStateOf(false) }

    val totalUnreadChats = remember(conversations) { conversations.sumOf { it.unreadCount } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            // Ẩn TopBar tổng khi đang ở sâu trong phòng chat chi tiết để ưu tiên diện tích nhắn tin
            if (!(currentTab == MainTab.CHAT && activeChatConvId != null)) {
                CenterAlignedTopAppBar(
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    navigationIcon = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Headphones,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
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
                        Text(
                            text = currentTab.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    actions = {
                        UserAvatar(
                            user = loggedInUser,
                            size = 36.dp,
                            showOnlineBadge = true,
                            modifier = Modifier
                                .padding(end = 14.dp)
                                .clickable { showProfileSheet = true }
                        )
                    }
                )
            }
        },
        bottomBar = {
            Column {
                // Thanh Mini-Player Đồng Bộ Nhạc Thời Gian Thực nổi xuyên suốt 3 tab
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
                        onSkipNext = {
                            vm.repository.skipToNextInQueue(syncState.roomId, loggedInUser.uid)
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
                            vm.repository.leaveActiveSyncRoom(loggedInUser.uid)
                        }
                    )
                }

                // Thanh Điều Hướng Material 3 chuẩn Google Apps
                NavigationBar {
                    MainTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                currentTab = tab
                                if (tab != MainTab.CHAT) activeChatConvId = null
                            },
                            icon = {
                                if (tab == MainTab.CHAT && totalUnreadChats > 0) {
                                    BadgedBox(
                                        badge = { Badge { Text(totalUnreadChats.toString()) } }
                                    ) {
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
                            },
                            label = { Text(tab.title) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedContent(
                targetState = currentTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "main_tab_switch"
            ) { targetTab ->
                when (targetTab) {
                    MainTab.FEED -> FeedScreen(
                        currentUser = loggedInUser,
                        posts = posts,
                        conversations = conversations,
                        isResolvingLink = isResolvingLink,
                        onCreatePost = { text, imgs, yt -> vm.publishPost(text, imgs, yt) },
                        onToggleLike = { postId -> vm.toggleLike(postId) },
                        onAddComment = { postId, text -> vm.commentOnPost(postId, text) },
                        onShareToChat = { postId, conv, summary, track ->
                            vm.sharePostToChat(postId, conv, summary, track)
                        },
                        onIncrementExternalShare = { postId ->
                            vm.repository.incrementShareCount(postId)
                        },
                        onPlayAttachedTrack = { track ->
                            vm.playTrackQuickly(track, "Bảng tin • ${track.artist}")
                        }
                    )

                    MainTab.CHAT -> ChatScreen(
                        currentUser = loggedInUser,
                        conversations = conversations,
                        messagesByConv = messagesByConv,
                        syncRooms = syncRooms,
                        activeConversationId = activeChatConvId,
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
                        onJoinConversationSync = { conv ->
                            val existingTrack = syncRooms[conv.syncRoomId]?.currentTrack
                            vm.repository.joinSyncRoom(
                                roomId = conv.syncRoomId,
                                roomLabel = "Trò chuyện • ${conv.partner.displayName}",
                                user = loggedInUser,
                                initialTrack = existingTrack
                            )
                        }
                    )

                    MainTab.CONNECT -> ConnectScreen(
                        currentUser = loggedInUser,
                        listeningBoxes = listeningBoxes,
                        isResolvingLink = isResolvingLink,
                        onCreateBox = { url, vibe, note, onCreated ->
                            vm.createNewListeningBox(url, vibe, note, onCreated)
                        },
                        onEnterBox = { box ->
                            vm.repository.enterListeningBox(box.id, loggedInUser)
                        },
                        onLeaveBox = { box ->
                            vm.repository.leaveListeningBox(box.id, loggedInUser.uid)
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
                            currentTab = MainTab.CHAT
                            activeChatConvId = conv.id
                        }
                    )
                }
            }
        }
    }

    if (showProfileSheet) {
        ProfileSettingsSheet(
            user = loggedInUser,
            useDynamicColor = useDynamicColor,
            darkThemeOverride = darkOverride,
            onToggleDynamicColor = { vm.toggleDynamicColor(it) },
            onChangeDarkTheme = { vm.setDarkThemeOverride(it) },
            onSignOut = {
                showProfileSheet = false
                vm.signOut(context)
            },
            onDismiss = { showProfileSheet = false }
        )
    }
}
