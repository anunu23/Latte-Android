package com.google.samples.latte.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.ui.components.UserAvatar
import com.google.samples.latte.ui.theme.stretchOverscroll
import com.google.samples.latte.util.SearchUtils
import kotlinx.coroutines.delay

private enum class UsernameCheckStatus {
    IDLE,
    INVALID,
    CHECKING,
    AVAILABLE,
    TAKEN,
    ERROR
}

@Composable
fun SetupProfileScreen(
    pendingUser: UserProfile,
    isSaving: Boolean,
    errorMessage: String?,
    onCheckUsernameAvailability: suspend (String) -> Result<Boolean>,
    onSubmit: (displayName: String, username: String) -> Unit,
    onSignOut: () -> Unit,
    onClearError: () -> Unit
) {
    var displayName by remember(pendingUser.uid) { mutableStateOf(pendingUser.displayName) }
    var username by remember(pendingUser.uid) {
        mutableStateOf(
            if (pendingUser.username.isNotBlank()) pendingUser.username
            else SearchUtils.suggestUsernameFromName(pendingUser.displayName, pendingUser.email)
        )
    }

    var checkStatus by remember { mutableStateOf(UsernameCheckStatus.IDLE) }
    var checkHint by remember { mutableStateOf("") }

    val validationError = remember(username) { SearchUtils.validateUsername(username) }
    val normalizedUsername = remember(username) { SearchUtils.normalizeUsername(username) }

    LaunchedEffect(normalizedUsername) {
        if (normalizedUsername.isBlank()) {
            checkStatus = UsernameCheckStatus.IDLE
            checkHint = ""
            return@LaunchedEffect
        }
        val invalid = SearchUtils.validateUsername(normalizedUsername)
        if (invalid != null) {
            checkStatus = UsernameCheckStatus.INVALID
            checkHint = invalid
            return@LaunchedEffect
        }
        checkStatus = UsernameCheckStatus.CHECKING
        checkHint = "Đang kiểm tra @$normalizedUsername..."
        delay(380L)
        val result = onCheckUsernameAvailability(normalizedUsername)
        result.onSuccess { available ->
            if (available) {
                checkStatus = UsernameCheckStatus.AVAILABLE
                checkHint = "Có thể sử dụng @$normalizedUsername"
            } else {
                checkStatus = UsernameCheckStatus.TAKEN
                checkHint = "Username @$normalizedUsername đã có người dùng"
            }
        }.onFailure { err ->
            checkStatus = UsernameCheckStatus.ERROR
            checkHint = err.message ?: "Không kiểm tra được username (kiểm tra mạng / Rules Firebase)"
        }
    }

    val canSubmit = !isSaving &&
        displayName.trim().isNotBlank() &&
        validationError == null &&
        checkStatus == UsernameCheckStatus.AVAILABLE

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.40f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.22f)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .stretchOverscroll()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            UserAvatar(
                user = pendingUser,
                size = 84.dp,
                showOnlineBadge = false
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Hoàn tất hồ sơ Latte",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Đặt tên hiển thị (cho phép trùng lặp) và username riêng không trùng lặp để mọi người tìm thấy bạn. Email của bạn sẽ luôn được ẩn.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = {
                            displayName = it.take(40)
                            if (errorMessage != null) onClearError()
                        },
                        label = { Text("Tên hiển thị") },
                        placeholder = { Text("VD: Minh Nguyễn") },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                        supportingText = { Text("Có thể trùng với người dùng khác") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = username,
                        onValueChange = { raw ->
                            username = SearchUtils.sanitizeUsernameInput(raw)
                            if (errorMessage != null) onClearError()
                        },
                        label = { Text("Username (không trùng lặp)") },
                        placeholder = { Text("minh_nguyen") },
                        leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null) },
                        supportingText = {
                            Text("3–24 ký tự: chữ thường (a-z), số (0-9) hoặc dấu gạch dưới (_)")
                        },
                        isError = checkStatus == UsernameCheckStatus.INVALID || checkStatus == UsernameCheckStatus.TAKEN,
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (checkStatus != UsernameCheckStatus.IDLE && checkHint.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            when (checkStatus) {
                                UsernameCheckStatus.CHECKING -> CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                UsernameCheckStatus.AVAILABLE -> Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF1E8E3E),
                                    modifier = Modifier.size(18.dp)
                                )
                                UsernameCheckStatus.INVALID,
                                UsernameCheckStatus.TAKEN,
                                UsernameCheckStatus.ERROR -> Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                UsernameCheckStatus.IDLE -> Unit
                            }
                            Text(
                                text = checkHint,
                                style = MaterialTheme.typography.labelMedium,
                                color = when (checkStatus) {
                                    UsernameCheckStatus.AVAILABLE -> Color(0xFF1E8E3E)
                                    UsernameCheckStatus.INVALID,
                                    UsernameCheckStatus.TAKEN,
                                    UsernameCheckStatus.ERROR -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        enabled = canSubmit,
                        onClick = { onSubmit(displayName.trim(), normalizedUsername) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Đang lưu hồ sơ...")
                        } else {
                            Text(
                                text = "Hoàn tất & vào Latte",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            TextButton(onClick = onSignOut) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Đăng xuất / Đổi tài khoản Google")
            }
        }
    }
}
