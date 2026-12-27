package com.google.samples.latte.data

import kotlinx.serialization.Serializable

data class StickerItem(
    val code: String,
    val emoji: String,
    val label: String,
    val bgHex: Long,
    val imageUrl: String = "",
    val pack: String = "Cảm xúc"
)

data class GifSample(
    val id: String,
    val title: String,
    val url: String,
    val category: String = "Cộng đồng",
    val previewUrl: String = url
)

@Serializable
data class CustomSavedSticker(
    val id: String,
    val label: String,
    val imageUrl: String,
    val createdAtMs: Long = 0L
)

object MediaCatalog {
    val stickerPackCategories = listOf(
        "Tất cả",
        "Vui nhộn",
        "Âm nhạc",
        "Yêu thương",
        "Phản ứng"
    )

    val googleExpressiveStickers = listOf(
        // Âm nhạc & Chill
        StickerItem("vibe_chill", "🎧", "Đang phiêu", 0xFFD3E3FD, pack = "Âm nhạc"),
        StickerItem("vibe_music", "🎵", "Nhạc hay", 0xFFE3F2FD, pack = "Âm nhạc"),
        StickerItem("vibe_party", "🪩", "Quẩy lên", 0xFFE8DEF8, pack = "Âm nhạc"),
        StickerItem("vibe_coffee", "☕", "Chill sáng", 0xFFD7CCC8, pack = "Âm nhạc"),
        StickerItem("vibe_sleep", "🌙", "Nhạc đêm", 0xFFC5CAE9, pack = "Âm nhạc"),
        StickerItem("vibe_mic", "🎤", "Hát theo", 0xFFF3E5F5, pack = "Âm nhạc"),
        StickerItem("vibe_guitar", "🎸", "Acoustic", 0xFFFFE0B2, pack = "Âm nhạc"),
        StickerItem("vibe_rain", "🌧️", "Mưa chill", 0xFFCFD8DC, pack = "Âm nhạc"),

        // Yêu thương
        StickerItem("vibe_love", "💖", "Thả tim", 0xFFF8D7DA, pack = "Yêu thương"),
        StickerItem("vibe_hug", "🫂", "Ôm cái", 0xFFFFE4EC, pack = "Yêu thương"),
        StickerItem("vibe_kiss", "😘", "Chụt chụt", 0xFFFCE4EC, pack = "Yêu thương"),
        StickerItem("vibe_blush", "🥰", "Thương quá", 0xFFFFCDD2, pack = "Yêu thương"),
        StickerItem("vibe_rose", "🌹", "Tặng hoa", 0xFFFFEBEE, pack = "Yêu thương"),
        StickerItem("vibe_star", "✨", "Tuyệt đỉnh", 0xFFFFF9C4, pack = "Yêu thương"),
        StickerItem("vibe_miss", "🥺", "Nhớ cậu", 0xFFE1BEE7, pack = "Yêu thương"),
        StickerItem("vibe_goodnight", "😴", "Ngủ ngon", 0xFFD1C4E9, pack = "Yêu thương"),

        // Vui nhộn
        StickerItem("fun_laugh", "🤣", "Cười xỉu", 0xFFFFF3E0, pack = "Vui nhộn"),
        StickerItem("fun_clown", "🤡", "Tới công chuyện", 0xFFFFECB3, pack = "Vui nhộn"),
        StickerItem("fun_cool", "😎", "Quá ngầu", 0xFFE0F7FA, pack = "Vui nhộn"),
        StickerItem("fun_chef", "🤌", "Hết nước chấm", 0xFFF1F8E9, pack = "Vui nhộn"),
        StickerItem("fun_tea", "🧋", "Trà sữa ko", 0xFFEFEBE9, pack = "Vui nhộn"),
        StickerItem("fun_cat", "😹", "Haha mèo", 0xFFFFF8E1, pack = "Vui nhộn"),
        StickerItem("fun_mindblown", "🤯", "Xỉu ngang", 0xFFFFCCBC, pack = "Vui nhộn"),
        StickerItem("fun_fire", "🔥", "Nhạc cháy", 0xFFFFE0B2, pack = "Vui nhộn"),

        // Phản ứng nhanh
        StickerItem("react_hi", "👋", "Chào bạn", 0xFFE8F5E9, pack = "Phản ứng"),
        StickerItem("react_ok", "👌", "Okela", 0xFFC8E6C9, pack = "Phản ứng"),
        StickerItem("react_cry", "🥹", "Cảm động", 0xFFC8E6C9, pack = "Phản ứng"),
        StickerItem("react_sob", "😭", "Hu hu", 0xFFBBDEFB, pack = "Phản ứng"),
        StickerItem("react_angry", "😤", "Dỗi rồi", 0xFFFFCDD2, pack = "Phản ứng"),
        StickerItem("react_sus", "🤨", "Hả gì vậy", 0xFFECEFF1, pack = "Phản ứng"),
        StickerItem("react_clap", "👏", "Quá đỉnh", 0xFFDCEDC8, pack = "Phản ứng"),
        StickerItem("react_thanks", "🙏", "Cảm ơn nha", 0xFFF0F4C3, pack = "Phản ứng")
    )

