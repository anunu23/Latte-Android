package com.google.samples.latte.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import com.google.firebase.FirebaseApp
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.roundToInt

data class CapturedKeyboardMedia(
    val tempFile: File,
    val ext: String,
    val mimeType: String,
    val isAnimated: Boolean,
    val sizeBytes: Long
)

object SharedMediaCloudSync {

    const val URI_SCHEME = "latte-media://"
    const val MAX_MEDIA_FILE_BYTES = 4L * 1024L * 1024L // 4 MB
    const val RELAY_EXPIRE_AFTER_MS = 7L * 24L * 60L * 60L * 1000L // 7 ngày
    const val CLEARED_MARKER = "CLEARED_LOCALLY"

    private const val CHUNK_SIZE_BYTES = 180 * 1024
    private const val CACHE_DIR_NAME = "latte_shared_media"
    private const val RELAY_PREFS = "latte_shared_media_relay_prefs"
    private const val UPLOAD_PARALLELISM = 3
    private const val DOWNLOAD_PARALLELISM = 4
    private const val DEFAULT_RTDB_URL =
        "https://latte-ad19f-default-rtdb.asia-southeast1.firebasedatabase.app"

    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlightResolves = ConcurrentHashMap<String, Deferred<Result<String>>>()
    private val missingMediaIds = ConcurrentHashMap.newKeySet<String>()

    fun isKnownMissing(mediaId: String): Boolean = mediaId in missingMediaIds

    fun markMediaPresent(mediaId: String) {
        missingMediaIds.remove(mediaId)
    }

    fun clearMissingCache() {
        missingMediaIds.clear()
    }

    fun isSharedMediaUri(url: String): Boolean =
        url.trim().startsWith(URI_SCHEME, ignoreCase = true)

    private fun safeFileName(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "media.jpg" }

    fun mediaIdFromUri(url: String): String {
        val withoutScheme = url.trim().removePrefix(URI_SCHEME)
        return safeFileName(withoutScheme.substringBefore('.'))
    }

    fun extFromUri(url: String): String {
        val withoutScheme = url.trim().removePrefix(URI_SCHEME)
        val dot = withoutScheme.lastIndexOf('.')
        return if (dot > 0 && dot < withoutScheme.lastIndex) {
            withoutScheme.substring(dot + 1).lowercase(Locale.ROOT)
        } else {
            "jpg"
        }
    }

    fun inferCategory(rawUrl: String): VaultCategory {
        val id = mediaIdFromUri(rawUrl).lowercase(Locale.ROOT)
        val ext = extFromUri(rawUrl)
        return when {
            id.startsWith("stk_") -> VaultCategory.STICKERS
            id.startsWith("gif_") || ext == "gif" -> VaultCategory.GIFS
            else -> VaultCategory.IMAGES
        }
    }

