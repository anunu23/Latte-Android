package com.google.samples.latte.util

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.Options
import coil.size.Dimension
import java.io.File
import java.nio.ByteBuffer
import java.security.KeyStore
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class VaultCategory(val folder: String, val label: String) {
    IMAGES("images", "Ảnh"),
    GIFS("gifs", "GIF"),
    STICKERS("stickers", "Sticker");

    companion object {
        fun fromFolder(raw: String): VaultCategory =
            entries.firstOrNull { it.folder.equals(raw, ignoreCase = true) } ?: IMAGES
    }
}

data class VaultFileEntry(
    val file: File,
    val category: VaultCategory,
    val mediaId: String,
    val ext: String,
    val sizeBytes: Long
)

data class StorageUsageInfo(
    val imagesBytes: Long = 0L,
    val imagesCount: Int = 0,
    val gifsBytes: Long = 0L,
    val gifsCount: Int = 0,
    val stickersBytes: Long = 0L,
    val stickersCount: Int = 0,
    val cacheBytes: Long = 0L
) {
    val totalBytes: Long get() = imagesBytes + gifsBytes + stickersBytes + cacheBytes
}

/**
 * Kho lưu trữ media mã hoá cục bộ bằng AndroidKeyStore (AES-256-GCM):
 * - Đặt trong `noBackupFilesDir/latte_vault/` để Android Auto Backup không sao lưu tệp mã hoá
 *   mất khóa phần cứng (người dùng tự sao lưu/khôi phục bằng tính năng Backup `.zip` mật khẩu 4 số).
 * - Tách riêng 3 thư mục: `images/`, `gifs/`, `stickers/`.
 * - Giải mã trực tiếp trên RAM khi hiển thị qua `VaultMediaFetcher` (không ghi tệp rõ ra ổ đĩa).
 */
object LocalMediaVault {
    const val VAULT_SCHEME = "latte-vault://"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "latte_vault_aes256_v1"
    private const val VAULT_ROOT_NAME = "latte_vault"
    private const val FORMAT_VERSION: Byte = 1
    private const val IV_LENGTH = 12
    private const val GCM_TAG_BITS = 128

    fun isVaultUri(url: String): Boolean =
        url.trim().startsWith(VAULT_SCHEME, ignoreCase = true)

    fun buildVaultUri(category: VaultCategory, mediaId: String, ext: String): String =
        "$VAULT_SCHEME${category.folder}/${safeSegment(mediaId)}.${safeExt(ext)}"

    private fun safeSegment(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "media" }

