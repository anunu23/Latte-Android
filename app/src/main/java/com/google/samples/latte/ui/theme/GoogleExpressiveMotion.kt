package com.google.samples.latte.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sign
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Hệ thống đường cong gia tốc thống nhất xuyên suốt toàn bộ ứng dụng Latte.
 */
val EmphasizedDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
val EmphasizedAccelerateEasing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
val CrispOutEasing = CubicBezierEasing(0.18f, 0.9f, 0.25f, 1.0f)

/**
 * Hồ sơ động lực học đồng bộ tự động theo tần số quét màn hình (60Hz / 90Hz / 120Hz+):
 * - Vuốt (overscroll): mềm mại, đàn hồi tự nhiên như dây thun đệm hơi.
 * - Popup / Dialog: thu phóng mượt mà (vào bung nhẹ, ra thu gọn sạch trước khi ẩn).
 * - Chuyển trang / Mở từ avatar: bung tròn tràn màn hình giống mở icon ứng dụng trên launcher.
 */
@Immutable
data class MotionProfile(
    val hz: Int = 60,
    val tabSlideFraction: Float = 0.06f,
    val tabScaleDelta: Float = 0f,
    val tabDurationMs: Int = 195,
    val drillSlideFraction: Float = 0.18f,
    val drillParallaxFraction: Float = 0.06f,
    val drillDurationInMs: Int = 225,
    val drillDurationOutMs: Int = 190,
    val fadeInMs: Int = 125,
    val fadeOutMs: Int = 80,
    val tabStiffness: Float = 600f,
    val tabDamping: Float = 0.95f,
    val drillStiffness: Float = 560f,
    val drillDamping: Float = 0.93f,
    val barStiffness: Float = 620f,
    val barDamping: Float = 0.93f,
    val overscrollStiffness: Float = 215f,
    val overscrollDamping: Float = 0.76f,
    val overscrollMaxStretch: Float = 0.095f,
    val containerExpandStiffness: Float = 360f,
    val containerExpandDamping: Float = 0.88f,
    val containerCollapseStiffness: Float = 410f,
    val containerCollapseDamping: Float = 0.92f,
    val popupEnterStiffness: Float = 430f,
    val popupEnterDamping: Float = 0.80f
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
            visibilityThreshold = 0.001f
        )
    } else {
        tween(durationMillis = drillDurationInMs, easing = EmphasizedDecelerateEasing)
    }

    fun drillOutSpec(): AnimationSpec<Float> = if (isHighRefresh) {
        spring(
            dampingRatio = 0.96f,
            stiffness = drillStiffness + 90f,
            visibilityThreshold = 0.001f
        )
    } else {
        tween(durationMillis = drillDurationOutMs, easing = CrispOutEasing)
    }

    /**
     * Lò xo phóng to/thu nhỏ giống icon ứng dụng trên launcher khi mở Trang cá nhân / Ảnh toàn màn hình.
     */
    fun containerExpandSpec(): AnimationSpec<Float> = if (isHighRefresh) {
        spring(
            dampingRatio = containerExpandDamping,
            stiffness = containerExpandStiffness,
            visibilityThreshold = 0.001f
        )
    } else {
        tween(durationMillis = 310, easing = EmphasizedDecelerateEasing)
    }

    fun containerCollapseSpec(): AnimationSpec<Float> = if (isHighRefresh) {
        spring(
            dampingRatio = containerCollapseDamping,
            stiffness = containerCollapseStiffness,
            visibilityThreshold = 0.001f
        )
    } else {
        tween(durationMillis = 250, easing = CrispOutEasing)
    }

    fun profileEnterSpec(): AnimationSpec<Float> = containerExpandSpec()
    fun profileExitSpec(): AnimationSpec<Float> = containerCollapseSpec()

    /**
     * Lò xo thu phóng đồng bộ cho toàn bộ Popup / Dialog / Reaction Bar / Video Viewer.
     */
    fun popupEnterSpec(): AnimationSpec<Float> = if (isHighRefresh) {
        spring(
            dampingRatio = popupEnterDamping,
            stiffness = popupEnterStiffness,
            visibilityThreshold = 0.002f
        )
    } else {
        tween(durationMillis = 220, easing = EmphasizedDecelerateEasing)
    }

    fun popupExitSpec(): AnimationSpec<Float> = tween(
        durationMillis = if (isUltraRefresh) 155 else 170,
        easing = EmphasizedAccelerateEasing
    )

    fun sheetEnterSpec(): AnimationSpec<Float> = if (isHighRefresh) {
        spring(
            dampingRatio = 0.86f,
            stiffness = if (isUltraRefresh) 470f else 410f,
            visibilityThreshold = 0.002f
        )
    } else {
        tween(durationMillis = 230, easing = EmphasizedDecelerateEasing)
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
        visibilityThreshold = 0.5f
    )

    fun iconScaleSpring(): AnimationSpec<Float> = spring(
        dampingRatio = 0.80f,
        stiffness = if (isUltraRefresh) 760f else if (isHighRefresh) 660f else 540f,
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
                tabStiffness = 740f,
                tabDamping = 0.95f,
                drillStiffness = 680f,
                drillDamping = 0.93f,
                barStiffness = 760f,
                barDamping = 0.93f,
                overscrollStiffness = 265f,
                overscrollDamping = 0.77f,
                overscrollMaxStretch = 0.095f,
                containerExpandStiffness = 410f,
                containerExpandDamping = 0.88f,
                containerCollapseStiffness = 460f,
                containerCollapseDamping = 0.92f,
                popupEnterStiffness = 500f,
                popupEnterDamping = 0.79f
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
                tabStiffness = 620f,
                tabDamping = 0.94f,
                drillStiffness = 580f,
                drillDamping = 0.93f,
                barStiffness = 650f,
                barDamping = 0.93f,
                overscrollStiffness = 238f,
                overscrollDamping = 0.76f,
                overscrollMaxStretch = 0.095f,
                containerExpandStiffness = 375f,
                containerExpandDamping = 0.88f,
                containerCollapseStiffness = 425f,
                containerCollapseDamping = 0.92f,
                popupEnterStiffness = 450f,
                popupEnterDamping = 0.80f
            )
            else -> MotionProfile(hz = hz.coerceAtLeast(60))
        }
    }
}

