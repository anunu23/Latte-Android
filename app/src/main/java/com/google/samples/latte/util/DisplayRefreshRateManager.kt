package com.google.samples.latte.util

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.WindowManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

data class RefreshRateInfo(
    val activeHz: Float = 60f,
    val maxSupportedHz: Float = 60f,
    val supportedHzList: List<Int> = listOf(60),
    val activeModeId: Int = 0,
    val preferredModeId: Int = 0,
    val autoHighRateEnabled: Boolean = true
) {
    val activeHzRounded: Int get() = activeHz.roundToInt().coerceAtLeast(60)
    val maxHzRounded: Int get() = maxSupportedHz.roundToInt().coerceAtLeast(60)
}

/**
 * Bộ quản lý nhận diện & áp dụng tần số quét màn hình tự động (60Hz / 90Hz / 120Hz / 144Hz / 165Hz):
 * - Chọn Display.Mode có tần số quét cao nhất giữ nguyên độ phân giải gốc.
 * - Gán preferredDisplayModeId + preferredRefreshRate lên Window.Attributes.
 * - Chỉ phát StateFlow mới khi thông số thực sự thay đổi để tránh recomposition thừa ở LatteTheme.
 */
object DisplayRefreshRateManager {

    private val _state = MutableStateFlow(RefreshRateInfo())
    val state: StateFlow<RefreshRateInfo> = _state.asStateFlow()

    private var displayListener: DisplayManager.DisplayListener? = null

    fun attachAndApply(activity: Activity, enableAutoHighHz: Boolean = _state.value.autoHighRateEnabled) {
        val displayManager = activity.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        applyOptimalRefreshRate(activity, enableAutoHighHz)

        if (displayListener == null && displayManager != null) {
            val listener = object : DisplayManager.DisplayListener {
                override fun onDisplayAdded(displayId: Int) = Unit
                override fun onDisplayRemoved(displayId: Int) = Unit
                override fun onDisplayChanged(displayId: Int) {
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        readAndUpdateDisplayState(activity, _state.value.autoHighRateEnabled)
                    }
                }
            }
            displayManager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
            displayListener = listener
        }
    }

    fun detach(context: Context) {
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        displayListener?.let {
            displayManager?.unregisterDisplayListener(it)
        }
        displayListener = null
    }

    fun setAutoHighRefreshRate(activity: Activity, enabled: Boolean) {
        applyOptimalRefreshRate(activity, enabled)
    }

    private fun getActivityDisplay(activity: Activity): Display? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                activity.display
            } catch (_: UnsupportedOperationException) {
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay
            }
        } else {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay
        }
    }

    fun applyOptimalRefreshRate(activity: Activity, enableAutoHighHz: Boolean) {
        val display = getActivityDisplay(activity) ?: return
        val supportedModes = display.supportedModes.orEmpty()
        val currentMode = display.mode

        if (supportedModes.isEmpty()) {
            emitIfChanged(
                RefreshRateInfo(
                    activeHz = display.refreshRate,
                    maxSupportedHz = display.refreshRate,
                    supportedHzList = listOf(display.refreshRate.roundToInt().coerceAtLeast(60)),
                    autoHighRateEnabled = enableAutoHighHz
                )
            )
            return
        }

        val sameResModes = supportedModes.filter {
            it.physicalWidth == currentMode.physicalWidth &&
                it.physicalHeight == currentMode.physicalHeight
        }.ifEmpty { supportedModes.toList() }

        val bestHighHzMode = sameResModes.maxByOrNull { it.refreshRate } ?: currentMode
        val maxHz = supportedModes.maxOfOrNull { it.refreshRate } ?: currentMode.refreshRate
        val distinctHz = supportedModes
            .map { it.refreshRate.roundToInt() }
            .distinct()
            .sorted()

        val window = activity.window
        val params: WindowManager.LayoutParams = window.attributes

        val targetModeId = if (enableAutoHighHz) bestHighHzMode.modeId else 0
        val targetHz = if (enableAutoHighHz) bestHighHzMode.refreshRate else 0f

        if (params.preferredDisplayModeId != targetModeId || params.preferredRefreshRate != targetHz) {
            params.preferredDisplayModeId = targetModeId
            params.preferredRefreshRate = targetHz
            window.attributes = params
        }

        emitIfChanged(
            RefreshRateInfo(
                activeHz = if (enableAutoHighHz) bestHighHzMode.refreshRate else display.refreshRate,
                maxSupportedHz = maxHz,
                supportedHzList = distinctHz,
                activeModeId = display.mode.modeId,
                preferredModeId = targetModeId,
                autoHighRateEnabled = enableAutoHighHz
            )
        )
    }

    private fun readAndUpdateDisplayState(activity: Activity, autoHighEnabled: Boolean) {
        val display = getActivityDisplay(activity) ?: return
        val supportedModes = display.supportedModes.orEmpty()
        val maxHz = supportedModes.maxOfOrNull { it.refreshRate } ?: display.refreshRate
        val distinctHz = supportedModes
            .map { it.refreshRate.roundToInt() }
            .distinct()
            .sorted()
            .ifEmpty { listOf(display.refreshRate.roundToInt().coerceAtLeast(60)) }

        emitIfChanged(
            _state.value.copy(
                activeHz = display.refreshRate,
                maxSupportedHz = maxHz,
                supportedHzList = distinctHz,
                activeModeId = display.mode.modeId,
                autoHighRateEnabled = autoHighEnabled
            )
        )
    }

    private fun emitIfChanged(next: RefreshRateInfo) {
        val prev = _state.value
        if (
            prev.activeHzRounded != next.activeHzRounded ||
            prev.maxHzRounded != next.maxHzRounded ||
            prev.supportedHzList != next.supportedHzList ||
            prev.activeModeId != next.activeModeId ||
            prev.preferredModeId != next.preferredModeId ||
            prev.autoHighRateEnabled != next.autoHighRateEnabled
        ) {
            _state.value = next
        }
    }
}
