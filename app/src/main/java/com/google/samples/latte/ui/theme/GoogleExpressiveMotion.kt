package com.google.samples.latte.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Đường cong gia tốc chuẩn Material 3 Expressive thanh thoát (lướt nhanh lúc đầu, hạ cánh êm không ì).
 */
val EmphasizedDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
val EmphasizedAccelerateEasing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
val CrispOutEasing = CubicBezierEasing(0.18f, 0.9f, 0.25f, 1.0f)

/**
 * Hồ sơ động lực học tự động tối ưu theo tần số quét màn hình thực tế (60Hz / 90Hz / 120Hz+):
 * - 120Hz+ (ngân sách ~8.3ms/frame): lò xo critically-damped nhanh & dứt khoát, quãng trượt gọn để mắt bắt nhịp sắc nét.
 * - 90Hz (~11.1ms/frame): cân bằng mượt mà, độ cứng vừa phải.
 * - 60Hz (~16.6ms/frame): dùng quãng trượt ngắn và easing mượt để tránh nháy/giật bóng ma.
 */
@Immutable
data class MotionProfile(
    val hz: Int = 60,
    val tabSlideFraction: Float = 0.06f,
    val tabScaleDelta: Float = 0f,
    val tabDurationMs: Int = 195,
    val drillSlideFraction: Float = 0.18f,
    val drillParallaxFraction: Float = 0.06f,
    val drillDurationInMs: Int = 220,
    val drillDurationOutMs: Int = 185,
    val fadeInMs: Int = 120,
    val fadeOutMs: Int = 75,
    val tabStiffness: Float = 620f,
    val tabDamping: Float = 0.96f,
    val drillStiffness: Float = 600f,
    val drillDamping: Float = 0.95f,
    val barStiffness: Float = 660f,
    val barDamping: Float = 0.94f,
    val overscrollStiffness: Float = 440f,
    val overscrollDamping: Float = 0.86f
) {
    val isHighRefresh: Boolean get() = hz >= 90
    val isUltraRefresh: Boolean get() = hz >= 115

    fun tabTransitionSpec(): AnimationSpec<Float> = if (isHighRefresh) {
        spring(
            dampingRatio = tabDamping,
            stiffness = tabStiffness,
            visibilityThreshold = 0.002f
        )
    } else {
        tween(durationMillis = tabDurationMs, easing = CrispOutEasing)
    }

    fun drillInSpec(): AnimationSpec<Float> = if (isHighRefresh) {
        spring(
            dampingRatio = drillDamping,
            stiffness = drillStiffness,
            visibilityThreshold = 0.002f
        )
    } else {
        tween(durationMillis = drillDurationInMs, easing = EmphasizedDecelerateEasing)
    }

    fun drillOutSpec(): AnimationSpec<Float> = if (isHighRefresh) {
        spring(
            dampingRatio = 0.98f,
            stiffness = drillStiffness + 120f,
            visibilityThreshold = 0.002f
        )
    } else {
        tween(durationMillis = drillDurationOutMs, easing = CrispOutEasing)
    }

    /**
     * Lò xo riêng cho trang cá nhân toàn màn hình: êm hơn, thoáng hơn và không bị khựng cứng khi quay lại.
     */
    fun profileEnterSpec(): AnimationSpec<Float> = if (isHighRefresh) {
        spring(
            dampingRatio = 0.90f,
            stiffness = if (isUltraRefresh) 460f else 410f,
            visibilityThreshold = 0.001f
        )
    } else {
        tween(durationMillis = 275, easing = EmphasizedDecelerateEasing)
    }

    fun profileExitSpec(): AnimationSpec<Float> = if (isHighRefresh) {
        spring(
            dampingRatio = 0.94f,
            stiffness = if (isUltraRefresh) 430f else 380f,
            visibilityThreshold = 0.001f
        )
    } else {
        tween(durationMillis = 260, easing = CrispOutEasing)
    }

    fun bottomBarSpec(): AnimationSpec<Float> = if (isHighRefresh) {
        spring(
            dampingRatio = barDamping,
            stiffness = barStiffness,
            visibilityThreshold = 0.003f
        )
    } else {
        tween(durationMillis = 190, easing = CrispOutEasing)
    }

    fun overscrollSpring(): AnimationSpec<Float> = spring(
        dampingRatio = overscrollDamping,
        stiffness = overscrollStiffness,
        visibilityThreshold = 0.75f
    )

    fun iconScaleSpring(): AnimationSpec<Float> = spring(
        dampingRatio = 0.84f,
        stiffness = if (isUltraRefresh) 820f else if (isHighRefresh) 700f else 560f,
        visibilityThreshold = 0.002f
    )

    companion object {
        fun forRefreshRate(hz: Int): MotionProfile = when {
            hz >= 115 -> MotionProfile(
                hz = hz,
                tabSlideFraction = 0.075f,
                tabScaleDelta = 0.012f,
                tabDurationMs = 190,
                drillSlideFraction = 0.22f,
                drillParallaxFraction = 0.075f,
                drillDurationInMs = 215,
                drillDurationOutMs = 175,
                fadeInMs = 105,
                fadeOutMs = 60,
                tabStiffness = 780f,
                tabDamping = 0.96f,
                drillStiffness = 720f,
                drillDamping = 0.95f,
                barStiffness = 800f,
                barDamping = 0.94f,
                overscrollStiffness = 580f,
                overscrollDamping = 0.86f
            )
            hz >= 85 -> MotionProfile(
                hz = hz,
                tabSlideFraction = 0.07f,
                tabScaleDelta = 0.008f,
                tabDurationMs = 195,
                drillSlideFraction = 0.20f,
                drillParallaxFraction = 0.065f,
                drillDurationInMs = 220,
                drillDurationOutMs = 180,
                fadeInMs = 115,
                fadeOutMs = 70,
                tabStiffness = 640f,
                tabDamping = 0.95f,
                drillStiffness = 600f,
                drillDamping = 0.94f,
                barStiffness = 680f,
                barDamping = 0.94f,
                overscrollStiffness = 500f,
                overscrollDamping = 0.86f
            )
            else -> MotionProfile(hz = hz.coerceAtLeast(60))
        }
    }
}

