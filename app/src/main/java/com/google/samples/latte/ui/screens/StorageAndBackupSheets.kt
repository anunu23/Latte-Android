package com.google.samples.latte.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.google.samples.latte.ui.components.ExpressiveModalBottomSheet
import com.google.samples.latte.ui.components.ExpressiveZoomAlertDialog
import com.google.samples.latte.ui.components.ExpressiveZoomDialog
import com.google.samples.latte.ui.theme.stretchOverscroll
import com.google.samples.latte.util.LocalMediaVault
import com.google.samples.latte.util.VaultCategory

private enum class CleanupTarget(val title: String, val confirmBody: String) {
    IMAGES(
        "Dọn dẹp ảnh?",
        "Tất cả ảnh chat lưu mã hoá trên máy này sẽ bị xoá. Vì Firebase đã tự xoá bản trung chuyển sau khi nhận, bạn sẽ không tải lại được trừ khi có file backup .zip."
    ),
    GIFS(
        "Dọn dẹp GIF?",
        "Tất cả GIF chat lưu mã hoá trên máy này sẽ bị xoá (không thể tải lại nếu không có file backup .zip)."
    ),
    STICKERS(
        "Dọn dẹp sticker?",
        "Tất cả sticker trong các cuộc trò chuyện lưu trên máy này sẽ bị xoá (bộ Sticker tự lưu trong mục \"Của tôi\" vẫn được giữ nguyên)."
    ),
    CACHE(
        "Dọn dẹp cache?",
        "Xoá các tệp tạm phát nhạc, tệp trung chuyển tạm và cache ảnh. Tin nhắn cùng kho ảnh/GIF/sticker đã mã hoá không bị ảnh hưởng."
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StorageCleanupModalSheet(
    onUsageChanged: () -> Unit,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var usage by remember { mutableStateOf(LocalMediaVault.computeStorageUsage(context)) }
    var confirmTarget by remember { mutableStateOf<CleanupTarget?>(null) }

    ExpressiveModalBottomSheet(onDismissRequest = onDismiss) { dismissSheet ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .stretchOverscroll()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CleaningServices,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Dọn dẹp bộ nhớ",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = dismissSheet, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Đóng")
                }
            }

            Text(
                text = "Tổng dung lượng trên máy: ${LocalMediaVault.formatSize(usage.totalBytes)}\nẢnh, GIF và Sticker chat được mã hoá riêng (AndroidKeyStore) trên máy, Firebase chỉ trung chuyển tạm tối đa 7 ngày.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            StorageCategoryRow(
                icon = Icons.Rounded.Image,
                iconBg = Color(0xFF0B57D0).copy(alpha = 0.14f),
                iconTint = Color(0xFF0B57D0),
                title = "Ảnh trong chat",
                subtitle = "${usage.imagesCount} tệp • ${LocalMediaVault.formatSize(usage.imagesBytes)}",
                buttonLabel = "Dọn ảnh",
                enabled = usage.imagesBytes > 0L || usage.imagesCount > 0,
                onClick = { confirmTarget = CleanupTarget.IMAGES }
            )

            StorageCategoryRow(
                icon = Icons.Rounded.GifBox,
                iconBg = Color(0xFF7C3AED).copy(alpha = 0.14f),
                iconTint = Color(0xFF7C3AED),
                title = "GIF trong chat",
                subtitle = "${usage.gifsCount} tệp • ${LocalMediaVault.formatSize(usage.gifsBytes)}",
                buttonLabel = "Dọn GIF",
                enabled = usage.gifsBytes > 0L || usage.gifsCount > 0,
                onClick = { confirmTarget = CleanupTarget.GIFS }
            )

            StorageCategoryRow(
                icon = Icons.Rounded.EmojiEmotions,
                iconBg = Color(0xFFD97706).copy(alpha = 0.14f),
                iconTint = Color(0xFFD97706),
                title = "Sticker đã nhận",
                subtitle = "${usage.stickersCount} tệp • ${LocalMediaVault.formatSize(usage.stickersBytes)}",
                buttonLabel = "Dọn sticker",
                enabled = usage.stickersBytes > 0L || usage.stickersCount > 0,
                onClick = { confirmTarget = CleanupTarget.STICKERS }
            )