    private fun safeExt(raw: String): String =
        raw.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]"), "")
            .takeIf { it in setOf("jpg", "jpeg", "png", "webp", "gif") }
            ?: "jpg"

    private fun vaultRoot(context: Context): File {
        val dir = File(context.applicationContext.noBackupFilesDir, VAULT_ROOT_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun categoryDir(context: Context, category: VaultCategory): File {
        val dir = File(vaultRoot(context), category.folder)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    @Volatile
    private var cachedMasterKey: SecretKey? = null

    private fun getOrCreateMasterKey(): SecretKey {
        cachedMasterKey?.let { return it }
        synchronized(this) {
            cachedMasterKey?.let { return it }
            val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) {
                cachedMasterKey = existing
                return existing
            }
            val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            gen.init(spec)
            val created = gen.generateKey()
            cachedMasterKey = created
            return created
        }
    }

    private fun encryptBytes(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val iv = cipher.iv
        val ct = cipher.doFinal(plain)
        val out = ByteArray(1 + iv.size + ct.size)
        out[0] = FORMAT_VERSION
        System.arraycopy(iv, 0, out, 1, iv.size)
        System.arraycopy(ct, 0, out, 1 + iv.size, ct.size)
        return out
    }

    private fun decryptBytes(blob: ByteArray): ByteArray? {
        if (blob.size <= 1 + IV_LENGTH + 16) return null
        if (blob[0] != FORMAT_VERSION) return null
        val iv = blob.copyOfRange(1, 1 + IV_LENGTH)
        val ct = blob.copyOfRange(1 + IV_LENGTH, blob.size)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(ct)
        } catch (_: Exception) {
            null
        }
    }

    fun saveEncrypted(
        context: Context,
        category: VaultCategory,
        mediaId: String,
        ext: String,
        plainBytes: ByteArray
    ): Result<File> {
        return try {
            val cleanId = safeSegment(mediaId)
            val cleanExt = safeExt(ext)
            val dir = categoryDir(context, category)
            val target = File(dir, "$cleanId.$cleanExt.enc")
            val tmp = File(dir, "$cleanId.$cleanExt.enc.tmp")
            val encrypted = encryptBytes(plainBytes)
            tmp.writeBytes(encrypted)
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            Result.success(target)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Không lưu được tệp mã hoá: ${e.message ?: "lỗi bộ nhớ"}"))
        }
    }

    fun findEntry(
        context: Context,
        mediaId: String,
        ext: String,
        categoryHint: VaultCategory? = null
    ): VaultFileEntry? {
        val cleanId = safeSegment(mediaId)
        val cleanExt = safeExt(ext)
        val cats = if (categoryHint != null) {
            listOf(categoryHint) + VaultCategory.entries.filterNot { it == categoryHint }
        } else {
            VaultCategory.entries.toList()
        }
        for (cat in cats) {
            val candidate = File(categoryDir(context, cat), "$cleanId.$cleanExt.enc")
            if (candidate.exists() && candidate.length() > 0L) {
                return VaultFileEntry(
                    file = candidate,
                    category = cat,
                    mediaId = cleanId,
                    ext = cleanExt,
                    sizeBytes = candidate.length()
                )
            }
        }
        return null
    }

    fun hasMedia(context: Context, mediaId: String, ext: String, categoryHint: VaultCategory? = null): Boolean =
        findEntry(context, mediaId, ext, categoryHint) != null

    fun readDecryptedBytes(file: File): ByteArray? {
        if (!file.exists() || file.length() <= 0L) return null
        return try {
            decryptBytes(file.readBytes())
        } catch (_: Exception) {
            null
        }
    }

    fun readDecryptedFromVaultUri(context: Context, vaultUri: String): Pair<ByteArray, String>? {
        if (!isVaultUri(vaultUri)) return null
        val withoutScheme = vaultUri.trim().removePrefix(VAULT_SCHEME)
        val slash = withoutScheme.indexOf('/')
        if (slash <= 0 || slash >= withoutScheme.lastIndex) return null
        val folder = withoutScheme.substring(0, slash)
        val filePart = withoutScheme.substring(slash + 1)
        val dot = filePart.lastIndexOf('.')
        val mediaId = if (dot > 0) filePart.substring(0, dot) else filePart
        val ext = if (dot > 0 && dot < filePart.lastIndex) filePart.substring(dot + 1) else "jpg"
        val cat = VaultCategory.fromFolder(folder)
        val entry = findEntry(context, mediaId, ext, cat) ?: return null
        val plain = readDecryptedBytes(entry.file) ?: return null
        return plain to entry.ext
    }

    fun deleteById(context: Context, mediaId: String, ext: String) {
        val cleanId = safeSegment(mediaId)
        val cleanExt = safeExt(ext)
        VaultCategory.entries.forEach { cat ->
            try {
                val f = File(categoryDir(context, cat), "$cleanId.$cleanExt.enc")
                if (f.exists()) f.delete()
            } catch (_: Exception) {
            }
        }
    }

    fun listVaultEntries(context: Context): List<VaultFileEntry> {
        val out = mutableListOf<VaultFileEntry>()
        VaultCategory.entries.forEach { cat ->
            val files = categoryDir(context, cat).listFiles().orEmpty()
            files.forEach { f ->
                if (!f.isFile || !f.name.endsWith(".enc")) return@forEach
                val base = f.name.removeSuffix(".enc")
                val dot = base.lastIndexOf('.')
                val mediaId = if (dot > 0) base.substring(0, dot) else base
                val ext = if (dot > 0 && dot < base.lastIndex) base.substring(dot + 1) else "jpg"
                out.add(
                    VaultFileEntry(
                        file = f,
                        category = cat,
                        mediaId = mediaId,
                        ext = ext,
                        sizeBytes = f.length()
                    )
                )
            }
        }
        return out
    }

    private fun dirSizeAndCount(dir: File): Pair<Long, Int> {
        if (!dir.exists()) return 0L to 0
        var bytes = 0L
        var count = 0
        dir.walkTopDown().forEach { f ->
            if (f.isFile) {
                bytes += f.length()
                count++
            }
        }
        return bytes to count
    }

    fun computeStorageUsage(context: Context): StorageUsageInfo {
        val (imgBytes, imgCnt) = dirSizeAndCount(categoryDir(context, VaultCategory.IMAGES))
        val (gifBytes, gifCnt) = dirSizeAndCount(categoryDir(context, VaultCategory.GIFS))
        val (stkBytes, stkCnt) = dirSizeAndCount(categoryDir(context, VaultCategory.STICKERS))
        val cDir = context.applicationContext.cacheDir
        val cacheBytes = dirSizeAndCount(File(cDir, "latte_shared_audio")).first +
            dirSizeAndCount(File(cDir, "latte_shared_media")).first +
            dirSizeAndCount(File(cDir, "latte_share")).first +
            dirSizeAndCount(File(cDir, "image_cache")).first +
            (cDir.listFiles()?.filter { it.isFile && it.name.endsWith(".tmp") }?.sumOf { it.length() } ?: 0L)
        return StorageUsageInfo(
            imagesBytes = imgBytes,
            imagesCount = imgCnt,
            gifsBytes = gifBytes,
            gifsCount = gifCnt,
            stickersBytes = stkBytes,
            stickersCount = stkCnt,
            cacheBytes = cacheBytes
        )
    }

    fun clearCategory(context: Context, category: VaultCategory): Int {
        var deleted = 0
        categoryDir(context, category).listFiles()?.forEach { f ->
            if (f.isFile && f.delete()) deleted++
        }
        return deleted
    }

    fun clearCache(context: Context): Long {
        var freed = 0L
        val cDir = context.applicationContext.cacheDir
        listOf("latte_shared_audio", "latte_shared_media", "latte_share", "image_cache").forEach { sub ->
            val target = File(cDir, sub)
            if (target.exists()) {
                target.walkBottomUp().forEach { f ->
                    if (f.isFile) {
                        freed += f.length()
                        f.delete()
                    }
                }
            }
        }
        cDir.listFiles()?.forEach { f ->
            if (f.isFile && f.name.endsWith(".tmp")) {
                freed += f.length()
                f.delete()
            }
        }
        return freed
    }

    fun formatSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", safe / (1024.0 * 1024.0))
        }
    }
}

