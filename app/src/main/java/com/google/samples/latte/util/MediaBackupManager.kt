package com.google.samples.latte.util

import android.content.Context
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class BackupManifestSummary(
    val ownerUid: String,
    val createdAtEpochMs: Long,
    val itemCount: Int,
    val totalSizeBytes: Long
)

data class BackupExportResult(
    val exportedCount: Int,
    val totalBytes: Long
)

data class BackupRestoreResult(
    val restoredCount: Int,
    val skippedExistingCount: Int,
    val failedCount: Int
)

/**
 * Sao lưu & khôi phục toàn bộ ảnh/GIF/sticker trong `LocalMediaVault` ra file `.zip` bảo vệ bằng
 * mật khẩu **4 số** (tái mã hoá bằng PBKDF2WithHmacSHA256 + AES-256-GCM để mang sang điện thoại mới):
 * - KHÔNG nén thẳng file mã hoá `AndroidKeyStore` vì khóa phần cứng máy cũ không tồn tại trên máy mới.
 * - Dùng `ZipEntry.STORED` để không tốn thời gian nén lại ảnh/GIF đã nén.
 * - Kiểm tra đường dẫn entry chống lỗi Zip Slip khi nạp lại.
 */
object MediaBackupManager {
    private const val MANIFEST_NAME = "manifest.json"
    private const val SCHEMA_VERSION = 1
    private const val PBKDF2_ITERATIONS = 60_000
    private const val VERIFIER_TEXT = "LATTE_VAULT_BACKUP_PIN_V1"
    private const val IV_LEN = 12
    private const val SALT_LEN = 16
    private const val GCM_TAG_BITS = 128
    private val pinRegex = Regex("^\\d{4}$")

    fun isValidPin(pin: String): Boolean = pinRegex.matches(pin.trim())

    private fun deriveKeyFromPin(pin: String, salt: ByteArray): SecretKey {
        val spec = PBEKeySpec(pin.trim().toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun encryptWithKey(key: SecretKey, plain: ByteArray): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return cipher.iv to cipher.doFinal(plain)
    }

    private fun decryptWithKey(key: SecretKey, iv: ByteArray, ct: ByteArray): ByteArray? {
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(ct)
        } catch (_: Exception) {
            null
        }
    }

    private fun writeStoredZipEntry(zos: ZipOutputStream, entryName: String, data: ByteArray) {
        val crc = CRC32().apply { update(data) }.value
        val entry = ZipEntry(entryName).apply {
            method = ZipEntry.STORED
            size = data.size.toLong()
            compressedSize = data.size.toLong()
            this.crc = crc
        }
        zos.putNextEntry(entry)
        zos.write(data)
        zos.closeEntry()
    }

    private fun isSafeEntryPath(name: String): Boolean {
        if (name.isBlank() || name.startsWith("/") || name.startsWith("\\")) return false
        if (name.contains("..") || name.contains("\\")) return false
        return true
    }