val LocalMotionProfile = compositionLocalOf { MotionProfile() }

/**
 * Lưu tọa độ màn hình (Rect trong root) mà KHÔNG kích hoạt recomposition khi cuộn danh sách 120Hz.
 */
class BoundsHolder(var rect: Rect? = null)

@Composable
fun rememberBoundsHolder(): BoundsHolder = remember { BoundsHolder() }

fun Modifier.captureBounds(holder: BoundsHolder): Modifier = this.onGloballyPositioned { coords ->
    if (coords.isAttached) {
        val r = coords.boundsInRoot()
        if (r.width > 1f && r.height > 1f) {
            holder.rect = r
        }
    }
}

/**
 * Shape cắt khung biến hình từ hình tròn của Avatar / khung bo góc của ảnh
 * phóng dần ra tràn toàn màn hình (giống mở icon app trên Android/iOS launcher).
 */
class MorphingContainerShape(
    private val progress: Float,
    private val origin: Rect,
    private val startCornerPx: Float? = null,
    private val endCornerPx: Float = 0f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val p = progress.coerceIn(0f, 1f)
        val left = origin.left + (0f - origin.left) * p
        val top = origin.top + (0f - origin.top) * p
        val right = origin.right + (size.width - origin.right) * p
        val bottom = origin.bottom + (size.height - origin.bottom) * p
        val originRadius = startCornerPx ?: (min(origin.width, origin.height) / 2f)
        val maxSafeRadius = min(abs(right - left), abs(bottom - top)) / 2f
        val radius = (originRadius + (endCornerPx - originRadius) * p).coerceIn(0f, maxSafeRadius)
        return Outline.Rounded(
            RoundRect(
                left = left,
                top = top,
                right = right,
                bottom = bottom,
                cornerRadius = CornerRadius(radius, radius)
            )
        )
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MorphingContainerShape) return false
        return progress == other.progress &&
            origin == other.origin &&
            startCornerPx == other.startCornerPx &&
            endCornerPx == other.endCornerPx
    }

    override fun hashCode(): Int {
        var result = progress.hashCode()
        result = 31 * result + origin.hashCode()
        result = 31 * result + (startCornerPx?.hashCode() ?: 0)
        result = 31 * result + endCornerPx.hashCode()
        return result
    }
}

/**
 * Bộ chuyển cửa sổ đồng bộ theo MotionProfile hiện tại.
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
            animationSpec = tween(motion.fadeInMs + 55, easing = CrispOutEasing),
            initialOffsetX = { (it * 0.14f * dir).toInt() }
        ) + scaleIn(
            initialScale = 0.96f,
            animationSpec = tween(motion.fadeInMs + 55, easing = CrispOutEasing)
        ) + fadeIn(tween(motion.fadeInMs, easing = EmphasizedDecelerateEasing))

        val exit = slideOutHorizontally(
            animationSpec = tween(motion.fadeOutMs + 30, easing = EmphasizedAccelerateEasing),
            targetOffsetX = { -(it * 0.10f * dir).toInt() }
        ) + scaleOut(
            targetScale = 0.96f,
            animationSpec = tween(motion.fadeOutMs + 30, easing = EmphasizedAccelerateEasing)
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
                initialScale = 0.94f,
                animationSpec = tween(motion.drillDurationInMs + 35, easing = CrispOutEasing)
            ) + fadeIn(tween(motion.fadeInMs + 50, easing = EmphasizedDecelerateEasing))) togetherWith
                (scaleOut(
                    targetScale = 1.03f,
                    animationSpec = tween(motion.fadeOutMs + 60, easing = EmphasizedAccelerateEasing)
                ) + fadeOut(tween(motion.fadeOutMs + 35)))
        } else {
            (scaleIn(
                initialScale = 1.03f,
                animationSpec = tween(motion.drillDurationInMs + 25, easing = CrispOutEasing)
            ) + fadeIn(tween(motion.fadeInMs + 45))) togetherWith
                (scaleOut(
                    targetScale = 0.94f,
                    animationSpec = tween(motion.fadeOutMs + 50, easing = EmphasizedAccelerateEasing)
                ) + fadeOut(tween(motion.fadeOutMs + 25)))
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
 * HIỆU ỨNG STRETCH OVERSCROLL MỀM ĐỒNG BỘ TOÀN ỨNG DỤNG:
 * - LocalOverscrollConfiguration đã đặt null trong LatteTheme để loại bỏ kéo kép với hệ điều hành.
 * - Kéo dẻo, độ cản lũy tiến mềm mại và nhả lò xo êm ái tự khớp tần số quét (60/90/120Hz+).
 */
