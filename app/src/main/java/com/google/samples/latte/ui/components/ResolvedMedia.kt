package com.google.samples.latte.ui.components

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.google.firebase.auth.FirebaseAuth
import com.google.samples.latte.util.LocalMediaVault
import com.google.samples.latte.util.SharedMediaCloudSync

data class ResolvedMediaState(
    val model: Any?,
    val isLoading: Boolean = false,
    val isCleared: Boolean = false,
    val errorText: String? = null
)

private fun buildSafeCoilModel(context: Context, resolvedUrl: String, maxSizePx: Int): Any {
    val isEncryptedOrInline = LocalMediaVault.isVaultUri(resolvedUrl) ||
        resolvedUrl.startsWith("data:image/", ignoreCase = true)
    return if (isEncryptedOrInline) {
        ImageRequest.Builder(context)
            .data(resolvedUrl)
            .diskCachePolicy(CachePolicy.DISABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .apply {
                if (maxSizePx > 0) size(maxSizePx)
            }
            .build()
    } else {
        resolvedUrl
    }
}

@Composable
fun rememberResolvedMediaState(rawUrl: String, maxSizePx: Int = 0): ResolvedMediaState {
    val context = LocalContext.current
    val trimmed = rawUrl.trim()
    if (!SharedMediaCloudSync.isSharedMediaUri(trimmed)) {
        val model = remember(trimmed, maxSizePx) { buildSafeCoilModel(context, trimmed, maxSizePx) }
        return ResolvedMediaState(model = model, isLoading = false, isCleared = false, errorText = null)
    }

    val mediaId = remember(trimmed) { SharedMediaCloudSync.mediaIdFromUri(trimmed) }
    val ext = remember(trimmed) { SharedMediaCloudSync.extFromUri(trimmed) }
    val catHint = remember(trimmed) { SharedMediaCloudSync.inferCategory(trimmed) }

    val existingVault = remember(trimmed) {
        LocalMediaVault.findEntry(context, mediaId, ext, catHint)
    }
    if (existingVault != null) {
        val vaultUri = remember(existingVault.file.absolutePath) {
            LocalMediaVault.buildVaultUri(existingVault.category, existingVault.mediaId, existingVault.ext)
        }
        val safeModel = remember(vaultUri, maxSizePx) { buildSafeCoilModel(context, vaultUri, maxSizePx) }
        return ResolvedMediaState(model = safeModel, isLoading = false, isCleared = false, errorText = null)
    }

    var state by remember(trimmed) {
        mutableStateOf(ResolvedMediaState(model = null, isLoading = true, isCleared = false, errorText = null))
    }

    LaunchedEffect(trimmed, maxSizePx) {
        state = ResolvedMediaState(model = null, isLoading = true, isCleared = false, errorText = null)
        val viewerUid = try { FirebaseAuth.getInstance().currentUser?.uid.orEmpty() } catch (_: Exception) { "" }
        val res = SharedMediaCloudSync.resolveVaultUri(context, trimmed, viewerUid)
        state = res.fold(
            onSuccess = { vaultUri ->
                ResolvedMediaState(
                    model = buildSafeCoilModel(context, vaultUri, maxSizePx),
                    isLoading = false,
                    isCleared = false,
                    errorText = null
                )
            },
            onFailure = { err ->
                val msg = err.message.orEmpty()
                if (msg == SharedMediaCloudSync.CLEARED_MARKER) {
                    ResolvedMediaState(
                        model = null,
                        isLoading = false,
                        isCleared = true,
                        errorText = "Đã dọn khỏi bộ nhớ máy"
                    )
                } else {
                    ResolvedMediaState(
                        model = null,
                        isLoading = false,
                        isCleared = false,
                        errorText = msg.ifBlank { "Không tải được tệp" }
                    )
                }
            }
        )
    }

    return state
}
