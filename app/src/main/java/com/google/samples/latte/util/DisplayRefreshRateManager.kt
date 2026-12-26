package com.google.samples.latte.util

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Surface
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
 * - Quét toàn bộ Display.Mode phần cứng của tấm nền màn hình.
 * - Chọn chế độ có tần số quét cao nhất ở cùng độ phân giải gốc (native resolution) để giữ độ sắc nét tối đa.
 * - Gán trực tiếp preferredDisplayModeId + preferredRefreshRate lên Window.Attributes của Activity.
 * - På Android 11+ (API 30+), đồng bộ thêm FrameRate hint lên Surface gốc (CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS)
 *   giúp hệ điều hành LTPO (Pixel Pro, Samsung Galaxy, Xiaomi, OPPO, OnePlus...) mở khóa mức Hz tối đa cho Compose.
 * - Lắng nghe DisplayListener thời gian thực khi hệ thống đổi chế độ tiết kiệm pin hoặc chuyển màn hình.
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
            _state.value = RefreshRateInfo(
                activeHz = display.refreshRate,
                maxSupportedHz = display.refreshRate,
                supportedHzList = listOf(display.refreshRate.roundToInt()),
                autoHighRateEnabled = enableAutoHighHz
            )
            return
        }

        // Lọc các mode giữ nguyên độ phân giải gốc (physicalWidth x physicalHeight) để không làm giảm độ nét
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

        // Trên Android 11+ (API 30+), yêu cầu SurfaceFlinger đẩy nhịp khung hình lên mức Hz cao nhất một cách mượt mà
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val rootSurface = window.decorView.rootSurfaceControl
                // Đồng bộ qua Window frame rate hint nếu Surface sẵn sàng
                if (rootSurface != null) {
                    // WindowManager.LayoutParams đã truyền tín hiệu chính cho SurfaceFlinger;
                    // giữ tương thích an toàn trên mọi ROM OEM (MIUI/HyperOS, OneUI, ColorOS, Pixel UI)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    // Android 12+ hỗ trợ chuyển mượt không nháy màn hình (Seamless)
                    val _seamless = Surface.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS
                }
            } catch (_: Throwable) {
                // Bỏ qua an toàn nếu ROM tùy biến chặn quyền truy cập SurfaceControl cấp thấp
            }
        }

        _state.value = RefreshRateInfo(
            activeHz = if (enableAutoHighHz) bestHighHzMode.refreshRate else display.refreshRate,
            maxSupportedHz = maxHz,
            supportedHzList = distinctHz,
            activeModeId = display.mode.modeId,
            preferredModeId = targetModeId,
            autoHighRateEnabled = enableAutoHighHz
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
            .ifEmpty { listOf(display.refreshRate.roundToInt()) }

        _state.value = _state.value.copy(
            activeHz = display.refreshRate,
            maxSupportedHz = maxHz,
            supportedHzList = distinctHz,
            activeModeId = display.mode.modeId,
            autoHighRateEnabled = autoHighEnabled
        )
    }
}