val LocalMotionProfile = compositionLocalOf { MotionProfile() }

/**
 * Bộ chuyển cửa sổ nhẹ và sắc nét theo MotionProfile hiện tại:
 * - Bỏ scale nặng trên chữ/TopAppBar để tránh nhòe và giật khung hình.
 * - Dùng SizeTransform(clip = false) để không cắt bóng/viền và giảm re-layout.
 */
object GoogleWindowTransitions {

    fun titleTransition(forward: Boolean, motion: MotionProfile): ContentTransform {
        val dir = if (forward) 1 else -1
        val shift = 16
        val enter = slideInHorizontally(
            animationSpec = tween(motion.fadeInMs + 40, easing = CrispOutEasing),
            initialOffsetX = { dir * shift }
        ) + fadeIn(tween(motion.fadeInMs, easing = EmphasizedDecelerateEasing))

        val exit = slideOutHorizontally(
            animationSpec = tween(motion.fadeOutMs + 20, easing = EmphasizedAccelerateEasing),
            targetOffsetX = { -dir * shift }
        ) + fadeOut(tween(motion.fadeOutMs, easing = FastOutLinearInEasing))

        return ContentTransform(
            targetContentEnter = enter,
            initialContentExit = exit,
            sizeTransform = SizeTransform(clip = false)
        )
    }

    fun topBarTransition(drillingIn: Boolean, motion: MotionProfile): ContentTransform {
        val dir = if (drillingIn) 1 else -1
        val enter = slideInHorizontally(
            animationSpec = tween(motion.fadeInMs + 50, easing = CrispOutEasing),
            initialOffsetX = { (it * 0.06f * dir).toInt() }
        ) + fadeIn(tween(motion.fadeInMs, easing = EmphasizedDecelerateEasing))

        val exit = slideOutHorizontally(
            animationSpec = tween(motion.fadeOutMs + 25, easing = EmphasizedAccelerateEasing),
            targetOffsetX = { -(it * 0.05f * dir).toInt() }
        ) + fadeOut(tween(motion.fadeOutMs, easing = FastOutLinearInEasing))

        return ContentTransform(
            targetContentEnter = enter,
            initialContentExit = exit,
            sizeTransform = SizeTransform(clip = false)
        )
    }

