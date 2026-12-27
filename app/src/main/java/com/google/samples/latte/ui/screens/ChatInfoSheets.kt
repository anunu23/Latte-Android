package com.google.samples.latte.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.samples.latte.data.LatteRepository
import com.google.samples.latte.model.ChatConversation
import com.google.samples.latte.model.ConversationMetaState
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.ui.components.ExpressiveModalBottomSheet
import com.google.samples.latte.ui.components.ExpressiveZoomAlertDialog
import com.google.samples.latte.ui.components.ExpressiveZoomDialog
import com.google.samples.latte.ui.components.UserAvatar
import com.google.samples.latte.ui.theme.stretchOverscroll
import com.google.samples.latte.util.SearchUtils
import com.google.samples.latte.util.TimeFormatters

internal data class ChatColorPreset(
    val hex: Long,
    val label: String,
    val bubbleGradient: List<Color> = emptyList(),
    val lightBgGradient: List<Color> = emptyList(),
    val darkBgGradient: List<Color> = emptyList(),
    val lightGlowTop: Color = Color.Transparent,
    val lightGlowBottom: Color = Color.Transparent,
    val darkGlowTop: Color = Color.Transparent,
    val darkGlowBottom: Color = Color.Transparent,
    val lightChromeColor: Color = Color.Transparent,
    val darkChromeColor: Color = Color.Transparent
)

internal data class ChatThemeSpec(
    val isDefault: Boolean,
    val isDark: Boolean,
    val label: String,
    val accent: Color,
    val onAccent: Color,
    val bubbleBrush: Brush,
    val swatchBrush: Brush,
    val backgroundBrush: Brush,
    val topGlowColor: Color,
    val bottomGlowColor: Color,
    val midGlowColor: Color,
    val topBarColor: Color,
    val inputBarColor: Color,
    val inputFieldColor: Color,
    val incomingBubbleColor: Color,
    val quoteBubbleColor: Color,
    val systemChipColor: Color,
    val musicCardColor: Color
)

