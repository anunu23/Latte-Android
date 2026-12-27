package com.google.samples.latte.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.util.Base64
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.Options
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Nén ảnh nội bộ (content:// hoặc file://) sang chuỗi data:image/jpeg;base64,...
 * để chia sẻ đồng bộ qua Firebase Realtime Database trên gói miễn phí Spark (không cần Storage).
 */
object ImageUploadEncoder {

    suspend fun encodeAvatarUri(context: Context, rawUrl: String): String =
        encodeIfLocalUri(context, rawUrl, maxDimensionPx = 280, quality = 68, maxBytes = 120_000)

    suspend fun encodeCoverUri(context: Context, rawUrl: String): String =
        encodeIfLocalUri(context, rawUrl, maxDimensionPx = 840, quality = 62, maxBytes = 200_000)

    suspend fun encodePostImageUri(context: Context, rawUrl: String): String =
        encodeIfLocalUri(context, rawUrl, maxDimensionPx = 800, quality = 62, maxBytes = 180_000)

    suspend fun encodeChatImageUri(context: Context, rawUrl: String): String =
        encodeIfLocalUri(context, rawUrl, maxDimensionPx = 760, quality = 62, maxBytes = 160_000)

    suspend fun encodeStickerUri(context: Context, rawUrl: String): String =
        withContext(Dispatchers.IO) {
            val trimmed = rawUrl.trim()
            if (trimmed.isBlank()) return@withContext ""
            if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("data:image/", ignoreCase = true)
            ) {
                return@withContext trimmed
            }
            if (!trimmed.startsWith("content://", ignoreCase = true) &&
                !trimmed.startsWith("file://", ignoreCase = true)
            ) {
                return@withContext ""
            }
            val uri = try { Uri.parse(trimmed) } catch (_: Exception) { return@withContext "" }
            val bitmap = decodeScaledBitmap(context, uri, 280) ?: return@withContext ""
            try {
                val resized = ensureMaxDimension(bitmap, 280)
                val baos = ByteArrayOutputStream()
                val fmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                resized.compress(fmt, 78, baos)
                var bytes = baos.toByteArray()
                var mime = "image/webp"
                if (bytes.size > 95_000) {
                    baos.reset()
                    resized.compress(fmt, 55, baos)
                    bytes = baos.toByteArray()
                }
                if (bytes.isEmpty()) {
                    baos.reset()
                    resized.compress(Bitmap.CompressFormat.JPEG, 72, baos)
                    bytes = baos.toByteArray()
                    mime = "image/jpeg"
                }
                if (resized !== bitmap) resized.recycle()
                bitmap.recycle()
                "data:$mime;base64,${Base64.encodeToString(bytes, Base64.NO_WRAP)}"
            } catch (_: Exception) {
                try { bitmap.recycle() } catch (_: Exception) {}
                ""
            }
        }

    suspend fun encodeIfLocalUri(
        context: Context,
        rawUrl: String,
        maxDimensionPx: Int = 800,
        quality: Int = 62,
        maxBytes: Int = 180_000
    ): String = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return@withContext ""
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("data:image/", ignoreCase = true)
        ) {
            return@withContext trimmed
        }
        if (!trimmed.startsWith("content://", ignoreCase = true) &&
            !trimmed.startsWith("file://", ignoreCase = true)
        ) {
            return@withContext trimmed
        }

        val uri = try {
            Uri.parse(trimmed)
        } catch (_: Exception) {
            return@withContext ""
        }

        val bitmap = decodeScaledBitmap(context, uri, maxDimensionPx) ?: return@withContext ""
        return@withContext try {
            val resized = ensureMaxDimension(bitmap, maxDimensionPx)
            val baos = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(40, 88), baos)
            var bytes = baos.toByteArray()

            // Giảm nhẹ chất lượng nếu ảnh vẫn nặng để giữ RTDB nhanh và tránh vượt giới hạn gói tin
            if (bytes.size > maxBytes) {
                baos.reset()
                resized.compress(Bitmap.CompressFormat.JPEG, 48, baos)
                bytes = baos.toByteArray()
            }

            if (resized !== bitmap) resized.recycle()
            bitmap.recycle()

            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:image/jpeg;base64,$b64"
        } catch (_: Exception) {
            try {
                bitmap.recycle()
            } catch (_: Exception) {
            }
            ""
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDimensionPx: Int): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val w = info.size.width
                    val h = info.size.height
                    val largest = max(w, h)
                    if (largest > maxDimensionPx && largest > 0) {
                        val scale = maxDimensionPx.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).roundToInt().coerceAtLeast(1),
                            (h * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun ensureMaxDimension(source: Bitmap, maxDimensionPx: Int): Bitmap {
        val largest = max(source.width, source.height)
        if (largest <= maxDimensionPx || largest <= 0) return source
        val scale = maxDimensionPx.toFloat() / largest.toFloat()
        val targetW = (source.width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (source.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqMax: Int): Int {
        var inSampleSize = 1
        val largest = max(width, height)
        if (largest > reqMax && reqMax > 0) {
            while ((largest / inSampleSize) > reqMax * 2) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}

/**
 * Custom Coil Fetcher hỗ trợ hiển thị ảnh Base64 dạng data:image/...;base64,...
 * Đăng ký cả Factory<Uri> (do Coil 2.x StringMapper chuyển String -> Uri trước Fetcher)
 * lẫn Factory<String> để đảm bảo hoạt động trên mọi AsyncImage / SubcomposeAsyncImage / thông báo.
 */
class DataUriFetcher(
    private val data: String,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val commaIndex = data.indexOf("base64,")
        if (commaIndex == -1) return null
        val header = data.substring(0, commaIndex).lowercase(Locale.ROOT)
        val isAnimatedCandidate = header.contains("image/gif") || header.contains("image/webp")
        val encoded = data.substring(commaIndex + 7)
        val bytes = try {
            Base64.decode(encoded, Base64.DEFAULT)
        } catch (_: Exception) {
            return null
        }

        // Hỗ trợ phát động GIF & WebP inline trên Android 9+ (API 28+) bằng ImageDecoder
        if (isAnimatedCandidate && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val animatedDrawable = try {
                val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
                ImageDecoder.decodeDrawable(source) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } catch (_: Exception) {
                null
            }
            if (animatedDrawable != null) {
                if (animatedDrawable is AnimatedImageDrawable) {
                    animatedDrawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                    animatedDrawable.start()
                }
                return DrawableResult(
                    drawable = animatedDrawable,
                    isSampled = false,
                    dataSource = DataSource.MEMORY
                )
            }
        }

        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        return DrawableResult(
            drawable = BitmapDrawable(options.context.resources, bitmap),
            isSampled = false,
            dataSource = DataSource.MEMORY
        )
    }

    class UriFactory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (!data.scheme.equals("data", ignoreCase = true)) return null
            val raw = data.toString()
            return if (raw.contains("base64,")) DataUriFetcher(raw, options) else null
        }
    }

    class StringFactory : Fetcher.Factory<String> {
        override fun create(data: String, options: Options, imageLoader: ImageLoader): Fetcher? {
            return if (data.startsWith("data:image/", ignoreCase = true) && data.contains("base64,")) {
                DataUriFetcher(data, options)
            } else {
                null
            }
        }
    }
}
