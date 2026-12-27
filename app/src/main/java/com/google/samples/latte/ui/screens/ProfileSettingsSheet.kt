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
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.google.samples.latte.ui.components.ExpressiveModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.google.samples.latte.ui.components.ExpressiveZoomAlertDialog
import com.google.samples.latte.util.BackupManifestSummary
import com.google.samples.latte.util.LocalMediaVault
import com.google.samples.latte.util.MediaBackupManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.samples.latte.ui.theme.stretchOverscroll

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsSheet(
    notificationsEnabled: Boolean,
    useDynamicColor: Boolean,
    darkThemeOverride: Boolean?,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onChangeDarkTheme: (Boolean?) -> Unit,
    currentUserUid: String = "",
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var usageTick by remember { mutableIntStateOf(0) }
    val storageUsage = remember(usageTick) { LocalMediaVault.computeStorageUsage(context) }

    var showCleanupSheet by remember { mutableStateOf(false) }
    var pendingExportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRestoreManifest by remember { mutableStateOf<BackupManifestSummary?>(null) }
    var showMismatchWarning by remember { mutableStateOf(false) }
    var showRestorePinDialog by remember { mutableStateOf(false) }
    var progressTitle by remember { mutableStateOf<String?>(null) }
    var progressPct by remember { mutableIntStateOf(0) }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            pendingExportUri = uri
        }
    }

    val importZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val infoRes = MediaBackupManager.inspectBackupZip(context, uri)
                infoRes.onSuccess { manifest ->
                    pendingRestoreUri = uri
                    pendingRestoreManifest = manifest
                    if (manifest.ownerUid.isNotBlank() && currentUserUid.isNotBlank() && manifest.ownerUid != currentUserUid) {
                        showMismatchWarning = true
                    } else {
                        showRestorePinDialog = true
                    }
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Tệp sao lưu không hợp lệ", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    ExpressiveModalBottomSheet(
        onDismissRequest = onDismiss
    ) { dismissSheet ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .stretchOverscroll()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Cài đặt",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = dismissSheet,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Đóng cài đặt",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            HorizontalDivider()

            // 1. Bật / Tắt thông báo tin nhắn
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
                        imageVector = if (notificationsEnabled) {
                            Icons.Rounded.NotificationsActive
                        } else {
                            Icons.Rounded.NotificationsOff
                        },
                        contentDescription = null,
                        tint = if (notificationsEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Thông báo tin nhắn & hoạt động",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (notificationsEnabled) {
                                "Đang bật thông báo tin nhắn, lượt thích, bình luận & kết bạn"
                            } else {
                                "Đã tắt thông báo tin nhắn & hoạt động mới"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = notificationsEnabled,
                    onCheckedChange = onToggleNotifications
                )
            }

            // 2. Material You (Màu động Android 12+)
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
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Material You (Màu động)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Đồng bộ màu ứng dụng theo hình nền Android 12+",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = useDynamicColor,
                    onCheckedChange = onToggleDynamicColor
                )
            }

            // 3. Giao diện sáng / tối / theo hệ thống
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.DarkMode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Giao diện sáng / tối",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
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

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Bộ nhớ & Sao lưu media",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Ảnh, GIF & sticker chat được mã hoá trên máy (${LocalMediaVault.formatSize(storageUsage.totalBytes)}). Firebase chỉ trung chuyển tạm 7 ngày.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FilledTonalButton(
                    onClick = { showCleanupSheet = true },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Dọn dẹp bộ nhớ (${LocalMediaVault.formatSize(storageUsage.totalBytes)})")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = {
                            val stamp = try {
                                SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                            } catch (_: Exception) { "backup" }
                            exportZipLauncher.launch("latte_media_$stamp.zip")
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sao lưu .zip", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = {
                            importZipLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Unarchive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Khôi phục", maxLines = 1)
                    }
                }
            }

            HorizontalDivider()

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

    if (showCleanupSheet) {
        StorageCleanupModalSheet(
            onUsageChanged = { usageTick++ },
            onMessage = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() },
            onDismiss = { showCleanupSheet = false }
        )
    }

    pendingExportUri?.let { destUri ->
        BackupPinDialog(
            title = "Đặt mật khẩu sao lưu",
            subtitle = "File .zip sẽ được mã hoá bằng mật khẩu 4 số. Hãy nhớ mật khẩu này để khôi phục trên điện thoại mới.",
            requireConfirm = true,
            confirmLabel = "Sao lưu",
            onConfirmPin = { pin ->
                pendingExportUri = null
                progressTitle = "Đang sao lưu media..."
                progressPct = 0
                scope.launch {
                    val res = MediaBackupManager.exportBackupZip(
                        context = context,
                        destUri = destUri,
                        ownerUid = currentUserUid,
                        pin = pin,
                        onProgress = { pct -> progressPct = pct }
                    )
                    progressTitle = null
                    res.onSuccess { out ->
                        Toast.makeText(
                            context,
                            "Đã sao lưu ${out.exportedCount} tệp (${LocalMediaVault.formatSize(out.totalBytes)})!",
                            Toast.LENGTH_LONG
                        ).show()
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Sao lưu thất bại", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onDismiss = { pendingExportUri = null }
        )
    }

    if (showMismatchWarning) {
        ExpressiveZoomAlertDialog(
            title = "Khác tài khoản Google",
            text = "Bản sao lưu này được tạo từ tài khoản khác. Bạn vẫn muốn tiếp tục khôi phục ${pendingRestoreManifest?.itemCount ?: 0} tệp vào máy này?",
            confirmText = "Tiếp tục",
            onConfirm = {
                showMismatchWarning = false
                showRestorePinDialog = true
            },
            onDismiss = {
                showMismatchWarning = false
                pendingRestoreUri = null
                pendingRestoreManifest = null
            }
        )
    }

    if (showRestorePinDialog && pendingRestoreUri != null) {
        val srcUri = pendingRestoreUri!!
        val countHint = pendingRestoreManifest?.itemCount ?: 0
        BackupPinDialog(
            title = "Nhập mật khẩu khôi phục",
            subtitle = "Tìm thấy $countHint tệp trong bản sao lưu. Nhập mật khẩu 4 số đã đặt lúc xuất file.",
            requireConfirm = false,
            confirmLabel = "Khôi phục",
            onConfirmPin = { pin ->
                showRestorePinDialog = false
                pendingRestoreUri = null
                pendingRestoreManifest = null
                progressTitle = "Đang khôi phục media..."
                progressPct = 0
                scope.launch {
                    val res = MediaBackupManager.restoreBackupZip(
                        context = context,
                        srcUri = srcUri,
                        pin = pin,
                        onProgress = { pct -> progressPct = pct }
                    )
                    progressTitle = null
                    usageTick++
                    res.onSuccess { out ->
                        Toast.makeText(
                            context,
                            "Đã khôi phục ${out.restoredCount} tệp (bỏ qua ${out.skippedExistingCount} tệp đã có).",
                            Toast.LENGTH_LONG
                        ).show()
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Khôi phục thất bại", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onDismiss = {
                showRestorePinDialog = false
                pendingRestoreUri = null
                pendingRestoreManifest = null
            }
        )
    }

    progressTitle?.let { t ->
        BackupProgressDialog(title = t, percent = progressPct)
    }
}
