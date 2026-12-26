package com.google.samples.latte.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.SystemClock
import android.view.MotionEvent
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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import java.lang.ref.WeakReference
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
        modifier = modifier.height(13.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        heights.forEach { ratio ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((13 * ratio).dp)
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
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = if (isYtMusic) Icons.Rounded.MusicNote else Icons.Rounded.PlayCircle,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(11.dp)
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

/**
 * Động cơ phát nhạc nhúng YouTube IFrame trực tiếp bằng Android WebView + HTTPS Referer chuẩn:
 * - Giải quyết triệt để lỗi YouTube chặn phát (Error 152-4 / 153 / Ô đen không tiếng của thư viện cũ)
 *   bằng cách nạp trang HTML qua baseUrl = "https://www.youtube-nocookie.com" và cấu hình Cookie của bên thứ 3 +
 *   Desktop Chrome User-Agent + giả lập thao tác chạm mở khóa AudioContext của Chromium.
 * - Tách hoàn toàn ảnh bìa (AsyncImage) khỏi WebView để ảnh cover bài hát luôn hiển thị sắc nét ngay lập tức!
 */
/**
 * WebView chuyên dụng cho phát nhạc nền:
 * - Chặn sự kiện onWindowVisibilityChanged(GONE/INVISIBLE) khi người dùng bấm Home, chuyển app hoặc tắt màn hình,
 *   luôn báo View.VISIBLE cho Chromium để luồng giải mã âm thanh HTML5 không bị hệ điều hành tạm dừng.
 */
private class BackgroundAudioWebView(context: Context) : WebView(context) {
    var keepPlayingInBackground: Boolean = true

    override fun onWindowVisibilityChanged(visibility: Int) {
        if (keepPlayingInBackground && visibility != View.VISIBLE) {
            super.onWindowVisibilityChanged(View.VISIBLE)
        } else {
            super.onWindowVisibilityChanged(visibility)
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        if (keepPlayingInBackground && visibility != View.VISIBLE) {
            super.onVisibilityChanged(changedView, View.VISIBLE)
        } else {
            super.onVisibilityChanged(changedView, visibility)
        }
    }
}

/**
 * Bộ giữ kết nối phát nhạc nền khi Activity chuyển sang onPause / onStop (bấm Home / khoá màn hình).
 */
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
                // Giả lập Page Visibility luôn 'visible' trước khi nạp YouTube IFrame API để YouTube không tự tạm dừng khi ẩn app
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
                                } else if (event.data === 2 && desiredPlay && bgResumeAttempts < 4) {
                                    // Nếu WebView/YouTube tự ngắt khi chuyển nền dù người dùng chưa bấm tạm dừng -> tự phát tiếp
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

private fun simulateTapToUnlockAudio(webView: WebView) {
    val now = SystemClock.uptimeMillis()
    val x = (webView.width / 2f).coerceAtLeast(10f)
    val y = (webView.height / 2f).coerceAtLeast(10f)
    val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0)
    val up = MotionEvent.obtain(now, now + 35, MotionEvent.ACTION_UP, x, y, 0)
    webView.dispatchTouchEvent(down)
    webView.dispatchTouchEvent(up)
    down.recycle()
    up.recycle()
}

@SuppressLint("SetJavaScriptEnabled")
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
                            simulateTapToUnlockAudio(this@apply)
                            val cur = latestSyncState
                            val curTrack = cur.currentTrack ?: return@post
                            val targetSec = cur.expectedPositionNow(latestOffsetMs)
                            loadedVideoId = curTrack.videoId
                            localCurrentSecond = targetSec
                            BackgroundAudioController.isShouldBePlaying = cur.isPlaying
                            evaluateJavascript(
                                "latteLoadTrack('${curTrack.videoId}', $targetSec, ${cur.isPlaying});",
                                null
                            )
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
                            if (code == 1) embedErrorText = null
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
                "latteLoadTrack('${track.videoId}', 0, true);",
                null
            )
            webView.postDelayed({ simulateTapToUnlockAudio(webView) }, 250)
        } else {
            if (!isScrubbing && abs(localCurrentSecond - targetPos) > 2.2f) {
                webView.evaluateJavascript("latteSeekTo($targetPos);", null)
            }
            webView.evaluateJavascript("latteSetPlaying(${syncState.isPlaying});", null)
        }
    }

    var coverUrl by remember(track.videoId, track.thumbnailUrl) {
        mutableStateOf(
            track.thumbnailUrl.ifBlank { "https://i.ytimg.com/vi/${track.videoId}/mqdefault.jpg" }
        )
    }

    val displaySec = if (isScrubbing) scrubTargetSecond else localCurrentSecond
    val maxSec = totalDurationSecond.coerceAtLeast(displaySec + 1f)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.90f)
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
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.03f),
                        factory = {
                            (webView.parent as? ViewGroup)?.removeView(webView)
                            webView
                        }
                    )
                    AsyncImage(
                        model = coverUrl,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        onError = {
                            val fallback = "https://i.ytimg.com/vi/${track.videoId}/mqdefault.jpg"
                            if (coverUrl != fallback) coverUrl = fallback
                        },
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
                        simulateTapToUnlockAudio(webView)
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
                    onClick = {
                        val target = syncState.expectedPositionNow(serverClockOffsetMs)
                        webView.evaluateJavascript("latteSeekTo($target); latteSetPlaying(true);", null)
                        onReSyncNow(localCurrentSecond)
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = "Đồng bộ thời gian",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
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

            Slider(
                value = displaySec.coerceIn(0f, maxSec),
                onValueChange = { value ->
                    isScrubbing = true
                    scrubTargetSecond = value
                },
                onValueChangeFinished = {
                    val target = scrubTargetSecond
                    localCurrentSecond = target
                    isScrubbing = false
                    webView.evaluateJavascript("latteSeekTo($target);", null)
                    onReSyncNow(target)
                },
                valueRange = 0f..maxSec,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
                    .padding(horizontal = 2.dp)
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
