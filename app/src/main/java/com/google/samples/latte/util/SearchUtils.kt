package com.google.samples.latte.util

import java.text.Normalizer
import java.util.Locale

object SearchUtils {
    private val diacriticsRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val usernameRegex = Regex("^[a-z0-9_]{3,24}$")
    private val mentionRegex = Regex("(?<![a-zA-Z0-9_])@([a-zA-Z0-9_]{3,24})")

    fun normalizeForSearch(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return diacriticsRegex.replace(decomposed, "")
            .replace('đ', 'd')
            .replace('Đ', 'd')
            .lowercase(Locale.ROOT)
            .trim()
    }

    fun matchesQuery(text: String, query: String): Boolean {
        val cleanQuery = normalizeForSearch(query).removePrefix("@")
        if (cleanQuery.isBlank()) return true
        if (text.isBlank()) return false
        return normalizeForSearch(text).contains(cleanQuery)
    }

    /**
     * Chuẩn hoá username để lưu làm khoá Firebase RTDB an toàn (chỉ a-z, 0-9, _).
     */
    fun normalizeUsername(raw: String): String {
        return raw.trim()
            .removePrefix("@")
            .lowercase(Locale.ROOT)
    }

    /**
     * Kiểm tra hợp lệ username. Trả về chuỗi thông báo lỗi tiếng Việt, hoặc null nếu hợp lệ.
     */
    fun validateUsername(raw: String): String? {
        val u = normalizeUsername(raw)
        return when {
            u.isBlank() -> "Vui lòng nhập username"
            u.length < 3 -> "Username phải có ít nhất 3 ký tự"
            u.length > 24 -> "Username tối đa 24 ký tự"
            !usernameRegex.matches(u) -> "Chỉ dùng chữ thường (a-z), số (0-9) và dấu gạch dưới (_)"
            else -> null
        }
    }

    fun sanitizeUsernameInput(raw: String): String {
        val noAt = raw.removePrefix("@")
        val normalized = normalizeForSearch(noAt)
        val filtered = buildString {
            for (ch in normalized) {
                if (ch in 'a'..'z' || ch in '0'..'9' || ch == '_') {
                    append(ch)
                } else if (ch == ' ' || ch == '-' || ch == '.') {
                    if (isNotEmpty() && last() != '_') append('_')
                }
            }
        }
        return filtered.take(24)
    }

    fun suggestUsernameFromName(displayName: String, fallbackSeed: String = "user"): String {
        val base = sanitizeUsernameInput(displayName)
            .ifBlank { sanitizeUsernameInput(fallbackSeed.substringBefore("@")) }
            .ifBlank { "latte_user" }
            .trim('_')
        val padded = if (base.length < 3) "${base}_01" else base
        return padded.take(24)
    }

    /**
     * Tách danh sách username (chữ thường, không trùng) được nhắc đến bằng @username trong văn bản.
     */
    fun extractMentionedUsernames(text: String): List<String> {
        if (text.isBlank() || !text.contains('@')) return emptyList()
        return mentionRegex.findAll(text)
            .map { it.groupValues[1].lowercase(Locale.ROOT) }
            .distinct()
            .toList()
    }
}
