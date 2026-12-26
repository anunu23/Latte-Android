package com.google.samples.latte.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import com.google.samples.latte.util.DisplayRefreshRateManager
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val EmphasizedDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
val EmphasizedAccelerateEasing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

object GoogleWindowTransitions {

    fun sharedAxisX(forward: Boolean): ContentTransform {
        val enter = slideInHorizontally(
            animationSpec = spring(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessMediumLow
            ),
            initialOffsetX = { fullWidth ->
                if (forward) (fullWidth * 0.26f).toInt() else -(fullWidth * 0.26f).toInt()
            }
        ) + fadeIn(
            animationSpec = tween(
                durationMillis = 240,
                delayMillis = 30,
                easing = EmphasizedDecelerateEasing
            )
        ) + scaleIn(
            initialScale = 0.955f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )

        val exit = slideOutHorizontally(
            animationSpec = tween(durationMillis = 190, easing = EmphasizedAccelerateEasing),
            targetOffsetX = { fullWidth ->
                if (forward) -(fullWidth * 0.18f).toInt() else (fullWidth * 0.18f).toInt()
            }
        ) + fadeOut(
            animationSpec = tween(durationMillis = 140, easing = FastOutLinearInEasing)
        ) + scaleOut(
            targetScale = 0.96f,
            animationSpec = tween(durationMillis = 190, easing = EmphasizedAccelerateEasing)
        )

        return (enter togetherWith exit).apply {
            targetContentZIndex = if (forward) 1f else 0f
        }
    }

