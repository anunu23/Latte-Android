package com.google.samples.latte.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

data class CommunityPackItem(
    val id: String,
    val title: String,
    val url: String,
    val kind: String = "sticker", // "sticker" or "gif"
    val packName: String = "Cộng đồng"
)

data class ThirdPartyMediaConfig(
    val giphyApiKey: String = "",
    val tenorApiKey: String = "",
    val communityPackUrls: List<String> = emptyList()
)

/**
 * Kết nối kho Sticker & GIF bên thứ 3 & cộng đồng:
 * - GIPHY API v1 (GIF + Sticker trending & tìm kiếm tiếng Việt/Anh).
 * - Tenor API v2 (GIF + Sticker trending & tìm kiếm tiếng Việt/Anh).
 * - Gói cộng đồng mở dạng JSON URL (raw GitHub / jsDelivr / CDN cá nhân).
 * - Kho Sticker cá nhân tải từ thư viện máy (Base64 WebP nhẹ gửi đồng bộ qua Firebase RTDB).
 */
object ThirdPartyMediaRepository {
    private const val PREFS_NAME = "latte_third_party_media_prefs"
    private const val KEY_GIPHY_API = "giphy_api_key"
    private const val KEY_TENOR_API = "tenor_api_key"
    private const val KEY_PACK_URLS = "community_pack_urls_json"
    private const val KEY_CUSTOM_STICKERS = "custom_saved_stickers_json"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun loadConfig(context: Context): ThirdPartyMediaConfig {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawPacks = prefs.getString(KEY_PACK_URLS, null).orEmpty()
        val packUrls = if (rawPacks.isNotBlank()) {
            runCatching { json.decodeFromString<List<String>>(rawPacks) }.getOrDefault(emptyList())
        } else emptyList()
        return ThirdPartyMediaConfig(
            giphyApiKey = prefs.getString(KEY_GIPHY_API, "").orEmpty().trim(),
            tenorApiKey = prefs.getString(KEY_TENOR_API, "").orEmpty().trim(),
            communityPackUrls = packUrls
        )
    }

