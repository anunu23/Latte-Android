package com.google.samples.latte.ui.components

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.google.samples.latte.ui.theme.LocalMotionProfile
import com.google.samples.latte.ui.theme.expressiveSheetSurface
import kotlinx.coroutines.launch

/**
 * Popup / Dialog dùng chung có hiệu ứng THU PHÓNG (Zoom In / Zoom Out) mượt ở 60/90/120Hz+:
 * - Khi mở: phóng nhẹ 0.80f -> 1.0f kèm nền tối mờ dần.
 * - Khi đóng (chạm ngoài, nút Back hoặc gọi dismiss()): thu nhỏ 1.0f -> 0.84f rồi mới gỡ khỏi cây UI.
 */
@Composable
fun ExpressiveZoomDialog(
    onDismissRequest: () -> Unit,
    dimAlpha: Float = 0.42f,
    maxWidthDp: Int = 340,
    content: @Composable (dismiss: () -> Unit) -> Unit
) {
    val motion = LocalMotionProfile.current
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f, visibilityThreshold = 0.002f) }
    var isClosing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, motion.popupEnterSpec())
    }

    val animatedDismiss: () -> Unit = {
        if (!isClosing) {
            isClosing = true
            scope.launch {
                progress.animateTo(0f, motion.popupExitSpec())
                onDismissRequest()
            }
        }
    }

    BackHandler(onBack = animatedDismiss)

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
                .background(Color.Black.copy(alpha = dimAlpha * progress.value.coerceIn(0f, 1f)))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = animatedDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .widthIn(max = maxWidthDp.dp)
                    .graphicsLayer {
                        val p = progress.value.coerceIn(0f, 1.08f)
                        val scale = if (isClosing) {
                            0.84f + 0.16f * p.coerceIn(0f, 1f)
                        } else {
                            0.80f + 0.20f * p
                        }
                        scaleX = scale
                        scaleY = scale
                        alpha = (p / 0.65f).coerceIn(0f, 1f)
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                content(animatedDismiss)
            }
        }
    }
}

/**
 * Hộp thoại xác nhận (Hủy lời mời kết bạn, Bỏ chặn...) dùng chung hiệu ứng thu phóng mượt.
 */
@Composable
fun ExpressiveZoomAlertDialog(
    title: String,
    text: String,
    confirmText: String,
    dismissText: String = "Hủy",
    confirmColor: Color = MaterialTheme.colorScheme.primary,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ExpressiveZoomDialog(onDismissRequest = onDismiss) { dismiss ->
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dismissText.isNotBlank()) {
                        TextButton(onClick = dismiss) {
                            Text(dismissText)
                        }
                        Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    }
                    TextButton(
                        onClick = {
                            onConfirm()
                            dismiss()
                        }
                    ) {
                        Text(
                            text = confirmText,
                            fontWeight = FontWeight.SemiBold,
                            color = confirmColor
                        )
                    }
                }
            }
        }
    }
}

/**
 * ModalBottomSheet chuẩn hóa toàn app:
 * - Luôn skipPartiallyExpanded = true để không bị khựng nửa chừng.
 * - Đồng bộ hình dạng bo góc 28.dp, scrim êm 0.36f, thu phóng nhẹ nội dung lúc bung lên.
 * - Cung cấp dismissSheet() để nút X hoặc nút hành động đóng mượt mà thay vì tắt phụt đột ngột.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpressiveModalBottomSheet(
    onDismissRequest: () -> Unit,
    shape: Shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.(dismissSheet: () -> Unit) -> Unit
) {
    val scope = rememberCoroutineScope()
    val dismissSheet: () -> Unit = {
        scope.launch {
            try {
                sheetState.hide()
            } finally {
                onDismissRequest()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = shape,
        scrimColor = Color.Black.copy(alpha = 0.36f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .expressiveSheetSurface()
        ) {
            content(dismissSheet)
        }
    }
}

/**
 * Trình phát video popup trong tin nhắn có hiệu ứng thu phóng mượt (tách riêng để không chạm GoogleComponents.kt).
 */
@Composable
fun ZoomVideoPlayerDialog(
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

    ExpressiveZoomDialog(
        onDismissRequest = onDismiss,
        dimAlpha = 0.72f,
        maxWidthDp = 420
    ) { dismiss ->
        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Black),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(
                        onClick = dismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Đóng",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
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