@Composable
fun Modifier.stretchOverscroll(
    orientation: Orientation = Orientation.Vertical,
    maxStretchRatio: Float = 0f
): Modifier {
    val scope = rememberCoroutineScope()
    val motion = LocalMotionProfile.current
    val resolvedMaxStretch = if (maxStretchRatio > 0f) maxStretchRatio else motion.overscrollMaxStretch
    val overscrollAmount = remember { Animatable(0f, visibilityThreshold = 0.5f) }
    val snapBackSpring = remember(motion.overscrollStiffness, motion.overscrollDamping) {
        motion.overscrollSpring()
    }

    val nestedConnection = remember(orientation, resolvedMaxStretch, snapBackSpring) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val current = overscrollAmount.value
                if (abs(current) > 0.5f && source == NestedScrollSource.UserInput) {
                    val delta = if (orientation == Orientation.Vertical) available.y else available.x
                    if (delta != 0f && sign(delta) != sign(current)) {
                        val next = if (abs(delta) >= abs(current)) 0f else current + delta * 0.78f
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
                    if (abs(leftover) > 0.4f) {
                        val damping = 1f / (1f + abs(overscrollAmount.value) / 420f)
                        val target = (overscrollAmount.value + leftover * 0.56f * damping)
                            .coerceIn(-880f, 880f)
                        if (abs(target - overscrollAmount.value) > 0.4f) {
                            scope.launch { overscrollAmount.snapTo(target) }
                        }
                        return available
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val leftoverVel = if (orientation == Orientation.Vertical) available.y else available.x
                if (abs(leftoverVel) > 130f && abs(overscrollAmount.value) < 32f) {
                    val impulse = (leftoverVel * 0.044f).coerceIn(-310f, 310f)
                    overscrollAmount.snapTo((overscrollAmount.value + impulse).coerceIn(-880f, 880f))
                }
                if (abs(overscrollAmount.value) > 0.5f) {
                    overscrollAmount.animateTo(
                        targetValue = 0f,
                        initialVelocity = leftoverVel * 0.14f,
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
                    if (!anyPressed && abs(overscrollAmount.value) > 0.5f && !overscrollAmount.isRunning) {
                        scope.launch {
                            overscrollAmount.animateTo(0f, snapBackSpring)
                        }
                    }
                }
            }
        }
        .graphicsLayer {
            val raw = overscrollAmount.value
            if (abs(raw) > 0.4f) {
                val normalized = (abs(raw) / 880f).coerceIn(0f, 1f)
                val eased = 1f - (1f - normalized) * (1f - normalized)
                val stretchDelta = eased * resolvedMaxStretch
                if (orientation == Orientation.Vertical) {
                    transformOrigin = if (raw > 0f) {
                        TransformOrigin(0.5f, 0f)
                    } else {
                        TransformOrigin(0.5f, 1f)
                    }
                    scaleY = 1f + stretchDelta
                    translationY = raw * 0.042f
                } else {
                    transformOrigin = if (raw > 0f) {
                        TransformOrigin(0f, 0.5f)
                    } else {
                        TransformOrigin(1f, 0.5f)
                    }
                    scaleX = 1f + stretchDelta
                    translationX = raw * 0.042f
                }
            }
        }
}

/**
 * Hiệu ứng thu phóng êm khi nội dung popup / sheet vừa hiện ra.
 */
@Composable
fun Modifier.expressiveSheetSurface(): Modifier {
    val motion = LocalMotionProfile.current
    val progress = remember { Animatable(0f, visibilityThreshold = 0.002f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, motion.sheetEnterSpec())
    }
    return this.graphicsLayer {
        val p = progress.value.coerceIn(0f, 1f)
        val scale = 0.945f + 0.055f * p
        scaleX = scale
        scaleY = scale
        translationY = (1f - p) * 20f
        alpha = (0.55f + 0.45f * p).coerceIn(0f, 1f)
    }
}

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
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = if (isPressed) {
            tween(durationMillis = 48, easing = CrispOutEasing)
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
