package com.example.util

import android.net.Uri

enum class VideoPlatform(val key: String, val label: String) {
    YOUTUBE("youtube", "YouTube"),
    TIKTOK("tiktok", "TikTok"),
    INSTAGRAM("instagram", "Instagram")
}

data class ParsedVideoEmbed(
    val platform: VideoPlatform,
    val videoId: String,
    val kind: String,
    val canonicalUrl: String,
    val embedUrl: String,
    val thumbnailUrl: String? = null
)

sealed interface VideoParseResult {
    data object Empty : VideoParseResult
    data class Valid(val embed: ParsedVideoEmbed) : VideoParseResult
    data class Invalid(val errorMessage: String) : VideoParseResult
}

object VideoEmbedParser {
    private val validIdRegex = Regex("^[a-zA-Z0-9_\\-]{1,64}$")
    private val urlExtractRegex = Regex("https?://[^\\s<>\"'\\])]+", RegexOption.IGNORE_CASE)

    fun extractFirstHttpUrl(text: String): String? {
        return urlExtractRegex.find(text)?.value?.trimEnd('.', ',', '!', '?', ';', ':')
    }

    fun parseVideoUrl(rawUrl: String): VideoParseResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return VideoParseResult.Empty

        val normalized = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }

        val uri = try {
            Uri.parse(normalized)
        } catch (_: Exception) {
            return VideoParseResult.Invalid("Tautan video tidak valid.")
        }

        val host = uri.host?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: ""
        val segments = uri.pathSegments.orEmpty().filter { it.isNotBlank() }

        // YouTube
        if (host == "youtu.be" || host == "youtube.com" || host == "youtube-nocookie.com") {
            var videoId: String? = null
            var kind = "video"

            when {
                host == "youtu.be" && segments.isNotEmpty() -> {
                    videoId = segments[0]
                }
                segments.getOrNull(0) == "shorts" && segments.size >= 2 -> {
                    videoId = segments[1]
                    kind = "shorts"
                }
                segments.getOrNull(0) == "embed" && segments.size >= 2 -> {
                    videoId = segments[1]
                }
                segments.getOrNull(0) == "live" && segments.size >= 2 -> {
                    videoId = segments[1]
                }
                else -> {
                    videoId = uri.getQueryParameter("v")
                }
            }

            if (videoId.isNullOrBlank() || !validIdRegex.matches(videoId)) {
                return VideoParseResult.Invalid("Tautan YouTube belum memiliki ID video yang valid.")
            }

            val canonicalUrl = if (kind == "shorts") {
                "https://www.youtube.com/shorts/$videoId"
            } else {
                "https://www.youtube.com/watch?v=$videoId"
            }
            val embedUrl =
                "https://www.youtube-nocookie.com/embed/$videoId?autoplay=1&mute=1&playsinline=1&rel=0"
            val thumbUrl = "https://img.youtube.com/vi/$videoId/hqdefault.jpg"

            return VideoParseResult.Valid(
                ParsedVideoEmbed(
                    platform = VideoPlatform.YOUTUBE,
                    videoId = videoId,
                    kind = kind,
                    canonicalUrl = canonicalUrl,
                    embedUrl = embedUrl,
                    thumbnailUrl = thumbUrl
                )
            )
        }

        // TikTok short links
        if (host == "vt.tiktok.com" || host == "vm.tiktok.com") {
            return VideoParseResult.Invalid(
                "Tautan pendek TikTok (vt.tiktok.com) tidak menyertakan ID video. Buka di TikTok lalu salin tautan lengkap (tiktok.com/@akun/video/...)."
            )
        }

        // TikTok full links
        if (host == "tiktok.com") {
            val videoIdx = segments.indexOf("video")
            val candidateId = if (videoIdx >= 0 && videoIdx + 1 < segments.size) {
                segments[videoIdx + 1]
            } else if (segments.getOrNull(0) == "embed" && segments.getOrNull(1) == "v2" && segments.size >= 3) {
                segments[2]
            } else {
                null
            }

            if (candidateId.isNullOrBlank() || !validIdRegex.matches(candidateId)) {
                return VideoParseResult.Invalid("Gunakan tautan video TikTok lengkap (tiktok.com/@user/video/ID).")
            }

            return VideoParseResult.Valid(
                ParsedVideoEmbed(
                    platform = VideoPlatform.TIKTOK,
                    videoId = candidateId,
                    kind = "video",
                    canonicalUrl = "https://www.tiktok.com/@tiktok/video/$candidateId",
                    embedUrl = "https://www.tiktok.com/embed/v2/$candidateId?autoplay=1"
                )
            )
        }

        // Instagram
        if (host == "instagram.com") {
            val first = segments.getOrNull(0)?.lowercase()
            val second = segments.getOrNull(1)
            val isReelOrPost = (first == "reel" || first == "reels" || first == "p" || first == "tv")
            if (!isReelOrPost || second.isNullOrBlank() || !validIdRegex.matches(second)) {
                return VideoParseResult.Invalid("Gunakan tautan Instagram Reel atau Post (instagram.com/reel/... atau /p/...).")
            }

            val kind = if (first == "p") "post" else "reel"
            val pathSegment = if (first == "p") "p" else "reel"
            val canonicalUrl = "https://www.instagram.com/$pathSegment/$second/"
            val embedUrl = "https://www.instagram.com/$pathSegment/$second/embed/"

            return VideoParseResult.Valid(
                ParsedVideoEmbed(
                    platform = VideoPlatform.INSTAGRAM,
                    videoId = second,
                    kind = kind,
                    canonicalUrl = canonicalUrl,
                    embedUrl = embedUrl
                )
            )
        }

        return VideoParseResult.Invalid("Hanya tautan video YouTube, TikTok, atau Instagram yang didukung.")
    }

    fun buildEmbedUrl(platformKey: String?, videoId: String?, kind: String?): String? {
        if (platformKey.isNullOrBlank() || videoId.isNullOrBlank()) return null
        return when (platformKey) {
            "youtube" -> "https://www.youtube-nocookie.com/embed/$videoId?autoplay=1&mute=1&playsinline=1&rel=0"
            "tiktok" -> "https://www.tiktok.com/embed/v2/$videoId?autoplay=1"
            "instagram" -> {
                val seg = if (kind == "post") "p" else "reel"
                "https://www.instagram.com/$seg/$videoId/embed/"
            }
            else -> null
        }
    }

    fun buildThumbnailUrl(platformKey: String?, videoId: String?): String? {
        if (platformKey == "youtube" && !videoId.isNullOrBlank()) {
            return "https://img.youtube.com/vi/$videoId/hqdefault.jpg"
        }
        return null
    }
}