internal object ChatThemePalette {
    val presets = listOf(
        ChatColorPreset(0L, "Mặc định"),
        ChatColorPreset(
            hex = 0xFFA033FFL,
            label = "Messenger",
            bubbleGradient = listOf(Color(0xFF007FFF), Color(0xFF8F2BFF), Color(0xFFE6337A)),
            lightBgGradient = listOf(Color(0xFFEAF3FF), Color(0xFFF3EBFF), Color(0xFFFFEDF5)),
            darkBgGradient = listOf(Color(0xFF09142B), Color(0xFF1D0D36), Color(0xFF2B0E24)),
            lightGlowTop = Color(0x440099FF),
            lightGlowBottom = Color(0x44FF4D94),
            darkGlowTop = Color(0x550088FF),
            darkGlowBottom = Color(0x4DFF3B8D),
            lightChromeColor = Color(0xF0F1F2FF),
            darkChromeColor = Color(0xEB140F26)
        ),
        ChatColorPreset(
            hex = 0xFF0B57D0L,
            label = "Xanh dương",
            bubbleGradient = listOf(Color(0xFF0084FF), Color(0xFF0B57D0), Color(0xFF1E3A8A)),
            lightBgGradient = listOf(Color(0xFFE8F3FF), Color(0xFFD6E9FF), Color(0xFFE5F6FF)),
            darkBgGradient = listOf(Color(0xFF061326), Color(0xFF0B2242), Color(0xFF071B30)),
            lightGlowTop = Color(0x4238BDF8),
            lightGlowBottom = Color(0x3D2563EB),
            darkGlowTop = Color(0x4D0284C7),
            darkGlowBottom = Color(0x4D1D4ED8),
            lightChromeColor = Color(0xF0EAF3FF),
            darkChromeColor = Color(0xEB0A182E)
        ),
        ChatColorPreset(
            hex = 0xFF7C3AEDL,
            label = "Tím",
            bubbleGradient = listOf(Color(0xFF9333EA), Color(0xFF7C3AED), Color(0xFF4338CA)),
            lightBgGradient = listOf(Color(0xFFF6EEFF), Color(0xFFEADEFF), Color(0xFFFBEBFF)),
            darkBgGradient = listOf(Color(0xFF140928), Color(0xFF251247), Color(0xFF1A0D33)),
            lightGlowTop = Color(0x42C084FC),
            lightGlowBottom = Color(0x3D818CF8),
            darkGlowTop = Color(0x529333EA),
            darkGlowBottom = Color(0x4A6366F1),
            lightChromeColor = Color(0xF0F4ECFF),
            darkChromeColor = Color(0xEB190E30)
        ),
        ChatColorPreset(
            hex = 0xFFE11D48L,
            label = "Đỏ hồng",
            bubbleGradient = listOf(Color(0xFFE83B5E), Color(0xFFE11D48), Color(0xFF9F1239)),
            lightBgGradient = listOf(Color(0xFFFFEEF2), Color(0xFFFFDAE3), Color(0xFFFFEEE8)),
            darkBgGradient = listOf(Color(0xFF240810), Color(0xFF3D0F1E), Color(0xFF2B0B15)),
            lightGlowTop = Color(0x42FB7185),
            lightGlowBottom = Color(0x3DFDA4AF),
            darkGlowTop = Color(0x4DE11D48),
            darkGlowBottom = Color(0x47BE123C),
            lightChromeColor = Color(0xF0FFF0F3),
            darkChromeColor = Color(0xEB260B14)
        ),
        ChatColorPreset(
            hex = 0xFF0891B2L,
            label = "Cực quang",
            bubbleGradient = listOf(Color(0xFF0E7490), Color(0xFF4F46E5), Color(0xFF9333EA)),
            lightBgGradient = listOf(Color(0xFFE6FAFD), Color(0xFFEAECFF), Color(0xFFF5ECFF)),
            darkBgGradient = listOf(Color(0xFF061B26), Color(0xFF12183E), Color(0xFF230F3A)),
            lightGlowTop = Color(0x4422D3EE),
            lightGlowBottom = Color(0x42A855F7),
            darkGlowTop = Color(0x5206B6D4),
            darkGlowBottom = Color(0x529333EA),
            lightChromeColor = Color(0xF0EAF7FB),
            darkChromeColor = Color(0xEB0E1730)
        ),
        ChatColorPreset(
            hex = 0xFF00796BL,
            label = "Xanh ngọc",
            bubbleGradient = listOf(Color(0xFF0D9488), Color(0xFF00796B), Color(0xFF115E59)),
            lightBgGradient = listOf(Color(0xFFEAFBF7), Color(0xFFD0F3EC), Color(0xFFE5F7FA)),
            darkBgGradient = listOf(Color(0xFF051C19), Color(0xFF0A332E), Color(0xFF062428)),
            lightGlowTop = Color(0x422DD4BF),
            lightGlowBottom = Color(0x3D34D399),
            darkGlowTop = Color(0x4D14B8A6),
            darkGlowBottom = Color(0x470D9488),
            lightChromeColor = Color(0xF0E8F9F5),
            darkChromeColor = Color(0xEB08211E)
        ),
        ChatColorPreset(
            hex = 0xFF16A34AL,
            label = "Xanh lá",
            bubbleGradient = listOf(Color(0xFF16A34A), Color(0xFF15803D), Color(0xFF0F766E)),
            lightBgGradient = listOf(Color(0xFFECFCF1), Color(0xFFD3F6DE), Color(0xFFE8FBF3)),
            darkBgGradient = listOf(Color(0xFF061B0E), Color(0xFF0C331B), Color(0xFF07261C)),
            lightGlowTop = Color(0x404ADE80),
            lightGlowBottom = Color(0x3B2DD4BF),
            darkGlowTop = Color(0x4A22C55E),
            darkGlowBottom = Color(0x420D9488),
            lightChromeColor = Color(0xF0EAFBF0),
            darkChromeColor = Color(0xEB092113)
        ),
        ChatColorPreset(
            hex = 0xFFD97706L,
            label = "Cam ấm",
            bubbleGradient = listOf(Color(0xFFD96B06), Color(0xFFD9480F), Color(0xFFB42318)),
            lightBgGradient = listOf(Color(0xFFFFF7E8), Color(0xFFFFE5C2), Color(0xFFFFECE0)),
            darkBgGradient = listOf(Color(0xFF231305), Color(0xFF3A1E08), Color(0xFF2C1207)),
            lightGlowTop = Color(0x44FBBF24),
            lightGlowBottom = Color(0x3DFB923C),
            darkGlowTop = Color(0x4DF59E0B),
            darkGlowBottom = Color(0x47EA580C),
            lightChromeColor = Color(0xF0FFF4E4),
            darkChromeColor = Color(0xEB261507)
        ),
        ChatColorPreset(
            hex = 0xFFDB2777L,
            label = "Hồng",
            bubbleGradient = listOf(Color(0xFFDB2777), Color(0xFFC026D3), Color(0xFF9D174D)),
            lightBgGradient = listOf(Color(0xFFFFEDF6), Color(0xFFFFD6EB), Color(0xFFFBE6FF)),
            darkBgGradient = listOf(Color(0xFF26091A), Color(0xFF3F102C), Color(0xFF2A0B27)),
            lightGlowTop = Color(0x44F472B6),
            lightGlowBottom = Color(0x3DE879F9),
            darkGlowTop = Color(0x52EC4899),
            darkGlowBottom = Color(0x4AC026D3),
            lightChromeColor = Color(0xF0FFEDF6),
            darkChromeColor = Color(0xEB290C1E)
        ),
        ChatColorPreset(
            hex = 0xFF4F46E5L,
            label = "Chàm",
            bubbleGradient = listOf(Color(0xFF4F46E5), Color(0xFF6D28D9), Color(0xFF3730A3)),
            lightBgGradient = listOf(Color(0xFFEEF0FF), Color(0xFFDCDEFF), Color(0xFFEEE4FF)),
            darkBgGradient = listOf(Color(0xFF0C0E26), Color(0xFF1A1B47), Color(0xFF200F3B)),
            lightGlowTop = Color(0x44818CF8),
            lightGlowBottom = Color(0x3DA78BFA),
            darkGlowTop = Color(0x526366F1),
            darkGlowBottom = Color(0x4A7C3AED),
            lightChromeColor = Color(0xF0ECEEFF),
            darkChromeColor = Color(0xEB10112D)
        ),
        ChatColorPreset(
            hex = 0xFF0284C7L,
            label = "Xanh biển",
            bubbleGradient = listOf(Color(0xFF0284C7), Color(0xFF0369A1), Color(0xFF0E7490)),
            lightBgGradient = listOf(Color(0xFFEAF7FF), Color(0xFFCFEAFF), Color(0xFFE1F6FA)),
            darkBgGradient = listOf(Color(0xFF051624), Color(0xFF092A42), Color(0xFF06232D)),
            lightGlowTop = Color(0x4438BDF8),
            lightGlowBottom = Color(0x3D22D3EE),
            darkGlowTop = Color(0x4D0EA5E9),
            darkGlowBottom = Color(0x4706B6D4),
            lightChromeColor = Color(0xF0E8F5FE),
            darkChromeColor = Color(0xEB071B2C)
        ),
        ChatColorPreset(
            hex = 0xFF334155L,
            label = "Xám đậm",
            bubbleGradient = listOf(Color(0xFF475569), Color(0xFF334155), Color(0xFF1E293B)),
            lightBgGradient = listOf(Color(0xFFF1F4F8), Color(0xFFE1E7EF), Color(0xFFECEFF4)),
            darkBgGradient = listOf(Color(0xFF0C1017), Color(0xFF161E29), Color(0xFF10161E)),
            lightGlowTop = Color(0x3394A3B8),
            lightGlowBottom = Color(0x2E64748B),
            darkGlowTop = Color(0x3B64748B),
            darkGlowBottom = Color(0x33475569),
            lightChromeColor = Color(0xF0EFF2F6),
            darkChromeColor = Color(0xEB11161F)
        )
    )

