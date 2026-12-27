package com.google.samples.latte.data

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.samples.latte.R
import com.google.samples.latte.model.UserProfile
import com.google.samples.latte.util.SearchUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class AuthRepository {

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

    private val _pendingSetupUser = MutableStateFlow<UserProfile?>(null)
    val pendingSetupUser: StateFlow<UserProfile?> = _pendingSetupUser.asStateFlow()

    private val _isCheckingSession = MutableStateFlow(false)
    val isCheckingSession: StateFlow<Boolean> = _isCheckingSession.asStateFlow()

    @Volatile
    var isDemoMode: Boolean = false
        private set

    fun setCheckingSession(checking: Boolean) {
        _isCheckingSession.value = checking
    }

    /**
     * Trả về thông tin cơ bản từ FirebaseAuth nếu đã đăng nhập trước đó.
     */
    fun getExistingFirebaseUserBase(context: Context): UserProfile? {
        return try {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                val fbUser = FirebaseAuth.getInstance().currentUser ?: return null
                UserProfile(
                    uid = fbUser.uid,
                    displayName = fbUser.displayName ?: "Người dùng Latte",
                    username = "",
                    email = fbUser.email ?: "",
                    avatarUrl = fbUser.photoUrl?.toString()
                        ?: "https://i.pravatar.cc/200?u=${fbUser.uid}",
                    isOnline = true
                )
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun requireProfileSetup(baseProfile: UserProfile) {
        isDemoMode = false
        _currentUser.value = null
        _pendingSetupUser.value = baseProfile
    }

    fun completeAuthenticatedSession(profile: UserProfile, isDemo: Boolean) {
        isDemoMode = isDemo
        _pendingSetupUser.value = null
        _currentUser.value = profile
    }

    /**
     * Đăng nhập chuẩn Google Gmail thông qua Android Credential Manager + Firebase Auth.
     */
    suspend fun signInWithGoogleGmail(activityContext: Context): Result<UserProfile> {
        val webClientId = activityContext.getString(R.string.google_web_client_id)
        if (webClientId.startsWith("YOUR_") || FirebaseApp.getApps(activityContext).isEmpty()) {
            return Result.failure(
                IllegalStateException(
                    "Chưa cấu hình google-services.json / Web Client ID. Bạn có thể bấm 'Chế độ trải nghiệm nhanh Gmail' bên dưới để thử giao diện."
                )
            )
        }

        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )

            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential =
                    GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                val authResult = FirebaseAuth.getInstance()
                    .signInWithCredential(firebaseCredential)
                    .await()

                val fbUser = authResult.user
                    ?: return Result.failure(IllegalStateException("Không đọc được hồ sơ tài khoản Google."))

                val profile = UserProfile(
                    uid = fbUser.uid,
                    displayName = fbUser.displayName ?: googleIdTokenCredential.displayName ?: "Người dùng Latte",
                    username = "",
                    email = fbUser.email ?: googleIdTokenCredential.id,
                    avatarUrl = fbUser.photoUrl?.toString()
                        ?: googleIdTokenCredential.profilePictureUri?.toString()
                        ?: "https://i.pravatar.cc/200?u=${fbUser.uid}",
                    isOnline = true
                )
                Result.success(profile)
            } else {
                Result.failure(IllegalStateException("Loại thông tin xác thực không được hỗ trợ."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Chế độ đăng nhập Gmail trải nghiệm cục bộ (dữ liệu được lưu vào máy qua LocalStateStorage).
     */
    fun signInDemoGmail(customName: String, customGmail: String): UserProfile {
        val cleanEmail = customGmail.trim().ifBlank { "minh.kysu@gmail.com" }
        val cleanName = customName.trim().ifBlank { "Minh Nguyễn" }
        val uid = "gmail_" + UUID.nameUUIDFromBytes(cleanEmail.toByteArray()).toString().take(8)
        val demoUsername = SearchUtils.suggestUsernameFromName(cleanName, cleanEmail)
        val profile = UserProfile(
            uid = uid,
            displayName = cleanName,
            username = demoUsername,
            email = cleanEmail,
            avatarUrl = "https://i.pravatar.cc/250?u=$cleanEmail",
            coverUrl = "https://images.unsplash.com/photo-1495474472287-4d71bcdd2085?w=1200",
            bio = "Đang kết nối âm nhạc trên Latte ✨",
            hometown = "Hà Nội, Việt Nam",
            birthDate = "15/08/2001",
            hobbies = listOf("Nghe nhạc Lofi", "Cà phê", "Chụp ảnh"),
            isOnline = true
        )
        completeAuthenticatedSession(profile, isDemo = true)
        return profile
    }

    fun updateCurrentUserProfile(
        displayName: String,
        username: String,
        bio: String,
        hometown: String,
        birthDate: String,
        hobbies: List<String>,
        avatarUrl: String,
        coverUrl: String
    ): UserProfile? {
        val current = _currentUser.value ?: return null
        val cleanUsername = SearchUtils.normalizeUsername(username).ifBlank { current.username }
        val updated = current.copy(
            displayName = displayName.trim().ifBlank { current.displayName },
            username = cleanUsername,
            bio = bio.trim(),
            hometown = hometown.trim(),
            birthDate = birthDate.trim(),
            hobbies = hobbies.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            avatarUrl = avatarUrl.ifBlank { current.avatarUrl },
            coverUrl = coverUrl
        )
        _currentUser.value = updated
        return updated
    }

    suspend fun signOut(context: Context) {
        try {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                FirebaseAuth.getInstance().signOut()
            }
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
        }
        LocalStateStorage.clearCachedCloudProfile(context)
        isDemoMode = false
        _pendingSetupUser.value = null
        _currentUser.value = null
    }
}
