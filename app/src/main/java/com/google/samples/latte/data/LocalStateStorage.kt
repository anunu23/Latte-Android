package com.google.samples.latte.data

import android.content.Context
import com.google.samples.latte.model.AppNotification
import com.google.samples.latte.model.ChatConversation
import com.google.samples.latte.model.ChatMessage
import com.google.samples.latte.model.FeedPost
import com.google.samples.latte.model.ListeningBox
import com.google.samples.latte.model.UserProfile
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.Executors

@Serializable
data class LocalDemoSnapshot(
    val posts: List<FeedPost> = emptyList(),
    val conversations: List<ChatConversation> = emptyList(),
    val messagesByConv: Map<String, List<ChatMessage>> = emptyMap(),
    val listeningBoxes: List<ListeningBox> = emptyList(),
    val friendshipsByUser: Map<String, List<String>> = emptyMap(),
    val blockedByUser: Map<String, List<String>> = emptyMap(),
    val outgoingFriendRequests: Map<String, List<String>> = emptyMap(),
    val incomingFriendRequests: Map<String, List<String>> = emptyMap(),
    val notifications: List<AppNotification> = emptyList(),
    val usersByUid: Map<String, UserProfile> = emptyMap(),
    val clearedBeforeByConv: Map<String, Long> = emptyMap()
)

object LocalStateStorage {
    private const val DEMO_FILE_NAME = "latte_demo_state.json"
    private const val SESSION_PREFS = "latte_session_prefs"
    private const val KEY_CACHED_CLOUD_USER = "cached_cloud_user_json"
    private const val CLEARED_CHAT_PREFS = "latte_chat_cleared_prefs"

    private val ioExecutor = Executors.newSingleThreadExecutor()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun loadDemoSnapshot(context: Context): LocalDemoSnapshot? {
        return try {
            val file = File(context.applicationContext.filesDir, DEMO_FILE_NAME)
            if (!file.exists() || file.length() == 0L) return null
            val raw = file.readText(Charsets.UTF_8)
            json.decodeFromString<LocalDemoSnapshot>(raw)
        } catch (_: Exception) {
            null
        }
    }

    fun saveDemoSnapshotAsync(context: Context, snapshot: LocalDemoSnapshot) {
        val appCtx = context.applicationContext
        ioExecutor.execute {
            try {
                val payload = json.encodeToString(snapshot)
                val target = File(appCtx.filesDir, DEMO_FILE_NAME)
                val tmp = File(appCtx.filesDir, "$DEMO_FILE_NAME.tmp")
                tmp.writeText(payload, Charsets.UTF_8)
                if (!tmp.renameTo(target)) {
                    target.writeText(payload, Charsets.UTF_8)
                    tmp.delete()
                }
            } catch (_: Exception) {
            }
        }
    }

    fun saveCachedCloudProfile(context: Context, profile: UserProfile) {
        try {
            val safe = profile.copy(email = "")
            val payload = json.encodeToString(safe)
            context.applicationContext
                .getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CACHED_CLOUD_USER, payload)
                .apply()
        } catch (_: Exception) {
        }
    }

    fun loadCachedCloudProfile(context: Context, expectedUid: String): UserProfile? {
        return try {
            val raw = context.applicationContext
                .getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                .getString(KEY_CACHED_CLOUD_USER, null)
                ?: return null
            val parsed = json.decodeFromString<UserProfile>(raw)
            if (parsed.uid == expectedUid && parsed.username.isNotBlank()) parsed else null
        } catch (_: Exception) {
            null
        }
    }

    fun clearCachedCloudProfile(context: Context) {
        try {
            context.applicationContext
                .getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_CACHED_CLOUD_USER)
                .apply()
        } catch (_: Exception) {
        }
    }

    fun saveChatClearedBefore(context: Context, uid: String, convId: String, epochMs: Long) {
        if (uid.isBlank() || convId.isBlank() || epochMs <= 0L) return
        try {
            context.applicationContext
                .getSharedPreferences(CLEARED_CHAT_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putLong("${uid}::$convId", epochMs)
                .apply()
        } catch (_: Exception) {
        }
    }

    fun loadChatClearedBeforeMap(context: Context, uid: String): Map<String, Long> {
        if (uid.isBlank()) return emptyMap()
        return try {
            val prefs = context.applicationContext
                .getSharedPreferences(CLEARED_CHAT_PREFS, Context.MODE_PRIVATE)
            val prefix = "${uid}::"
            val result = mutableMapOf<String, Long>()
            for ((k, v) in prefs.all) {
                if (k.startsWith(prefix)) {
                    val convId = k.removePrefix(prefix)
                    val ts = (v as? Long) ?: 0L
                    if (convId.isNotBlank() && ts > 0L) {
                        result[convId] = ts
                    }
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }
}
