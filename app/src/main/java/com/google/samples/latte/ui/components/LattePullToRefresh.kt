package com.google.samples.latte.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.google.samples.latte.ui.theme.CrispOutEasing
import com.google.samples.latte.ui.theme.LocalMotionProfile
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/**
 * Bộ kéo từ trên xuống để làm mới (Pull-to-Refresh) kết hợp Stretch Overscroll mềm ở cạnh dưới
 * trong CÙNG một NestedScrollConnection:
 * - Không xung đột với HorizontalPager khi vuốt ngang chuyển Tab (chỉ xử lý trục dọc).
 * - Khi kéo xuống ở đầu trang: hiện vòng làm mới Material 3, rung nhẹ khi vượt ngưỡng kích hoạt.
 * - Khi kéo lên ở cuối trang: giữ nguyên hiệu ứng stretch overscroll mềm dẻo theo LocalMotionProfile.
 */
@Composable
fun LattePullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val motion = LocalMotionProfile.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val thresholdPx = remember(density) { with(density) { 78.dp.toPx() } }
    val restingPx = remember(density) { with(density) { 62.dp.toPx() } }
    val maxPullPx = remember(density) { with(density) { 132.dp.toPx() } }
    val indicatorStartOffsetPx = remember(density) { with(density) { -46.dp.toPx() } }

    val pullOffset = remember { Animatable(0f, visibilityThreshold = 0.5f) }
    val bottomOverscroll = remember { Animatable(0f, visibilityThreshold = 0.5f) }
    var crossedThreshold by remember { mutableStateOf(false) }

    val latestRefreshing by rememberUpdatedState(isRefreshing)
    val latestOnRefresh by rememberUpdatedState(onRefresh)
    val latestEnabled by rememberUpdatedState(enabled)

    val snapBackSpring = remember(motion.overscrollStiffness, motion.overscrollDamping) {
        motion.overscrollSpring()
    }

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            crossedThreshold = true
            pullOffset.animateTo(
                targetValue = restingPx,
                animationSpec = snapBackSpring
            )
        } else {
            crossedThreshold = false
            if (pullOffset.value > 0.5f) {
                pullOffset.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 220, easing = CrispOutEasing)
                )
            }
        }
    }

    val nestedConnection = remember(thresholdPx, restingPx, maxPullPx, snapBackSpring) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val dy = available.y
                if (dy == 0f) return Offset.Zero

                // Đang kéo xuống làm mới mà người dùng đẩy ngược lên -> thu chỉ báo lại trước khi cuộn danh sách
                val currentPull = pullOffset.value
                if (!latestRefreshing && currentPull > 0.5f && dy < 0f) {
                    val next = (currentPull + dy * 0.82f).coerceAtLeast(0f)
                    val consumedY = next - currentPull
                    if (next < thresholdPx && crossedThreshold) {
                        crossedThreshold = false
                    }
                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        pullOffset.snapTo(next)
                    }
                    return Offset(0f, consumedY)
                }

                // Đang co giãn đáy (kéo lên quá cuối) mà người dùng kéo ngược xuống -> trả đáy về 0 trước
                val currentBottom = bottomOverscroll.value
                if (abs(currentBottom) > 0.5f && sign(dy) != sign(currentBottom)) {
                    val next = if (abs(dy) >= abs(currentBottom)) 0f else currentBottom + dy * 0.78f
                    val consumedY = next - currentBottom
                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        bottomOverscroll.snapTo(next)
                    }
                    return Offset(0f, consumedY)
                }

                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val leftoverY = available.y
                if (abs(leftoverY) <= 0.4f) return Offset.Zero

                if (leftoverY > 0f && latestEnabled && !latestRefreshing) {
                    // Kéo xuống ở đầu trang -> tích lũy pull-to-refresh với độ cản mềm lũy tiến
                    val damping = 1f / (1f + pullOffset.value / (thresholdPx * 1.45f))
                    val next = (pullOffset.value + leftoverY * 0.62f * damping).coerceIn(0f, maxPullPx)
                    if (next >= thresholdPx && !crossedThreshold) {
                        crossedThreshold = true
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        pullOffset.snapTo(next)
                    }
                    return Offset(0f, leftoverY)
                }

                if (leftoverY < 0f && pullOffset.value <= 0.5f) {
                    // Kéo lên ở cuối trang -> stretch overscroll mềm dẻo đồng bộ toàn app
                    val damping = 1f / (1f + abs(bottomOverscroll.value) / 420f)
                    val target = (bottomOverscroll.value + leftoverY * 0.56f * damping)
                        .coerceIn(-880f, 0f)
                    if (abs(target - bottomOverscroll.value) > 0.4f) {
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            bottomOverscroll.snapTo(target)
                        }
                    }
                    return Offset(0f, leftoverY)
                }

                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (latestEnabled && !latestRefreshing && pullOffset.value > 0.5f) {
                    if (pullOffset.value >= thresholdPx) {
                        crossedThreshold = true
                        latestOnRefresh()
                        pullOffset.animateTo(
                            targetValue = restingPx,
                            animationSpec = snapBackSpring
                        )
                    } else {
                        crossedThreshold = false
                        pullOffset.animateTo(
                            targetValue = 0f,
                            animationSpec = snapBackSpring
                        )
                    }
                    return Velocity(0f, available.y)
                }

                val leftoverVel = available.y
                if (abs(leftoverVel) > 130f && abs(bottomOverscroll.value) < 32f && leftoverVel < 0f) {
                    val impulse = (leftoverVel * 0.044f).coerceIn(-310f, 0f)
                    bottomOverscroll.snapTo((bottomOverscroll.value + impulse).coerceIn(-880f, 0f))
                }
                if (abs(bottomOverscroll.value) > 0.5f) {
                    bottomOverscroll.animateTo(
                        targetValue = 0f,
                        initialVelocity = leftoverVel * 0.14f,
                        animationSpec = snapBackSpring
                    )
                }
                return available
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .nestedScroll(nestedConnection)
            .pointerInput(snapBackSpring) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        val anyPressed = event.changes.any { it.pressed }
                        if (!anyPressed) {
                            if (!latestRefreshing && pullOffset.value > 0.5f && !pullOffset.isRunning) {
                                scope.launch {
                                    if (latestEnabled && pullOffset.value >= thresholdPx) {
                                        crossedThreshold = true
                                        latestOnRefresh()
                                        pullOffset.animateTo(restingPx, snapBackSpring)
                                    } else {
                                        crossedThreshold = false
                                        pullOffset.animateTo(0f, snapBackSpring)
                                    }
                                }
                            }
                            if (abs(bottomOverscroll.value) > 0.5f && !bottomOverscroll.isRunning) {
                                scope.launch {
                                    bottomOverscroll.animateTo(0f, snapBackSpring)
                                }
                            }
                        }
                    }
                }
            }
    ) {
        // Nội dung danh sách: trượt nhẹ khi kéo làm mới ở đỉnh và giãn mềm khi kéo quá đáy
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val pull = pullOffset.value
                    val bottomRaw = bottomOverscroll.value
                    if (pull > 0.4f) {
                        translationY = pull * 0.46f
                        scaleY = 1f
                        transformOrigin = TransformOrigin(0.5f, 0f)
                    } else if (abs(bottomRaw) > 0.4f) {
                        val normalized = (abs(bottomRaw) / 880f).coerceIn(0f, 1f)
                        val eased = 1f - (1f - normalized) * (1f - normalized)
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        scaleY = 1f + eased * motion.overscrollMaxStretch
                        translationY = bottomRaw * 0.042f
                    } else {
                        translationY = 0f
                        scaleY = 1f
                    }
                },
            content = content
        )

        // Vòng làm mới nổi phía trên giữa màn hình
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .zIndex(10f)
                .graphicsLayer {
                    val pull = pullOffset.value
                    if (pull > 0.5f || latestRefreshing) {
                        val progress = (pull / thresholdPx).coerceIn(0f, 1f)
                        translationY = indicatorStartOffsetPx + pull
                        alpha = (progress * 1.35f).coerceIn(0f, 1f)
                        val s = 0.62f + 0.38f * progress
                        scaleX = s
                        scaleY = s
                    } else {
                        translationY = indicatorStartOffsetPx
                        alpha = 0f
                        scaleX = 0.62f
                        scaleY = 0.62f
                    }
                }
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = 4.dp,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.4.dp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Kéo xuống để làm mới",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .size(21.dp)
                                .graphicsLayer {
                                    val progress = (pullOffset.value / thresholdPx).coerceIn(0f, 1.5f)
                                    rotationZ = progress * 240f
                                }
                        )
                    }
                }
            }
        }
    }
}
