package com.google.samples.latte.util

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.google.firebase.FirebaseApp
import com.google.firebase.database.FirebaseDatabase
import com.google.samples.latte.model.MusicTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Đồng bộ tệp nhạc nội bộ (MP3, AAC, M4A, OPUS, OGG) giữa 2 người dùng trên gói Firebase Spark
 * (không cần Firebase Storage / thẻ Blaze) bằng cách chia nhỏ thành các mảnh Base64 trong nhánh
 * riêng biệt `shared_audio/$audioId` trên Firebase Realtime Database và lưu đệm tệp giải mã tại
 * `cacheDir/latte_shared_audio/` để Media3 ExoPlayer phát Native mượt mà ở nền.
 */
object SharedAudioCloudSync {

    const val URI_SCHEME = "latte-audio://"
    private const val CACHE_DIR_NAME = "latte_shared_audio"
    private const val UPLOADED_PREFS = "latte_shared_audio_prefs"
    private const val EXPIRE_AFTER_MS = 24L * 60L * 60L * 1000L
    private const val CHUNK_SIZE_BYTES = 180 * 1024 // 180 KB raw ~ 240 KB Base64 / chunk
    const val MAX_AUDIO_FILE_BYTES = 12L * 1024L * 1024L // 12 MB
    private const val UPLOAD_BATCH_SIZE = 3
    private const val DOWNLOAD_BATCH_SIZE = 4
    private const val DEFAULT_RTDB_URL =
        "https://latte-ad19f-default-rtdb.asia-southeast1.firebasedatabase.app"

    private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlightDownloads = ConcurrentHashMap<String, Deferred<Result<Uri>>>()

    fun isSharedAudioUri(url: String): Boolean =
        url.trim().startsWith(URI_SCHEME, ignoreCase = true)

    fun isLocalContentOrFileUri(url: String): Boolean {
        val trimmed = url.trim().lowercase(Locale.ROOT)
        return trimmed.startsWith("content://") || trimmed.startsWith("file://")
    }

    private fun safeFileName(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "audio.mp3" }

    private fun audioIdFromUri(url: String): String {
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
     * Sao chép tệp nhạc người dùng vừa chọn vào cache cục bộ, mã hoá ảnh bìa (nếu có),
     * rồi tải từng mảnh Base64 lên `shared_audio/$audioId` để người kia tải và nghe cùng.
     */
    suspend fun prepareAndUploadAudio(
        context: Context,
        track: MusicTrack,
        uploaderUid: String,
        uploadToCloud: Boolean,
        onProgress: (Int) -> Unit = {}
    ): Result<MusicTrack> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val rawUrl = track.originalUrl.trim()
        if (!isLocalContentOrFileUri(rawUrl)) {
            return@withContext Result.success(track)
        }

        val ext = track.audioFormat
            .lowercase(Locale.ROOT)
            .takeIf { it in setOf("mp3", "aac", "m4a", "opus", "ogg") }
            ?: "mp3"
        val audioId = "aud_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        val sharedUri = "$URI_SCHEME$audioId.$ext"
        val destFile = localCacheFile(appCtx, sharedUri)

        val totalBytes: Long = try {
            val parsedUri = Uri.parse(rawUrl)
            val input = appCtx.contentResolver.openInputStream(parsedUri)
                ?: return@withContext Result.failure(
                    IllegalStateException("Không mở được tệp nhạc đã chọn.")
                )
            var count = 0L
            input.use { stream ->
                FileOutputStream(destFile).use { out ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        count += read
                        if (count > MAX_AUDIO_FILE_BYTES) {
                            destFile.delete()
                            return@withContext Result.failure(
                                IllegalArgumentException("Tệp nhạc vượt quá 12 MB. Vui lòng chọn tệp nhẹ hơn (MP3/AAC/OPUS/OGG).")
                            )
                        }
                        out.write(buffer, 0, read)
                    }
                    out.flush()
                }
            }
            if (count <= 0L) {
                destFile.delete()
                return@withContext Result.failure(IllegalArgumentException("Tệp nhạc rỗng."))
            }
            count
        } catch (e: Exception) {
            destFile.delete()
            return@withContext Result.failure(
                IllegalStateException("Không đọc được tệp nhạc: ${e.message ?: "lỗi không xác định"}")
            )
        }

