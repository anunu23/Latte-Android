package com.google.samples.latte.ui.components

import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.google.samples.latte.model.MusicSourceType
import com.google.samples.latte.model.SyncPlaybackState
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.ui.theme.GoogleMotion
import com.google.samples.latte.util.TimeFormatters
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlin.math.abs

@Composable
fun GoogleEqualizerBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val transition = rememberInfiniteTransition(label = "eq")
    val bar1 by transition.animateFloat(
        initialValue = 0.25f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.9f, targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(350, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.35f, targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(510, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b3"
    )
    val bar4 by transition.animateFloat(
        initialValue = 0.75f, targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(460, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b4"
    )
    val heights = if (isPlaying) listOf(bar1, bar2, bar3, bar4) else listOf(0.25f, 0.25f, 0.25f, 0.25f)

    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        heights.forEach { ratio ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((16 * ratio).dp)
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
    }
}

@Composable
fun UserAvatar(
    user: UserProfile,
    size: Dp = 44.dp,
    showOnlineBadge: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.size(size)) {
        AsyncImage(
            model = user.avatarUrl.ifBlank { "https://i.pravatar.cc/200?u=${user.uid}" },
            contentDescription = user.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
        )
        if (showOnlineBadge && user.isOnline) {
            Box(
                modifier = Modifier
                    .size(size * 0.28f)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(Color(0xFF1E8E3E))
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
}

@Composable
fun PairedMusicBoxAvatars(
    host: UserProfile,
    guest: UserProfile?,
    avatarSize: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "mystery_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryContainer = MaterialTheme.colorScheme.tertiaryContainer

    Box(
        modifier = modifier.width(avatarSize * 1.72f).height(avatarSize + 6.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        AsyncImage(
            model = host.avatarUrl.ifBlank { "https://i.pravatar.cc/200?u=${host.uid}" },
            contentDescription = host.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(avatarSize)
                .clip(CircleShape)
                .border(2.dp, MaterialTheme.colorScheme.surfaceContainerLow, CircleShape)
        )
        Box(
            modifier = Modifier
                .offset(x = avatarSize * 0.7f)
                .size(avatarSize)
        ) {
            AnimatedContent(
                targetState = guest,
                transitionSpec = {
                    (scaleIn(animationSpec = GoogleMotion.bouncySpring()) + fadeIn()) togetherWith
                        (scaleOut() + fadeOut())
                },
                label = "guest_or_mystery"
            ) { targetGuest ->
                if (targetGuest == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primaryContainer,
                                        tertiaryContainer
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
                            drawCircle(
                                color = primaryColor,
                                style = Stroke(
                                    width = 3.5f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                )
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.QuestionMark,
                            contentDescription = "Người lạ bí ẩn",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(avatarSize * 0.48f)
                        )
                    }
                } else {
                    AsyncImage(
                        model = targetGuest.avatarUrl.ifBlank {
                            "https://i.pravatar.cc/200?u=${targetGuest.uid}"
                        },
                        contentDescription = targetGuest.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .border(2.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
fun MusicSourceBadge(sourceType: MusicSourceType, modifier: Modifier = Modifier) {
    val isYtMusic = sourceType == MusicSourceType.YOUTUBE_MUSIC
    val bgColor = if (isYtMusic) Color(0xFFFF0033).copy(alpha = 0.14f) else Color(0xFFE62117).copy(alpha = 0.12f)
    val contentColor = if (isYtMusic) Color(0xFFD90429) else Color(0xFFC1121F)

    Surface(color = bgColor, shape = RoundedCornerShape(50), modifier = modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isYtMusic) Icons.Rounded.MusicNote else Icons.Rounded.PlayCircle,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = if (isYtMusic) "YT Music" else "YouTube",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
        }
    }
}

private fun unlockWebViewAudioAutoplay(view: View) {
    if (view is WebView) {
        view.settings.mediaPlaybackRequiresUserGesture = false
        view.settings.javaScriptEnabled = true
        view.settings.domStorageEnabled = true
    } else if (view is ViewGroup) {
        for (i in 0 until view.childCount) {
            unlockWebViewAudioAutoplay(view.getChildAt(i))
        }
    }
}

@Composable
fun GlobalSyncedMusicBar(
    syncState: SyncPlaybackState,
    currentUserUid: String,
    serverClockOffsetMs: Long,
    onTogglePlayPause: (Boolean, Float) -> Unit,
    onSkipNext: () -> Unit,
    onReSyncNow: (Float) -> Unit,
    onCloseRoom: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = syncState.currentTrack ?: return
    val context = LocalContext.current

    val latestSyncState by rememberUpdatedState(syncState)
    val latestOffsetMs by rememberUpdatedState(serverClockOffsetMs)
    val latestOnSkipNext by rememberUpdatedState(onSkipNext)

    var expandedVideo by remember { mutableStateOf(false) }
    var ytPlayerRef by remember { mutableStateOf<YouTubePlayer?>(null) }
    var loadedVideoId by remember { mutableStateOf<String?>(null) }
    var localCurrentSecond by remember { mutableFloatStateOf(syncState.positionSeconds) }
    var embedErrorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(track.videoId, syncState.isPlaying, syncState.lastUpdatedEpochMs) {
        val player = ytPlayerRef ?: return@LaunchedEffect
        val targetPos = syncState.expectedPositionNow(serverClockOffsetMs)

        if (loadedVideoId != track.videoId) {
            loadedVideoId = track.videoId
            embedErrorText = null
            if (syncState.isPlaying) {
                player.loadVideo(track.videoId, targetPos)
            } else {
                player.cueVideo(track.videoId, targetPos)
            }
        } else {
            if (abs(localCurrentSecond - targetPos) > 2.0f) {
                player.seekTo(targetPos)
            }
            if (syncState.isPlaying) player.play() else player.pause()
        }
    }

    val playerView = remember(context) {
        YouTubePlayerView(context).apply {
            enableAutomaticInitialization = false
            enableBackgroundPlayback(true)

            val options = IFramePlayerOptions.Builder()
                .controls(1)
                .rel(0)
                .ivLoadPolicy(3)
                .ccLoadPolicy(0)
                .origin("https://www.youtube.com")
                .build()

            initialize(
                object : AbstractYouTubePlayerListener() {
                    override fun onReady(youTubePlayer: YouTubePlayer) {
                        unlockWebViewAudioAutoplay(this@apply)
                        ytPlayerRef = youTubePlayer
                        val cur = latestSyncState
                        val curTrack = cur.currentTrack ?: return
                        loadedVideoId = curTrack.videoId
                        embedErrorText = null
                        val startSec = cur.expectedPositionNow(latestOffsetMs)
                        if (cur.isPlaying) {
                            youTubePlayer.loadVideo(curTrack.videoId, startSec)
                        } else {
                            youTubePlayer.cueVideo(curTrack.videoId, startSec)
                        }
                    }

                    override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) {
                        localCurrentSecond = second
                    }

                    override fun onStateChange(
                        youTubePlayer: YouTubePlayer,
                        state: PlayerConstants.PlayerState
                    ) {
                        if (state == PlayerConstants.PlayerState.ENDED && latestSyncState.queue.size > 1) {
                            latestOnSkipNext()
                        }
                    }

                    override fun onError(
                        youTubePlayer: YouTubePlayer,
                        error: PlayerConstants.PlayerError
                    ) {
                        embedErrorText = when (error) {
                            PlayerConstants.PlayerError.VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER ->
                                "Bài này bị hãng đĩa chặn phát nhúng ngoài YouTube"
                            PlayerConstants.PlayerError.VIDEO_NOT_FOUND ->
                                "Không tìm thấy video hoặc video riêng tư"
                            else -> "Lỗi tải luồng nhạc ($error)"
                        }
                    }
                },
                true,
                options
            )
            post { unlockWebViewAudioAutoplay(this) }
        }
    }

    DisposableEffect(playerView) {
        onDispose { playerView.release() }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (expandedVideo) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp)
                        .padding(start = 10.dp, end = 10.dp, top = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black)
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = {
                            (playerView.parent as? ViewGroup)?.removeView(playerView)
                            playerView
                        }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expandedVideo = !expandedVideo }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!expandedVideo) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black)
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = {
                                (playerView.parent as? ViewGroup)?.removeView(playerView)
                                playerView
                            }
                        )
                    }
                } else {
                    AsyncImage(
                        model = track.thumbnailUrl,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GoogleEqualizerBars(isPlaying = syncState.isPlaying && embedErrorText == null)
                        Text(
                            text = "${TimeFormatters.formatDurationSeconds(localCurrentSecond)} • ${syncState.queue.size} bài",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        MusicSourceBadge(sourceType = track.sourceType)
                    }
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = embedErrorText ?: (track.artist + " • Chạm để " + if (expandedVideo) "thu gọn" else "mở MV"),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (embedErrorText != null)
                            MaterialTheme.colorScheme.error
                        else
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FilledTonalIconButton(
                    onClick = {
                        val nextPlay = !syncState.isPlaying
                        if (nextPlay) ytPlayerRef?.play() else ytPlayerRef?.pause()
                        onTogglePlayPause(nextPlay, localCurrentSecond)
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (syncState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Phát / Tạm dừng",
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (syncState.queue.size > 1) {
                    IconButton(onClick = onSkipNext, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Bài tiếp theo",
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        val target = syncState.expectedPositionNow(serverClockOffsetMs)
                        ytPlayerRef?.seekTo(target)
                        onReSyncNow(localCurrentSecond)
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = "Đồng bộ thời gian",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(onClick = onCloseRoom, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Đóng trình phát",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (embedErrorText != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Surface(
                        onClick = {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://music.youtube.com/watch?v=${track.videoId}")
                            )
                            context.startActivity(intent)
                        },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Mở trực tiếp trên YT Music",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VideoPlayerDialog(
    videoUrl: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val exoPlayer = remember(videoUrl) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse(videoUrl)))
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Black)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = Color.White)
                    }
                }
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                    factory = { ctx ->
                        PlayerView(ctx).apply { player = exoPlayer }
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
