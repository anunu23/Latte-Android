package com.google.samples.latte.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.ui.components.UserAvatar
import com.google.samples.latte.ui.theme.stretchOverscroll
import com.google.samples.latte.util.RefreshRateInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsSheet(
    user: UserProfile,
    useDynamicColor: Boolean,
    darkThemeOverride: Boolean?,
    refreshRateInfo: RefreshRateInfo,
    onToggleAutoHighHz: (Boolean) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onTestIncomingNotification: () -> Unit = {},
    onChangeDarkTheme: (Boolean?) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .stretchOverscroll()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(user = user, size = 60.dp, showOnlineBadge = true)
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = user.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${refreshRateInfo.activeHzRounded} Hz",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            HorizontalDivider()

            // TÍNH NĂNG MỚI: Nhận diện & Áp dụng Tần số quét màn hình tự động
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Tự động tối ưu tần số quét (${refreshRateInfo.maxHzRounded}Hz)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        val supportedStr = refreshRateInfo.supportedHzList.joinToString(" / ") { "${it}Hz" }
                        Text(
                            text = "Đang chạy: ${refreshRateInfo.activeHzRounded}Hz • Hỗ trợ: $supportedStr",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = refreshRateInfo.autoHighRateEnabled,
                    onCheckedChange = onToggleAutoHighHz
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Palette, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Material You (Màu động Android 12+)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Đồng bộ màu ứng dụng theo hình nền Pixel/Android",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(checked = useDynamicColor, onCheckedChange = onToggleDynamicColor)
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Chế độ giao diện:", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = darkThemeOverride == null,
                        onClick = { onChangeDarkTheme(null) },
                        label = { Text("Theo hệ thống") }
                    )
                    FilterChip(
                        selected = darkThemeOverride == false,
                        onClick = { onChangeDarkTheme(false) },
                        label = { Text("Sáng") }
                    )
                    FilterChip(
                        selected = darkThemeOverride == true,
                        onClick = { onChangeDarkTheme(true) },
                        label = { Text("Tối") }
                    )
                }
            }

            HorizontalDivider()

            FilledTonalButton(
                onClick = onTestIncomingNotification,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Thử thông báo tin nhắn mới (sau 3 giây)")
            }

            FilledTonalButton(
                onClick = onSignOut,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Đăng xuất tài khoản Google")
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
