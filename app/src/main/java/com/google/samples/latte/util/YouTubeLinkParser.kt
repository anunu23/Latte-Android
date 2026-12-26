package com.google.samples.latte.util

import com.google.samples.latte.model.MusicSourceType
import com.google.samples.latte.model.MusicTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object YouTubeLinkParser {

    private val VIDEO_ID_PATTERNS = listOf(
        Regex("(?:music\\.youtube\\.com|youtube\\.com)/watch\\?.*?v=([a-zA-Z0-9_-]{11})"),
        Regex("youtu\\.be/([a-zA-Z0-9_-]{11})"),
        Regex("youtube\\.com/(?:shorts|embed|live)/([a-zA-Z0-9_-]{11})"),
        Regex("^([a-zA-Z0-9_-]{11})$")
    )

    fun extractVideoId(inputUrl: String): String? {
        val trimmed = inputUrl.trim()
        for (regex in VIDEO_ID_PATTERNS) {
            val match = regex.find(trimmed)
            if (match != null) {
                return match.groupValues[1]
            }
        }
        return null
    }

    fun detectSourceType(inputUrl: String): MusicSourceType {
        return if (inputUrl.lowercase().contains("music.youtube.com")) {
            MusicSourceType.YOUTUBE_MUSIC
        } else {
            MusicSourceType.YOUTUBE
        }
    }

    /**
     * Phân tích link YouTube hoặc YouTube Music và tự động lấy Tên bài hát, Nghệ sĩ, Ảnh bìa HD
     * thông qua giao thức YouTube oEmbed (không cần API key tốn phí).
     */
    suspend fun resolveTrackFromUrl(
        rawUrl: String,
        addedByUid: String,
        addedByName: String
    ): Result<MusicTrack> = withContext(Dispatchers.IO) {
        val videoId = extractVideoId(rawUrl)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Link không hợp lệ. Vui lòng dán link từ YouTube hoặc YouTube Music.")
            )

        val sourceType = detectSourceType(rawUrl)
        val canonicalWatchUrl = "https://www.youtube.com/watch?v=$videoId"
        val highResThumb = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        var resolvedTitle = if (sourceType == MusicSourceType.YOUTUBE_MUSIC) {
            "Bản nhạc YouTube Music ($videoId)"
        } else {
            "Video âm nhạc YouTube ($videoId)"
        }
        var resolvedArtist = "YouTube Artist"

        try {
            val encoded = URLEncoder.encode(canonicalWatchUrl, "UTF-8")
            val oembedEndpoint = URL("https://www.youtube.com/oembed?url=$encoded&format=json")
            val conn = (oembedEndpoint.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                requestMethod = "GET"
            }
            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                resolvedTitle = json.optString("title", resolvedTitle)
                resolvedArtist = json.optString("author_name", resolvedArtist)
                    .removeSuffix(" - Topic")
            }
            conn.disconnect()
        } catch (_: Exception) {
            // Fallback sang thông tin mặc định khi ngoại tuyến
        }

        Result.success(
            MusicTrack(
                videoId = videoId,
                title = resolvedTitle,
                artist = resolvedArtist,
                thumbnailUrl = highResThumb,
                sourceType = sourceType,
                originalUrl = rawUrl.trim(),
                addedByUid = addedByUid,
                addedByName = addedByName
            )
        )
    }
}