    fun presetFor(hex: Long): ChatColorPreset? =
        if (hex == 0L) null else presets.firstOrNull { it.hex == hex }

    fun accentColor(hex: Long, defaultColor: Color): Color =
        if (hex == 0L) defaultColor else Color(hex.toInt() or 0xFF000000.toInt())

    fun onAccentColor(bg: Color): Color =
        if (bg.luminance() > 0.55f) Color(0xFF141414) else Color.White

    fun swatchBrushFor(preset: ChatColorPreset, defaultColor: Color): Brush =
        if (preset.bubbleGradient.size >= 2) {
            Brush.linearGradient(colors = preset.bubbleGradient)
        } else {
            val base = accentColor(preset.hex, defaultColor)
            Brush.linearGradient(colors = listOf(base, base))
        }

    fun resolveTheme(
        hex: Long,
        isDark: Boolean,
        defaultAccent: Color,
        defaultOnAccent: Color,
        defaultSurface: Color,
        defaultSurfaceLow: Color,
        defaultSurfaceHigh: Color,
        defaultPrimaryContainer: Color
    ): ChatThemeSpec {
        val preset = presetFor(hex)
        if (preset == null && hex == 0L) {
            return ChatThemeSpec(
                isDefault = true,
                isDark = isDark,
                label = "Mặc định",
                accent = defaultAccent,
                onAccent = defaultOnAccent,
                bubbleBrush = Brush.linearGradient(colors = listOf(defaultAccent, defaultAccent)),
                swatchBrush = Brush.linearGradient(colors = listOf(defaultAccent, defaultAccent)),
                backgroundBrush = Brush.verticalGradient(colors = listOf(defaultSurface, defaultSurface)),
                topGlowColor = Color.Transparent,
                bottomGlowColor = Color.Transparent,
                midGlowColor = Color.Transparent,
                topBarColor = defaultSurfaceLow,
                inputBarColor = defaultSurfaceLow,
                inputFieldColor = defaultSurface,
                incomingBubbleColor = defaultSurfaceHigh,
                quoteBubbleColor = defaultSurfaceHigh.copy(alpha = 0.72f),
                systemChipColor = Color.Transparent,
                musicCardColor = defaultPrimaryContainer
            )
        }

        val accent = accentColor(hex, defaultAccent)
        val bubbleColors = preset?.bubbleGradient?.takeIf { it.size >= 2 }
            ?: listOf(accent, accent.copy(alpha = 0.88f))
        val onAccent = Color.White
        val bgColors = if (preset != null) {
            if (isDark) preset.darkBgGradient else preset.lightBgGradient
        } else {
            if (isDark) {
                listOf(defaultSurface, accent.copy(alpha = 0.20f), defaultSurface)
            } else {
                listOf(defaultSurface, accent.copy(alpha = 0.14f), defaultSurface)
            }
        }
        val glowTop = preset?.let { if (isDark) it.darkGlowTop else it.lightGlowTop }
            ?: accent.copy(alpha = if (isDark) 0.28f else 0.20f)
        val glowBottom = preset?.let { if (isDark) it.darkGlowBottom else it.lightGlowBottom }
            ?: accent.copy(alpha = if (isDark) 0.24f else 0.16f)
        val chromeColor = preset?.let { if (isDark) it.darkChromeColor else it.lightChromeColor }
            ?: defaultSurfaceLow

        return ChatThemeSpec(
            isDefault = false,
            isDark = isDark,
            label = preset?.label ?: "Tuỳ chỉnh",
            accent = accent,
            onAccent = onAccent,
            bubbleBrush = Brush.linearGradient(
                colors = bubbleColors,
                start = Offset(0f, 0f),
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
            ),
            swatchBrush = Brush.linearGradient(colors = bubbleColors),
            backgroundBrush = Brush.linearGradient(
                colors = bgColors,
                start = Offset(0f, 0f),
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
            ),
            topGlowColor = glowTop,
            bottomGlowColor = glowBottom,
            midGlowColor = glowTop.copy(alpha = glowTop.alpha * 0.45f),
            topBarColor = chromeColor,
            inputBarColor = chromeColor,
            inputFieldColor = if (isDark) {
                Color(0xFF1E2029).copy(alpha = 0.88f)
            } else {
                Color.White.copy(alpha = 0.88f)
            },
            incomingBubbleColor = if (isDark) {
                Color(0xFF262834).copy(alpha = 0.90f)
            } else {
                Color.White.copy(alpha = 0.92f)
            },
            quoteBubbleColor = if (isDark) {
                Color(0xFF2A2D3A).copy(alpha = 0.80f)
            } else {
                Color.White.copy(alpha = 0.78f)
            },
            systemChipColor = if (isDark) {
                Color.Black.copy(alpha = 0.34f)
            } else {
                Color.White.copy(alpha = 0.68f)
            },
            musicCardColor = if (isDark) {
                Color(0xFF252836).copy(alpha = 0.92f)
            } else {
                Color.White.copy(alpha = 0.92f)
            }
        )
    }
}