    fun modalStepTransition(drillingIn: Boolean, motion: MotionProfile): ContentTransform {
        val dir = if (drillingIn) 1 else -1
        val enter = slideInHorizontally(
            animationSpec = tween(motion.fadeInMs + 60, easing = CrispOutEasing),
            initialOffsetX = { (it * 0.14f * dir).toInt() }
        ) + fadeIn(tween(motion.fadeInMs, easing = EmphasizedDecelerateEasing))

        val exit = slideOutHorizontally(
            animationSpec = tween(motion.fadeOutMs + 30, easing = EmphasizedAccelerateEasing),
            targetOffsetX = { -(it * 0.10f * dir).toInt() }
        ) + fadeOut(tween(motion.fadeOutMs, easing = FastOutLinearInEasing))

        return ContentTransform(
            targetContentEnter = enter,
            initialContentExit = exit,
            sizeTransform = SizeTransform(clip = false)
        )
    }

    fun authToHomeTransition(enteringHome: Boolean, motion: MotionProfile): ContentTransform {
        return if (enteringHome) {
            (scaleIn(
                initialScale = 0.965f,
                animationSpec = tween(motion.drillDurationInMs, easing = CrispOutEasing)
            ) + fadeIn(tween(motion.fadeInMs + 40, easing = EmphasizedDecelerateEasing))) togetherWith
                (scaleOut(
                    targetScale = 1.02f,
                    animationSpec = tween(motion.fadeOutMs + 50, easing = EmphasizedAccelerateEasing)
                ) + fadeOut(tween(motion.fadeOutMs + 30)))
        } else {
            (scaleIn(
                initialScale = 1.02f,
                animationSpec = tween(motion.drillDurationInMs, easing = CrispOutEasing)
            ) + fadeIn(tween(motion.fadeInMs + 40))) togetherWith
                (scaleOut(
                    targetScale = 0.97f,
                    animationSpec = tween(motion.fadeOutMs + 40, easing = EmphasizedAccelerateEasing)
                ) + fadeOut(tween(motion.fadeOutMs + 20)))
        }
    }

    fun topPlayerEnter(motion: MotionProfile): EnterTransition =
        expandVertically(
            expandFrom = Alignment.Top,
            animationSpec = spring(
                dampingRatio = motion.barDamping,
                stiffness = motion.barStiffness
            )
        ) + slideInVertically(
            initialOffsetY = { -it / 3 },
            animationSpec = spring(
                dampingRatio = motion.barDamping,
                stiffness = motion.barStiffness
            )
        ) + fadeIn(tween(motion.fadeInMs))

    fun topPlayerExit(motion: MotionProfile): ExitTransition =
        shrinkVertically(
            shrinkTowards = Alignment.Top,
            animationSpec = tween(motion.fadeOutMs + 50, easing = CrispOutEasing)
        ) + fadeOut(tween(motion.fadeOutMs))
}

/**
 * HIỆU ỨNG STRETCH OVERSCROLL TỐI ƯU THEO TẦN SỐ QUÉT:
 * - Đọc LocalMotionProfile dùng chung (không tạo collector StateFlow mới trên mỗi danh sách).
 * - Độ giãn tinh gọn (maxStretchRatio = 0.068f) & visibilityThreshold = 0.75f giúp bật nhả êm, nhẹ và dứt khoát trên 90Hz/120Hz.
 * - Bỏ qua cập nhật sub-pixel (< 0.5px) để giảm tải coroutine & garbage collector khi vuốt nhanh.
 */