    // Sticker / Emoji động 512px (chuẩn GIF động qua Unicode codepoint công khai)
    private fun animatedEmojiGif(id: String, codepoint: String, title: String) = GifSample(
        id = "anim_$id",
        title = title,
        url = "https://fonts.gstatic.com/s/e/notoemoji/latest/$codepoint/512.gif",
        category = "Emoji động"
    )

    val animatedEmojiPack = listOf(
        animatedEmojiGif("heart", "2764_fe0f", "Tim đập"),
        animatedEmojiGif("fire", "1f525", "Cháy hết mình"),
        animatedEmojiGif("laugh", "1f602", "Cười ra nước mắt"),
        animatedEmojiGif("rofl", "1f923", "Cười lăn lộn"),
        animatedEmojiGif("love_eyes", "1f60d", "Mê mẩn"),
        animatedEmojiGif("hearts", "1f970", "Yêu thương"),
        animatedEmojiGif("plead", "1f97a", "Năn nỉ"),
        animatedEmojiGif("cry", "1f62d", "Khóc ròng"),
        animatedEmojiGif("wave", "1f44b", "Chào nhé"),
        animatedEmojiGif("clap", "1f44f", "Vỗ tay"),
        animatedEmojiGif("party", "1f973", "Ăn mừng"),
        animatedEmojiGif("confetti", "1f389", "Chúc mừng"),
        animatedEmojiGif("cool", "1f60e", "Ngầu lòi"),
        animatedEmojiGif("mindblown", "1f92f", "Bùng nổ"),
        animatedEmojiGif("think", "1f914", "Suy nghĩ"),
        animatedEmojiGif("sleep", "1f634", "Ngủ ngon"),
        animatedEmojiGif("sparkles", "2728", "Lấp lánh"),
        animatedEmojiGif("music", "1f3b5", "Nốt nhạc"),
        animatedEmojiGif("cat_love", "1f63b", "Mèo thả tim"),
        animatedEmojiGif("ghost", "1f47b", "Hù nè"),
        animatedEmojiGif("thumbs_up", "1f44d", "Chuẩn luôn"),
        animatedEmojiGif("kiss", "1f618", "Hôn gió"),
        animatedEmojiGif("angry", "1f621", "Giận lắm"),
        animatedEmojiGif("shrug", "1f937", "Chịu thua")
    )

    // Các GIF động mẫu dùng sẵn không cần API key (Unicode Noto Animated Emoji 512px)
    val trendingGifs = listOf(
        GifSample(
            id = "gif_music_cat",
            title = "Mèo thả tim cực yêu",
            url = "https://fonts.gstatic.com/s/e/notoemoji/latest/1f63b/512.gif",
            category = "Yêu thương"
        ),
        GifSample(
            id = "gif_music_notes",
            title = "Đang phiêu cùng nhạc",
            url = "https://fonts.gstatic.com/s/e/notoemoji/latest/1f3b5/512.gif",
            category = "Âm nhạc"
        ),
        GifSample(
            id = "gif_hello_wave",
            title = "Xin chào làm quen",
            url = "https://fonts.gstatic.com/s/e/notoemoji/latest/1f44b/512.gif",
            category = "Chào hỏi"
        ),
        GifSample(
            id = "gif_dance_party",
            title = "Quẩy hết mình",
            url = "https://fonts.gstatic.com/s/e/notoemoji/latest/1f973/512.gif",
            category = "Vui nhộn"
        ),
        GifSample(
            id = "gif_heart_love",
            title = "Yêu thích bài này",
            url = "https://fonts.gstatic.com/s/e/notoemoji/latest/2764_fe0f/512.gif",
            category = "Yêu thương"
        ),
        GifSample(
            id = "gif_sleep_chill",
            title = "Chill đêm khuya",
            url = "https://fonts.gstatic.com/s/e/notoemoji/latest/1f634/512.gif",
            category = "Chill"
        )
    )

    val vibeCategories = listOf(
        "Tất cả",
        "Đang chờ người lạ",
        "Chill đêm khuya",
        "Lofi học bài",
        "Indie Việt",
        "V-Pop",
        "US-UK",
        "Acoustic"
    )

    val sampleVideoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4"
}
