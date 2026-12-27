package com.google.samples.latte.util

import android.Manifest
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Xuất ảnh (chuyển sang `.jpg`) & GIF (giữ nguyên `.gif`) từ kho mã hoá `LocalMediaVault`
 * (hoặc `latte-media://`, `data:image/`, `content://`, `file://`, `https://`):
 * - Lưu về Thư viện ảnh tại `Pictures/Latte` (bản trong vault vẫn giữ nguyên mã hoá AES-256-GCM).
 * - Chia sẻ qua `FileProvider` (`cacheDir/latte_share/`), tự dọn tệp tạm quá 10 phút.
 */
object MediaExportHelper {
    private const val SHARE_DIR_NAME = "latte_share"
    private const val SHARE_EXPIRE_MS = 10L * 60L * 1000L
    private const val MAX_EXPORT_BYTES = 12L * 1024L * 1024L // 12 MB
    private const val GALLERY_SUBFOLDER = "Latte"

    fun needsLegacyStoragePermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return false
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) != PackageManager.PERMISSION_GRANTED
    }

    suspend fun loadRawBytes(
        context: Context,
        rawUrl: String
    ): Result<Pair<ByteArray, String>> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Không có đường dẫn ảnh hợp lệ."))
        }

        // 1. Đã là URI kho mã hoá latte-vault://
        if (LocalMediaVault.isVaultUri(trimmed)) {
            val pair = LocalMediaVault.readDecryptedFromVaultUri(appCtx, trimmed)
                ?: return@withContext Result.failure(IllegalStateException("Ảnh đã bị dọn khỏi bộ nhớ máy."))
            return@withContext Result.success(pair)
        }

        // 2. URI trung chuyển latte-media:// (ưu tiên đọc từ vault, nếu chưa có thì tải tạm về vault)
        if (SharedMediaCloudSync.isSharedMediaUri(trimmed)) {
            val mediaId = SharedMediaCloudSync.mediaIdFromUri(trimmed)
            val ext = SharedMediaCloudSync.extFromUri(trimmed)
            val catHint = SharedMediaCloudSync.inferCategory(trimmed)
            val localEntry = LocalMediaVault.findEntry(appCtx, mediaId, ext, catHint)
            if (localEntry != null) {
                val plain = LocalMediaVault.readDecryptedBytes(localEntry.file)
                if (plain != null && plain.isNotEmpty()) {
                    return@withContext Result.success(plain to localEntry.ext)
                }
            }
            val viewerUid = try { FirebaseAuth.getInstance().currentUser?.uid.orEmpty() } catch (_: Exception) { "" }
            val resolvedVaultUri = SharedMediaCloudSync.resolveVaultUri(appCtx, trimmed, viewerUid)
                .getOrElse { err ->
                    val msg = if (err.message == SharedMediaCloudSync.CLEARED_MARKER) {
                        "Ảnh/GIF đã bị dọn khỏi bộ nhớ máy và không còn trên máy chủ."
                    } else {
                        err.message ?: "Không tải được ảnh/GIF."
                    }
                    return@withContext Result.failure(IllegalStateException(msg))
                }
            val pair = LocalMediaVault.readDecryptedFromVaultUri(appCtx, resolvedVaultUri)
                ?: return@withContext Result.failure(IllegalStateException("Không giải mã được tệp trong kho máy."))
            return@withContext Result.success(pair)
        }

        // 3. Inline Base64 data:image/...;base64,...
        if (trimmed.startsWith("data:image/", ignoreCase = true)) {
            val comma = trimmed.indexOf("base64,")
            if (comma == -1) {
                return@withContext Result.failure(IllegalArgumentException("Dữ liệu ảnh Base64 không hợp lệ."))
            }
            val mimeHeader = trimmed.substring(5, comma).substringBefore(';').trim()
            val bytes = try {
                Base64.decode(trimmed.substring(comma + 7), Base64.DEFAULT)
            } catch (_: Exception) {
                return@withContext Result.failure(IllegalStateException("Không giải mã được dữ liệu Base64."))
            }
            if (bytes.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Tệp ảnh rỗng."))
            }
            val (sniffExt, _, _) = SharedMediaCloudSync.sniffMediaHeader(bytes.copyOf(minOf(256, bytes.size)), mimeHeader)
            return@withContext Result.success(bytes to sniffExt)
        }

        // 4. Local content:// hoặc file://
        if (trimmed.startsWith("content://", ignoreCase = true) || trimmed.startsWith("file://", ignoreCase = true)) {
            return@withContext try {
                val uri = Uri.parse(trimmed)
                val hintMime = try { appCtx.contentResolver.getType(uri) } catch (_: Exception) { null }
                val stream = appCtx.contentResolver.openInputStream(uri)
                    ?: return@withContext Result.failure(IllegalStateException("Không mở được tệp ảnh nguồn."))
                val bytes = stream.use { readLimitedBytes(it, MAX_EXPORT_BYTES) }
                    ?: return@withContext Result.failure(IllegalArgumentException("Tệp quá nặng (> 12 MB)."))
                val (sniffExt, _, _) = SharedMediaCloudSync.sniffMediaHeader(bytes.copyOf(minOf(256, bytes.size)), hintMime)
                Result.success(bytes to sniffExt)
            } catch (e: Exception) {
                Result.failure(IllegalStateException("Không đọc được ảnh cục bộ: ${e.message ?: "lỗi"}"))
            }
        }

        // 5. Link web http(s)://
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return@withContext try {
                val conn = (URL(trimmed).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    requestMethod = "GET"
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "LatteAndroid/1.7.8")
                }
                try {
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        return@withContext Result.failure(IllegalStateException("Không tải được ảnh (HTTP $code)."))
                    }
                    val hintMime = conn.contentType
                    val bytes = conn.inputStream.use { readLimitedBytes(it, MAX_EXPORT_BYTES) }
                        ?: return@withContext Result.failure(IllegalArgumentException("Tệp tải về quá nặng (> 12 MB)."))
                    val (sniffExt, _, _) = SharedMediaCloudSync.sniffMediaHeader(bytes.copyOf(minOf(256, bytes.size)), hintMime)
                    Result.success(bytes to sniffExt)
                } finally {
                    conn.disconnect()
                }
            } catch (e: Exception) {
                Result.failure(IllegalStateException("Không tải được ảnh từ mạng: ${e.message ?: "lỗi kết nối"}"))
            }
        }

        Result.failure(IllegalArgumentException("Định dạng đường dẫn ảnh không được hỗ trợ."))
    }

    private fun readLimitedBytes(input: java.io.InputStream, maxBytes: Long): ByteArray? {
        val baos = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return null
            baos.write(buf, 0, read)
        }
        return baos.toByteArray()
    }

    private fun transcodeToJpegBytes(plainBytes: ByteArray, quality: Int = 94): ByteArray? {
        val decoded = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val src = ImageDecoder.createSource(ByteBuffer.wrap(plainBytes))
                ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                BitmapFactory.decodeByteArray(plainBytes, 0, plainBytes.size)
            }
        } catch (_: Exception) {
            try {
                BitmapFactory.decodeByteArray(plainBytes, 0, plainBytes.size)
            } catch (_: Exception) {
                null
            }
        } ?: return null

        var workingBitmap = decoded
        return try {
            if (decoded.hasAlpha()) {
                val whiteBg = Bitmap.createBitmap(
                    decoded.width.coerceAtLeast(1),
                    decoded.height.coerceAtLeast(1),
                    Bitmap.Config.ARGB_8888
                )
                val canvas = Canvas(whiteBg)
                canvas.drawColor(Color.WHITE)
                canvas.drawBitmap(decoded, 0f, 0f, null)
                workingBitmap = whiteBg
            }
            val baos = ByteArrayOutputStream()
            val ok = workingBitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(70, 98), baos)
            if (ok && baos.size() > 0) baos.toByteArray() else null
        } catch (_: Exception) {
            null
        } finally {
            if (workingBitmap !== decoded) {
                try { workingBitmap.recycle() } catch (_: Exception) {}
            }
            try { decoded.recycle() } catch (_: Exception) {}
        }
    }

    /**
     * Lưu ảnh về thư viện `Pictures/Latte`:
     * - Ảnh thường -> chuyển và lưu dưới định dạng `.jpg` (`image/jpeg`, chất lượng 94).
     * - GIF động -> giữ nguyên `.gif` (`image/gif`) để không mất chuyển động.
     */
    suspend fun saveToGallery(
        context: Context,
        rawUrl: String,
        isGifHint: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        if (needsLegacyStoragePermission(appCtx)) {
            return@withContext Result.failure(
                IllegalStateException("Cần cấp quyền lưu trữ để lưu ảnh về máy trên Android 8–9.")
            )
        }

        val (rawBytes, detectedExt) = loadRawBytes(appCtx, rawUrl)
            .getOrElse { return@withContext Result.failure(it) }

        val saveAsGif = isGifHint || detectedExt == "gif"
        val outBytes: ByteArray
        val ext: String
        val mime: String
        if (saveAsGif) {
            outBytes = rawBytes
            ext = "gif"
            mime = "image/gif"
        } else {
            outBytes = transcodeToJpegBytes(rawBytes, quality = 94)
                ?: return@withContext Result.failure(IllegalStateException("Không chuyển được ảnh sang định dạng JPG."))
            ext = "jpg"
            mime = "image/jpeg"
        }

        val stamp = try {
            SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        } catch (_: Exception) {
            System.currentTimeMillis().toString()
        }
        val fileName = "Latte_${stamp}_${UUID.randomUUID().toString().take(4)}.$ext"

        return@withContext if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appCtx.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$GALLERY_SUBFOLDER")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(IllegalStateException("Không tạo được tệp trong thư viện ảnh."))
            try {
                val os = resolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Không ghi được tệp vào thư viện.")
                os.use { it.write(outBytes); it.flush() }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                val label = if (saveAsGif) "GIF" else "ảnh JPG"
                Result.success("Đã lưu $label vào Pictures/$GALLERY_SUBFOLDER/$fileName")
            } catch (e: Exception) {
                try { resolver.delete(uri, null, null) } catch (_: Exception) {}
                Result.failure(IllegalStateException("Lưu về máy thất bại: ${e.message ?: "lỗi ghi"}"))
            }
        } else {
            try {
                @Suppress("DEPRECATION")
                val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                val targetDir = File(picturesDir, GALLERY_SUBFOLDER)
                if (!targetDir.exists()) targetDir.mkdirs()
                val targetFile = File(targetDir, fileName)
                targetFile.writeBytes(outBytes)
                MediaScannerConnection.scanFile(
                    appCtx,
                    arrayOf(targetFile.absolutePath),
                    arrayOf(mime),
                    null
                )
                val label = if (saveAsGif) "GIF" else "ảnh JPG"
                Result.success("Đã lưu $label vào Pictures/$GALLERY_SUBFOLDER/$fileName")
            } catch (e: Exception) {
                Result.failure(IllegalStateException("Lưu về máy thất bại: ${e.message ?: "lỗi ghi"}"))
            }
        }
    }

    /**
     * Chuẩn bị `Intent.ACTION_SEND` hỗ trợ chia sẻ cả ảnh/GIF mã hoá trong `LocalMediaVault` qua `FileProvider`.
     */
    suspend fun prepareShareIntent(
        context: Context,
        rawUrl: String,
        isGifHint: Boolean
    ): Result<Intent> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val trimmed = rawUrl.trim()

        // Link web công khai -> chia sẻ thẳng text/plain cho nhanh
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, trimmed)
            }
            return@withContext Result.success(intent)
        }

        val (rawBytes, detectedExt) = loadRawBytes(appCtx, trimmed)
            .getOrElse { return@withContext Result.failure(it) }

        val shareAsGif = isGifHint || detectedExt == "gif"
        val outBytes: ByteArray
        val ext: String
        val mime: String
        if (shareAsGif) {
            outBytes = rawBytes
            ext = "gif"
            mime = "image/gif"
        } else {
            outBytes = transcodeToJpegBytes(rawBytes, quality = 94)
                ?: return@withContext Result.failure(IllegalStateException("Không chuẩn bị được tệp ảnh JPG để chia sẻ."))
            ext = "jpg"
            mime = "image/jpeg"
        }

        return@withContext try {
            val shareDir = File(appCtx.cacheDir, SHARE_DIR_NAME)
            if (!shareDir.exists()) shareDir.mkdirs()
            val now = System.currentTimeMillis()
            shareDir.listFiles()?.forEach { old ->
                if (old.isFile && now - old.lastModified() > SHARE_EXPIRE_MS) {
                    try { old.delete() } catch (_: Exception) {}
                }
            }
            val tempFile = File(shareDir, "share_${now}_${UUID.randomUUID().toString().take(6)}.$ext")
            tempFile.writeBytes(outBytes)
            val contentUri = FileProvider.getUriForFile(
                appCtx,
                "${appCtx.packageName}.fileprovider",
                tempFile
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, contentUri)
                clipData = ClipData.newRawUri("Latte", contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Result.success(intent)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Không tạo được liên kết chia sẻ: ${e.message ?: "lỗi"}"))
        }
    }
}