class VaultMediaFetcher(
    private val appContext: Context,
    private val vaultUri: String,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val (bytes, ext) = LocalMediaVault.readDecryptedFromVaultUri(appContext, vaultUri) ?: return null
        val reqW = (options.size.width as? Dimension.Pixels)?.px ?: 0
        val reqH = (options.size.height as? Dimension.Pixels)?.px ?: 0
        val reqMax = max(reqW, reqH)
        var isSampled = false

        val isAnimatedCandidate = ext == "gif" || ext == "webp"
        if (isAnimatedCandidate && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val drawable = try {
                val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
                ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
                    val largest = max(info.size.width, info.size.height)
                    if (reqMax > 0 && largest > reqMax && largest > 0) {
                        val s = reqMax.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * s).roundToInt().coerceAtLeast(1),
                            (info.size.height * s).roundToInt().coerceAtLeast(1)
                        )
                        isSampled = true
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } catch (_: Exception) {
                null
            }
            if (drawable != null) {
                if (drawable is AnimatedImageDrawable) {
                    drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                    drawable.start()
                }
                return DrawableResult(
                    drawable = drawable,
                    isSampled = isSampled,
                    dataSource = DataSource.DISK
                )
            }
        }

        // Giải mã xuống mẫu theo kích thước preview khi hiển thị thumbnail nhỏ để giảm RAM/CPU
        val bitmap = if (reqMax > 0) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val largest = max(bounds.outWidth, bounds.outHeight)
            var inSample = 1
            while (largest / inSample > reqMax * 2) {
                inSample *= 2
            }
            if (inSample > 1) isSampled = true
            BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply { inSampleSize = inSample }
            )
        } else {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } ?: return null

        return DrawableResult(
            drawable = BitmapDrawable(options.context.resources, bitmap),
            isSampled = isSampled,
            dataSource = DataSource.DISK
        )
    }

    class UriFactory(context: Context) : Fetcher.Factory<Uri> {
        private val appContext = context.applicationContext
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (!data.scheme.equals("latte-vault", ignoreCase = true)) return null
            return VaultMediaFetcher(appContext, data.toString(), options)
        }
    }

    class StringFactory(context: Context) : Fetcher.Factory<String> {
        private val appContext = context.applicationContext
        override fun create(data: String, options: Options, imageLoader: ImageLoader): Fetcher? {
            return if (LocalMediaVault.isVaultUri(data)) {
                VaultMediaFetcher(appContext, data, options)
            } else {
                null
            }
        }
    }
}
