package com.google.samples.latte.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QuestionMark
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
import androidx.compose.ui.graphics.compositeOver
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
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.google.samples.latte.model.MusicSourceType
import com.google.samples.latte.model.MusicTrack
import com.google.samples.latte.model.SyncPlaybackState
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.ui.theme.GoogleMotion
import com.google.samples.latte.util.SharedAudioCloudSync
import com.google.samples.latte.util.TimeFormatters
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlinx.coroutines.delay

@Composable
fun GoogleEqualizerBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val transition = rememberInfiniteTransition(label = "eq")
    val bar1 by transition.animateFloat(
        initialValue = 0.42f, targetValue = 0.96f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.92f, targetValue = 0.38f,
        animationSpec = infiniteRepeatable(tween(360, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.50f, targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b3"
    )
    val bar4 by transition.animateFloat(
        initialValue = 0.80f, targetValue = 0.44f,
        animationSpec = infiniteRepeatable(tween(440, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "b4"
    )
    val heights = if (isPlaying) listOf(bar1, bar2, bar3, bar4) else listOf(0.36f, 0.36f, 0.36f, 0.36f)

    Row(
        modifier = modifier.height(12.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        heights.forEach { ratio ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((12f * ratio.coerceIn(0.35f, 1f)).dp)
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
fun MusicSourceBadge(
    sourceType: MusicSourceType,
    audioFormat: String = "",
    modifier: Modifier = Modifier
) {
    val bgColor: Color
    val contentColor: Color
    val icon: androidx.compose.ui.graphics.vector.ImageVector
    val label: String

    when (sourceType) {
        MusicSourceType.YOUTUBE_MUSIC -> {
            bgColor = Color(0xFFFF0033).copy(alpha = 0.14f)
            contentColor = Color(0xFFD90429)
            icon = Icons.Rounded.MusicNote
            label = "YT Music"
        }
        MusicSourceType.YOUTUBE -> {
            bgColor = Color(0xFFE62117).copy(alpha = 0.12f)
            contentColor = Color(0xFFC1121F)
            icon = Icons.Rounded.PlayCircle
            label = "YouTube"
        }
        MusicSourceType.AUDIO_FILE -> {
            bgColor = Color(0xFF00796B).copy(alpha = 0.14f)
            contentColor = Color(0xFF00695C)
            icon = Icons.Rounded.AudioFile
            label = if (audioFormat.isNotBlank()) "Native • $audioFormat" else "Native Audio"
        }
    }

    Surface(color = bgColor, shape = RoundedCornerShape(50), modifier = modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
        }
    }
}

/**
 * Ảnh bìa thông minh cho mọi nguồn nhạc (YouTube, YT Music, hoặc file âm thanh MP3/AAC/OPUS/OGG).
 */
@Composable
fun MusicTrackCover(
    track: MusicTrack,
    modifier: Modifier = Modifier
) {
    var loadFailed by remember(track.videoId, track.thumbnailUrl) { mutableStateOf(false) }

    if (track.isDirectAudio) {
        if (track.thumbnailUrl.isNotBlank() && !loadFailed) {
            AsyncImage(
                model = track.thumbnailUrl,
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                onError = { loadFailed = true },
                modifier = modifier
            )
        } else {
            Box(
                modifier = modifier.background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            Color(0xFF00897B)
                        )
                    )
                ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AudioFile,
                    contentDescription = track.title,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    } else {
        var fallbackStep by remember(track.videoId, track.thumbnailUrl) { mutableStateOf(0) }
        val resolvedUrl = remember(track.videoId, track.thumbnailUrl, fallbackStep) {
            when (fallbackStep) {
                0 -> track.thumbnailUrl.ifBlank { "https://i.ytimg.com/vi/${track.videoId}/mqdefault.jpg" }
                1 -> "https://i.ytimg.com/vi/${track.videoId}/hqdefault.jpg"
                2 -> "https://img.youtube.com/vi/${track.videoId}/0.jpg"
                else -> ""
            }
        }
        Box(
            modifier = modifier.background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.tertiaryContainer
                    )
                )
            ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                modifier = Modifier.size(18.dp)
            )
            if (resolvedUrl.isNotBlank() && track.videoId.isNotBlank()) {
                AsyncImage(
                    model = resolvedUrl,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    onError = {
                        if (fallbackStep < 3) fallbackStep++
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/**
 * WebView chuyên dụng cho phát nhạc YouTube nền (chỉ được khởi tạo khi người dùng phát link YouTube/YT Music).
 */
private class BackgroundAudioWebView(context: Context) : WebView(context) {
    var keepPlayingInBackground: Boolean = true

    override fun onWindowVisibilityChanged(visibility: Int) {
        // Chỉ giữ trạng thái VISIBLE khi WebView đã gắn vào cửa sổ và đang phát nhạc nền
        if (keepPlayingInBackground && isAttachedToWindow && visibility != View.VISIBLE) {
            super.onWindowVisibilityChanged(View.VISIBLE)
        } else {
            super.onWindowVisibilityChanged(visibility)
        }
    }
}

object BackgroundAudioController {
    private var activeWebViewRef: WeakReference<WebView>? = null
    @Volatile
    var isShouldBePlaying: Boolean = false

    fun register(webView: WebView) {
        activeWebViewRef = WeakReference(webView)
    }

    fun unregister(webView: WebView) {
        if (activeWebViewRef?.get() === webView) {
            activeWebViewRef = null
        }
    }

    fun ensureBackgroundAudioAlive() {
        if (!isShouldBePlaying) return
        val wv = activeWebViewRef?.get() ?: return
        wv.post {
            try {
                wv.onResume()
                wv.resumeTimers()
                wv.evaluateJavascript("if (window.latteKeepAlive) window.latteKeepAlive();", null)
            } catch (_: Exception) {
            }
        }
        wv.postDelayed({
            if (!isShouldBePlaying) return@postDelayed
            try {
                wv.onResume()
                wv.resumeTimers()
                wv.evaluateJavascript("if (window.latteKeepAlive) window.latteKeepAlive();", null)
            } catch (_: Exception) {
            }
        }, 450L)
    }
}

private fun buildDirectYouTubeHtml(initialVideoId: String, startSec: Int, autoPlay: Boolean): String {
    val autoPlayFlag = if (autoPlay) 1 else 0
    val desiredJs = if (autoPlay) "true" else "false"
    return """
        <!DOCTYPE html>
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
            <meta name="referrer" content="strict-origin-when-cross-origin">
            <style>
                html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; overflow: hidden; }
                #player { width: 100%; height: 100%; border: 0; }
            </style>
            <script>
                (function() {
                    try {
                        Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
                        Object.defineProperty(document, 'webkitHidden', { get: function() { return false; }, configurable: true });
                        Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
                        Object.defineProperty(document, 'webkitVisibilityState', { get: function() { return 'visible'; }, configurable: true });
                        var blockEvent = function(e) { e.stopImmediatePropagation(); };
                        document.addEventListener('visibilitychange', blockEvent, true);
                        document.addEventListener('webkitvisibilitychange', blockEvent, true);
                        window.addEventListener('pagehide', blockEvent, true);
                        window.addEventListener('freeze', blockEvent, true);
                        window.addEventListener('blur', blockEvent, true);
                    } catch (e) {}
                })();
            </script>
        </head>
        <body>
            <div id="player"></div>
            <script>
                var player = null;
                var isReady = false;
                var progressTimer = null;
                var desiredPlay = $desiredJs;
                var bgResumeAttempts = 0;

                var tag = document.createElement('script');
                tag.src = "https://www.youtube.com/iframe_api";
                var firstScriptTag = document.getElementsByTagName('script')[0];
                firstScriptTag.parentNode.insertBefore(tag, firstScriptTag);

                function onYouTubeIframeAPIReady() {
                    player = new YT.Player('player', {
                        width: '100%',
                        height: '100%',
                        videoId: '$initialVideoId',
                        host: 'https://www.youtube-nocookie.com',
                        playerVars: {
                            'autoplay': $autoPlayFlag,
                            'playsinline': 1,
                            'controls': 0,
                            'rel': 0,
                            'iv_load_policy': 3,
                            'modestbranding': 1,
                            'fs': 0,
                            'start': $startSec,
                            'origin': 'https://www.youtube-nocookie.com'
                        },
                        events: {
                            'onReady': function(event) {
                                isReady = true;
                                event.target.unMute();
                                event.target.setVolume(100);
                                if (desiredPlay) {
                                    event.target.playVideo();
                                }
                                if (window.LatteBridge) window.LatteBridge.onReady();
                                startTimer();
                            },
                            'onStateChange': function(event) {
                                if (event.data === 1) {
                                    bgResumeAttempts = 0;
                                } else if (event.data === 0 && desiredPlay) {
                                    // Tự động phát lại bài hát từ đầu cho đến khi đổi bài khác
                                    player.unMute();
                                    player.seekTo(0, true);
                                    player.playVideo();
                                } else if (event.data === 2 && desiredPlay && bgResumeAttempts < 4) {
                                    bgResumeAttempts++;
                                    setTimeout(function() {
                                        if (desiredPlay && player && player.playVideo) {
                                            player.unMute();
                                            player.playVideo();
                                        }
                                    }, 220);
                                }
                                if (window.LatteBridge) window.LatteBridge.onState(event.data);
                            },
                            'onError': function(event) {
                                if (window.LatteBridge) window.LatteBridge.onError(event.data);
                            }
                        }
                    });
                }

                function startTimer() {
                    if (progressTimer) clearInterval(progressTimer);
                    progressTimer = setInterval(function() {
                        if (isReady && player && player.getCurrentTime) {
                            var t = player.getCurrentTime() || 0;
                            var d = player.getDuration ? (player.getDuration() || 0) : 0;
                            if (window.LatteBridge) window.LatteBridge.onTime(t, d);
                        }
                    }, 400);
                }

                function latteLoadTrack(vid, sec, shouldPlay) {
                    desiredPlay = !!shouldPlay;
                    bgResumeAttempts = 0;
                    if (!isReady || !player) return;
                    player.unMute();
                    player.setVolume(100);
                    if (desiredPlay) {
                        player.loadVideoById({'videoId': vid, 'startSeconds': sec});
                    } else {
                        player.cueVideoById({'videoId': vid, 'startSeconds': sec});
                    }
                }

                function latteSetPlaying(shouldPlay) {
                    desiredPlay = !!shouldPlay;
                    bgResumeAttempts = 0;
                    if (!isReady || !player) return;
                    player.unMute();
                    if (desiredPlay) player.playVideo();
                    else player.pauseVideo();
                }

                function latteSeekTo(sec) {
                    if (!isReady || !player) return;
                    player.seekTo(sec, true);
                }

                window.latteKeepAlive = function() {
                    if (isReady && player && desiredPlay) {
                        var st = player.getPlayerState ? player.getPlayerState() : -1;
                        if (st !== 1 && st !== 3) {
                            player.unMute();
                            player.playVideo();
                        }
                    }
                };
            </script>
        </body>
        </html>
    """.trimIndent()
}

/**
 * Bộ điều phối trình phát kép:
 * - Khi là file/link âm thanh MP3, AAC, M4A, OPUS, OGG -> khởi chạy 100% Native Android Media3 ExoPlayer.
 * - Khi là link YouTube / YT Music -> khởi chạy BackgroundAudioWebView (YouTube IFrame API).
 * Tách riêng 2 nhánh để đảm bảo không bao giờ phát chồng tiếng và giải phóng tài nguyên ngay khi đổi nguồn.
 */
/**
 * Thanh tua nhạc mảnh (4.dp track + nút tròn 12.dp) thay cho Material 3 Slider 1.3 mặc định
 * vốn có thanh 16.dp + tay nắm dọc 44.dp bị cắt/méo khi đặt trong thanh nhạc gọn.
 */
@Composable
private fun SlimMusicSeekBar(
    value: Float,
    maxValue: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.22f)
) {
    val safeMax = maxValue.coerceAtLeast(1f)
    val fraction = (value / safeMax).coerceIn(0f, 1f)
    var barWidthPx by remember { mutableStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var latestSeekValue by remember { mutableFloatStateOf(value.coerceIn(0f, safeMax)) }
    val thumbScale by animateFloatAsState(
        targetValue = if (isDragging) 1.22f else 1f,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "seek_thumb_scale"
    )

    fun posToValue(xPx: Float): Float {
        val pad = 7f
        val usable = (barWidthPx - pad * 2f).coerceAtLeast(1f)
        val f = ((xPx - pad) / usable).coerceIn(0f, 1f)
        return f * safeMax
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
            .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(safeMax) {
                detectTapGestures { offset ->
                    val target = posToValue(offset.x)
                    latestSeekValue = target
                    onValueChange(target)
                    onValueChangeFinished(target)
                }
            }
            .pointerInput(safeMax) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val target = posToValue(offset.x)
                        latestSeekValue = target
                        onValueChange(target)
                    },
                    onDragEnd = {
                        isDragging = false
                        onValueChangeFinished(latestSeekValue)
                    },
                    onDragCancel = {
                        isDragging = false
                        onValueChangeFinished(latestSeekValue)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val target = posToValue(change.position.x)
                        latestSeekValue = target
                        onValueChange(target)
                    }
                )
            }
    ) {
        val trackHeightPx = 4.dp.toPx()
        val thumbRadiusPx = 5.5.dp.toPx() * thumbScale
        val padX = 7.dp.toPx()
        val usableWidth = (size.width - padX * 2f).coerceAtLeast(1f)
        val centerY = size.height / 2f
        val trackTop = centerY - trackHeightPx / 2f
        val corner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)

        // Rãnh nền
        drawRoundRect(
            color = inactiveColor,
            topLeft = Offset(padX, trackTop),
            size = Size(usableWidth, trackHeightPx),
            cornerRadius = corner
        )

        // Phần đã phát
        val activeWidth = (usableWidth * fraction).coerceIn(0f, usableWidth)
        if (activeWidth > 0f) {
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(padX, trackTop),
                size = Size(activeWidth, trackHeightPx),
                cornerRadius = corner
            )
        }

        // Nút tròn kéo tua
        drawCircle(
            color = activeColor,
            radius = thumbRadiusPx,
            center = Offset(padX + activeWidth, centerY)
        )
    }
}

@Composable
fun GlobalSyncedMusicBar(
    syncState: SyncPlaybackState,
    currentUserUid: String,
    serverClockOffsetMs: Long,
    onTogglePlayPause: (Boolean, Float) -> Unit,
    onReSyncNow: (Float) -> Unit,
    onCloseRoom: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = syncState.currentTrack ?: return
    if (track.isDirectAudio) {
        NativeExoPlayerMusicBar(
            syncState = syncState,
            track = track,
            serverClockOffsetMs = serverClockOffsetMs,
            onTogglePlayPause = onTogglePlayPause,
            onReSyncNow = onReSyncNow,
            onCloseRoom = onCloseRoom,
            modifier = modifier
        )
    } else {
        YouTubeWebViewMusicBar(
            syncState = syncState,
            track = track,
            serverClockOffsetMs = serverClockOffsetMs,
            onTogglePlayPause = onTogglePlayPause,
            onReSyncNow = onReSyncNow,
            onCloseRoom = onCloseRoom,
            modifier = modifier
        )
    }
}

/**
 * Trình phát 100% Native bằng Android Media3 ExoPlayer cho MP3 / AAC / M4A / OPUS / OGG.
 * Hỗ trợ chạy nền & khóa màn hình ổn định tuyệt đối nhờ AudioFocus + WAKE_MODE_NETWORK + MusicPlaybackService.
 */
@Composable
private fun NativeExoPlayerMusicBar(
    syncState: SyncPlaybackState,
    track: MusicTrack,
    serverClockOffsetMs: Long,
    onTogglePlayPause: (Boolean, Float) -> Unit,
    onReSyncNow: (Float) -> Unit,
    onCloseRoom: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var loadedAudioUrl by remember { mutableStateOf("") }
    var localCurrentSecond by remember { mutableFloatStateOf(syncState.positionSeconds) }
    var totalDurationSecond by remember { mutableFloatStateOf(0f) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubTargetSecond by remember { mutableFloatStateOf(0f) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var loadingAudioText by remember { mutableStateOf<String?>(null) }
    var isPreparingMedia by remember { mutableStateOf(false) }
    val latestSyncState by rememberUpdatedState(syncState)
    val latestOffsetMs by rememberUpdatedState(serverClockOffsetMs)

    val exoPlayer = remember(context) {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        ExoPlayer.Builder(context)
            .setAudioAttributes(audioAttributes, true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply {
                // Tự động phát lại bài hiện tại cho đến khi đổi bài khác
                repeatMode = Player.REPEAT_MODE_ONE
            }
    }

    DisposableEffect(exoPlayer) {
        BackgroundAudioController.isShouldBePlaying = false
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    errorText = null
                    val durMs = exoPlayer.duration
                    if (durMs > 0L && durMs != C.TIME_UNSET) {
                        totalDurationSecond = durMs / 1000f
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                errorText = "Không thể phát tệp ${track.audioFormat.ifBlank { "âm thanh" }} (${error.errorCodeName})"
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(track.originalUrl, syncState.isPlaying, syncState.lastUpdatedEpochMs) {
        val currentTrackUrl = track.originalUrl
        if (loadedAudioUrl != currentTrackUrl) {
            loadedAudioUrl = currentTrackUrl
            localCurrentSecond = syncState.expectedPositionNow(serverClockOffsetMs)
            totalDurationSecond = 0f
            errorText = null
            isPreparingMedia = true
            loadingAudioText = if (SharedAudioCloudSync.isSharedAudioUri(currentTrackUrl)) {
                "Đang tải tệp nhạc đồng bộ..."
            } else {
                null
            }
            val resolvedRes = SharedAudioCloudSync.resolvePlayableUri(
                context = context,
                rawUrl = currentTrackUrl,
                onProgress = { pct ->
                    if (loadedAudioUrl == currentTrackUrl) {
                        loadingAudioText = "Đang tải tệp nhạc ($pct%)..."
                    }
                }
            )
            if (loadedAudioUrl != currentTrackUrl) return@LaunchedEffect
            loadingAudioText = null
            isPreparingMedia = false
            resolvedRes.onSuccess { playableUri ->
                val freshSync = latestSyncState
                val freshTargetSec = freshSync.expectedPositionNow(latestOffsetMs)
                localCurrentSecond = freshTargetSec
                exoPlayer.setMediaItem(MediaItem.fromUri(playableUri))
                exoPlayer.prepare()
                if (freshTargetSec > 0.5f) {
                    exoPlayer.seekTo((freshTargetSec * 1000f).toLong())
                }
                exoPlayer.playWhenReady = freshSync.isPlaying
            }.onFailure { err ->
                errorText = err.message ?: "Không tải được tệp nhạc đồng bộ"
            }
        } else if (!isPreparingMedia) {
            val targetPosSec = syncState.expectedPositionNow(serverClockOffsetMs)
            val currentPosSec = exoPlayer.currentPosition / 1000f
            if (!isScrubbing && abs(currentPosSec - targetPosSec) > 2.2f) {
                exoPlayer.seekTo((targetPosSec * 1000f).toLong())
            }
            exoPlayer.playWhenReady = syncState.isPlaying
        }
    }

    LaunchedEffect(exoPlayer, syncState.isPlaying, isScrubbing) {
        while (true) {
            if (!isScrubbing) {
                val posMs = exoPlayer.currentPosition
                if (posMs >= 0L) {
                    localCurrentSecond = posMs / 1000f
                }
                val durMs = exoPlayer.duration
                if (durMs > 0L && durMs != C.TIME_UNSET) {
                    totalDurationSecond = durMs / 1000f
                }
            }
            delay(350L)
        }
    }

    val displaySec = if (isScrubbing) scrubTargetSecond else localCurrentSecond
    val maxSec = totalDurationSecond.coerceAtLeast(displaySec + 1f)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f).compositeOver(MaterialTheme.colorScheme.surface)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MusicTrackCover(
                    track = track,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                )

                Spacer(modifier = Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        GoogleEqualizerBars(isPlaying = syncState.isPlaying && errorText == null && loadingAudioText == null)
                        val timeText = if (totalDurationSecond > 0f) {
                            "${TimeFormatters.formatDurationSeconds(displaySec)} / ${TimeFormatters.formatDurationSeconds(totalDurationSecond)}"
                        } else {
                            TimeFormatters.formatDurationSeconds(displaySec)
                        }
                        Text(
                            text = errorText ?: loadingAudioText ?: "$timeText • ${track.artist}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (errorText != null)
                                MaterialTheme.colorScheme.error
                            else
                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                FilledTonalIconButton(
                    onClick = {
                        val nextPlay = !syncState.isPlaying
                        exoPlayer.playWhenReady = nextPlay
                        onTogglePlayPause(nextPlay, localCurrentSecond)
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (syncState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Phát / Tạm dừng",
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = onCloseRoom,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Đóng trình phát",
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            SlimMusicSeekBar(
                value = displaySec.coerceIn(0f, maxSec),
                maxValue = maxSec,
                onValueChange = { value ->
                    isScrubbing = true
                    scrubTargetSecond = value
                },
                onValueChangeFinished = { target ->
                    localCurrentSecond = target
                    isScrubbing = false
                    exoPlayer.seekTo((target * 1000f).toLong())
                    onReSyncNow(target)
                }
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YouTubeWebViewMusicBar(
    syncState: SyncPlaybackState,
    track: MusicTrack,
    serverClockOffsetMs: Long,
    onTogglePlayPause: (Boolean, Float) -> Unit,
    onReSyncNow: (Float) -> Unit,
    onCloseRoom: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val latestSyncState by rememberUpdatedState(syncState)
    val latestOffsetMs by rememberUpdatedState(serverClockOffsetMs)

    var isPlayerReady by remember { mutableStateOf(false) }
    var loadedVideoId by remember { mutableStateOf(track.videoId) }
    var localCurrentSecond by remember { mutableFloatStateOf(syncState.positionSeconds) }
    var totalDurationSecond by remember { mutableFloatStateOf(0f) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubTargetSecond by remember { mutableFloatStateOf(0f) }
    var embedErrorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(syncState.isPlaying) {
        BackgroundAudioController.isShouldBePlaying = syncState.isPlaying
    }

    val webView = remember(context) {
        BackgroundAudioWebView(context).apply {
            keepPlayingInBackground = true
            setBackgroundColor(AndroidColor.BLACK)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                cacheMode = WebSettings.LOAD_DEFAULT
                loadsImagesAutomatically = true
                userAgentString =
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36"
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val host = request?.url?.host.orEmpty()
                    return !(host.contains("youtube.com") || host.contains("youtube-nocookie.com") || host.contains("googlevideo.com"))
                }
            }

            addJavascriptInterface(
                object {
                    @JavascriptInterface
                    fun onReady() {
                        post {
                            isPlayerReady = true
                            embedErrorText = null
                            val cur = latestSyncState
                            val curTrack = cur.currentTrack ?: return@post
                            val targetSec = cur.expectedPositionNow(latestOffsetMs)
                            BackgroundAudioController.isShouldBePlaying = cur.isPlaying
                            if (curTrack.videoId != loadedVideoId) {
                                // Chỉ nạp lại nếu người dùng đã đổi sang bài khác trong lúc WebView đang khởi tạo
                                loadedVideoId = curTrack.videoId
                                localCurrentSecond = targetSec
                                evaluateJavascript(
                                    "latteLoadTrack('${curTrack.videoId}', $targetSec, ${cur.isPlaying});",
                                    null
                                )
                            } else if (!cur.isPlaying) {
                                evaluateJavascript("latteSetPlaying(false);", null)
                            } else {
                                evaluateJavascript("latteSetPlaying(true);", null)
                            }
                        }
                    }

                    @JavascriptInterface
                    fun onTime(sec: Float, duration: Float) {
                        if (!sec.isNaN() && sec >= 0f) {
                            post {
                                if (!isScrubbing) {
                                    localCurrentSecond = sec
                                }
                                if (!duration.isNaN() && duration > 0f) {
                                    totalDurationSecond = duration
                                }
                            }
                        }
                    }

                    @JavascriptInterface
                    fun onState(code: Int) {
                        post {
                            when (code) {
                                1 -> embedErrorText = null
                                0 -> if (latestSyncState.isPlaying) {
                                    // Đang tự động phát lại từ 0s
                                    localCurrentSecond = 0f
                                }
                            }
                        }
                    }

                    @JavascriptInterface
                    fun onError(errCode: Int) {
                        post {
                            embedErrorText = when (errCode) {
                                101, 150, 152, 153 -> "Chủ bản quyền tắt nhúng • Chạm ↗ mở YT Music"
                                100 -> "Không tìm thấy video hoặc video riêng tư"
                                else -> "Lỗi tải luồng nhạc ($errCode)"
                            }
                        }
                    }
                },
                "LatteBridge"
            )

            val initStart = syncState.expectedPositionNow(serverClockOffsetMs).toInt().coerceAtLeast(0)
            val html = buildDirectYouTubeHtml(
                initialVideoId = track.videoId,
                startSec = initStart,
                autoPlay = syncState.isPlaying
            )
            loadDataWithBaseURL(
                "https://www.youtube-nocookie.com",
                html,
                "text/html",
                "UTF-8",
                null
            )
        }
    }

    DisposableEffect(webView) {
        BackgroundAudioController.register(webView)
        onDispose {
            BackgroundAudioController.isShouldBePlaying = false
            BackgroundAudioController.unregister(webView)
            webView.keepPlayingInBackground = false
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
    }

    LaunchedEffect(track.videoId, syncState.isPlaying, syncState.lastUpdatedEpochMs, isPlayerReady) {
        if (!isPlayerReady) return@LaunchedEffect
        val targetPos = syncState.expectedPositionNow(serverClockOffsetMs)
        BackgroundAudioController.isShouldBePlaying = syncState.isPlaying
        webView.keepPlayingInBackground = syncState.isPlaying
        if (loadedVideoId != track.videoId) {
            loadedVideoId = track.videoId
            localCurrentSecond = 0f
            totalDurationSecond = 0f
            embedErrorText = null
            webView.evaluateJavascript(
                "latteLoadTrack('${track.videoId}', 0, ${syncState.isPlaying});",
                null
            )
        } else {
            if (!isScrubbing && abs(localCurrentSecond - targetPos) > 2.8f) {
                webView.evaluateJavascript("latteSeekTo($targetPos);", null)
            }
            webView.evaluateJavascript("latteSetPlaying(${syncState.isPlaying});", null)
        }
    }

    val displaySec = if (isScrubbing) scrubTargetSecond else localCurrentSecond
    val maxSec = totalDurationSecond.coerceAtLeast(displaySec + 1f)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.90f).compositeOver(MaterialTheme.colorScheme.surface)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = {
                            (webView.parent as? ViewGroup)?.removeView(webView)
                            webView
                        }
                    )
                    MusicTrackCover(
                        track = track,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        GoogleEqualizerBars(isPlaying = syncState.isPlaying && embedErrorText == null)
                        val timeText = if (totalDurationSecond > 0f) {
                            "${TimeFormatters.formatDurationSeconds(displaySec)} / ${TimeFormatters.formatDurationSeconds(totalDurationSecond)}"
                        } else {
                            TimeFormatters.formatDurationSeconds(displaySec)
                        }
                        Text(
                            text = embedErrorText ?: "$timeText • ${track.artist}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (embedErrorText != null)
                                MaterialTheme.colorScheme.error
                            else
                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (embedErrorText != null) {
                    IconButton(
                        onClick = {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://music.youtube.com/watch?v=${track.videoId}")
                            )
                            context.startActivity(intent)
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = "Mở trên YT Music",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                FilledTonalIconButton(
                    onClick = {
                        val nextPlay = !syncState.isPlaying
                        BackgroundAudioController.isShouldBePlaying = nextPlay
                        webView.evaluateJavascript("latteSetPlaying($nextPlay);", null)
                        onTogglePlayPause(nextPlay, localCurrentSecond)
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (syncState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Phát / Tạm dừng",
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = onCloseRoom,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Đóng trình phát",
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            SlimMusicSeekBar(
                value = displaySec.coerceIn(0f, maxSec),
                maxValue = maxSec,
                onValueChange = { value ->
                    isScrubbing = true
                    scrubTargetSecond = value
                },
                onValueChangeFinished = { target ->
                    localCurrentSecond = target
                    isScrubbing = false
                    webView.evaluateJavascript("latteSeekTo($target);", null)
                    onReSyncNow(target)
                }
            )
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