    suspend fun exportBackupZip(
        context: Context,
        destUri: Uri,
        ownerUid: String,
        pin: String,
        onProgress: (Int) -> Unit = {}
    ): Result<BackupExportResult> = withContext(Dispatchers.IO) {
        if (!isValidPin(pin)) {
            return@withContext Result.failure(IllegalArgumentException("Mật khẩu sao lưu phải gồm đúng 4 chữ số."))
        }
        val entries = LocalMediaVault.listVaultEntries(context)
        if (entries.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Chưa có ảnh, GIF hoặc sticker nào trong bộ nhớ máy để sao lưu."))
        }

        val salt = ByteArray(SALT_LEN).also { SecureRandom().nextBytes(it) }
        val backupKey = deriveKeyFromPin(pin, salt)
        val (verifierIv, verifierCt) = encryptWithKey(backupKey, VERIFIER_TEXT.toByteArray(Charsets.UTF_8))

        try {
            val outStream = context.applicationContext.contentResolver.openOutputStream(destUri)
                ?: return@withContext Result.failure(IllegalStateException("Không mở được tệp đích để lưu backup."))

            val itemsArray = JSONArray()
            var exported = 0
            var totalBytes = 0L

            ZipOutputStream(outStream).use { zos ->
                entries.forEachIndexed { idx, vaultEntry ->
                    val plain = LocalMediaVault.readDecryptedBytes(vaultEntry.file)
                    if (plain != null && plain.isNotEmpty()) {
                        val (iv, ct) = encryptWithKey(backupKey, plain)
                        val blob = ByteArray(iv.size + ct.size)
                        System.arraycopy(iv, 0, blob, 0, iv.size)
                        System.arraycopy(ct, 0, blob, iv.size, ct.size)

                        val zipPath = "${vaultEntry.category.folder}/${vaultEntry.mediaId}.${vaultEntry.ext}.lenc"
                        writeStoredZipEntry(zos, zipPath, blob)

                        itemsArray.put(
                            JSONObject().apply {
                                put("entryName", zipPath)
                                put("mediaId", vaultEntry.mediaId)
                                put("category", vaultEntry.category.folder)
                                put("ext", vaultEntry.ext)
                                put("sizeBytes", plain.size.toLong())
                            }
                        )
                        exported++
                        totalBytes += blob.size.toLong()
                    }
                    onProgress((((idx + 1) * 95) / entries.size).coerceIn(1, 95))
                }

                val manifestObj = JSONObject().apply {
                    put("schemaVersion", SCHEMA_VERSION)
                    put("ownerUid", ownerUid)
                    put("createdAtEpochMs", System.currentTimeMillis())
                    put("saltB64", Base64.encodeToString(salt, Base64.NO_WRAP))
                    put("verifierIvB64", Base64.encodeToString(verifierIv, Base64.NO_WRAP))
                    put("verifierCtB64", Base64.encodeToString(verifierCt, Base64.NO_WRAP))
                    put("items", itemsArray)
                }
                writeStoredZipEntry(zos, MANIFEST_NAME, manifestObj.toString().toByteArray(Charsets.UTF_8))
                zos.finish()
            }
            onProgress(100)
            Result.success(BackupExportResult(exportedCount = exported, totalBytes = totalBytes))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Sao lưu thất bại: ${e.message ?: "lỗi ghi tệp"}"))
        }
    }

