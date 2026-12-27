package com.google.samples.latte.ui.components

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.google.samples.latte.util.SharedMediaCloudSync

data class ResolvedMediaState(
    val model: Any?,
    val isLoading: Boolean = false,
    val errorText: String? = null
)

@Composable
fun rememberResolvedMediaState(rawUrl: String): ResolvedMediaState {
    val context = LocalContext.current
    val trimmed = rawUrl.trim()
    if (!SharedMediaCloudSync.isSharedMediaUri(trimmed)) {
        return ResolvedMediaState(model = trimmed, isLoading = false, errorText = null)
    }

    val existingCached = remember(trimmed) {
        SharedMediaCloudSync.localCacheFile(context, trimmed)
            .takeIf { it.exists() && it.length() > 0L }
    }
    if (existingCached != null) {
        return ResolvedMediaState(model = Uri.fromFile(existingCached), isLoading = false, errorText = null)
    }

    var state by remember(trimmed) {
        mutableStateOf(ResolvedMediaState(model = null, isLoading = true, errorText = null))
    }

    LaunchedEffect(trimmed) {
        state = ResolvedMediaState(model = null, isLoading = true, errorText = null)
        val res = SharedMediaCloudSync.resolvePlayableUri(context, trimmed)
        state = res.fold(
            onSuccess = { uri -> ResolvedMediaState(model = uri, isLoading = false, errorText = null) },
            onFailure = { err -> ResolvedMediaState(model = null, isLoading = false, errorText = err.message ?: "Không tải được tệp") }
        )
    }

    return state
}
