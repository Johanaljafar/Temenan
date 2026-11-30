package com.example.util

enum class StageEmojiCategory(val key: String, val label: String) {
    ALL("all", "Semua"),
    STAGE("stage", "Panggung"),
    REACTION("reaction", "Reaksi"),
    BACKSTAGE("backstage", "Backstage")
}

data class StageEmoji(
    val id: String,
    val emoji: String,
    val label: String,
    val category: StageEmojiCategory
)

object StageEmojis {
    val all: List<StageEmoji> = listOf(
        StageEmoji("masks", "\uD83C\uDFAD", "Topeng Teater", StageEmojiCategory.STAGE),
        StageEmoji("mic", "\uD83C\uDFA4", "Mikrofon", StageEmojiCategory.STAGE),
        StageEmoji("clapper", "\uD83C\uDFAC", "Papan Adegan", StageEmojiCategory.STAGE),
        StageEmoji("spotlight", "\uD83D\uDD26", "Lampu Sorot", StageEmojiCategory.STAGE),
        StageEmoji("ticket", "\uD83C\uDFAB", "Tiket Masuk", StageEmojiCategory.STAGE),
        StageEmoji("circus", "\uD83C\uDFAA", "Tenda Panggung", StageEmojiCategory.STAGE),
        StageEmoji("music", "\uD83C\uDFB5", "Musik Latar", StageEmojiCategory.STAGE),
        StageEmoji("star", "\uD83C\uDF1F", "Bintang Utama", StageEmojiCategory.STAGE),
        StageEmoji("clap", "\uD83D\uDC4F", "Tepuk Tangan", StageEmojiCategory.REACTION),
        StageEmoji("fire", "\uD83D\uDD25", "Pecah Banget", StageEmojiCategory.REACTION),
        StageEmoji("heart", "\u2764\uFE0F", "Suka", StageEmojiCategory.REACTION),
        StageEmoji("laugh", "\uD83D\uDE02", "Ngakak", StageEmojiCategory.REACTION),
        StageEmoji("wow", "\uD83E\uDD29", "Terpukau", StageEmojiCategory.REACTION),
        StageEmoji("tears", "\uD83E\uDD79", "Terharu", StageEmojiCategory.REACTION),
        StageEmoji("mindblown", "\uD83E\uDD2F", "Plot Twist", StageEmojiCategory.REACTION),
        StageEmoji("hundred", "\uD83D\uDCAF", "Sempurna", StageEmojiCategory.REACTION),
        StageEmoji("script", "\uD83D\uDCDC", "Naskah", StageEmojiCategory.BACKSTAGE),
        StageEmoji("coffee", "\u2615", "Ngopi Latihan", StageEmojiCategory.BACKSTAGE),
        StageEmoji("camera", "\uD83D\uDCF8", "Dokumentasi", StageEmojiCategory.BACKSTAGE),
        StageEmoji("headset", "\uD83C\uDFA7", "Kru Audio", StageEmojiCategory.BACKSTAGE),
        StageEmoji("clock", "\u23F0", "Siap Tampil", StageEmojiCategory.BACKSTAGE),
        StageEmoji("sparkles", "\u2728", "Tata Cahaya", StageEmojiCategory.BACKSTAGE),
        StageEmoji("bowtie", "\uD83C\uDF80", "Kostum", StageEmojiCategory.BACKSTAGE),
        StageEmoji("rose", "\uD83C\uDF39", "Encore", StageEmojiCategory.BACKSTAGE)
    )
}
