package com.google.samples.latte.util

import android.content.Context
import android.graphics.Bitmap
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.max
import kotlin.math.roundToInt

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
 * Kho lưu trữ media mã hoá cục bộ tối ưu theo mô hình Envelope Encryption (KEK + DEK):
 * - Khóa gốc AES-256-GCM trong `AndroidKeyStore` chỉ đóng vai trò KEK để bọc/mở khóa dữ liệu DEK
 *   ngẫu nhiên 256-bit (`.dek_v2.enc` đặt trong `noBackupFilesDir/latte_vault/`).
 * - Sau 1 lần mở khóa duy nhất mỗi phiên app, mọi thao tác mã hoá / giải mã tệp đều chạy bằng
 *   AES-256-GCM phần mềm tăng tốc phần cứng (BoringSSL/Conscrypt), KHÔNG gọi Binder IPC xuống TEE/Keystore2
 *   trên từng ảnh/GIF/sticker -> loại bỏ hẳn hiện tượng giật/nghẽn khi mở hội thoại nhiều tệp.
 * - Vẫn đọc mượt 100% tệp cũ định dạng v1 (mã hoá trực tiếp bằng KeyStore) và tự động nâng cấp dần sang v2.
 * - Lưu sẵn chỉ mục tệp trên RAM (`entryIndex`) để luồng giao diện không bao giờ gọi `exists()`/`mkdirs()`.
 */
object LocalMediaVault {
    const val VAULT_SCHEME = "latte-vault://"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "latte_vault_aes256_v1"
    private const val VAULT_ROOT_NAME = "latte_vault"
    private const val DEK_FILE_NAME = ".dek_v2.enc"
    private const val FORMAT_VERSION_V1: Byte = 1
    private const val FORMAT_VERSION_V2: Byte = 2
    private const val IV_LENGTH = 12
    private const val DEK_BYTES_LEN = 32
    private const val GCM_TAG_BITS = 128

    private val vaultScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val keystoreLock = Any()
    private val dekLock = Any()
    private val indexLock = Any()
    private val migratingPaths = ConcurrentHashMap.newKeySet<String>()
    private val entryIndex = ConcurrentHashMap<String, VaultFileEntry>()
    private val indexLoaded = AtomicBoolean(false)

    @Volatile
    private var appContextCache: Context? = null

    @Volatile
    private var cachedMasterKey: SecretKey? = null

    @Volatile
    private var cachedDataKey: SecretKey? = null

    @Volatile
    private var cachedRootDir: File? = null

    private val cachedCategoryDirs = ConcurrentHashMap<VaultCategory, File>()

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

    private fun indexKey(cleanId: String, cleanExt: String): String = "$cleanId.$cleanExt"

    private fun rememberContext(context: Context): Context {
        val app = context.applicationContext
        if (appContextCache == null) appContextCache = app
        return app
    }

    private fun vaultRoot(context: Context): File {
        val app = rememberContext(context)
        cachedRootDir?.let { if (it.exists()) return it }
        val dir = File(app.noBackupFilesDir, VAULT_ROOT_NAME)
        if (!dir.exists()) dir.mkdirs()
        cachedRootDir = dir
        return dir
    }

    fun categoryDir(context: Context, category: VaultCategory): File {
        rememberContext(context)
        cachedCategoryDirs[category]?.let { if (it.exists()) return it }
        val dir = File(vaultRoot(context), category.folder)
        if (!dir.exists()) dir.mkdirs()
        cachedCategoryDirs[category] = dir
        return dir
    }

    /**
     * Khởi động trước chỉ mục kho ảnh và mở khóa DEK trên luồng nền IO lúc app mở lên,
     * giúp lúc người dùng chạm vào hội thoại nhiều tệp gần như không còn độ trễ khởi tạo.
     */
    fun warmUpAsync(context: Context) {
        val app = rememberContext(context)
        vaultScope.launch {
            runCatching { ensureIndexLoaded(app) }
            runCatching { getOrCreateDataKey(app) }
        }
    }

    fun ensureIndexLoaded(context: Context) {
        rememberContext(context)
        if (indexLoaded.get()) return
        synchronized(indexLock) {
            if (indexLoaded.get()) return
            val scanned = HashMap<String, VaultFileEntry>()
            VaultCategory.entries.forEach { cat ->
                val files = categoryDir(context, cat).listFiles().orEmpty()
                files.forEach { f ->
                    if (!f.isFile || f.name.startsWith(".") || !f.name.endsWith(".enc") || f.length() <= 0L) {
                        return@forEach
                    }
                    val base = f.name.removeSuffix(".enc")
                    val dot = base.lastIndexOf('.')
                    val mediaId = if (dot > 0) base.substring(0, dot) else base
                    val ext = if (dot > 0 && dot < base.lastIndex) base.substring(dot + 1) else "jpg"
                    val cleanId = safeSegment(mediaId)
                    val cleanExt = safeExt(ext)
                    scanned[indexKey(cleanId, cleanExt)] = VaultFileEntry(
                        file = f,
                        category = cat,
                        mediaId = cleanId,
                        ext = cleanExt,
                        sizeBytes = f.length()
                    )
                }
            }
            entryIndex.clear()
            entryIndex.putAll(scanned)
            indexLoaded.set(true)
        }
    }