internal fun Modifier.chatThemeBackdrop(spec: ChatThemeSpec): Modifier =
    this
        .background(spec.backgroundBrush)
        .drawWithCache {
            val minDim = size.minDimension.coerceAtLeast(1f)
            val topGlow = if (!spec.isDefault && spec.topGlowColor.alpha > 0f) {
                Brush.radialGradient(
                    colors = listOf(spec.topGlowColor, Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.14f),
                    radius = minDim * 0.92f
                )
            } else null
            val bottomGlow = if (!spec.isDefault && spec.bottomGlowColor.alpha > 0f) {
                Brush.radialGradient(
                    colors = listOf(spec.bottomGlowColor, Color.Transparent),
                    center = Offset(size.width * 0.10f, size.height * 0.82f),
                    radius = minDim * 0.98f
                )
            } else null
            val midGlow = if (!spec.isDefault && spec.midGlowColor.alpha > 0f) {
                Brush.radialGradient(
                    colors = listOf(spec.midGlowColor, Color.Transparent),
                    center = Offset(size.width * 0.92f, size.height * 0.56f),
                    radius = minDim * 0.56f
                )
            } else null
            onDrawBehind {
                topGlow?.let { drawRect(brush = it) }
                bottomGlow?.let { drawRect(brush = it) }
                midGlow?.let { drawRect(brush = it) }
            }
        }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CreateGroupModalSheet(
    currentUser: UserProfile,
    friendUsers: List<UserProfile>,
    onCreateGroup: (groupName: String, selectedMembers: List<UserProfile>) -> Unit,
    onDismiss: () -> Unit
) {
    var groupName by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    val selectedUids = remember { mutableStateListOf<String>() }
    val maxOthers = LatteRepository.MAX_GROUP_MEMBERS - 1

    val allFriends = remember(friendUsers, currentUser.uid) {
        friendUsers
            .filter { it.uid.isNotBlank() && it.uid != currentUser.uid }
            .distinctBy { it.uid }
    }
    val chosenCount = allFriends.count { it.uid in selectedUids }
    val candidates = remember(allFriends, searchQuery) {
        allFriends.filter {
            searchQuery.isBlank() ||
                SearchUtils.matchesQuery(it.displayName, searchQuery) ||
                SearchUtils.matchesQuery(it.username, searchQuery)
        }
    }

    ExpressiveModalBottomSheet(onDismissRequest = onDismiss) { dismissSheet ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.GroupAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Tạo nhóm (tối đa 10 người)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = dismissSheet, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Đóng")
                }
            }

            OutlinedTextField(
                value = groupName,
                onValueChange = { groupName = it.take(40) },
                label = { Text("Tên nhóm") },
                placeholder = { Text("VD: Hội nghe nhạc đêm...") },
                supportingText = if (groupName.isBlank() && chosenCount > 0) {
                    { Text("Nhập tên nhóm để bật nút Tạo nhóm") }
                } else {
                    null
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Tìm bạn bè...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Đã chọn $chosenCount/$maxOthers bạn bè (tổng ${chosenCount + 1}/10 người gồm cả bạn)",
                style = MaterialTheme.typography.labelMedium,
                color = if (chosenCount >= maxOthers) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (candidates.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (allFriends.isEmpty()) {
                            "Bạn chưa có bạn bè nào để lập nhóm. Hãy sang tab Kết nối để kết bạn trước nhé!"
                        } else {
                            "Không tìm thấy bạn bè phù hợp."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .stretchOverscroll(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(candidates, key = { it.uid }) { user ->
                        val isSelected = user.uid in selectedUids
                        val canToggle = isSelected || chosenCount < maxOthers
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = canToggle) {
                                    if (isSelected) selectedUids.remove(user.uid) else selectedUids.add(user.uid)
                                }
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Checkbox(
                                checked = isSelected,
                                enabled = canToggle,
                                onCheckedChange = { checked ->
                                    if (checked && chosenCount < maxOthers && user.uid !in selectedUids) {
                                        selectedUids.add(user.uid)
                                    } else if (!checked) {
                                        selectedUids.remove(user.uid)
                                    }
                                }
                            )
                            UserAvatar(user = user, size = 38.dp, showOnlineBadge = true)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                if (user.username.isNotBlank()) {
                                    Text("@${user.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            Button(
                enabled = groupName.isNotBlank() && chosenCount > 0,
                onClick = {
                    val chosen = allFriends.filter { it.uid in selectedUids }
                    onCreateGroup(groupName.trim(), chosen)
                    dismissSheet()
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Tạo nhóm (${chosenCount + 1} người)")
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatInfoModalSheet(
    conversation: ChatConversation,
    meta: ConversationMetaState?,
    currentUser: UserProfile,
    allUsers: List<UserProfile>,
    friendUsers: List<UserProfile> = emptyList(),
    serverClockOffsetMs: Long,
    onOpenProfile: (UserProfile) -> Unit,
    onRenameGroup: (String) -> Unit,
    onAddMembers: (List<UserProfile>) -> Unit,
    onLeaveGroup: () -> Unit,
    onSetNickname: (targetUid: String, targetDisplayName: String, nickname: String) -> Unit,
    onSetThemeColor: (colorHex: Long, colorLabel: String) -> Unit,
    onDismiss: () -> Unit
) {
    val activeThemeHex = meta?.themeColorHex ?: conversation.themeColorHex
    val colorScheme = MaterialTheme.colorScheme
    val isDarkTheme = colorScheme.surface.luminance() < 0.5f
    val activeThemeSpec = remember(activeThemeHex, isDarkTheme, colorScheme) {
        ChatThemePalette.resolveTheme(
            hex = activeThemeHex,
            isDark = isDarkTheme,
            defaultAccent = colorScheme.primary,
            defaultOnAccent = colorScheme.onPrimary,
            defaultSurface = colorScheme.surface,
            defaultSurfaceLow = colorScheme.surfaceContainerLow,
            defaultSurfaceHigh = colorScheme.surfaceContainerHigh,
            defaultPrimaryContainer = colorScheme.primaryContainer
        )
    }
    val activeAccent = activeThemeSpec.accent
    val nicknames = meta?.nicknamesByUid ?: conversation.nicknamesByUid
    val effTitle = conversation.displayTitle(meta)

    val members: List<UserProfile> = remember(conversation, meta, allUsers, currentUser) {
        if (conversation.isGroup) {
            val uids = (meta?.memberUids.orEmpty() + conversation.memberUids + currentUser.uid)
                .filter { it.isNotBlank() }.distinct()
            uids.map { uid ->
                if (uid == currentUser.uid) currentUser
                else allUsers.find { it.uid == uid } ?: UserProfile(uid = uid, displayName = "Người dùng Latte")
            }
        } else {
            val partnerFresh = allUsers.find { it.uid == conversation.partner.uid } ?: conversation.partner
            listOf(currentUser, partnerFresh)
        }
    }

    var showRenameDialog by remember { mutableStateOf(false) }
    var nicknameTarget by remember { mutableStateOf<UserProfile?>(null) }
    var showAddMembersDialog by remember { mutableStateOf(false) }
    var showLeaveGroupConfirm by remember { mutableStateOf(false) }

    ExpressiveModalBottomSheet(onDismissRequest = onDismiss) { dismissSheet ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .stretchOverscroll()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (conversation.isGroup) {
                        Surface(
                            shape = CircleShape,
                            color = activeAccent.copy(alpha = 0.16f),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Groups, contentDescription = null, tint = activeAccent, modifier = Modifier.size(26.dp))
                            }
                        }
                    } else {
                        val partnerFresh = allUsers.find { it.uid == conversation.partner.uid } ?: conversation.partner
                        UserAvatar(user = partnerFresh, size = 48.dp, showOnlineBadge = true)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = effTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sub = if (conversation.isGroup) {
                            "${members.size}/${LatteRepository.MAX_GROUP_MEMBERS} thành viên"
                        } else {
                            val partnerFresh = allUsers.find { it.uid == conversation.partner.uid } ?: conversation.partner
                            if (partnerFresh.isOnline) "Đang hoạt động"
                            else TimeFormatters.lastSeenVi(partnerFresh.lastSeenEpochMs, serverClockOffsetMs)
                        }
                        Text(text = sub, style = MaterialTheme.typography.bodySmall, color = activeAccent)
                    }
                }
                IconButton(onClick = dismissSheet, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Đóng")
                }
            }

            if (conversation.isGroup) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = { showRenameDialog = true },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Đổi tên nhóm", maxLines = 1)
                    }
                    if (members.size < LatteRepository.MAX_GROUP_MEMBERS) {
                        FilledTonalButton(
                            onClick = { showAddMembersDialog = true },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Thêm người", maxLines = 1)
                        }
                    }
                }
            } else {
                val partnerFresh = allUsers.find { it.uid == conversation.partner.uid } ?: conversation.partner
                FilledTonalButton(
                    onClick = {
                        dismissSheet()
                        onOpenProfile(partnerFresh)
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Xem trang cá nhân của ${partnerFresh.displayName}")
                }
            }

            HorizontalDivider()

            // Đổi chủ đề & nền gradient cuộc trò chuyện (cả 1-1 lẫn nhóm, giống Messenger)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = activeAccent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Chủ đề trò chuyện", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = activeAccent.copy(alpha = if (isDarkTheme) 0.24f else 0.14f)
                    ) {
                        Text(
                            text = activeThemeSpec.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = activeAccent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }

                // Khung xem trước trực tiếp nền gradient & bong bóng tin nhắn
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .chatThemeBackdrop(activeThemeSpec)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp))
                                .background(activeThemeSpec.incomingBubbleColor)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Nền mới xinh quá!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.End)
                                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp))
                                .background(activeThemeSpec.bubbleBrush)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Đồng bộ gradient cho cả 2 nè",
                                style = MaterialTheme.typography.bodySmall,
                                color = activeThemeSpec.onAccent
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ChatThemePalette.presets.forEach { preset ->
                        val swatchBrush = ChatThemePalette.swatchBrushFor(preset, MaterialTheme.colorScheme.primary)
                        val swatchAccent = ChatThemePalette.accentColor(preset.hex, MaterialTheme.colorScheme.primary)
                        val selected = activeThemeHex == preset.hex
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSetThemeColor(preset.hex, preset.label) }
                                .padding(horizontal = 2.dp, vertical = 2.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(swatchBrush)
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.28f),
                                        shape = CircleShape
                                    )
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = preset.label,
                                        tint = if (preset.hex == 0L) ChatThemePalette.onAccentColor(swatchAccent) else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            // Đặt biệt danh (cả 1-1 lẫn nhóm) & xem trạng thái hoạt động
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Badge, contentDescription = null, tint = activeAccent, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (conversation.isGroup) "Thành viên & biệt danh (${members.size}/10)" else "Biệt danh cuộc trò chuyện (1-1)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                members.forEach { member ->
                    val nick = nicknames[member.uid].orEmpty()
                    val statusSub = when {
                        member.uid == currentUser.uid -> if (nick.isNotBlank()) "Bạn • Tên gốc: ${member.displayName}" else "Bạn • Chạm để đặt biệt danh"
                        member.isOnline -> "Đang hoạt động"
                        else -> TimeFormatters.lastSeenVi(member.lastSeenEpochMs, serverClockOffsetMs)
                    }
                    Surface(
                        onClick = { nicknameTarget = member },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(user = member, size = 38.dp, showOnlineBadge = member.uid != currentUser.uid)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (nick.isNotBlank()) "$nick (${member.displayName})" else member.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = statusSub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (member.uid != currentUser.uid && member.isOnline) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Đặt biệt danh",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (conversation.isGroup) {
                HorizontalDivider()
                FilledTonalButton(
                    onClick = { showLeaveGroupConfirm = true },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Rời khỏi nhóm")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }

    if (showRenameDialog) {
        var nameInput by remember { mutableStateOf(meta?.groupName?.takeIf { it.isNotBlank() } ?: conversation.groupName) }
        ExpressiveZoomDialog(onDismissRequest = { showRenameDialog = false }, maxWidthDp = 340) { dismiss ->
            val dialogFocus = LocalFocusManager.current
            val dialogKeyboard = LocalSoftwareKeyboardController.current
            val closeDialogClean: () -> Unit = {
                dialogFocus.clearFocus(force = true)
                dialogKeyboard?.hide()
                dismiss()
            }
            DisposableEffect(Unit) {
                onDispose {
                    dialogFocus.clearFocus(force = true)
                    dialogKeyboard?.hide()
                }
            }
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Đổi tên nhóm", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it.take(40) },
                        label = { Text("Tên nhóm mới") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = closeDialogClean) { Text("Hủy") }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            enabled = nameInput.isNotBlank(),
                            onClick = {
                                onRenameGroup(nameInput.trim())
                                closeDialogClean()
                            },
                            shape = RoundedCornerShape(50)
                        ) { Text("Lưu") }
                    }
                }
            }
        }
    }

    nicknameTarget?.let { target ->
        var nickInput by remember(target.uid) { mutableStateOf(nicknames[target.uid].orEmpty()) }
        ExpressiveZoomDialog(onDismissRequest = { nicknameTarget = null }, maxWidthDp = 340) { dismiss ->
            val dialogFocus = LocalFocusManager.current
            val dialogKeyboard = LocalSoftwareKeyboardController.current
            val closeDialogClean: () -> Unit = {
                dialogFocus.clearFocus(force = true)
                dialogKeyboard?.hide()
                dismiss()
            }
            DisposableEffect(Unit) {
                onDispose {
                    dialogFocus.clearFocus(force = true)
                    dialogKeyboard?.hide()
                }
            }
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Đặt biệt danh", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Cho ${target.displayName} (để trống để xoá biệt danh).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = nickInput,
                        onValueChange = { nickInput = it.take(28) },
                        label = { Text("Biệt danh") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = closeDialogClean) { Text("Hủy") }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = {
                                onSetNickname(target.uid, target.displayName, nickInput.trim())
                                closeDialogClean()
                            },
                            shape = RoundedCornerShape(50)
                        ) { Text("Lưu") }
                    }
                }
            }
        }
    }

    if (showAddMembersDialog) {
        val currentIds = members.map { it.uid }.toSet()
        val remainingSlots = (LatteRepository.MAX_GROUP_MEMBERS - members.size).coerceAtLeast(0)
        val candidates = friendUsers
            .filter { it.uid.isNotBlank() && it.uid !in currentIds }
            .distinctBy { it.uid }
        val chosenIds = remember { mutableStateListOf<String>() }
        val validChosenCount = candidates.count { it.uid in chosenIds }

        ExpressiveZoomDialog(onDismissRequest = { showAddMembersDialog = false }, maxWidthDp = 360) { dismiss ->
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Thêm thành viên", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Còn trống $remainingSlots chỗ • chỉ thêm từ danh sách bạn bè (tối đa ${LatteRepository.MAX_GROUP_MEMBERS} người).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (candidates.isEmpty()) {
                        Text(
                            text = if (friendUsers.isEmpty()) {
                                "Bạn chưa có bạn bè nào để thêm vào nhóm."
                            } else {
                                "Tất cả bạn bè của bạn đều đã ở trong nhóm."
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)) {
                            items(candidates, key = { it.uid }) { user ->
                                val isChecked = user.uid in chosenIds
                                val canPick = isChecked || validChosenCount < remainingSlots
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = canPick) {
                                            if (isChecked) chosenIds.remove(user.uid) else chosenIds.add(user.uid)
                                        }
                                        .padding(vertical = 4.dp)
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        enabled = canPick,
                                        onCheckedChange = { c ->
                                            if (c && validChosenCount < remainingSlots && user.uid !in chosenIds) chosenIds.add(user.uid)
                                            else if (!c) chosenIds.remove(user.uid)
                                        }
                                    )
                                    UserAvatar(user = user, size = 34.dp, showOnlineBadge = false)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(user.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        if (user.username.isNotBlank()) {
                                            Text("@${user.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = dismiss) { Text("Hủy") }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            enabled = validChosenCount > 0,
                            onClick = {
                                onAddMembers(candidates.filter { it.uid in chosenIds })
                                dismiss()
                            },
                            shape = RoundedCornerShape(50)
                        ) { Text("Thêm ($validChosenCount)") }
                    }
                }
            }
        }
    }

    if (showLeaveGroupConfirm) {
        ExpressiveZoomAlertDialog(
            title = "Rời khỏi nhóm?",
            text = "Bạn sẽ không còn nhận tin nhắn từ nhóm này và lịch sử trên máy bạn sẽ được ẩn đi.",
            confirmText = "Rời nhóm",
            confirmColor = MaterialTheme.colorScheme.error,
            onConfirm = {
                onLeaveGroup()
                onDismiss()
            },
            onDismiss = { showLeaveGroupConfirm = false }
        )
    }
}
