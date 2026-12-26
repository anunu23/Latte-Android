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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class AuthRepository {

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

    fun checkExistingSession(context: Context) {
        if (FirebaseApp.getApps(context).isNotEmpty()) {
            val fbUser = FirebaseAuth.getInstance().currentUser
            if (fbUser != null) {
                _currentUser.value = UserProfile(
                    uid = fbUser.uid,
                    displayName = fbUser.displayName ?: "Người dùng Gmail",
                    email = fbUser.email ?: "",
                    avatarUrl = fbUser.photoUrl?.toString()
                        ?: "https://i.pravatar.cc/200?u=${fbUser.uid}",
                    isOnline = true
                )
            }
        }
    }

    /**
     * Đăng nhập chuẩn Google Gmail thông qua Android Credential Manager + Firebase Auth.
     */
    suspend fun signInWithGoogleGmail(activityContext: Context): Result<UserProfile> {
        val webClientId = activityContext.getString(R.string.google_web_client_id)
        if (webClientId.startsWith("YOUR_") || FirebaseApp.getApps(activityContext).isEmpty()) {
            return Result.failure(
                IllegalStateException(
                    "Chưa cấu hình google-services.json / Web Client ID. Bạn có thể bấm 'Đăng nhập nhanh Gmail Demo' bên dưới để trải nghiệm ngay toàn bộ tính năng, hoặc thêm google-services.json từ Firebase Console."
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
                    ?: return Result.failure(IllegalStateException("Không đọc được hồ sơ Gmail."))

                val profile = UserProfile(
                    uid = fbUser.uid,
                    displayName = fbUser.displayName ?: googleIdTokenCredential.displayName ?: "Google User",
                    email = fbUser.email ?: googleIdTokenCredential.id,
                    avatarUrl = fbUser.photoUrl?.toString()
                        ?: googleIdTokenCredential.profilePictureUri?.toString()
                        ?: "https://i.pravatar.cc/200?u=${fbUser.uid}",
                    isOnline = true
                )
                _currentUser.value = profile
                Result.success(profile)
            } else {
                Result.failure(IllegalStateException("Loại thông tin xác thực không được hỗ trợ."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Chế độ đăng nhập Gmail trải nghiệm tức thì (dành cho kiểm thử UI/Animation trước khi gắn Firebase Key).
     */
    fun signInDemoGmail(customName: String, customGmail: String): UserProfile {
        val cleanEmail = customGmail.trim().ifBlank { "minh.kysu@gmail.com" }
        val cleanName = customName.trim().ifBlank { "Minh Nguyễn" }
        val uid = "gmail_" + UUID.nameUUIDFromBytes(cleanEmail.toByteArray()).toString().take(8)
        val profile = UserProfile(
            uid = uid,
            displayName = cleanName,
            email = cleanEmail,
            avatarUrl = "https://i.pravatar.cc/250?u=$cleanEmail",
            bio = "Đang kết nối âm nhạc trên Latte ✨",
            isOnline = true
        )
        _currentUser.value = profile
        return profile
    }

    suspend fun signOut(context: Context) {
        try {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                FirebaseAuth.getInstance().signOut()
            }
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
        }
        _currentUser.value = null
    }
}