    /**
     * Tra cứu O(1) hoàn toàn trên RAM (KHÔNG chạm ổ đĩa / syscall), an toàn gọi trên Main Thread.
     */
    fun findEntryCached(mediaId: String, ext: String): VaultFileEntry? {
        val key = indexKey(safeSegment(mediaId), safeExt(ext))
        return entryIndex[key]
    }

    private fun getOrCreateMasterKey(): SecretKey {
        cachedMasterKey?.let { return it }
        synchronized(keystoreLock) {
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

    private fun getOrCreateDataKey(context: Context): SecretKey {
        cachedDataKey?.let { return it }
        synchronized(dekLock) {
            cachedDataKey?.let { return it }
            val dekFile = File(vaultRoot(context), DEK_FILE_NAME)
            if (dekFile.exists() && dekFile.length() > (1 + IV_LENGTH + 16).toLong()) {
                val blob = dekFile.readBytes()
                if (blob.isNotEmpty() && blob[0] == FORMAT_VERSION_V2) {
                    val iv = blob.copyOfRange(1, 1 + IV_LENGTH)
                    val rawDek = synchronized(keystoreLock) {
                        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                        cipher.init(
                            Cipher.DECRYPT_MODE,
                            getOrCreateMasterKey(),
                            GCMParameterSpec(GCM_TAG_BITS, iv)
                        )
                        cipher.doFinal(blob, 1 + IV_LENGTH, blob.size - 1 - IV_LENGTH)
                    }
                    if (rawDek.size == DEK_BYTES_LEN) {
                        val spec = SecretKeySpec(rawDek, "AES")
                        rawDek.fill(0)
                        cachedDataKey = spec
                        return spec
                    }
                }
                throw IllegalStateException("Không mở khóa được DEK hiện có trong kho mã hoá.")
            }

            // Tạo mới DEK 256-bit ngẫu nhiên, bọc bằng KEK trong AndroidKeyStore và ghi nguyên tử
            val rawDek = ByteArray(DEK_BYTES_LEN)
            SecureRandom().nextBytes(rawDek)
            val wrapped = synchronized(keystoreLock) {
                encryptWithKeyAndVersion(getOrCreateMasterKey(), FORMAT_VERSION_V2, rawDek)
            }
            val tmp = File(dekFile.parentFile, "$DEK_FILE_NAME.tmp")
            tmp.writeBytes(wrapped)
            if (!tmp.renameTo(dekFile)) {
                tmp.copyTo(dekFile, overwrite = true)
                tmp.delete()
            }
            val spec = SecretKeySpec(rawDek, "AES")
            rawDek.fill(0)
            cachedDataKey = spec
            return spec
        }
    }

    private fun encryptWithKeyAndVersion(key: SecretKey, version: Byte, plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val headerLen = 1 + iv.size
        val out = ByteArray(headerLen + cipher.getOutputSize(plain.size))
        out[0] = version
        System.arraycopy(iv, 0, out, 1, iv.size)
        val ctLen = cipher.doFinal(plain, 0, plain.size, out, headerLen)
        val finalLen = headerLen + ctLen
        return if (finalLen == out.size) out else out.copyOf(finalLen)
    }

    private fun encryptBytesV2(context: Context, plain: ByteArray): ByteArray {
        return try {
            encryptWithKeyAndVersion(getOrCreateDataKey(context), FORMAT_VERSION_V2, plain)
        } catch (_: Exception) {
            // Dự phòng an toàn nếu không khởi tạo được DEK -> ghi theo chuẩn v1
            synchronized(keystoreLock) {
                encryptWithKeyAndVersion(getOrCreateMasterKey(), FORMAT_VERSION_V1, plain)
            }
        }
    }

    private fun decryptBytesWithVersion(blob: ByteArray, context: Context?): Pair<ByteArray, Byte>? {
        if (blob.size <= 1 + IV_LENGTH + 16) return null
        val version = blob[0]
        if (version != FORMAT_VERSION_V1 && version != FORMAT_VERSION_V2) return null
        val headerLen = 1 + IV_LENGTH
        val iv = blob.copyOfRange(1, headerLen)
        val ctLen = blob.size - headerLen
        return try {
            val plain = if (version == FORMAT_VERSION_V2) {
                val ctx = context ?: appContextCache ?: return null
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, getOrCreateDataKey(ctx), GCMParameterSpec(GCM_TAG_BITS, iv))
                cipher.doFinal(blob, headerLen, ctLen)
            } else {
                synchronized(keystoreLock) {
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
                    cipher.doFinal(blob, headerLen, ctLen)
                }
            }
            plain to version
        } catch (_: Exception) {
            null
        }
    }

    private fun migrateLegacyV1FileToV2(context: Context, file: File, plain: ByteArray) {
        val path = file.absolutePath
        if (!migratingPaths.add(path)) return
        vaultScope.launch {
            try {
                if (!file.exists()) return@launch
                val encrypted = encryptWithKeyAndVersion(getOrCreateDataKey(context), FORMAT_VERSION_V2, plain)
                val tmp = File(file.parentFile, "${file.name}.mig.tmp")
                tmp.writeBytes(encrypted)
                if (!tmp.renameTo(file)) {
                    tmp.copyTo(file, overwrite = true)
                    tmp.delete()
                }
                val base = file.name.removeSuffix(".enc")
                val dot = base.lastIndexOf('.')
                if (dot > 0) {
                    val cleanId = safeSegment(base.substring(0, dot))
                    val cleanExt = safeExt(base.substring(dot + 1))
                    val folder = file.parentFile?.name.orEmpty()
                    val cat = VaultCategory.fromFolder(folder)
                    entryIndex[indexKey(cleanId, cleanExt)] = VaultFileEntry(
                        file = file,
                        category = cat,
                        mediaId = cleanId,
                        ext = cleanExt,
                        sizeBytes = file.length()
                    )
                }
            } catch (_: Exception) {
            } finally {
                migratingPaths.remove(path)
            }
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
            val app = rememberContext(context)
            val cleanId = safeSegment(mediaId)
            val cleanExt = safeExt(ext)
            val dir = categoryDir(app, category)
            val target = File(dir, "$cleanId.$cleanExt.enc")
            val tmp = File(dir, "$cleanId.$cleanExt.enc.${System.nanoTime()}.tmp")
            val encrypted = encryptBytesV2(app, plainBytes)
            tmp.writeBytes(encrypted)
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            entryIndex[indexKey(cleanId, cleanExt)] = VaultFileEntry(
                file = target,
                category = category,
                mediaId = cleanId,
                ext = cleanExt,
                sizeBytes = target.length()
            )
            SharedMediaCloudSync.markMediaPresent(cleanId)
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
        val app = rememberContext(context)
        val cleanId = safeSegment(mediaId)
        val cleanExt = safeExt(ext)
        val key = indexKey(cleanId, cleanExt)
        entryIndex[key]?.let { cached ->
            if (cached.file.exists() && cached.file.length() > 0L) return cached
            entryIndex.remove(key)
        }
        val cats = if (categoryHint != null) {
            listOf(categoryHint) + VaultCategory.entries.filterNot { it == categoryHint }
        } else {
            VaultCategory.entries.toList()
        }
        for (cat in cats) {
            val candidate = File(categoryDir(app, cat), "$cleanId.$cleanExt.enc")
            if (candidate.exists() && candidate.length() > 0L) {
                val entry = VaultFileEntry(
                    file = candidate,
                    category = cat,
                    mediaId = cleanId,
                    ext = cleanExt,
                    sizeBytes = candidate.length()
                )
                entryIndex[key] = entry
                return entry
            }
        }
        return null
    }

    fun hasMedia(context: Context, mediaId: String, ext: String, categoryHint: VaultCategory? = null): Boolean =
        findEntry(context, mediaId, ext, categoryHint) != null

    fun readDecryptedBytes(file: File, context: Context? = null): ByteArray? {
        if (!file.exists() || file.length() <= 0L) return null
        val ctx = context?.applicationContext ?: appContextCache
        return try {
            val (plain, version) = decryptBytesWithVersion(file.readBytes(), ctx) ?: return null
            if (version == FORMAT_VERSION_V1 && ctx != null) {
                migrateLegacyV1FileToV2(ctx, file, plain)
            }
            plain
        } catch (_: Exception) {
            null
        }
    }

    fun readDecryptedFromVaultUri(context: Context, vaultUri: String): Pair<ByteArray, String>? {
        val app = rememberContext(context)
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
        val entry = findEntry(app, mediaId, ext, cat) ?: return null
        val plain = readDecryptedBytes(entry.file, app) ?: return null
        return plain to entry.ext
    }

    fun deleteById(context: Context, mediaId: String, ext: String) {
        val app = rememberContext(context)
        val cleanId = safeSegment(mediaId)
        val cleanExt = safeExt(ext)
        entryIndex.remove(indexKey(cleanId, cleanExt))
        VaultCategory.entries.forEach { cat ->
            try {
                val f = File(categoryDir(app, cat), "$cleanId.$cleanExt.enc")
                if (f.exists()) f.delete()
            } catch (_: Exception) {
            }
        }
    }

    fun listVaultEntries(context: Context): List<VaultFileEntry> {
        val app = rememberContext(context)
        val out = mutableListOf<VaultFileEntry>()
        VaultCategory.entries.forEach { cat ->
            val files = categoryDir(app, cat).listFiles().orEmpty()
            files.forEach { f ->
                if (!f.isFile || f.name.startsWith(".") || !f.name.endsWith(".enc")) return@forEach
                val base = f.name.removeSuffix(".enc")
                val dot = base.lastIndexOf('.')
                val mediaId = if (dot > 0) base.substring(0, dot) else base
                val ext = if (dot > 0 && dot < base.lastIndex) base.substring(dot + 1) else "jpg"
                val cleanId = safeSegment(mediaId)
                val cleanExt = safeExt(ext)
                val entry = VaultFileEntry(
                    file = f,
                    category = cat,
                    mediaId = cleanId,
                    ext = cleanExt,
                    sizeBytes = f.length()
                )
                entryIndex[indexKey(cleanId, cleanExt)] = entry
                out.add(entry)
            }
        }
        indexLoaded.set(true)
        return out
    }

    private fun dirSizeAndCount(dir: File): Pair<Long, Int> {
        if (!dir.exists()) return 0L to 0
        var bytes = 0L
        var count = 0
        dir.walkTopDown().forEach { f ->
            if (f.isFile && !f.name.startsWith(".")) {
                bytes += f.length()
                count++
            }
        }
        return bytes to count
    }

    fun computeStorageUsage(context: Context): StorageUsageInfo {
        val app = rememberContext(context)
        val (imgBytes, imgCnt) = dirSizeAndCount(categoryDir(app, VaultCategory.IMAGES))
        val (gifBytes, gifCnt) = dirSizeAndCount(categoryDir(app, VaultCategory.GIFS))
        val (stkBytes, stkCnt) = dirSizeAndCount(categoryDir(app, VaultCategory.STICKERS))
        val cDir = app.cacheDir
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
        val app = rememberContext(context)
        var deleted = 0
        categoryDir(app, category).listFiles()?.forEach { f ->
            if (f.isFile && !f.name.startsWith(".") && f.delete()) deleted++
        }
        entryIndex.entries.removeAll { it.value.category == category }
        return deleted
    }

    fun clearCache(context: Context): Long {
        val app = rememberContext(context)
        var freed = 0L
        val cDir = app.cacheDir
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

    override suspend fun fetch(): FetchResult? = decodeSemaphore.withPermit {
        val (bytes, ext) = LocalMediaVault.readDecryptedFromVaultUri(appContext, vaultUri) ?: return@withPermit null
        val reqW = (options.size.width as? Dimension.Pixels)?.px ?: 0
        val reqH = (options.size.height as? Dimension.Pixels)?.px ?: 0
        val reqMax = max(reqW, reqH)
        var isSampled = false

        // Chỉ chạy nhánh AnimatedImageDrawable khi byte header thực sự là GIF/WebP động;
        // ảnh tĩnh WebP 1600px đi thẳng BitmapFactory xuống mẫu để tiết kiệm CPU/RAM khi cuộn chat.
        val isActuallyAnimated = (ext == "gif" || ext == "webp") &&
            SharedMediaCloudSync.sniffIsAnimated(bytes)
        if (isActuallyAnimated && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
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
                return@withPermit DrawableResult(
                    drawable = drawable,
                    isSampled = isSampled,
                    dataSource = DataSource.DISK
                )
            }
        }

        val rawBitmap = if (reqMax > 0) {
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
        } ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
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
        } else {
            null
        } ?: return@withPermit null

        // Thu gọn thêm 1 bước nếu bitmap vẫn lớn hơn rõ rệt so với khung preview (VD 1200px -> 720px)
        val decodedMax = max(rawBitmap.width, rawBitmap.height)
        val finalBitmap = if (reqMax > 0 && decodedMax > (reqMax * 1.25f).roundToInt()) {
            val s = reqMax.toFloat() / decodedMax.toFloat()
            val scaled = Bitmap.createScaledBitmap(
                rawBitmap,
                (rawBitmap.width * s).roundToInt().coerceAtLeast(1),
                (rawBitmap.height * s).roundToInt().coerceAtLeast(1),
                true
            )
            if (scaled !== rawBitmap) rawBitmap.recycle()
            isSampled = true
            scaled
        } else {
            rawBitmap
        }

        DrawableResult(
            drawable = BitmapDrawable(options.context.resources, finalBitmap),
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

    companion object {
        // Giới hạn tối đa 3 tệp giải mã & decode đồng thời để tránh vọt RAM/GC khi mở phòng chat nhiều ảnh
        private val decodeSemaphore = Semaphore(3)
    }
}
