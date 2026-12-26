package com.google.samples.latte.data

data class StickerItem(
    val code: String,
    val emoji: String,
    val label: String,
    val bgHex: Long
)

data class GifSample(
    val id: String,
    val title: String,
    val url: String
)

object MediaCatalog {
    val googleExpressiveStickers = listOf(
        StickerItem("vibe_chill", "🎧", "Đang phiêu", 0xFFD3E3FD),
        StickerItem("vibe_love", "💖", "Thả tim", 0xFFF8D7DA),
        StickerItem("vibe_fire", "🔥", "Nhạc cháy", 0xFFFFE0B2),
        StickerItem("vibe_party", "🪩", "Quẩy lên", 0xFFE8DEF8),
        StickerItem("vibe_coffee", "☕", "Chill sáng", 0xFFD7CCC8),
        StickerItem("vibe_cry", "🥹", "Cảm động", 0xFFC8E6C9),
        StickerItem("vibe_sleep", "🌙", "Nhạc đêm", 0xFFC5CAE9),
        StickerItem("vibe_star", "✨", "Tuyệt đỉnh", 0xFFFFF9C4)
    )

    val trendingGifs = listOf(
        GifSample(
            id = "gif_music_cat",
            title = "Mèo nghe nhạc gật gù",
            url = "https://media.giphy.com/media/GeimqsH0TLDt4tScGw/giphy.gif"
        ),
        GifSample(
            id = "gif_headphones_vibe",
            title = "Đeo tai nghe chill",
            url = "https://media.giphy.com/media/tqfS3mgQU28ko/giphy.gif"
        ),
        GifSample(
            id = "gif_hello_wave",
            title = "Xin chào làm quen",
            url = "https://media.giphy.com/media/xT9IgG50Fb7Mi0prBC/giphy.gif"
        ),
        GifSample(
            id = "gif_dance_party",
            title = "Nhảy cùng điệu nhạc",
            url = "https://media.giphy.com/media/blSTtZehjAZ8I/giphy.gif"
        ),
        GifSample(
            id = "gif_heart_love",
            title = "Yêu thích bài này",
            url = "https://media.giphy.com/media/M90mJvfWfd5mbUuULX/giphy.gif"
        ),
        GifSample(
            id = "gif_rain_lofi",
            title = "Đêm mưa Lofi",
            url = "https://media.giphy.com/media/67ThRZlYBvibtdF9JH/giphy.gif"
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