    suspend fun inspectBackupZip(
        context: Context,
        srcUri: Uri
    ): Result<BackupManifestSummary> = withContext(Dispatchers.IO) {
        try {
            val manifestJson = readManifestFromUri(context, srcUri)
                ?: return@withContext Result.failure(IllegalArgumentException("Tệp ZIP không phải bản sao lưu hợp lệ của Latte."))
            val root = JSONObject(manifestJson)
            val schema = root.optInt("schemaVersion", 0)
            if (schema != SCHEMA_VERSION) {
                return@withContext Result.failure(IllegalArgumentException("Phiên bản bản sao lưu không tương thích ($schema)."))
            }
            val arr = root.optJSONArray("items") ?: JSONArray()
            var total = 0L
            for (i in 0 until arr.length()) {
                total += arr.optJSONObject(i)?.optLong("sizeBytes", 0L) ?: 0L
            }
            Result.success(
                BackupManifestSummary(
                    ownerUid = root.optString("ownerUid", ""),
                    createdAtEpochMs = root.optLong("createdAtEpochMs", 0L),
                    itemCount = arr.length(),
                    totalSizeBytes = total
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Không đọc được tệp backup: ${e.message ?: "tệp lỗi"}"))
        }
    }

    suspend fun restoreBackupZip(
        context: Context,
        srcUri: Uri,
        pin: String,
        onProgress: (Int) -> Unit = {}
    ): Result<BackupRestoreResult> = withContext(Dispatchers.IO) {
        if (!isValidPin(pin)) {
            return@withContext Result.failure(IllegalArgumentException("Vui lòng nhập đúng mật khẩu 4 số."))
        }
        try {
            val manifestRaw = readManifestFromUri(context, srcUri)
                ?: return@withContext Result.failure(IllegalArgumentException("Không tìm thấy manifest.json trong tệp backup."))
            val root = JSONObject(manifestRaw)
            val salt = Base64.decode(root.getString("saltB64"), Base64.NO_WRAP)
            val vIv = Base64.decode(root.getString("verifierIvB64"), Base64.NO_WRAP)
            val vCt = Base64.decode(root.getString("verifierCtB64"), Base64.NO_WRAP)
            val backupKey = deriveKeyFromPin(pin, salt)
            val verified = decryptWithKey(backupKey, vIv, vCt)?.toString(Charsets.UTF_8)
            if (verified != VERIFIER_TEXT) {
                return@withContext Result.failure(IllegalArgumentException("Mật khẩu 4 số không đúng!"))
            }

            val itemsArr = root.optJSONArray("items") ?: JSONArray()
            val expectedMap = mutableMapOf<String, Triple<String, VaultCategory, String>>()
            for (i in 0 until itemsArr.length()) {
                val obj = itemsArr.optJSONObject(i) ?: continue
                val entryName = obj.optString("entryName", "")
                if (!isSafeEntryPath(entryName)) continue
                val mediaId = obj.optString("mediaId", "")
                val cat = VaultCategory.fromFolder(obj.optString("category", "images"))
                val ext = obj.optString("ext", "jpg")
                if (mediaId.isNotBlank()) {
                    expectedMap[entryName] = Triple(mediaId, cat, ext)
                }
            }

            val totalExpected = expectedMap.size.coerceAtLeast(1)
            var processed = 0
            var restored = 0
            var skipped = 0
            var failed = 0

            val inputStream = context.applicationContext.contentResolver.openInputStream(srcUri)
                ?: return@withContext Result.failure(IllegalStateException("Không mở được tệp backup."))

            ZipInputStream(inputStream).use { zis ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val name = entry.name
                    if (!entry.isDirectory && isSafeEntryPath(name)) {
                        val meta = expectedMap[name]
                        if (meta != null) {
                            val (mediaId, cat, ext) = meta
                            if (LocalMediaVault.hasMedia(context, mediaId, ext, cat)) {
                                skipped++
                            } else {
                                val baos = ByteArrayOutputStream()
                                while (true) {
                                    val r = zis.read(buf)
                                    if (r <= 0) break
                                    baos.write(buf, 0, r)
                                }
                                val blob = baos.toByteArray()
                                if (blob.size > IV_LEN + 16) {
                                    val iv = blob.copyOfRange(0, IV_LEN)
                                    val ct = blob.copyOfRange(IV_LEN, blob.size)
                                    val plain = decryptWithKey(backupKey, iv, ct)
                                    if (plain != null && LocalMediaVault.saveEncrypted(context, cat, mediaId, ext, plain).isSuccess) {
                                        restored++
                                    } else {
                                        failed++
                                    }
                                } else {
                                    failed++
                                }
                            }
                            processed++
                            onProgress(((processed * 100) / totalExpected).coerceIn(1, 100))
                        }
                    }
                    zis.closeEntry()
                }
            }
            onProgress(100)
            Result.success(
                BackupRestoreResult(
                    restoredCount = restored,
                    skippedExistingCount = skipped,
                    failedCount = failed
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Khôi phục thất bại: ${e.message ?: "kiểm tra lại tệp & mật khẩu"}"))
        }
    }

    private fun readManifestFromUri(context: Context, srcUri: Uri): String? {
        val input = context.applicationContext.contentResolver.openInputStream(srcUri) ?: return null
        ZipInputStream(input).use { zis ->
            val buf = ByteArray(8192)
            while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.name == MANIFEST_NAME) {
                    val baos = ByteArrayOutputStream()
                    while (true) {
                        val r = zis.read(buf)
                        if (r <= 0) break
                        baos.write(buf, 0, r)
                    }
                    zis.closeEntry()
                    return baos.toString(Charsets.UTF_8.name())
                }
                zis.closeEntry()
            }
        }
        return null
    }
}