@Composable
fun Modifier.stretchOverscroll(
    orientation: Orientation = Orientation.Vertical,
    maxStretchRatio: Float = 0.068f
): Modifier {
    val scope = rememberCoroutineScope()
    val motion = LocalMotionProfile.current
    val overscrollAmount = remember { Animatable(0f, visibilityThreshold = 0.75f) }
    val snapBackSpring = remember(motion.overscrollStiffness, motion.overscrollDamping) {
        motion.overscrollSpring()
    }

    val nestedConnection = remember(orientation, maxStretchRatio, snapBackSpring) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val current = overscrollAmount.value
                if (abs(current) > 0.75f && source == NestedScrollSource.UserInput) {
                    val delta = if (orientation == Orientation.Vertical) available.y else available.x
                    if (delta != 0f && sign(delta) != sign(current)) {
                        val next = if (abs(delta) >= abs(current)) 0f else current + delta * 0.72f
                        val consumed = current - next
                        scope.launch { overscrollAmount.snapTo(next) }
                        return if (orientation == Orientation.Vertical) {
                            Offset(0f, -consumed)
                        } else {
                            Offset(-consumed, 0f)
                        }
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput) {
                    val leftover = if (orientation == Orientation.Vertical) available.y else available.x
                    if (abs(leftover) > 0.5f) {
                        val damping = 1f / (1f + abs(overscrollAmount.value) / 360f)
                        val target = (overscrollAmount.value + leftover * 0.48f * damping)
                            .coerceIn(-760f, 760f)
                        if (abs(target - overscrollAmount.value) > 0.5f) {
                            scope.launch { overscrollAmount.snapTo(target) }
                        }
                        return available
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val leftoverVel = if (orientation == Orientation.Vertical) available.y else available.x
                if (abs(leftoverVel) > 160f && abs(overscrollAmount.value) < 24f) {
                    val impulse = (leftoverVel * 0.036f).coerceIn(-250f, 250f)
                    overscrollAmount.snapTo(overscrollAmount.value + impulse)
                }
                if (abs(overscrollAmount.value) > 0.75f) {
                    overscrollAmount.animateTo(
                        targetValue = 0f,
                        initialVelocity = leftoverVel * 0.12f,
                        animationSpec = snapBackSpring
                    )
                }
                return available
            }
        }
    }

    return this
        .nestedScroll(nestedConnection)
        .pointerInput(orientation, snapBackSpring) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    val anyPressed = event.changes.any { it.pressed }
                    if (!anyPressed && abs(overscrollAmount.value) > 0.75f && !overscrollAmount.isRunning) {
                        scope.launch {
                            overscrollAmount.animateTo(0f, snapBackSpring)
                        }
                    }
                }
            }
        }
        .graphicsLayer {
            val raw = overscrollAmount.value
            if (abs(raw) > 0.5f) {
                val normalized = (abs(raw) / 760f).coerceIn(0f, 1f)
                val stretchDelta = normalized * maxStretchRatio
                if (orientation == Orientation.Vertical) {
                    transformOrigin = if (raw > 0f) {
                        TransformOrigin(0.5f, 0f)
                    } else {
                        TransformOrigin(0.5f, 1f)
                    }
                    scaleY = 1f + stretchDelta
                    translationY = raw * 0.032f
                } else {
                    transformOrigin = if (raw > 0f) {
                        TransformOrigin(0f, 0.5f)
                    } else {
                        TransformOrigin(1f, 0.5f)
                    }
                    scaleX = 1f + stretchDelta
                    translationX = raw * 0.032f
                }
            }
        }
}

/**
 * Hiệu ứng xuất hiện nhẹ 1 lần cho màn hình chào / đăng nhập (KHÔNG dùng lên từng thẻ trong danh sách tab
 * để tránh hiện tượng double-animation nặng nề khi chuyển tab hoặc quay lại).
 */
fun Modifier.expressiveItemEntrance(index: Int = 0): Modifier = composed {
    val progress = remember { Animatable(0f, visibilityThreshold = 0.005f) }
    val motion = LocalMotionProfile.current
    LaunchedEffect(Unit) {
        val staggerDelay = (index.coerceIn(0, 4) * 14).toLong()
        if (staggerDelay > 0L) {
            delay(staggerDelay)
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = motion.drillDurationInMs,
                easing = CrispOutEasing
            )
        )
    }
    this.graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * 14f
    }
}

@Composable
fun Modifier.expressivePressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.968f
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val motion = LocalMotionProfile.current
    // Nhấn xuống phản hồi ngay (50ms) để loại bỏ cảm giác trễ; nhả tay bung nhẹ bằng lò xo khớp Hz
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = if (isPressed) {
            tween(durationMillis = 50, easing = CrispOutEasing)
        } else {
            motion.iconScaleSpring()
        },
        label = "press_scale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
