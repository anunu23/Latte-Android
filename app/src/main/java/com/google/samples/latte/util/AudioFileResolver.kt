package com.google.samples.latte.util

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.google.samples.latte.model.MusicSourceType
import com.google.samples.latte.model.MusicTrack
import java.io.File
import java.net.URLDecoder
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Bộ phân tích tệp âm thanh & đường dẫn trực tiếp (MP3, AAC, M4A, OPUS, OGG)
 * để phát 100% Native qua Android Media3 ExoPlayer (không cần WebView).
 */
object AudioFileResolver {

    val SUPPORTED_EXTENSIONS = setOf("mp3", "aac", "m4a", "opus", "ogg")

    private val MIME_TO_LABEL = mapOf(
        "audio/mpeg" to "MP3",
        "audio/mp3" to "MP3",
        "audio/aac" to "AAC",
        "audio/aacp" to "AAC",
        "audio/mp4" to "AAC",
        "audio/x-m4a" to "M4A",
        "audio/m4a" to "M4A",
        "audio/opus" to "OPUS",
        "audio/ogg" to "OGG",
        "application/ogg" to "OGG",
        "audio/vorbis" to "OGG",
        "audio/webm" to "OPUS"
    )

    fun extractFormatFromExtension(nameOrUrl: String): String? {
        val cleanPath = nameOrUrl.substringBefore("?").substringBefore("#")
        val ext = cleanPath.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return if (ext in SUPPORTED_EXTENSIONS) ext.uppercase(Locale.ROOT) else null
    }

    suspend fun resolveFromUri(
        context: Context,
        uri: Uri,
        addedByUid: String,
        addedByName: String
    ): Result<MusicTrack> = withContext(Dispatchers.IO) {
        try {
            // Cố gắng giữ quyền đọc URI lâu dài khi chọn qua ACTION_OPEN_DOCUMENT
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }

            var displayName: String? = null
            try {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            displayName = cursor.getString(idx)
                        }
                    }
                }
            } catch (_: Exception) {
            }

            val mimeType = try {
                context.contentResolver.getType(uri)?.lowercase(Locale.ROOT)
            } catch (_: Exception) {
                null
            }

            val extLabel = displayName?.let { extractFormatFromExtension(it) }
                ?: extractFormatFromExtension(uri.lastPathSegment.orEmpty())
            val mimeLabel = mimeType?.let { MIME_TO_LABEL[it] }

            val formatLabel = extLabel ?: mimeLabel ?: if (mimeType?.startsWith("audio/") == true) {
                mimeType.removePrefix("audio/").uppercase(Locale.ROOT).take(6)
            } else {
                return@withContext Result.failure(
                    IllegalArgumentException("Định dạng không được hỗ trợ. Vui lòng chọn tệp MP3, AAC, OPUS hoặc OGG.")
                )
            }

            val fallbackTitle = displayName
                ?.substringBeforeLast('.')
                ?.ifBlank { null }
                ?: "Tệp âm thanh $formatLabel"

            var title = fallbackTitle
            var artist = "$formatLabel • Tệp từ thiết bị"
            var artUriString = ""

            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { title = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { artist = "$it • $formatLabel" }

                val embeddedBytes = retriever.embeddedPicture
                if (embeddedBytes != null && embeddedBytes.isNotEmpty()) {
                    val safeHash = abs(uri.toString().hashCode())
                    val artFile = File(context.cacheDir, "latte_audio_art_$safeHash.jpg")
                    artFile.writeBytes(embeddedBytes)
                    artUriString = Uri.fromFile(artFile).toString()
                }
            } catch (_: Exception) {
                // Giữ thông tin từ tên tệp nếu metadata không đọc được
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }

            val trackId = "audio_${abs(uri.toString().hashCode())}"
            Result.success(
                MusicTrack(
                    videoId = trackId,
                    title = title,
                    artist = artist,
                    thumbnailUrl = artUriString,
                    sourceType = MusicSourceType.AUDIO_FILE,
                    originalUrl = uri.toString(),
                    addedByUid = addedByUid,
                    addedByName = addedByName,
                    audioFormat = formatLabel
                )
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalArgumentException("Không thể đọc tệp âm thanh: ${e.message ?: "lỗi không xác định"}")
            )
        }
    }

    suspend fun resolveFromDirectUrl(
        rawUrl: String,
        addedByUid: String,
        addedByName: String
    ): Result<MusicTrack> = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        val lower = trimmed.lowercase(Locale.ROOT)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return@withContext Result.failure(
                IllegalArgumentException("Link phải bắt đầu bằng https:// hoặc http://")
            )
        }

        val formatLabel = extractFormatFromExtension(trimmed)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Link cần trỏ trực tiếp đến file .mp3, .aac, .m4a, .opus hoặc .ogg")
            )

        val cleanPath = trimmed.substringBefore("?").substringBefore("#")
        val rawFileName = cleanPath.substringAfterLast('/', "audio.$formatLabel")
        val decodedName = try {
            URLDecoder.decode(rawFileName, "UTF-8")
        } catch (_: Exception) {
            rawFileName
        }
        val displayTitle = decodedName
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .ifBlank { "Audio Stream ($formatLabel)" }

        val trackId = "audio_url_${abs(trimmed.hashCode())}"
        Result.success(
            MusicTrack(
                videoId = trackId,
                title = displayTitle,
                artist = "$formatLabel • Direct Stream",
                thumbnailUrl = "",
                sourceType = MusicSourceType.AUDIO_FILE,
                originalUrl = trimmed,
                addedByUid = addedByUid,
                addedByName = addedByName,
                audioFormat = formatLabel
            )
        )
    }
}
