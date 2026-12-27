package com.google.samples.latte.ui.components

import android.content.Intent
import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import com.google.samples.latte.ui.theme.LocalMotionProfile
import android.widget.Toast
import com.google.samples.latte.ui.theme.MorphingContainerShape
import com.google.samples.latte.util.MediaExportHelper
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

data class ViewerImageItem(
    val url: String,
    val senderName: String = "",
    val subtitle: String = "",
    val isGif: Boolean = false
)

/**
 * Trình xem ảnh toàn màn hình đồng bộ với MotionProfile:
 * - Nếu có originBounds: phóng to mượt từ đúng vị trí ảnh thumbnail ra tràn màn hình và thu nhỏ về lại khi đóng.
 * - Vuốt ngang giữa các ảnh album/chat, chụm 2 ngón phóng to 1x..4x, chạm đúp 2.5x, vuốt dọc xuống để đóng mềm.
 */
@Composable
fun ImageViewerDialog(
    items: List<ViewerImageItem>,
    initialIndex: Int = 0,
    originBounds: Rect? = null,
    onDismiss: () -> Unit
) {
    if (items.isEmpty()) return

    val context = LocalContext.current
    val motion = LocalMotionProfile.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val safeInitial = initialIndex.coerceIn(0, items.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { items.size })

    var showChrome by remember { mutableStateOf(true) }
    var currentPageScale by remember { mutableFloatStateOf(1f) }
    var isClosing by remember { mutableStateOf(false) }
    val dismissOffsetY = remember { Animatable(0f) }
    val openProgress = remember { Animatable(0f, visibilityThreshold = 0.002f) }

    val startCornerPx = remember(density) { with(density) { 20.dp.toPx() } }
    val validOrigin = originBounds?.takeIf { it.width > 1f && it.height > 1f }

    LaunchedEffect(Unit) {
        openProgress.animateTo(1f, motion.containerExpandSpec())
    }

    LaunchedEffect(pagerState.currentPage) {
        currentPageScale = 1f
    }

    val animatedDismiss: () -> Unit = {
        if (!isClosing) {
            isClosing = true
            scope.launch {
                openProgress.animateTo(0f, motion.containerCollapseSpec())
                onDismiss()
            }
        }
    }

    BackHandler(onBack = animatedDismiss)

    val currentItem = items[pagerState.currentPage.coerceIn(0, items.lastIndex)]
    val p = openProgress.value.coerceIn(0f, 1f)
    val dragDismissRatio = (abs(dismissOffsetY.value) / 520f).coerceIn(0f, 1f)
    val backdropAlpha = (p * (1f - dragDismissRatio * 0.65f)).coerceIn(0f, 1f)
    val canMorphToOrigin = validOrigin != null && pagerState.currentPage == safeInitial && abs(dismissOffsetY.value) < 6f

    var resetZoomSignal by remember { mutableStateOf(0) }
    var isSavingMedia by remember { mutableStateOf(false) }
    var isSharingMedia by remember { mutableStateOf(false) }
    var pendingSaveItem by remember { mutableStateOf<ViewerImageItem?>(null) }

    val triggerSaveItem: (ViewerImageItem) -> Unit = { target ->
        if (!isSavingMedia) {
            isSavingMedia = true
            scope.launch {
                val res = MediaExportHelper.saveToGallery(
                    context = context,
                    rawUrl = target.url,
                    isGifHint = target.isGif
                )
                isSavingMedia = false
                res.onSuccess { msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Lưu về máy thất bại.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val legacyStoragePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingSaveItem
        pendingSaveItem = null
        if (granted && pending != null) {
            triggerSaveItem(pending)
        } else if (!granted) {
            Toast.makeText(context, "Bạn cần cấp quyền lưu trữ để lưu ảnh về máy.", Toast.LENGTH_SHORT).show()
        }
    }

    Dialog(
        onDismissRequest = animatedDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF050505).copy(alpha = backdropAlpha))
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = currentPageScale <= 1.03f && abs(dismissOffsetY.value) < 6f && !isClosing,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val sDrag = (1f - dragDismissRatio * 0.14f).coerceIn(0.86f, 1f)
                        if (canMorphToOrigin && validOrigin != null && p < 0.998f) {
                            shape = MorphingContainerShape(
                                progress = p,
                                origin = validOrigin,
                                startCornerPx = startCornerPx,
                                endCornerPx = 0f
                            )
                            clip = true
                            val zoomS = 0.88f + 0.12f * p
                            scaleX = zoomS * sDrag
                            scaleY = zoomS * sDrag
                            translationY = dismissOffsetY.value
                            alpha = (p / 0.35f).coerceIn(0f, 1f)
                        } else {
                            shape = RectangleShape
                            clip = false
                            val zoomS = 0.86f + 0.14f * p
                            scaleX = zoomS * sDrag
                            scaleY = zoomS * sDrag
                            translationY = dismissOffsetY.value
                            alpha = (p / 0.60f).coerceIn(0f, 1f)
                        }
                    }
            ) { pageIndex ->
                val item = items[pageIndex]
                ZoomableImagePage(
                    item = item,
                    isActivePage = pagerState.currentPage == pageIndex,
                    resetZoomSignal = resetZoomSignal,
                    onScaleChanged = { newScale ->
                        if (pagerState.currentPage == pageIndex) {
                            currentPageScale = newScale
                        }
                    },
                    onSingleTap = { showChrome = !showChrome },
                    onVerticalDragDelta = { deltaY ->
                        scope.launch {
                            dismissOffsetY.snapTo((dismissOffsetY.value + deltaY).coerceIn(-620f, 620f))
                        }
                    },
                    onVerticalDragEnd = {
                        if (abs(dismissOffsetY.value) > 180f) {
                            animatedDismiss()
                        } else {
                            scope.launch {
                                dismissOffsetY.animateTo(
                                    targetValue = 0f,
                                    animationSpec = motion.overscrollSpring()
                                )
                            }
                        }
                    }
                )
            }

            // Thanh tiêu đề phía trên
            AnimatedVisibility(
                visible = showChrome && !isClosing && p > 0.72f && dragDismissRatio < 0.18f,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(110)),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.72f),
                                    Color.Transparent
                                )
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = animatedDismiss,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Đóng trình xem ảnh",
                            tint = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = currentItem.senderName.ifBlank { "Hình ảnh" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (currentItem.isGif) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.White.copy(alpha = 0.22f)
                                ) {
                                    Text(
                                        text = "GIF",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        if (currentItem.subtitle.isNotBlank()) {
                            Text(
                                text = currentItem.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.76f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        enabled = !isSavingMedia,
                        onClick = {
                            if (MediaExportHelper.needsLegacyStoragePermission(context)) {
                                pendingSaveItem = currentItem
                                legacyStoragePermLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            } else {
                                triggerSaveItem(currentItem)
                            }
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                    ) {
                        if (isSavingMedia) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = if (currentItem.isGif) "Lưu GIF về máy" else "Lưu ảnh JPG về máy",
                                tint = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        enabled = !isSharingMedia,
                        onClick = {
                            isSharingMedia = true
                            scope.launch {
                                val res = MediaExportHelper.prepareShareIntent(
                                    context = context,
                                    rawUrl = currentItem.url,
                                    isGifHint = currentItem.isGif
                                )
                                isSharingMedia = false
                                res.onSuccess { shareIntent ->
                                    try {
                                        val chooser = Intent.createChooser(
                                            shareIntent,
                                            if (currentItem.isGif) "Chia sẻ GIF" else "Chia sẻ hình ảnh"
                                        ).apply {
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(chooser)
                                    } catch (_: Exception) {
                                        Toast.makeText(context, "Không mở được bảng chia sẻ.", Toast.LENGTH_SHORT).show()
                                    }
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Không chia sẻ được tệp này.", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                    ) {
                        if (isSharingMedia) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Chia sẻ ảnh",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            // Thanh chỉ báo trang & nút đặt lại thu phóng phía dưới
            AnimatedVisibility(
                visible = showChrome && !isClosing && p > 0.72f && dragDismissRatio < 0.18f && (items.size > 1 || currentPageScale > 1.05f),
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(110)),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.68f)
                                )
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (currentPageScale > 1.05f) {
                        Surface(
                            onClick = { resetZoomSignal++ },
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.18f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ZoomOutMap,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "${(currentPageScale * 100f).roundToInt()}% • Đặt lại",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    if (items.size > 1) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "${pagerState.currentPage + 1} / ${items.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }

                            if (items.size <= 10) {
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    repeat(items.size) { idx ->
                                        val isSelected = idx == pagerState.currentPage
                                        Box(
                                            modifier = Modifier
                                                .size(if (isSelected) 7.dp else 5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSelected) Color.White else Color.White.copy(alpha = 0.4f)
                                                )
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
}

@Composable
private fun ZoomableImagePage(
    item: ViewerImageItem,
    isActivePage: Boolean,
    resetZoomSignal: Int,
    onScaleChanged: (Float) -> Unit,
    onSingleTap: () -> Unit,
    onVerticalDragDelta: (Float) -> Unit,
    onVerticalDragEnd: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val touchSlop = LocalViewConfiguration.current.touchSlop

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var targetScale by remember(item.url) { mutableFloatStateOf(1f) }
    var offsetX by remember(item.url) { mutableFloatStateOf(0f) }
    var offsetY by remember(item.url) { mutableFloatStateOf(0f) }

    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 560f),
        label = "viewer_zoom_scale"
    )

    fun clampOffset(rawX: Float, rawY: Float, scale: Float): Offset {
        if (scale <= 1.01f || containerSize == IntSize.Zero) return Offset.Zero
        val maxX = (containerSize.width * (scale - 1f)) / 2f
        val maxY = (containerSize.height * (scale - 1f)) / 2f
        return Offset(
            x = rawX.coerceIn(-maxX, maxX),
            y = rawY.coerceIn(-maxY, maxY)
        )
    }

    LaunchedEffect(isActivePage) {
        if (!isActivePage && targetScale != 1f) {
            targetScale = 1f
            offsetX = 0f
            offsetY = 0f
        }
    }

    LaunchedEffect(resetZoomSignal) {
        if (isActivePage && targetScale != 1f) {
            targetScale = 1f
            offsetX = 0f
            offsetY = 0f
            onScaleChanged(1f)
        }
    }

    LaunchedEffect(targetScale) {
        if (isActivePage) {
            onScaleChanged(targetScale)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(item.url) {
                detectTapGestures(
                    onTap = { onSingleTap() },
                    onDoubleTap = {
                        if (targetScale > 1.2f) {
                            targetScale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        } else {
                            targetScale = 2.5f
                        }
                    }
                )
            }
            .pointerInput(item.url, touchSlop) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var verticalDismissLocked = false
                    var totalDx = 0f
                    var totalDy = 0f

                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }

                        if (pointerCount >= 2 || targetScale > 1.02f) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            if (zoomChange != 1f || panChange != Offset.Zero) {
                                val nextScale = (targetScale * zoomChange).coerceIn(1f, 4f)
                                val clamped = clampOffset(offsetX + panChange.x, offsetY + panChange.y, nextScale)
                                targetScale = nextScale
                                offsetX = clamped.x
                                offsetY = clamped.y
                                onScaleChanged(nextScale)
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        } else if (pointerCount == 1) {
                            val change = event.changes.first()
                            val delta = change.position - change.previousPosition
                            totalDx += delta.x
                            totalDy += delta.y

                            if (!verticalDismissLocked) {
                                if (abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx) * 1.5f) {
                                    verticalDismissLocked = true
                                }
                            }
                            if (verticalDismissLocked && change.positionChanged()) {
                                change.consume()
                                onVerticalDragDelta(delta.y)
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (verticalDismissLocked) {
                        onVerticalDragEnd()
                    } else if (targetScale < 1.03f) {
                        targetScale = 1f
                        offsetX = 0f
                        offsetY = 0f
                        onScaleChanged(1f)
                    } else {
                        val clamped = clampOffset(offsetX, offsetY, targetScale)
                        if (clamped.x != offsetX || clamped.y != offsetY) {
                            scope.launch {
                                offsetX = clamped.x
                                offsetY = clamped.y
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val resolvedMedia = rememberResolvedMediaState(item.url)
        if (resolvedMedia.isLoading) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(32.dp)
            )
            return@Box
        }
        if (resolvedMedia.errorText != null || resolvedMedia.model == null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.BrokenImage,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = resolvedMedia.errorText ?: "Không thể tải hình ảnh này",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.75f)
                )
            }
            return@Box
        }
        SubcomposeAsyncImage(
            model = resolvedMedia.model,
            contentDescription = item.senderName.ifBlank { "Hình ảnh" },
            contentScale = ContentScale.Fit,
            loading = {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(32.dp)
                    )
                }
            },
            error = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BrokenImage,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "Không thể tải hình ảnh này",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.75f)
                    )
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val activeScale = animatedScale
                    scaleX = activeScale
                    scaleY = activeScale
                    translationX = offsetX
                    translationY = offsetY
                }
        )
    }
}