    fun saveApiKeys(context: Context, giphyKey: String, tenorKey: String) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_GIPHY_API, giphyKey.trim())
            .putString(KEY_TENOR_API, tenorKey.trim())
            .apply()
    }

    fun addCommunityPackUrl(context: Context, rawUrl: String): List<String> {
        val clean = rawUrl.trim()
        if (!clean.startsWith("http://", ignoreCase = true) && !clean.startsWith("https://", ignoreCase = true)) {
            return loadConfig(context).communityPackUrls
        }
        val current = loadConfig(context).communityPackUrls
        val updated = (listOf(clean) + current.filterNot { it == clean }).take(12)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PACK_URLS, json.encodeToString(updated))
            .apply()
        return updated
    }

    fun removeCommunityPackUrl(context: Context, targetUrl: String): List<String> {
        val updated = loadConfig(context).communityPackUrls.filterNot { it == targetUrl }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PACK_URLS, json.encodeToString(updated))
            .apply()
        return updated
    }

    fun loadCustomStickers(context: Context): List<CustomSavedSticker> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_STICKERS, null)
            .orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<CustomSavedSticker>>(raw) }.getOrDefault(emptyList())
    }

    fun saveCustomSticker(context: Context, label: String, imageUrl: String): List<CustomSavedSticker> {
        val cleanUrl = imageUrl.trim()
        if (cleanUrl.isBlank()) return loadCustomStickers(context)
        val item = CustomSavedSticker(
            id = "cst_${UUID.randomUUID().toString().take(8)}",
            label = label.trim().ifBlank { "Sticker của tôi" },
            imageUrl = cleanUrl,
            createdAtMs = System.currentTimeMillis()
        )
        val updated = (listOf(item) + loadCustomStickers(context).filterNot { it.imageUrl == cleanUrl }).take(40)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOM_STICKERS, json.encodeToString(updated))
            .apply()
        return updated
    }

    fun deleteCustomSticker(context: Context, stickerId: String): List<CustomSavedSticker> {
        val updated = loadCustomStickers(context).filterNot { it.id == stickerId }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOM_STICKERS, json.encodeToString(updated))
            .apply()
        return updated
    }

    suspend fun fetchGiphy(
        apiKey: String,
        query: String,
        isSticker: Boolean,
        limit: Int = 24
    ): Result<List<GifSample>> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Chưa cấu hình GIPHY API Key"))
        }
        val kindPath = if (isSticker) "stickers" else "gifs"
        val cleanQuery = query.trim()
        val endpoint = if (cleanQuery.isBlank()) {
            "https://api.giphy.com/v1/$kindPath/trending?api_key=${URLEncoder.encode(cleanKey, "UTF-8")}&limit=$limit&rating=g"
        } else {
            "https://api.giphy.com/v1/$kindPath/search?api_key=${URLEncoder.encode(cleanKey, "UTF-8")}&q=${URLEncoder.encode(cleanQuery, "UTF-8")}&limit=$limit&rating=g&lang=vi"
        }
        try {
            val body = httpGet(endpoint)
            val root = JSONObject(body)
            val data = root.optJSONArray("data") ?: JSONArray()
            val results = mutableListOf<GifSample>()
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val id = obj.optString("id", "giphy_$i")
                val title = obj.optString("title", if (isSticker) "Sticker GIPHY" else "GIF GIPHY").ifBlank { "GIPHY" }
                val images = obj.optJSONObject("images") ?: continue
                val fixed = images.optJSONObject("fixed_width")?.optString("url").orEmpty()
                val fixedSmall = images.optJSONObject("fixed_width_small")?.optString("url").orEmpty()
                val downsized = images.optJSONObject("downsized")?.optString("url").orEmpty()
                val original = images.optJSONObject("original")?.optString("url").orEmpty()
                val fullUrl = fixed.ifBlank { downsized }.ifBlank { original }
                val preview = fixedSmall.ifBlank { fixed }.ifBlank { fullUrl }
                if (fullUrl.startsWith("http")) {
                    results.add(
                        GifSample(
                            id = "giphy_$id",
                            title = title,
                            url = fullUrl,
                            category = "GIPHY",
                            previewUrl = preview
                        )
                    )
                }
            }
            Result.success(results)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Không tải được dữ liệu từ GIPHY"))
        }
    }

    suspend fun fetchTenor(
        apiKey: String,
        query: String,
        isSticker: Boolean,
        limit: Int = 24
    ): Result<List<GifSample>> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Chưa cấu hình Tenor API Key"))
        }
        val cleanQuery = query.trim()
        val filterParam = if (isSticker) "&searchfilter=sticker" else ""
        val endpoint = if (cleanQuery.isBlank()) {
            "https://tenor.googleapis.com/v2/featured?key=${URLEncoder.encode(cleanKey, "UTF-8")}&client_key=latte_app&limit=$limit&locale=vi_VN$filterParam"
        } else {
            "https://tenor.googleapis.com/v2/search?key=${URLEncoder.encode(cleanKey, "UTF-8")}&q=${URLEncoder.encode(cleanQuery, "UTF-8")}&client_key=latte_app&limit=$limit&locale=vi_VN$filterParam"
        }
        try {
            val body = httpGet(endpoint)
            val root = JSONObject(body)
            val items = root.optJSONArray("results") ?: JSONArray()
            val results = mutableListOf<GifSample>()
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                val id = obj.optString("id", "tenor_$i")
                val title = obj.optString("content_description", "")
                    .ifBlank { obj.optString("title", "") }
                    .ifBlank { if (isSticker) "Sticker Tenor" else "GIF Tenor" }
                val formats = obj.optJSONObject("media_formats") ?: continue
                val gif = formats.optJSONObject("gif")?.optString("url").orEmpty()
                val tinyGif = formats.optJSONObject("tinygif")?.optString("url").orEmpty()
                val webp = formats.optJSONObject("webp")?.optString("url").orEmpty()
                val nanoGif = formats.optJSONObject("nanogif")?.optString("url").orEmpty()
                val fullUrl = (if (isSticker) webp.ifBlank { tinyGif } else tinyGif.ifBlank { gif })
                    .ifBlank { gif }.ifBlank { webp }
                val preview = nanoGif.ifBlank { tinyGif }.ifBlank { fullUrl }
                if (fullUrl.startsWith("http")) {
                    results.add(
                        GifSample(
                            id = "tenor_$id",
                            title = title,
                            url = fullUrl,
                            category = "Tenor",
                            previewUrl = preview
                        )
                    )
                }
            }
            Result.success(results)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Không tải được dữ liệu từ Tenor"))
        }
    }

    /**
     * Tải gói Sticker/GIF cộng đồng từ một URL JSON công khai:
     * - Hỗ trợ mảng trực tiếp: `[{"title":"...","url":"https://...","type":"sticker|gif","pack":"..."}]`
     * - Hoặc object: `{"pack":"...","items":[...]}` / `{"stickers":[...]}` / `{"gifs":[...]}`
     */
    suspend fun fetchCommunityPack(packUrl: String): Result<List<CommunityPackItem>> =
        withContext(Dispatchers.IO) {
            val clean = packUrl.trim()
            if (!clean.startsWith("http://", ignoreCase = true) && !clean.startsWith("https://", ignoreCase = true)) {
                return@withContext Result.failure(IllegalArgumentException("URL gói không hợp lệ"))
            }
            try {
                val body = httpGet(clean).trim()
                val out = mutableListOf<CommunityPackItem>()
                if (body.startsWith("[")) {
                    parsePackArray(JSONArray(body), "Cộng đồng", "sticker", out)
                } else {
                    val root = JSONObject(body)
                    val defaultPack = root.optString("pack", root.optString("name", "Cộng đồng")).ifBlank { "Cộng đồng" }
                    root.optJSONArray("items")?.let { parsePackArray(it, defaultPack, "sticker", out) }
                    root.optJSONArray("stickers")?.let { parsePackArray(it, defaultPack, "sticker", out) }
                    root.optJSONArray("gifs")?.let { parsePackArray(it, defaultPack, "gif", out) }
                }
                Result.success(out)
            } catch (e: Exception) {
                Result.failure(IllegalStateException("Lỗi tải gói cộng đồng: ${e.message ?: "kiểm tra URL JSON"}"))
            }
        }

    private fun parsePackArray(
        arr: JSONArray,
        defaultPack: String,
        defaultKind: String,
        out: MutableList<CommunityPackItem>
    ) {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val url = obj.optString("url", obj.optString("imageUrl", "")).trim()
            if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) continue
            val title = obj.optString("title", obj.optString("label", "Sticker")).ifBlank { "Sticker" }
            val kindRaw = obj.optString("type", defaultKind).lowercase()
            val kind = if (kindRaw == "gif") "gif" else "sticker"
            val pack = obj.optString("pack", defaultPack).ifBlank { defaultPack }
            val id = obj.optString("id", "cp_${url.hashCode()}_$i")
            out.add(CommunityPackItem(id = id, title = title, url = url, kind = kind, packName = pack))
        }
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "LatteAndroid/1.7.4")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code: hãy kiểm tra lại API key hoặc URL")
            }
            return text
        } finally {
            conn.disconnect()
        }
    }
}
