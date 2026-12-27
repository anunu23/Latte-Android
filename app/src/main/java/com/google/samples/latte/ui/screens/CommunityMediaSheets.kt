package com.google.samples.latte.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.samples.latte.data.CommunityPackItem
import com.google.samples.latte.data.GifSample
import com.google.samples.latte.data.MediaCatalog
import com.google.samples.latte.data.ThirdPartyMediaRepository
import com.google.samples.latte.ui.components.ExpressiveModalBottomSheet
import com.google.samples.latte.ui.theme.stretchOverscroll
import com.google.samples.latte.util.ImageUploadEncoder
import com.google.samples.latte.util.SearchUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class StickerSourceTab(val label: String) {
    COMMUNITY("Cộng đồng"),
    ANIMATED("Emoji động"),
    GIPHY("GIPHY"),
    TENOR("Tenor"),
    MINE("Của tôi")
}

private enum class GifSourceTab(val label: String) {
    COMMUNITY("Cộng đồng"),
    ANIMATED("Emoji động"),
    GIPHY("GIPHY"),
    TENOR("Tenor")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CommunityStickerModalSheet(
    configVersion: Int,
    onConfigUpdated: () -> Unit,
    onSendEmojiSticker: (emoji: String, label: String) -> Unit,
    onSendImageSticker: (imageUrl: String, label: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config = remember(configVersion) { ThirdPartyMediaRepository.loadConfig(context) }

    var activeTab by remember { mutableStateOf(StickerSourceTab.COMMUNITY) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Tất cả") }
    var showSourceConfig by remember { mutableStateOf(false) }

    var customStickers by remember { mutableStateOf(ThirdPartyMediaRepository.loadCustomStickers(context)) }
    var customUrlInput by remember { mutableStateOf("") }
    var isEncodingSticker by remember { mutableStateOf(false) }

    var remoteCommunityStickers by remember { mutableStateOf<List<CommunityPackItem>>(emptyList()) }
    var isLoadingCommunity by remember { mutableStateOf(false) }

    var thirdPartyItems by remember { mutableStateOf<List<GifSample>>(emptyList()) }
    var isLoadingApi by remember { mutableStateOf(false) }
    var apiError by remember { mutableStateOf<String?>(null) }
    var retryTick by remember { mutableIntStateOf(0) }

    val stickerImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isEncodingSticker = true
                val encoded = ImageUploadEncoder.encodeStickerUri(context, uri.toString())
                isEncodingSticker = false
                if (encoded.isNotBlank()) {
                    customStickers = ThirdPartyMediaRepository.saveCustomSticker(
                        context = context,
                        label = "Sticker cá nhân",
                        imageUrl = encoded
                    )
                    Toast.makeText(context, "Đã lưu vào mục Sticker của tôi!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Không đọc được ảnh đã chọn", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Tải các gói JSON cộng đồng mà người dùng đã thêm
    LaunchedEffect(config.communityPackUrls) {
        if (config.communityPackUrls.isEmpty()) {
            remoteCommunityStickers = emptyList()
            return@LaunchedEffect
        }
        isLoadingCommunity = true
        val collected = mutableListOf<CommunityPackItem>()
        config.communityPackUrls.forEach { url ->
            ThirdPartyMediaRepository.fetchCommunityPack(url).onSuccess { list ->
                collected.addAll(list.filter { it.kind == "sticker" })
            }
        }
        remoteCommunityStickers = collected
        isLoadingCommunity = false
    }

    // Tải live từ GIPHY / Tenor API (Sticker) khi chuyển tab hoặc gõ tìm kiếm
    LaunchedEffect(activeTab, searchQuery, config.giphyApiKey, config.tenorApiKey, retryTick) {
        if (activeTab != StickerSourceTab.GIPHY && activeTab != StickerSourceTab.TENOR) return@LaunchedEffect
        val key = if (activeTab == StickerSourceTab.GIPHY) config.giphyApiKey else config.tenorApiKey
        if (key.isBlank()) {
            thirdPartyItems = emptyList()
            apiError = null
            isLoadingApi = false
            return@LaunchedEffect
        }
        if (searchQuery.isNotBlank()) delay(420L)
        isLoadingApi = true
        apiError = null
        val res = if (activeTab == StickerSourceTab.GIPHY) {
            ThirdPartyMediaRepository.fetchGiphy(key, searchQuery, isSticker = true)
        } else {
            ThirdPartyMediaRepository.fetchTenor(key, searchQuery, isSticker = true)
        }
        isLoadingApi = false
        res.onSuccess { list -> thirdPartyItems = list }
            .onFailure { err ->
                thirdPartyItems = emptyList()
                apiError = err.message ?: "Không tải được Sticker"
            }
    }

    ExpressiveModalBottomSheet(onDismissRequest = onDismiss) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kho Sticker cộng đồng",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                FilledTonalButton(
                    onClick = { showSourceConfig = true },
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Nguồn", style = MaterialTheme.typography.labelMedium)
                }
            }

            // Tabs nguồn Sticker
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StickerSourceTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab.label, maxLines = 1) }
                    )
                }
            }

            if (activeTab != StickerSourceTab.MINE) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            when (activeTab) {
                                StickerSourceTab.GIPHY -> "Tìm Sticker trên GIPHY (mèo, haha, chào...)"
                                StickerSourceTab.TENOR -> "Tìm Sticker trên Tenor (cute, love, meme...)"
                                else -> "Tìm nhanh nhãn dán..."
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Xoá từ khoá")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            when (activeTab) {
                StickerSourceTab.COMMUNITY -> {
                    val dynamicPacks = remember(remoteCommunityStickers) {
                        remoteCommunityStickers.map { it.packName }.distinct()
                    }
                    val allCats = remember(dynamicPacks) {
                        MediaCatalog.stickerPackCategories + dynamicPacks.filterNot { it in MediaCatalog.stickerPackCategories }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allCats.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    val filteredEmojis = remember(searchQuery, selectedCategory) {
                        MediaCatalog.googleExpressiveStickers.filter { s ->
                            val matchCat = selectedCategory == "Tất cả" || s.pack == selectedCategory
                            val matchQ = searchQuery.isBlank() ||
                                SearchUtils.matchesQuery(s.label, searchQuery) ||
                                SearchUtils.matchesQuery(s.pack, searchQuery)
                            matchCat && matchQ
                        }
                    }
                    val filteredRemote = remember(remoteCommunityStickers, searchQuery, selectedCategory) {
                        remoteCommunityStickers.filter { item ->
                            val matchCat = selectedCategory == "Tất cả" || item.packName == selectedCategory
                            val matchQ = searchQuery.isBlank() ||
                                SearchUtils.matchesQuery(item.title, searchQuery) ||
                                SearchUtils.matchesQuery(item.packName, searchQuery)
                            matchCat && matchQ
                        }
                    }

                    if (isLoadingCommunity && filteredRemote.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().height(250.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().height(270.dp).stretchOverscroll()
                        ) {
                            items(filteredRemote, key = { it.id }) { item ->
                                Surface(
                                    onClick = {
                                        onSendImageSticker(item.url, item.title)
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    AsyncImage(
                                        model = item.url,
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxWidth().height(76.dp).padding(6.dp)
                                    )
                                }
                            }
                            items(filteredEmojis, key = { it.code }) { sticker ->
                                Surface(
                                    onClick = {
                                        onSendEmojiSticker(sticker.emoji, sticker.label)
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color(sticker.bgHex)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(text = sticker.emoji, fontSize = 30.sp)
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = sticker.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF1F1F1F),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                StickerSourceTab.ANIMATED -> {
                    val filtered = remember(searchQuery) {
                        MediaCatalog.animatedEmojiPack.filter {
                            searchQuery.isBlank() || SearchUtils.matchesQuery(it.title, searchQuery)
                        }
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().height(295.dp).stretchOverscroll()
                    ) {
                        items(filtered, key = { it.id }) { item ->
                            Surface(
                                onClick = {
                                    onSendImageSticker(item.url, item.title)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(6.dp)
                                ) {
                                    AsyncImage(
                                        model = item.url,
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(56.dp)
                                    )
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                StickerSourceTab.GIPHY, StickerSourceTab.TENOR -> {
                    val hasKey = if (activeTab == StickerSourceTab.GIPHY) {
                        config.giphyApiKey.isNotBlank()
                    } else {
                        config.tenorApiKey.isNotBlank()
                    }
                    val providerName = if (activeTab == StickerSourceTab.GIPHY) "GIPHY" else "Tenor"
                    if (!hasKey) {
                        ApiKeyPromptCard(
                            providerName = providerName,
                            description = if (activeTab == StickerSourceTab.GIPHY) {
                                "Dán API Key miễn phí từ developers.giphy.com để tìm hàng triệu Sticker động & Meme cộng đồng."
                            } else {
                                "Dán API Key miễn phí từ Google Cloud (Tenor API v2) để mở kho Sticker Tenor trực tiếp."
                            },
                            onConfigureClick = { showSourceConfig = true }
                        )
                    } else if (isLoadingApi) {
                        Box(modifier = Modifier.fillMaxWidth().height(275.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else if (apiError != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth().height(275.dp).padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(apiError.orEmpty(), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(onClick = { retryTick++ }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Thử lại")
                                }
                                TextButton(onClick = { showSourceConfig = true }) { Text("Sửa Key") }
                            }
                        }
                    } else if (thirdPartyItems.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().height(275.dp), contentAlignment = Alignment.Center) {
                            Text("Không tìm thấy Sticker phù hợp trên $providerName.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().height(295.dp).stretchOverscroll()
                        ) {
                            items(thirdPartyItems, key = { it.id }) { item ->
                                Surface(
                                    onClick = {
                                        onSendImageSticker(item.url, item.title)
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    AsyncImage(
                                        model = item.previewUrl,
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxWidth().height(92.dp).padding(6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                StickerSourceTab.MINE -> {
                    Button(
                        enabled = !isEncodingSticker,
                        onClick = {
                            stickerImagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isEncodingSticker) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Đang tạo Sticker...")
                        } else {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Tạo Sticker từ ảnh trên máy")
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = customUrlInput,
                            onValueChange = { customUrlInput = it },
                            placeholder = { Text("Dán link .png / .webp / .gif...") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            enabled = customUrlInput.isNotBlank(),
                            onClick = {
                                customStickers = ThirdPartyMediaRepository.saveCustomSticker(
                                    context = context,
                                    label = "Sticker tuỳ chỉnh",
                                    imageUrl = customUrlInput.trim()
                                )
                                customUrlInput = ""
                            }
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Lưu")
                        }
                    }

                    if (customStickers.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(190.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Chưa có Sticker nào.\nChọn ảnh trong máy hoặc dán link ảnh bên trên để tạo bộ Sticker riêng gửi đồng bộ cho bạn bè!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().height(210.dp).stretchOverscroll()
                        ) {
                            items(customStickers, key = { it.id }) { st ->
                                Box {
                                    Surface(
                                        onClick = {
                                            onSendImageSticker(st.imageUrl, st.label)
                                            onDismiss()
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        AsyncImage(
                                            model = st.imageUrl,
                                            contentDescription = st.label,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxWidth().height(78.dp).padding(6.dp)
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.6f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(2.dp)
                                            .size(20.dp)
                                            .clickable {
                                                customStickers = ThirdPartyMediaRepository.deleteCustomSticker(context, st.id)
                                            }
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Xoá",
                                            tint = Color.White,
                                            modifier = Modifier.padding(3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }

    if (showSourceConfig) {
        ThirdPartyMediaConfigSheet(
            onSaved = {
                onConfigUpdated()
                showSourceConfig = false
            },
            onDismiss = { showSourceConfig = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CommunityGifModalSheet(
    configVersion: Int,
    onConfigUpdated: () -> Unit,
    onSendGif: (title: String, url: String) -> Unit,
    onSendSampleVideo: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val config = remember(configVersion) { ThirdPartyMediaRepository.loadConfig(context) }

    var activeTab by remember { mutableStateOf(GifSourceTab.COMMUNITY) }
    var gifSearch by remember { mutableStateOf("") }
    var customGifUrl by remember { mutableStateOf("") }
    var showSourceConfig by remember { mutableStateOf(false) }

    var remoteCommunityGifs by remember { mutableStateOf<List<GifSample>>(emptyList()) }
    var isLoadingCommunity by remember { mutableStateOf(false) }

    var thirdPartyItems by remember { mutableStateOf<List<GifSample>>(emptyList()) }
    var isLoadingApi by remember { mutableStateOf(false) }
    var apiError by remember { mutableStateOf<String?>(null) }
    var retryTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(config.communityPackUrls) {
        if (config.communityPackUrls.isEmpty()) {
            remoteCommunityGifs = emptyList()
            return@LaunchedEffect
        }
        isLoadingCommunity = true
        val collected = mutableListOf<GifSample>()
        config.communityPackUrls.forEach { url ->
            ThirdPartyMediaRepository.fetchCommunityPack(url).onSuccess { list ->
                list.filter { it.kind == "gif" }.forEach { item ->
                    collected.add(GifSample(id = item.id, title = item.title, url = item.url, category = item.packName))
                }
            }
        }
        remoteCommunityGifs = collected
        isLoadingCommunity = false
    }

    LaunchedEffect(activeTab, gifSearch, config.giphyApiKey, config.tenorApiKey, retryTick) {
        if (activeTab != GifSourceTab.GIPHY && activeTab != GifSourceTab.TENOR) return@LaunchedEffect
        val key = if (activeTab == GifSourceTab.GIPHY) config.giphyApiKey else config.tenorApiKey
        if (key.isBlank()) {
            thirdPartyItems = emptyList()
            apiError = null
            isLoadingApi = false
            return@LaunchedEffect
        }
        if (gifSearch.isNotBlank()) delay(420L)
        isLoadingApi = true
        apiError = null
        val res = if (activeTab == GifSourceTab.GIPHY) {
            ThirdPartyMediaRepository.fetchGiphy(key, gifSearch, isSticker = false)
        } else {
            ThirdPartyMediaRepository.fetchTenor(key, gifSearch, isSticker = false)
        }
        isLoadingApi = false
        res.onSuccess { list -> thirdPartyItems = list }
            .onFailure { err ->
                thirdPartyItems = emptyList()
                apiError = err.message ?: "Không tải được GIF"
            }
    }

    ExpressiveModalBottomSheet(onDismissRequest = onDismiss) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Kho ảnh GIF động", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onSendSampleVideo(); onDismiss() }) {
                        Text("+ Video mẫu", style = MaterialTheme.typography.labelMedium)
                    }
                    FilledTonalButton(
                        onClick = { showSourceConfig = true },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Nguồn", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GifSourceTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab.label, maxLines = 1) }
                    )
                }
            }

            OutlinedTextField(
                value = gifSearch,
                onValueChange = { gifSearch = it },
                placeholder = {
                    Text(
                        when (activeTab) {
                            GifSourceTab.GIPHY -> "Tìm GIF trên GIPHY (mèo, cười, dance, meme...)"
                            GifSourceTab.TENOR -> "Tìm GIF trên Tenor (hello, love, chill...)"
                            else -> "Tìm GIF (mèo, chill, nhảy, tim...)"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (gifSearch.isNotEmpty()) {
                        IconButton(onClick = { gifSearch = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Xoá từ khoá")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth()
            )

            when (activeTab) {
                GifSourceTab.COMMUNITY, GifSourceTab.ANIMATED -> {
                    val baseList = if (activeTab == GifSourceTab.COMMUNITY) {
                        remoteCommunityGifs + MediaCatalog.trendingGifs
                    } else {
                        MediaCatalog.animatedEmojiPack
                    }
                    val filtered = remember(baseList, gifSearch) {
                        if (gifSearch.isBlank()) baseList
                        else baseList.filter {
                            SearchUtils.matchesQuery(it.title, gifSearch) ||
                                SearchUtils.matchesQuery(it.category, gifSearch)
                        }
                    }
                    if (isLoadingCommunity && activeTab == GifSourceTab.COMMUNITY && remoteCommunityGifs.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().height(250.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth().height(255.dp).stretchOverscroll()
                        ) {
                            items(filtered, key = { it.id }) { gif ->
                                Card(
                                    onClick = {
                                        onSendGif(gif.title, gif.url)
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(18.dp)
                                ) {
                                    Box(modifier = Modifier.height(118.dp).fillMaxWidth()) {
                                        AsyncImage(
                                            model = gif.previewUrl,
                                            contentDescription = gif.title,
                                            contentScale = if (activeTab == GifSourceTab.ANIMATED) ContentScale.Fit else ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        )
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.55f),
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .fillMaxWidth()
                                        ) {
                                            Text(
                                                text = gif.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                GifSourceTab.GIPHY, GifSourceTab.TENOR -> {
                    val hasKey = if (activeTab == GifSourceTab.GIPHY) {
                        config.giphyApiKey.isNotBlank()
                    } else {
                        config.tenorApiKey.isNotBlank()
                    }
                    val providerName = if (activeTab == GifSourceTab.GIPHY) "GIPHY" else "Tenor"
                    if (!hasKey) {
                        ApiKeyPromptCard(
                            providerName = providerName,
                            description = if (activeTab == GifSourceTab.GIPHY) {
                                "Dán API Key miễn phí từ developers.giphy.com để mở kho GIF Trending & tìm kiếm vô hạn."
                            } else {
                                "Dán API Key miễn phí từ Google Cloud (Tenor API v2) để mở kho GIF Tenor trực tiếp."
                            },
                            onConfigureClick = { showSourceConfig = true }
                        )
                    } else if (isLoadingApi) {
                        Box(modifier = Modifier.fillMaxWidth().height(255.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else if (apiError != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth().height(255.dp).padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(apiError.orEmpty(), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(onClick = { retryTick++ }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Thử lại")
                                }
                                TextButton(onClick = { showSourceConfig = true }) { Text("Sửa Key") }
                            }
                        }
                    } else if (thirdPartyItems.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().height(255.dp), contentAlignment = Alignment.Center) {
                            Text("Không tìm thấy GIF phù hợp trên $providerName.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth().height(255.dp).stretchOverscroll()
                        ) {
                            items(thirdPartyItems, key = { it.id }) { gif ->
                                Card(
                                    onClick = {
                                        onSendGif(gif.title, gif.url)
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(18.dp)
                                ) {
                                    AsyncImage(
                                        model = gif.previewUrl,
                                        contentDescription = gif.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(118.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = customGifUrl,
                    onValueChange = { customGifUrl = it },
                    placeholder = { Text("Hoặc dán link .gif / .webp bất kỳ...") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = customGifUrl.isNotBlank(),
                    onClick = {
                        onSendGif("Ảnh GIF", customGifUrl.trim())
                        onDismiss()
                    }
                ) {
                    Text("Gửi")
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }

    if (showSourceConfig) {
        ThirdPartyMediaConfigSheet(
            onSaved = {
                onConfigUpdated()
                showSourceConfig = false
            },
            onDismiss = { showSourceConfig = false }
        )
    }
}

@Composable
private fun ApiKeyPromptCard(
    providerName: String,
    description: String,
    onConfigureClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth().height(255.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Kết nối kho $providerName",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(onClick = onConfigureClick, shape = RoundedCornerShape(50)) {
                Text("Nhập API Key ngay")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThirdPartyMediaConfigSheet(
    onSaved: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val initial = remember { ThirdPartyMediaRepository.loadConfig(context) }
    var giphyKey by remember { mutableStateOf(initial.giphyApiKey) }
    var tenorKey by remember { mutableStateOf(initial.tenorApiKey) }
    var packUrls by remember { mutableStateOf(initial.communityPackUrls) }
    var newPackUrl by remember { mutableStateOf("") }

    ExpressiveModalBottomSheet(onDismissRequest = onDismiss) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Nguồn Sticker & GIF bên thứ 3",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Key và URL gói được lưu riêng trên thiết bị của bạn (không gửi lên máy chủ).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = giphyKey,
                onValueChange = { giphyKey = it },
                label = { Text("GIPHY API Key (developers.giphy.com)") },
                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = tenorKey,
                onValueChange = { tenorKey = it },
                label = { Text("Tenor API v2 Key (Google Cloud)") },
                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    ThirdPartyMediaRepository.saveApiKeys(context, giphyKey, tenorKey)
                    Toast.makeText(context, "Đã lưu API Key!", Toast.LENGTH_SHORT).show()
                    onSaved()
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Lưu cấu hình API Key")
            }

            HorizontalDivider()

            Text(
                text = "Gói cộng đồng JSON (GitHub / jsDelivr)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Định dạng hỗ trợ: [{\"title\":\"Tên\",\"url\":\"https://...\",\"type\":\"sticker\"|\"gif\",\"pack\":\"Tên bộ\"}]",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = newPackUrl,
                    onValueChange = { newPackUrl = it },
                    placeholder = { Text("https://raw.githubusercontent.com/.../pack.json") },
                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    enabled = newPackUrl.startsWith("http"),
                    onClick = {
                        packUrls = ThirdPartyMediaRepository.addCommunityPackUrl(context, newPackUrl)
                        newPackUrl = ""
                        onSaved()
                    }
                ) {
                    Text("Thêm")
                }
            }

            if (packUrls.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    packUrls.forEach { url ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = url,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        packUrls = ThirdPartyMediaRepository.removeCommunityPackUrl(context, url)
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Xoá gói",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