    private fun cacheDir(context: Context): File {
        val dir = File(context.applicationContext.cacheDir, CACHE_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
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

    fun sniffIsAnimated(bytes: ByteArray): Boolean {
        val len = minOf(bytes.size, 512)
        if (len >= 6 &&
            bytes[0] == 'G'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte()
        ) {
            return true
        }
        if (len >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        ) {
            // Bit 1 (0x02) của byte cờ VP8X báo hiệu WebP động theo đặc tả RIFF/WebP
            val vp8xAnim = len >= 21 &&
                bytes[12] == 'V'.code.toByte() &&
                bytes[13] == 'P'.code.toByte() &&
                bytes[14] == '8'.code.toByte() &&
                bytes[15] == 'X'.code.toByte() &&
                (bytes[20].toInt() and 0x02) != 0
            return vp8xAnim ||
                containsFourCc(bytes, 12, len, "ANIM") ||
                containsFourCc(bytes, 12, len, "ANMF")
        }
        return false
    }

    fun sniffMediaHeader(header: ByteArray, hintMime: String?): Triple<String, String, Boolean> {
        val len = header.size
        if (len >= 6 &&
            header[0] == 'G'.code.toByte() &&
            header[1] == 'I'.code.toByte() &&
            header[2] == 'F'.code.toByte()
        ) {
            return Triple("gif", "image/gif", true)
        }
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
            return Triple("webp", "image/webp", sniffIsAnimated(header))
        }
        if (len >= 8 &&
            (header[0].toInt() and 0xFF) == 0x89 &&
            (header[1].toInt() and 0xFF) == 0x50 &&
            (header[2].toInt() and 0xFF) == 0x4E &&
            (header[3].toInt() and 0xFF) == 0x47
        ) {
            return Triple("png", "image/png", false)
        }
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

    suspend fun compressChatImageToWebpBytes(context: Context, uri: Uri, maxDimPx: Int = 1600, quality: Int = 80): ByteArray? =
        withContext(Dispatchers.IO) {
            try {
                val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                        val largest = max(info.size.width, info.size.height)
                        if (largest > maxDimPx && largest > 0) {
                            val s = maxDimPx.toFloat() / largest.toFloat()
                            decoder.setTargetSize(
                                (info.size.width * s).roundToInt().coerceAtLeast(1),
                                (info.size.height * s).roundToInt().coerceAtLeast(1)
                            )
                        }
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                } else {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, bounds)
                    }
                    var inSample = 1
                    val largest = max(bounds.outWidth, bounds.outHeight)
                    while (largest / inSample > maxDimPx * 2) inSample *= 2
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = inSample })
                    }
                } ?: return@withContext null

                val largest = max(bitmap.width, bitmap.height)
                val scaled = if (largest > maxDimPx && largest > 0) {
                    val s = maxDimPx.toFloat() / largest.toFloat()
                    Bitmap.createScaledBitmap(
                        bitmap,
                        (bitmap.width * s).roundToInt().coerceAtLeast(1),
                        (bitmap.height * s).roundToInt().coerceAtLeast(1),
                        true
                    )
                } else bitmap

                val baos = ByteArrayOutputStream()
                val fmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                scaled.compress(fmt, quality, baos)
                var bytes = baos.toByteArray()
                if (bytes.isEmpty()) {
                    baos.reset()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 80, baos)
                    bytes = baos.toByteArray()
                }
                if (scaled !== bitmap) scaled.recycle()
                bitmap.recycle()
                bytes
            } catch (_: Exception) {
                null
            }
        }

    suspend fun saveAndRelayBytes(
        context: Context,
        plainBytes: ByteArray,
        ext: String,
        mimeType: String,
        category: VaultCategory,
        uploaderUid: String,
        recipientUids: List<String>,
        uploadToCloud: Boolean,
        onLargeUploadStart: () -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val prefix = when (category) {
            VaultCategory.IMAGES -> "img"
            VaultCategory.GIFS -> "gif"
            VaultCategory.STICKERS -> "stk"
        }
        val cleanExt = ext.lowercase(Locale.ROOT).takeIf { it in setOf("jpg", "jpeg", "png", "webp", "gif") } ?: "webp"
        val mediaId = "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        val sharedUri = "$URI_SCHEME$mediaId.$cleanExt"

        LocalMediaVault.saveEncrypted(appCtx, category, mediaId, cleanExt, plainBytes)
            .getOrElse { return@withContext Result.failure(it) }

        val recipients = recipientUids.filter { it.isNotBlank() && it != uploaderUid }.distinct()
        if (!uploadToCloud || recipients.isEmpty()) {
            return@withContext Result.success(sharedUri)
        }

        val db = getDatabase(appCtx)
            ?: return@withContext Result.failure(IllegalStateException("Chưa kết nối Firebase Realtime Database."))

        if (plainBytes.size > 320 * 1024) {
            onLargeUploadStart()
        }

        val ref = db.getReference("shared_media/$mediaId")
        val totalChunks = ((plainBytes.size + CHUNK_SIZE_BYTES - 1) / CHUNK_SIZE_BYTES).coerceAtLeast(1)
        val now = System.currentTimeMillis()
        val expiresAt = now + RELAY_EXPIRE_AFTER_MS

        try {
            ref.child("meta").setValue(
                mapOf(
                    "mediaId" to mediaId,
                    "category" to category.folder,
                    "ext" to cleanExt,
                    "mimeType" to mimeType,
                    "sizeBytes" to plainBytes.size.toLong(),
                    "totalChunks" to totalChunks,
                    "uploaderUid" to uploaderUid,
                    "recipients" to recipients.associateWith { true },
                    "ready" to false,
                    "createdAtEpochMs" to now,
                    "expiresAtEpochMs" to expiresAt
                )
            ).await()

            val uploadSem = Semaphore(UPLOAD_PARALLELISM)
            coroutineScope {
                (0 until totalChunks).map { idx ->
                    async {
                        uploadSem.withPermit {
                            val start = idx * CHUNK_SIZE_BYTES
                            val end = minOf(plainBytes.size, start + CHUNK_SIZE_BYTES)
                            val b64 = Base64.encodeToString(plainBytes, start, end - start, Base64.NO_WRAP)
                            ref.child("chunks/$idx").setValue(b64).await()
                        }
                    }
                }.awaitAll()
            }

            ref.child("meta/ready").setValue(true).await()
            recordRelayExpiry(appCtx, mediaId, expiresAt)
            Result.success(sharedUri)
        } catch (e: Exception) {
            try {
                ref.removeValue()
            } catch (_: Exception) {
            }
            val rawMsg = e.message.orEmpty()
            val friendly = if (rawMsg.contains("Permission denied", ignoreCase = true)) {
                "Firebase chặn quyền tải media lên shared_media — hãy Publish bộ Rules mới trên Firebase Console!"
            } else {
                "Không tải được media lên trung chuyển Firebase: ${rawMsg.ifBlank { "lỗi mạng" }}"
            }
            Result.failure(IllegalStateException(friendly))
        }
    }

    suspend fun prepareAndUploadMedia(
        context: Context,
        captured: CapturedKeyboardMedia,
        uploaderUid: String,
        recipientUids: List<String>,
        uploadToCloud: Boolean,
        onLargeUploadStart: () -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        val bytes = try {
            captured.tempFile.readBytes()
        } catch (_: Exception) {
            captured.tempFile.delete()
            return@withContext Result.failure(IllegalStateException("Không đọc được tệp tạm GIF/Sticker."))
        } finally {
            try {
                captured.tempFile.delete()
            } catch (_: Exception) {
            }
        }
        val category = when {
            captured.ext == "gif" -> VaultCategory.GIFS
            captured.ext == "webp" && captured.isAnimated -> VaultCategory.GIFS
            captured.ext == "webp" || captured.ext == "png" -> VaultCategory.STICKERS
            else -> VaultCategory.IMAGES
        }
        saveAndRelayBytes(
            context = context,
            plainBytes = bytes,
            ext = captured.ext,
            mimeType = captured.mimeType,
            category = category,
            uploaderUid = uploaderUid,
            recipientUids = recipientUids,
            uploadToCloud = uploadToCloud,
            onLargeUploadStart = onLargeUploadStart
        )
    }

    suspend fun resolveVaultUri(
        context: Context,
        rawUrl: String,
        viewerUid: String
    ): Result<String> {
        val trimmed = rawUrl.trim()
        if (!isSharedMediaUri(trimmed)) {
            return Result.success(trimmed)
        }
        val appCtx = context.applicationContext
        val mediaId = mediaIdFromUri(trimmed)
        val ext = extFromUri(trimmed)
        val guessedCat = inferCategory(trimmed)

        LocalMediaVault.findEntryCached(mediaId, ext)?.let { cached ->
            missingMediaIds.remove(mediaId)
            return Result.success(LocalMediaVault.buildVaultUri(cached.category, cached.mediaId, cached.ext))
        }
        if (mediaId in missingMediaIds) {
            return Result.failure(IllegalStateException(CLEARED_MARKER))
        }

        // Gộp các yêu cầu tải trùng cùng 1 mediaId (VD: bubble + quote thumbnail + trình xem ảnh)
        inFlightResolves[mediaId]?.let { existingJob ->
            return existingJob.await()
        }

        val deferred = syncScope.async {
            resolveVaultUriInternal(appCtx, mediaId, ext, guessedCat, viewerUid)
        }
        val raced = inFlightResolves.putIfAbsent(mediaId, deferred)
        if (raced != null) {
            deferred.cancel()
            return raced.await()
        }
        deferred.invokeOnCompletion { inFlightResolves.remove(mediaId, deferred) }
        return deferred.await()
    }

    private suspend fun resolveVaultUriInternal(
        appCtx: Context,
        mediaId: String,
        ext: String,
        guessedCat: VaultCategory,
        viewerUid: String
    ): Result<String> = withContext(Dispatchers.IO) {
        LocalMediaVault.ensureIndexLoaded(appCtx)
        val existing = LocalMediaVault.findEntry(appCtx, mediaId, ext, guessedCat)
        if (existing != null) {
            missingMediaIds.remove(mediaId)
            return@withContext Result.success(LocalMediaVault.buildVaultUri(existing.category, existing.mediaId, existing.ext))
        }

        val db = getDatabase(appCtx)
            ?: return@withContext Result.failure(IllegalStateException(CLEARED_MARKER))

        val ref = db.getReference("shared_media/$mediaId")
        try {
            var metaSnap = ref.child("meta").get().await()
            var attempts = 0
            while ((!metaSnap.exists() || metaSnap.child("ready").getValue(Boolean::class.java) != true) && attempts < 6) {
                delay(350L)
                metaSnap = ref.child("meta").get().await()
                attempts++
            }
            if (!metaSnap.exists()) {
                missingMediaIds.add(mediaId)
                return@withContext Result.failure(IllegalStateException(CLEARED_MARKER))
            }
            if (metaSnap.child("ready").getValue(Boolean::class.java) != true) {
                return@withContext Result.failure(IllegalStateException("Đang tải lên, thử lại sau giây lát."))
            }

            val totalChunks = (metaSnap.child("totalChunks").value as? Number)?.toInt() ?: 0
            if (totalChunks <= 0) {
                missingMediaIds.add(mediaId)
                return@withContext Result.failure(IllegalStateException(CLEARED_MARKER))
            }
            val expectedSize = ((metaSnap.child("sizeBytes").value as? Number)?.toLong() ?: (totalChunks * CHUNK_SIZE_BYTES).toLong())
                .coerceIn(16L * 1024L, MAX_MEDIA_FILE_BYTES)
                .toInt()
            val finalCat = VaultCategory.fromFolder(metaSnap.child("category").getValue(String::class.java).orEmpty().ifBlank { guessedCat.folder })
            val finalExt = metaSnap.child("ext").getValue(String::class.java).orEmpty().ifBlank { ext }

            val downloadSem = Semaphore(DOWNLOAD_PARALLELISM)
            val decodedChunks = coroutineScope {
                (0 until totalChunks).map { idx ->
                    async {
                        downloadSem.withPermit {
                            val b64 = ref.child("chunks/$idx").get().await().getValue(String::class.java)
                                ?: return@withPermit null
                            Base64.decode(b64, Base64.DEFAULT)
                        }
                    }
                }.awaitAll()
            }

            val baos = ByteArrayOutputStream(expectedSize)
            for (chunk in decodedChunks) {
                if (chunk == null) {
                    missingMediaIds.add(mediaId)
                    return@withContext Result.failure(IllegalStateException(CLEARED_MARKER))
                }
                baos.write(chunk)
            }
            val plainBytes = baos.toByteArray()

            LocalMediaVault.saveEncrypted(appCtx, finalCat, mediaId, finalExt, plainBytes)
                .getOrElse { return@withContext Result.failure(it) }
            missingMediaIds.remove(mediaId)

            if (viewerUid.isNotBlank()) {
                val recipients = metaSnap.child("recipients").children.mapNotNull { c ->
                    if (c.getValue(Boolean::class.java) == true) c.key else null
                }.toSet()
                val isRecipient = viewerUid in recipients
                if (isRecipient) {
                    try {
                        ref.child("acks/$viewerUid").setValue(true).await()
                        val acksSnap = ref.child("acks").get().await()
                        val ackedUids = acksSnap.children.mapNotNull { c ->
                            if (c.getValue(Boolean::class.java) == true) c.key else null
                        }.toSet() + viewerUid
                        if (recipients.isNotEmpty() && recipients.all { it in ackedUids }) {
                            ref.removeValue()
                        }
                    } catch (_: Exception) {
                    }
                }
            }

            Result.success(LocalMediaVault.buildVaultUri(finalCat, mediaId, finalExt))
        } catch (e: Exception) {
            val rawMsg = e.message.orEmpty()
            if (rawMsg.contains("Permission denied", ignoreCase = true)) {
                Result.failure(IllegalStateException("Bị chặn quyền đọc shared_media — hãy Publish bộ Rules mới!"))
            } else {
                Result.failure(IllegalStateException(CLEARED_MARKER))
            }
        }
    }

    private fun recordRelayExpiry(context: Context, mediaId: String, expiresAtMs: Long) {
        try {
            context.applicationContext
                .getSharedPreferences(RELAY_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putLong(mediaId, expiresAtMs)
                .apply()
        } catch (_: Exception) {
        }
    }

    private fun removeRelayRecord(context: Context, mediaId: String) {
        try {
            context.applicationContext
                .getSharedPreferences(RELAY_PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(mediaId)
                .apply()
        } catch (_: Exception) {
        }
    }

    fun deleteSharedMedia(context: Context, rawUrl: String) {
        val trimmed = rawUrl.trim()
        if (!isSharedMediaUri(trimmed)) return
        val appCtx = context.applicationContext
        val mediaId = mediaIdFromUri(trimmed)
        val ext = extFromUri(trimmed)
        if (mediaId.isBlank()) return

        LocalMediaVault.deleteById(appCtx, mediaId, ext)
        removeRelayRecord(appCtx, mediaId)

        try {
            getDatabase(appCtx)?.getReference("shared_media/$mediaId")?.removeValue()
        } catch (_: Exception) {
        }
    }

    fun cleanupExpiredOwnedUploads(context: Context) {
        val appCtx = context.applicationContext
        try {
            val prefs = appCtx.getSharedPreferences(RELAY_PREFS, Context.MODE_PRIVATE)
            val all = prefs.all
            val now = System.currentTimeMillis()
            val db = getDatabase(appCtx)
            val editor = prefs.edit()
            var changed = false
            for ((mediaId, tsAny) in all) {
                val expiresAt = (tsAny as? Long) ?: 0L
                if (now >= expiresAt) {
                    try {
                        db?.getReference("shared_media/$mediaId")?.removeValue()
                    } catch (_: Exception) {
                    }
                    editor.remove(mediaId)
                    changed = true
                }
            }
            if (changed) editor.apply()
        } catch (_: Exception) {
        }
    }
}