        // Mã hoá ảnh bìa nhúng trong file nhạc (nếu có) để máy người kia cũng nhìn thấy
        val encodedThumb = if (track.thumbnailUrl.isNotBlank() && isLocalContentOrFileUri(track.thumbnailUrl)) {
            ImageUploadEncoder.encodeIfLocalUri(
                context = appCtx,
                rawUrl = track.thumbnailUrl,
                maxDimensionPx = 220,
                quality = 60,
                maxBytes = 60_000
            )
        } else {
            track.thumbnailUrl
        }

        if (!uploadToCloud) {
            return@withContext Result.success(
                track.copy(
                    videoId = audioId,
                    originalUrl = Uri.fromFile(destFile).toString(),
                    thumbnailUrl = encodedThumb
                )
            )
        }

        val db = getDatabase(appCtx)
            ?: return@withContext Result.failure(IllegalStateException("Chưa kết nối Firebase Realtime Database."))

        val ref = db.getReference("shared_audio/$audioId")
        val totalChunks = ((totalBytes + CHUNK_SIZE_BYTES - 1L) / CHUNK_SIZE_BYTES).toInt().coerceAtLeast(1)

        try {
            // Ghi meta TRƯỚC để Firebase Rules kiểm tra uploaderUid hợp lệ cho mọi mảnh tiếp theo
            ref.child("meta").setValue(
                mapOf(
                    "audioId" to audioId,
                    "ext" to ext,
                    "format" to track.audioFormat.ifBlank { ext.uppercase(Locale.ROOT) },
                    "sizeBytes" to totalBytes,
                    "totalChunks" to totalChunks,
                    "uploaderUid" to uploaderUid,
                    "ready" to false,
                    "createdAtEpochMs" to System.currentTimeMillis()
                )
            ).await()

            val uploadedCounter = AtomicInteger(0)
            FileInputStream(destFile).use { fis ->
                var nextIdx = 0
                while (nextIdx < totalChunks) {
                    val batch = mutableListOf<Pair<Int, String>>()
                    while (batch.size < UPLOAD_BATCH_SIZE && nextIdx < totalChunks) {
                        val chunkBuf = ByteArray(CHUNK_SIZE_BYTES)
                        var offset = 0
                        while (offset < CHUNK_SIZE_BYTES) {
                            val read = fis.read(chunkBuf, offset, CHUNK_SIZE_BYTES - offset)
                            if (read <= 0) break
                            offset += read
                        }
                        if (offset <= 0) break
                        val b64 = Base64.encodeToString(chunkBuf, 0, offset, Base64.NO_WRAP)
                        batch.add(nextIdx to b64)
                        nextIdx++
                    }
                    if (batch.isEmpty()) break
                    coroutineScope {
                        batch.map { (idx, b64) ->
                            async {
                                ref.child("chunks/$idx").setValue(b64).await()
                                val done = uploadedCounter.incrementAndGet()
                                onProgress(((done * 100) / totalChunks).coerceIn(1, 99))
                            }
                        }.awaitAll()
                    }
                }
            }

            ref.child("meta/ready").setValue(true).await()
            recordUploadedAudio(appCtx, audioId)
            onProgress(100)

            Result.success(
                track.copy(
                    videoId = audioId,
                    originalUrl = sharedUri,
                    thumbnailUrl = encodedThumb
                )
            )
        } catch (e: Exception) {
            try {
                ref.removeValue()
            } catch (_: Exception) {
            }
            val rawMsg = e.message.orEmpty()
            val friendly = if (rawMsg.contains("Permission denied", ignoreCase = true)) {
                "Firebase chặn quyền tải nhạc lên (shared_audio) — hãy Publish bộ Rules mới trên Firebase Console!"
            } else {
                "Không tải được tệp nhạc lên Firebase: ${rawMsg.ifBlank { "lỗi mạng" }}"
            }
            Result.failure(IllegalStateException(friendly))
        }
    }

    /**
     * Chuyển URI `latte-audio://...` thành `file://...` trong cache để ExoPlayer phát Native.
     * Nếu máy chưa có tệp đệm -> tự tải từng mảnh Base64 từ Firebase Realtime Database.
     */
    suspend fun resolvePlayableUri(
        context: Context,
        rawUrl: String,
        onProgress: (Int) -> Unit = {}
    ): Result<Uri> {
        val trimmed = rawUrl.trim()
        if (!isSharedAudioUri(trimmed)) {
            return Result.success(Uri.parse(trimmed))
        }
        val appCtx = context.applicationContext
        val targetFile = localCacheFile(appCtx, trimmed)
        if (targetFile.exists() && targetFile.length() > 0L) {
            return Result.success(Uri.fromFile(targetFile))
        }
        val audioId = audioIdFromUri(trimmed)
        inFlightDownloads[audioId]?.let { existingJob ->
            return existingJob.await()
        }
        val deferred = audioScope.async {
            resolvePlayableUriInternal(appCtx, audioId, targetFile, onProgress)
        }
        val raced = inFlightDownloads.putIfAbsent(audioId, deferred)
        if (raced != null) {
            deferred.cancel()
            return raced.await()
        }
        deferred.invokeOnCompletion { inFlightDownloads.remove(audioId, deferred) }
        return deferred.await()
    }

    private suspend fun resolvePlayableUriInternal(
        appCtx: Context,
        audioId: String,
        targetFile: File,
        onProgress: (Int) -> Unit
    ): Result<Uri> = withContext(Dispatchers.IO) {
        if (targetFile.exists() && targetFile.length() > 0L) {
            return@withContext Result.success(Uri.fromFile(targetFile))
        }
        val db = getDatabase(appCtx)
            ?: return@withContext Result.failure(IllegalStateException("Chưa kết nối Firebase để tải tệp nhạc."))
        val ref = db.getReference("shared_audio/$audioId")

        try {
            var metaSnap = ref.child("meta").get().await()
            var attempts = 0
            while ((!metaSnap.exists() || metaSnap.child("ready").getValue(Boolean::class.java) != true) && attempts < 10) {
                delay(600L)
                metaSnap = ref.child("meta").get().await()
                attempts++
            }
            if (!metaSnap.exists()) {
                return@withContext Result.failure(
                    IllegalStateException("Phiên nghe đã kết thúc (tệp nhạc đã được tự động dọn).")
                )
            }
            val ready = metaSnap.child("ready").getValue(Boolean::class.java) ?: false
            if (!ready) {
                return@withContext Result.failure(
                    IllegalStateException("Tệp nhạc đang được người gửi tải lên, vui lòng thử lại sau vài giây.")
                )
            }

            val totalChunks = (metaSnap.child("totalChunks").value as? Number)?.toInt() ?: 0
            if (totalChunks <= 0) {
                return@withContext Result.failure(IllegalStateException("Dữ liệu tệp nhạc không hợp lệ."))
            }

            val tmpFile = File(targetFile.parentFile, "${targetFile.name}.${System.nanoTime()}.tmp")
            try {
                BufferedOutputStream(FileOutputStream(tmpFile), 64 * 1024).use { bos ->
                    var batchStart = 0
                    while (batchStart < totalChunks) {
                        val batchEnd = minOf(totalChunks, batchStart + DOWNLOAD_BATCH_SIZE)
                        val decodedBatch = coroutineScope {
                            (batchStart until batchEnd).map { idx ->
                                async {
                                    val b64 = ref.child("chunks/$idx").get().await().getValue(String::class.java)
                                        ?: return@async idx to null
                                    idx to Base64.decode(b64, Base64.DEFAULT)
                                }
                            }.awaitAll()
                        }
                        for ((idx, bytes) in decodedBatch) {
                            if (bytes == null) {
                                tmpFile.delete()
                                return@withContext Result.failure(
                                    IllegalStateException("Thiếu mảnh dữ liệu âm thanh (#$idx).")
                                )
                            }
                            bos.write(bytes)
                        }
                        batchStart = batchEnd
                        onProgress(((batchStart * 100) / totalChunks).coerceIn(1, 99))
                    }
                    bos.flush()
                }
            } catch (e: Exception) {
                tmpFile.delete()
                throw e
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }
            onProgress(100)
            Result.success(Uri.fromFile(targetFile))
        } catch (e: Exception) {
            val rawMsg = e.message.orEmpty()
            val friendly = if (rawMsg.contains("Permission denied", ignoreCase = true)) {
                "Bị chặn quyền đọc shared_audio — hãy Publish bộ Rules mới trên Firebase!"
            } else {
                "Lỗi tải tệp nhạc: ${rawMsg.ifBlank { "lỗi mạng" }}"
            }
            Result.failure(IllegalStateException(friendly))
        }
    }

    private fun recordUploadedAudio(context: Context, audioId: String) {
        try {
            context.applicationContext
                .getSharedPreferences(UPLOADED_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putLong(audioId, System.currentTimeMillis())
                .apply()
        } catch (_: Exception) {
        }
    }

    private fun removeRecordedAudio(context: Context, audioId: String) {
        try {
            context.applicationContext
                .getSharedPreferences(UPLOADED_PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(audioId)
                .apply()
        } catch (_: Exception) {
        }
    }

    /**
     * Xoá hẳn dữ liệu file nhạc trên Firebase RTDB (`shared_audio/$audioId`) và trong bộ nhớ đệm máy.
     */
    fun deleteSharedAudio(context: Context, rawUrl: String) {
        val trimmed = rawUrl.trim()
        if (!isSharedAudioUri(trimmed)) return
        val appCtx = context.applicationContext
        val audioId = audioIdFromUri(trimmed)
        if (audioId.isBlank()) return

        try {
            val cacheFile = localCacheFile(appCtx, trimmed)
            if (cacheFile.exists()) cacheFile.delete()
            val tmpFile = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
            if (tmpFile.exists()) tmpFile.delete()
        } catch (_: Exception) {
        }

        removeRecordedAudio(appCtx, audioId)

        try {
            getDatabase(appCtx)?.getReference("shared_audio/$audioId")?.removeValue()
        } catch (_: Exception) {
        }
    }

    /**
     * Dọn dẹp dự phòng các tệp nhạc do chính thiết bị này tải lên trước đó nếu app từng bị đóng đột ngột.
     * Chỉ xoá các ID lưu trong SharedPreferences cục bộ nên không tốn băng thông quét nhánh `shared_audio`.
     */
    fun cleanupExpiredOwnedUploads(context: Context, activeSharedAudioUrls: Set<String> = emptySet()) {
        val appCtx = context.applicationContext
        val activeIds = activeSharedAudioUrls
            .filter { isSharedAudioUri(it) }
            .map { audioIdFromUri(it) }
            .toSet()
        try {
            val prefs = appCtx.getSharedPreferences(UPLOADED_PREFS, Context.MODE_PRIVATE)
            val all = prefs.all
            val now = System.currentTimeMillis()
            val db = getDatabase(appCtx)
            val editor = prefs.edit()
            var changed = false
            for ((audioId, tsAny) in all) {
                if (audioId in activeIds) continue
                val uploadedAt = (tsAny as? Long) ?: 0L
                if (now - uploadedAt > EXPIRE_AFTER_MS) {
                    try {
                        db?.getReference("shared_audio/$audioId")?.removeValue()
                    } catch (_: Exception) {
                    }
                    editor.remove(audioId)
                    changed = true
                }
            }
            if (changed) editor.apply()
        } catch (_: Exception) {
        }
    }
}