            StorageCategoryRow(
                icon = Icons.Rounded.Cached,
                iconBg = Color(0xFF00796B).copy(alpha = 0.14f),
                iconTint = Color(0xFF00796B),
                title = "Bộ nhớ đệm (Cache)",
                subtitle = "Nhạc tạm & cache ảnh • ${LocalMediaVault.formatSize(usage.cacheBytes)}",
                buttonLabel = "Dọn cache",
                enabled = usage.cacheBytes > 0L,
                isDestructive = false,
                onClick = { confirmTarget = CleanupTarget.CACHE }
            )

            Spacer(modifier = Modifier.height(14.dp))
        }
    }

    confirmTarget?.let { target ->
        ExpressiveZoomAlertDialog(
            title = target.title,
            text = target.confirmBody,
            confirmText = "Dọn ngay",
            confirmColor = if (target == CleanupTarget.CACHE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            onConfirm = {
                when (target) {
                    CleanupTarget.IMAGES -> {
                        val cnt = LocalMediaVault.clearCategory(context, VaultCategory.IMAGES)
                        onMessage("Đã dọn $cnt ảnh trong bộ nhớ máy.")
                    }
                    CleanupTarget.GIFS -> {
                        val cnt = LocalMediaVault.clearCategory(context, VaultCategory.GIFS)
                        onMessage("Đã dọn $cnt GIF trong bộ nhớ máy.")
                    }
                    CleanupTarget.STICKERS -> {
                        val cnt = LocalMediaVault.clearCategory(context, VaultCategory.STICKERS)
                        onMessage("Đã dọn $cnt sticker đã nhận.")
                    }
                    CleanupTarget.CACHE -> {
                        val freed = LocalMediaVault.clearCache(context)
                        onMessage("Đã dọn cache (${LocalMediaVault.formatSize(freed)}).")
                    }
                }
                usage = LocalMediaVault.computeStorageUsage(context)
                onUsageChanged()
            },
            onDismiss = { confirmTarget = null }
        )
    }
}

@Composable
private fun StorageCategoryRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    buttonLabel: String,
    enabled: Boolean,
    isDestructive: Boolean = true,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = CircleShape, color = iconBg, modifier = Modifier.size(42.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.width(8.dp))
            FilledTonalButton(
                enabled = enabled,
                onClick = onClick,
                colors = if (isDestructive) {
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                } else {
                    ButtonDefaults.filledTonalButtonColors()
                },
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(buttonLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun BackupPinDialog(
    title: String,
    subtitle: String,
    requireConfirm: Boolean,
    confirmLabel: String,
    onConfirmPin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    ExpressiveZoomDialog(onDismissRequest = onDismiss, maxWidthDp = 340) { dismiss ->
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                OutlinedTextField(
                    value = pin,
                    onValueChange = { raw ->
                        pin = raw.filter { it.isDigit() }.take(4)
                        errorText = null
                    },
                    label = { Text("Mật khẩu 4 số") },
                    singleLine = true,
                    visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    trailingIcon = {
                        IconButton(onClick = { showPin = !showPin }) {
                            Icon(
                                if (showPin) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Ẩn/hiện mật khẩu"
                            )
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (requireConfirm) {
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { raw ->
                            confirmPin = raw.filter { it.isDigit() }.take(4)
                            errorText = null
                        },
                        label = { Text("Nhập lại mật khẩu 4 số") },
                        singleLine = true,
                        visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                errorText?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = dismiss) { Text("Hủy") }
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        onClick = {
                            when {
                                pin.length != 4 -> errorText = "Vui lòng nhập đủ 4 chữ số."
                                requireConfirm && pin != confirmPin -> errorText = "Hai lần nhập mật khẩu không khớp."
                                else -> {
                                    onConfirmPin(pin)
                                    dismiss()
                                }
                            }
                        },
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(confirmLabel)
                    }
                }
            }
        }
    }
}

@Composable
internal fun BackupProgressDialog(
    title: String,
    percent: Int
) {
    ExpressiveZoomDialog(onDismissRequest = {}, maxWidthDp = 300) { _ ->
        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                LinearProgressIndicator(
                    progress = { (percent.coerceIn(0, 100)) / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("$percent%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
