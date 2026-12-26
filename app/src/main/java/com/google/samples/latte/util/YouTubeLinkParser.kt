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
        Regex("(?:music\\.youtube\\.com|m\\.youtube\\.com|www\\.youtube\\.com|youtube\\.com)/watch\\?.*?v=([a-zA-Z0-9_-]{11})"),
        Regex("youtu\\.be/([a-zA-Z0-9_-]{11})"),
        Regex("(?:m\\.youtube\\.com|www\\.youtube\\.com|youtube\\.com)/(?:shorts|embed|live|v)/([a-zA-Z0-9_-]{11})"),
        Regex("[?&]v=([a-zA-Z0-9_-]{11})"),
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
        var resolvedThumb = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        var resolvedTitle = if (sourceType == MusicSourceType.YOUTUBE_MUSIC) {
            "Bản nhạc YouTube Music ($videoId)"
        } else {
            "Video âm nhạc YouTube ($videoId)"
        }
        var resolvedArtist = "YouTube Music"

        try {
            val encoded = URLEncoder.encode(canonicalWatchUrl, "UTF-8")
            val oembedEndpoint = URL("https://www.youtube.com/oembed?url=$encoded&format=json")
            val conn = (oembedEndpoint.openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                requestMethod = "GET"
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                )
            }
            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                resolvedTitle = json.optString("title", resolvedTitle).ifBlank { resolvedTitle }
                resolvedArtist = json.optString("author_name", resolvedArtist)
                    .removeSuffix(" - Topic")
                    .ifBlank { resolvedArtist }
                val oembedThumb = json.optString("thumbnail_url", "")
                if (oembedThumb.startsWith("http")) {
                    resolvedThumb = oembedThumb
                }
            }
            conn.disconnect()
        } catch (_: Exception) {
            // Nếu oEmbed lỗi mạng, kiểm tra nhanh mqdefault làm dự phòng ổn định nhất cho mọi video YT
            resolvedThumb = "https://i.ytimg.com/vi/$videoId/mqdefault.jpg"
        }

        Result.success(
            MusicTrack(
                videoId = videoId,
                title = resolvedTitle,
                artist = resolvedArtist,
                thumbnailUrl = resolvedThumb,
                sourceType = sourceType,
                originalUrl = rawUrl.trim(),
                addedByUid = addedByUid,
                addedByName = addedByName
            )
        )
    }
}
