package com.google.samples.latte.util

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.google.firebase.FirebaseApp
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

data class CapturedKeyboardMedia(
    val tempFile: File,
    val ext: String,
    val mimeType: String,
    val isAnimated: Boolean,
    val sizeBytes: Long
)

/**
 * Đồng bộ GIF / Sticker / Emoji Kitchen dán từ bàn phím Android (Gboard, Samsung, OPPO, SwiftKey...)
 * hoặc clipboard trên gói Firebase Spark (không cần API key & không cần Firebase Storage):
 * - Tệp nhỏ (<= 320 KB): mã hoá inline data:image/<ext>;base64,... gửi thẳng trong tin nhắn (chạy ngay
 *   không cần đổi Firebase Rules).
 * - Tệp lớn (320 KB .. 4 MB): chia nhỏ mảnh Base64 vào nhánh `shared_media/$mediaId` và cache xuống
 *   `cacheDir/latte_shared_media/` để phát động mượt mà bằng Coil ImageDecoderDecoder / GifDecoder.
 */
object SharedMediaCloudSync {

    const val URI_SCHEME = "latte-media://"
    const val INLINE_MAX_BYTES = 320 * 1024 // 320 KB raw ~ 426 KB Base64
    const val MAX_MEDIA_FILE_BYTES = 4L * 1024L * 1024L // 4 MB
    private const val CHUNK_SIZE_BYTES = 180 * 1024 // 180 KB raw ~ 240 KB Base64 / chunk
    private const val CACHE_DIR_NAME = "latte_shared_media"
    private const val DEFAULT_RTDB_URL =
        "https://latte-ad19f-default-rtdb.asia-southeast1.firebasedatabase.app"

    fun isSharedMediaUri(url: String): Boolean =
        url.trim().startsWith(URI_SCHEME, ignoreCase = true)

    private fun safeFileName(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "media.gif" }

    private fun mediaIdFromUri(url: String): String {
        val withoutScheme = url.trim().removePrefix(URI_SCHEME)
        return safeFileName(withoutScheme.substringBefore('.'))
    }