    fun sharedAxisZ(drillingIn: Boolean): ContentTransform {
        return if (drillingIn) {
            val enter = slideInHorizontally(
                animationSpec = spring(
                    dampingRatio = 0.84f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                initialOffsetX = { (it * 0.32f).toInt() }
            ) + scaleIn(
                initialScale = 0.91f,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(
                animationSpec = tween(240, easing = EmphasizedDecelerateEasing)
            )

            val exit = slideOutHorizontally(
                animationSpec = tween(210, easing = EmphasizedAccelerateEasing),
                targetOffsetX = { -(it * 0.14f).toInt() }
            ) + scaleOut(
                targetScale = 0.935f,
                animationSpec = tween(210, easing = EmphasizedAccelerateEasing)
            ) + fadeOut(
                animationSpec = tween(165, easing = FastOutLinearInEasing)
            )

            (enter togetherWith exit).apply { targetContentZIndex = 2f }
        } else {
            val enter = slideInHorizontally(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                initialOffsetX = { -(it * 0.18f).toInt() }
            ) + scaleIn(
                initialScale = 0.94f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(
                animationSpec = tween(220, easing = EmphasizedDecelerateEasing)
            )

            val exit = slideOutHorizontally(
                animationSpec = tween(205, easing = EmphasizedAccelerateEasing),
                targetOffsetX = { (it * 0.34f).toInt() }
            ) + scaleOut(
                targetScale = 0.90f,
                animationSpec = tween(205, easing = EmphasizedAccelerateEasing)
            ) + fadeOut(
                animationSpec = tween(155, easing = FastOutLinearInEasing)
            )

            (enter togetherWith exit).apply { targetContentZIndex = 0f }
        }
    }

    fun authToHomeTransition(enteringHome: Boolean): ContentTransform {
        return if (enteringHome) {
            (scaleIn(
                initialScale = 0.88f,
                animationSpec = spring(
                    dampingRatio = 0.80f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(tween(280, easing = EmphasizedDecelerateEasing))) togetherWith
                (scaleOut(
                    targetScale = 1.06f,
                    animationSpec = tween(210, easing = EmphasizedAccelerateEasing)
                ) + fadeOut(tween(170)))
        } else {
            (scaleIn(
                initialScale = 1.05f,
                animationSpec = tween(250, easing = EmphasizedDecelerateEasing)
            ) + fadeIn(tween(230))) togetherWith
                (scaleOut(
                    targetScale = 0.92f,
                    animationSpec = tween(195, easing = EmphasizedAccelerateEasing)
                ) + fadeOut(tween(155)))
        }
    }

    fun topPlayerEnter(): EnterTransition =
        expandVertically(
            expandFrom = Alignment.Top,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow
            )
        ) + slideInVertically(
            initialOffsetY = { -it / 2 },
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow
            )
        ) + fadeIn(tween(210))

    fun topPlayerExit(): ExitTransition =
        shrinkVertically(
            shrinkTowards = Alignment.Top,
            animationSpec = tween(185, easing = EmphasizedAccelerateEasing)
        ) + fadeOut(tween(145))
}

/**
 * HIỆU ỨNG STRETCH OVERSCROLL ĐÀN HỒI XUYÊN SUỐT (Tự động tinh chỉnh độ cứng lò xo theo tần số quét Hz):
 * - Trên màn hình 90Hz / 120Hz / 144Hz, lò xo phản hồi mượt từng sub-frame thông qua Compose FrameClock.
 * - Hỗ trợ cả kéo vượt biên bằng tay (onPostScroll) lẫn lực hất quán tính chạm biên (onPostFling).
 */
fun Modifier.stretchOverscroll(
    orientation: Orientation = Orientation.Vertical,
    maxStretchRatio: Float = 0.115f
): Modifier = composed {
    val scope = rememberCoroutineScope()
    val overscrollAmount = remember { Animatable(0f) }
    val hzState by DisplayRefreshRateManager.state.collectAsState()

    val snapBackSpring = remember(hzState.activeHzRounded) {
        val stiffness = if (hzState.activeHzRounded >= 90) {
            460f // Khớp mượt với nhịp khung hình cao 90Hz-144Hz
        } else {
            Spring.StiffnessMediumLow
        }
        spring<Float>(
            dampingRatio = 0.74f,
            stiffness = stiffness
        )
    }

    val nestedConnection = remember(orientation, maxStretchRatio, snapBackSpring) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val current = overscrollAmount.value
                if (abs(current) > 0.5f && source == NestedScrollSource.UserInput) {
                    val delta = if (orientation == Orientation.Vertical) available.y else available.x
                    if (delta != 0f && sign(delta) != sign(current)) {
                        val next = if (abs(delta) >= abs(current)) 0f else current + delta * 0.7f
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
                    if (abs(leftover) > 0.1f) {
                        val damping = 1f / (1f + abs(overscrollAmount.value) / 340f)
                        val target = (overscrollAmount.value + leftover * 0.58f * damping)
                            .coerceIn(-960f, 960f)
                        scope.launch { overscrollAmount.snapTo(target) }
                        return available
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val leftoverVel = if (orientation == Orientation.Vertical) available.y else available.x
                if (abs(leftoverVel) > 110f && abs(overscrollAmount.value) < 30f) {
                    val impulse = (leftoverVel * 0.052f).coerceIn(-360f, 360f)
                    overscrollAmount.snapTo(overscrollAmount.value + impulse)
                }
                if (abs(overscrollAmount.value) > 0.01f) {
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

    this
        .nestedScroll(nestedConnection)
        .pointerInput(orientation) {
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
            if (abs(raw) > 0.2f) {
                val normalized = (abs(raw) / 960f).coerceIn(0f, 1f)
                val stretchDelta = normalized * maxStretchRatio
                if (orientation == Orientation.Vertical) {
                    transformOrigin = if (raw > 0f) {
                        TransformOrigin(0.5f, 0f)
                    } else {
                        TransformOrigin(0.5f, 1f)
                    }
                    scaleY = 1f + stretchDelta
                    translationY = raw * 0.045f
                } else {
                    transformOrigin = if (raw > 0f) {
                        TransformOrigin(0f, 0.5f)
                    } else {
                        TransformOrigin(1f, 0.5f)
                    }
                    scaleX = 1f + stretchDelta
                    translationX = raw * 0.045f
                }
            }
        }
}

fun Modifier.expressiveItemEntrance(index: Int = 0): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val staggerDelay = (index.coerceIn(0, 8) * 20).toLong()
        if (staggerDelay > 0L) {
            delay(staggerDelay)
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }
    this.graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        val scale = 0.945f + (0.055f * p)
        scaleX = scale
        scaleY = scale
        translationY = (1f - p) * 24f
    }
}

fun Modifier.expressivePressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.968f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
