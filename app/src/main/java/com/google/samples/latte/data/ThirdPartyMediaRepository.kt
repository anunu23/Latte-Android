package com.google.samples.latte.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class CommunityPackItem(
    val id: String,
    val title: String,
    val url: String,
    val kind: String = "sticker", // "sticker" or "gif"
    val packName: String = "Cộng đồng"
)

data class ThirdPartyMediaConfig(
    val communityPackUrls: List<String> = emptyList()
)

/**
 * Quản lý kho Sticker & GIF cộng đồng không cần API key:
 * - Gói cộng đồng mở dạng JSON URL (raw GitHub / jsDelivr / CDN cá nhân).
 * - Kho Sticker cá nhân tải từ thư viện máy (Base64 WebP nhẹ gửi đồng bộ qua Firebase RTDB).
 */
object ThirdPartyMediaRepository {
    private const val PREFS_NAME = "latte_third_party_media_prefs"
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
        return ThirdPartyMediaConfig(communityPackUrls = packUrls)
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
            setRequestProperty("User-Agent", "LatteAndroid/1.7.5")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code: hãy kiểm tra lại URL gói cộng đồng")
            }
            return text
        } finally {
            conn.disconnect()
        }
    }
}