    private fun cacheDir(context: Context): File {
        val dir = File(context.applicationContext.cacheDir, CACHE_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun localCacheFile(context: Context, sharedUri: String): File {
        val fileName = safeFileName(sharedUri.trim().removePrefix(URI_SCHEME))
        return File(cacheDir(context), fileName)
    }

    private fun getDatabase(context: Context): FirebaseDatabase? {
        if (FirebaseApp.getApps(context.applicationContext).isEmpty()) return null
        return try {
            val url = FirebaseApp.getInstance().options.databaseUrl
                ?.takeIf { it.isNotBlank() }
                ?: DEFAULT_RTDB_URL
            FirebaseDatabase.getInstance(url)
        } catch (_: Exception) {
            try {
                FirebaseDatabase.getInstance()
            } catch (_: Exception) {
                null
            }
        }
    }

    /**
     * Nhận diện chính xác định dạng (GIF / WebP động / WebP tĩnh / PNG / JPEG) bằng magic bytes
     * để không bị phụ thuộc vào MIME type sai lệch giữa các bàn phím hãng (Gboard, Samsung, OPPO...).
     */
    fun sniffMediaHeader(header: ByteArray, hintMime: String?): Triple<String, String, Boolean> {
        val len = header.size
        // GIF87a / GIF89a
        if (len >= 6 &&
            header[0] == 'G'.code.toByte() &&
            header[1] == 'I'.code.toByte() &&
            header[2] == 'F'.code.toByte()
        ) {
            return Triple("gif", "image/gif", true)
        }
        // WebP: RIFF....WEBP
        if (len >= 12 &&
            header[0] == 'R'.code.toByte() &&
            header[1] == 'I'.code.toByte() &&
            header[2] == 'F'.code.toByte() &&
            header[3] == 'F'.code.toByte() &&
            header[8] == 'W'.code.toByte() &&
            header[9] == 'E'.code.toByte() &&
            header[10] == 'B'.code.toByte() &&
            header[11] == 'P'.code.toByte()
        ) {
            val animated = containsFourCc(header, 12, len, "ANIM") ||
                containsFourCc(header, 12, len, "ANMF")
            return Triple("webp", "image/webp", animated)
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (len >= 8 &&
            (header[0].toInt() and 0xFF) == 0x89 &&
            (header[1].toInt() and 0xFF) == 0x50 &&
            (header[2].toInt() and 0xFF) == 0x4E &&
            (header[3].toInt() and 0xFF) == 0x47
        ) {
            return Triple("png", "image/png", false)
        }
        // JPEG: FF D8 FF
        if (len >= 3 &&
            (header[0].toInt() and 0xFF) == 0xFF &&
            (header[1].toInt() and 0xFF) == 0xD8 &&
            (header[2].toInt() and 0xFF) == 0xFF
        ) {
            return Triple("jpg", "image/jpeg", false)
        }

        val norm = hintMime.orEmpty().lowercase(Locale.ROOT)
        return when {
            norm.contains("gif") -> Triple("gif", "image/gif", true)
            norm.contains("webp") -> Triple("webp", "image/webp", false)
            norm.contains("png") -> Triple("png", "image/png", false)
            else -> Triple("jpg", "image/jpeg", false)
        }
    }

    private fun containsFourCc(data: ByteArray, from: Int, limit: Int, tag: String): Boolean {
        val end = minOf(limit, data.size) - 4
        if (end < from || tag.length != 4) return false
        val b0 = tag[0].code.toByte()
        val b1 = tag[1].code.toByte()
        val b2 = tag[2].code.toByte()
        val b3 = tag[3].code.toByte()
        for (i in from..end) {
            if (data[i] == b0 && data[i + 1] == b1 && data[i + 2] == b2 && data[i + 3] == b3) {
                return true
            }
        }
        return false
    }

    suspend fun captureUriToTempFileAsync(
        context: Context,
        uri: Uri,
        mimeHint: String?
    ): Result<CapturedKeyboardMedia> = withContext(Dispatchers.IO) {
        captureUriToTempFile(context, uri, mimeHint)
    }

    /**
     * Đọc ngay tệp từ URI bàn phím / clipboard sang tệp đệm cục bộ trước khi bàn phím thu hồi quyền.
     */
    fun captureUriToTempFile(
        context: Context,
        uri: Uri,
        mimeHint: String?
    ): Result<CapturedKeyboardMedia> {
        val appCtx = context.applicationContext
        val tmpFile = File(cacheDir(appCtx), "tmp_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.bin")
        val resolvedMime = mimeHint?.takeIf { it.isNotBlank() && it != "image/*" }
            ?: try { appCtx.contentResolver.getType(uri) } catch (_: Exception) { null }
        val headerBuf = ByteArray(256)
        var headerLen = 0
        var total = 0L

        return try {
            val input = appCtx.contentResolver.openInputStream(uri)
                ?: return Result.failure(IllegalStateException("Không đọc được nội dung từ bàn phím."))
            input.use { stream ->
                FileOutputStream(tmpFile).use { out ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = stream.read(buf)
                        if (read <= 0) break
                        if (headerLen < headerBuf.size) {
                            val toCopy = minOf(read, headerBuf.size - headerLen)
                            System.arraycopy(buf, 0, headerBuf, headerLen, toCopy)
                            headerLen += toCopy
                        }
                        total += read
                        if (total > MAX_MEDIA_FILE_BYTES) {
                            tmpFile.delete()
                            return Result.failure(
                                IllegalArgumentException("GIF/Sticker quá nặng (> 4 MB). Vui lòng chọn tệp nhẹ hơn.")
                            )
                        }
                        out.write(buf, 0, read)
                    }
                    out.flush()
                }
            }
            if (total <= 0L) {
                tmpFile.delete()
                return Result.failure(IllegalStateException("Tệp GIF/Sticker rỗng."))
            }
            val header = if (headerLen == headerBuf.size) headerBuf else headerBuf.copyOf(headerLen)
            val (ext, finalMime, isAnimated) = sniffMediaHeader(header, resolvedMime)
            Result.success(
                CapturedKeyboardMedia(
                    tempFile = tmpFile,
                    ext = ext,
                    mimeType = finalMime,
                    isAnimated = isAnimated,
                    sizeBytes = total
                )
            )
        } catch (e: Exception) {
            tmpFile.delete()
            Result.failure(
                IllegalStateException("Không nhận được GIF/Sticker: ${e.message ?: "lỗi đọc dữ liệu"}")
            )
        }
    }

    /**
     * Trả về URL media sẵn sàng gửi trong tin nhắn:
     * - Offline/Demo: `file://...`
     * - Cloud <= 320 KB: `data:image/<ext>;base64,...` (inline, không cần thêm Firebase Rules)
     * - Cloud > 320 KB .. 4 MB: `latte-media://<id>.<ext>` (chunked RTDB nhánh `shared_media/$mediaId`)
     */
    suspend fun prepareAndUploadMedia(
        context: Context,
        captured: CapturedKeyboardMedia,
        uploaderUid: String,
        uploadToCloud: Boolean,
        onLargeUploadStart: () -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val mediaId = "med_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        val sharedUri = "$URI_SCHEME$mediaId.${captured.ext}"
        val destFile = localCacheFile(appCtx, sharedUri)

        if (!uploadToCloud) {
            return@withContext try {
                if (!captured.tempFile.renameTo(destFile)) {
                    captured.tempFile.copyTo(destFile, overwrite = true)
                    captured.tempFile.delete()
                }
                Result.success(Uri.fromFile(destFile).toString())
            } catch (e: Exception) {
                captured.tempFile.delete()
                Result.failure(IllegalStateException("Không lưu được GIF/Sticker: ${e.message ?: "lỗi"}"))
            }
        }

        // Nhánh 1: inline Base64 cho Sticker, Emoji Kitchen và GIF nhẹ (<= 320 KB)
        if (captured.sizeBytes <= INLINE_MAX_BYTES.toLong()) {
            return@withContext try {
                val bytes = captured.tempFile.readBytes()
                captured.tempFile.delete()
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                Result.success("data:${captured.mimeType};base64,$b64")
            } catch (e: Exception) {
                captured.tempFile.delete()
                Result.failure(IllegalStateException("Không mã hoá được GIF/Sticker: ${e.message ?: "lỗi"}"))
            }
        }

        // Nhánh 2: chia nhỏ mảnh Base64 cho GIF/Sticker lớn (> 320 KB .. 4 MB)
        onLargeUploadStart()
        try {
            if (!captured.tempFile.renameTo(destFile)) {
                captured.tempFile.copyTo(destFile, overwrite = true)
                captured.tempFile.delete()
            }
        } catch (e: Exception) {
            captured.tempFile.delete()
            return@withContext Result.failure(IllegalStateException("Không lưu được tệp đệm: ${e.message ?: "lỗi"}"))
        }

        val db = getDatabase(appCtx) ?: run {
            destFile.delete()
            return@withContext Result.failure(IllegalStateException("Chưa kết nối Firebase Realtime Database."))
        }

        val ref = db.getReference("shared_media/$mediaId")
        val totalChunks = ((captured.sizeBytes + CHUNK_SIZE_BYTES - 1L) / CHUNK_SIZE_BYTES).toInt().coerceAtLeast(1)

        try {
            ref.child("meta").setValue(
                mapOf(
                    "mediaId" to mediaId,
                    "ext" to captured.ext,
                    "mimeType" to captured.mimeType,
                    "sizeBytes" to captured.sizeBytes,
                    "totalChunks" to totalChunks,
                    "uploaderUid" to uploaderUid,
                    "ready" to false,
                    "createdAtEpochMs" to System.currentTimeMillis()
                )
            ).await()

            FileInputStream(destFile).use { fis ->
                val chunkBuf = ByteArray(CHUNK_SIZE_BYTES)
                var idx = 0
                while (idx < totalChunks) {
                    var offset = 0
                    while (offset < CHUNK_SIZE_BYTES) {
                        val read = fis.read(chunkBuf, offset, CHUNK_SIZE_BYTES - offset)
                        if (read <= 0) break
                        offset += read
                    }
                    if (offset <= 0) break
                    val payloadBytes = if (offset == chunkBuf.size) chunkBuf else chunkBuf.copyOf(offset)
                    val b64 = Base64.encodeToString(payloadBytes, Base64.NO_WRAP)
                    ref.child("chunks/$idx").setValue(b64).await()
                    idx++
                }
            }

            ref.child("meta/ready").setValue(true).await()
            Result.success(sharedUri)
        } catch (e: Exception) {
            try {
                ref.removeValue()
            } catch (_: Exception) {
            }
            destFile.delete()
            val rawMsg = e.message.orEmpty()
            val friendly = if (rawMsg.contains("Permission denied", ignoreCase = true)) {
                "Firebase chặn quyền tải GIF lớn (>320 KB) lên shared_media — hãy Publish bộ Rules mới trên Firebase Console!"
            } else {
                "Không tải được GIF/Sticker lên Firebase: ${rawMsg.ifBlank { "lỗi mạng" }}"
            }
            Result.failure(IllegalStateException(friendly))
        }
    }

    suspend fun resolvePlayableUri(
        context: Context,
        rawUrl: String
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        if (!isSharedMediaUri(trimmed)) {
            return@withContext Result.success(Uri.parse(trimmed))
        }

        val appCtx = context.applicationContext
        val targetFile = localCacheFile(appCtx, trimmed)
        if (targetFile.exists() && targetFile.length() > 0L) {
            return@withContext Result.success(Uri.fromFile(targetFile))
        }

        val db = getDatabase(appCtx)
            ?: return@withContext Result.failure(IllegalStateException("Chưa kết nối Firebase để tải GIF/Sticker."))

        val mediaId = mediaIdFromUri(trimmed)
        val ref = db.getReference("shared_media/$mediaId")

        try {
            var metaSnap = ref.child("meta").get().await()
            var attempts = 0
            while ((!metaSnap.exists() || metaSnap.child("ready").getValue(Boolean::class.java) != true) && attempts < 10) {
                delay(500L)
                metaSnap = ref.child("meta").get().await()
                attempts++
            }
            if (!metaSnap.exists()) {
                return@withContext Result.failure(IllegalStateException("GIF/Sticker không còn tồn tại trên máy chủ."))
            }
            val ready = metaSnap.child("ready").getValue(Boolean::class.java) ?: false
            if (!ready) {
                return@withContext Result.failure(IllegalStateException("GIF/Sticker đang tải lên, thử lại sau giây lát."))
            }
            val totalChunks = (metaSnap.child("totalChunks").value as? Number)?.toInt() ?: 0
            if (totalChunks <= 0) {
                return@withContext Result.failure(IllegalStateException("Dữ liệu GIF/Sticker không hợp lệ."))
            }

            val tmpFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
            BufferedOutputStream(FileOutputStream(tmpFile)).use { bos ->
                for (idx in 0 until totalChunks) {
                    val b64 = ref.child("chunks/$idx").get().await().getValue(String::class.java)
                        ?: run {
                            tmpFile.delete()
                            return@withContext Result.failure(IllegalStateException("Thiếu mảnh dữ liệu GIF/Sticker (#$idx)."))
                        }
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    bos.write(bytes)
                }
                bos.flush()
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }
            Result.success(Uri.fromFile(targetFile))
        } catch (e: Exception) {
            val rawMsg = e.message.orEmpty()
            val friendly = if (rawMsg.contains("Permission denied", ignoreCase = true)) {
                "Bị chặn quyền đọc shared_media — hãy Publish bộ Rules mới trên Firebase!"
            } else {
                "Lỗi tải GIF/Sticker: ${rawMsg.ifBlank { "lỗi mạng" }}"
            }
            Result.failure(IllegalStateException(friendly))
        }
    }

    fun deleteSharedMedia(context: Context, rawUrl: String) {
        val trimmed = rawUrl.trim()
        if (!isSharedMediaUri(trimmed)) return
        val appCtx = context.applicationContext
        val mediaId = mediaIdFromUri(trimmed)
        if (mediaId.isBlank()) return

        try {
            val cacheFile = localCacheFile(appCtx, trimmed)
            if (cacheFile.exists()) cacheFile.delete()
            val tmpFile = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
            if (tmpFile.exists()) tmpFile.delete()
        } catch (_: Exception) {
        }

        try {
            getDatabase(appCtx)?.getReference("shared_media/$mediaId")?.removeValue()
        } catch (_: Exception) {
        }
    }
}
