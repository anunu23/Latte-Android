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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
    val label: String
)

internal object ChatThemePalette {
    val presets = listOf(
        ChatColorPreset(0L, "Mặc định"),
        ChatColorPreset(0xFF0B57D0L, "Xanh dương"),
        ChatColorPreset(0xFF7C3AEDL, "Tím"),
        ChatColorPreset(0xFFE11D48L, "Đỏ hồng"),
        ChatColorPreset(0xFF00796BL, "Xanh ngọc"),
        ChatColorPreset(0xFF16A34AL, "Xanh lá"),
        ChatColorPreset(0xFFD97706L, "Cam ấm"),
        ChatColorPreset(0xFFDB2777L, "Hồng"),
        ChatColorPreset(0xFF4F46E5L, "Chàm"),
        ChatColorPreset(0xFF0284C7L, "Xanh biển"),
        ChatColorPreset(0xFF334155L, "Xám đậm")
    )

    fun accentColor(hex: Long, defaultColor: Color): Color =
        if (hex == 0L) defaultColor else Color(hex.toInt() or 0xFF000000.toInt())

    fun onAccentColor(bg: Color): Color =
        if (bg.luminance() > 0.55f) Color(0xFF141414) else Color.White
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CreateGroupModalSheet(
    currentUser: UserProfile,
    allUsers: List<UserProfile>,
    onCreateGroup: (groupName: String, selectedMembers: List<UserProfile>) -> Unit,
    onDismiss: () -> Unit
) {
    var groupName by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    val selectedUids = remember { mutableStateListOf<String>() }
    val maxOthers = LatteRepository.MAX_GROUP_MEMBERS - 1

    val candidates = remember(allUsers, currentUser.uid, searchQuery) {
        allUsers
            .filter { it.uid.isNotBlank() && it.uid != currentUser.uid }
            .filter {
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
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Tìm thành viên...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Đã chọn ${selectedUids.size}/$maxOthers thành viên (tổng ${selectedUids.size + 1}/10 người gồm cả bạn)",
                style = MaterialTheme.typography.labelMedium,
                color = if (selectedUids.size >= maxOthers) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (candidates.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Không tìm thấy người dùng phù hợp.",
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
                        val canToggle = isSelected || selectedUids.size < maxOthers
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
                                    if (checked && selectedUids.size < maxOthers && user.uid !in selectedUids) {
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
                enabled = groupName.isNotBlank() && selectedUids.isNotEmpty(),
                onClick = {
                    val chosen = allUsers.filter { it.uid in selectedUids }
                    onCreateGroup(groupName.trim(), chosen)
                    dismissSheet()
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Tạo nhóm (${selectedUids.size + 1} người)")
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
    val activeAccent = ChatThemePalette.accentColor(activeThemeHex, MaterialTheme.colorScheme.primary)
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

            // Đổi màu cuộc trò chuyện (cả 1-1 lẫn nhóm)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = activeAccent, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Màu cuộc trò chuyện", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ChatThemePalette.presets.forEach { preset ->
                        val swatchColor = ChatThemePalette.accentColor(preset.hex, MaterialTheme.colorScheme.primary)
                        val selected = activeThemeHex == preset.hex
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { onSetThemeColor(preset.hex, preset.label) }
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = preset.label,
                                    tint = ChatThemePalette.onAccentColor(swatchColor),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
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
                        TextButton(onClick = dismiss) { Text("Hủy") }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            enabled = nameInput.isNotBlank(),
                            onClick = {
                                onRenameGroup(nameInput.trim())
                                dismiss()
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
                        TextButton(onClick = dismiss) { Text("Hủy") }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = {
                                onSetNickname(target.uid, target.displayName, nickInput.trim())
                                dismiss()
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
        val candidates = allUsers.filter { it.uid.isNotBlank() && it.uid !in currentIds }
        val chosenIds = remember { mutableStateListOf<String>() }

        ExpressiveZoomDialog(onDismissRequest = { showAddMembersDialog = false }, maxWidthDp = 360) { dismiss ->
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Thêm thành viên", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Còn trống $remainingSlots chỗ (tối đa ${LatteRepository.MAX_GROUP_MEMBERS} người).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (candidates.isEmpty()) {
                        Text("Không còn người dùng mới để thêm.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)) {
                            items(candidates, key = { it.uid }) { user ->
                                val isChecked = user.uid in chosenIds
                                val canPick = isChecked || chosenIds.size < remainingSlots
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
                                            if (c && chosenIds.size < remainingSlots) chosenIds.add(user.uid)
                                            else if (!c) chosenIds.remove(user.uid)
                                        }
                                    )
                                    UserAvatar(user = user, size = 34.dp, showOnlineBadge = false)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(user.displayName, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = dismiss) { Text("Hủy") }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            enabled = chosenIds.isNotEmpty(),
                            onClick = {
                                onAddMembers(candidates.filter { it.uid in chosenIds })
                                dismiss()
                            },
                            shape = RoundedCornerShape(50)
                        ) { Text("Thêm (${chosenIds.size})") }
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
