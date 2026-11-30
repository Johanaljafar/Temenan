package com.example.util

import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ChatLogic {
    const val MAIN_STAGE_CHAT_ID = "panggung-utama"
    const val STAGE_PRESENCE_TTL_MS = 75_000L
    const val STAGE_PRESENCE_HEARTBEAT_MS = 30_000L
    const val TYPING_TTL_MS = 6_000L
    const val TYPING_THROTTLE_MS = 2_200L
    const val MAX_FILE_BYTES = 10 * 1024 * 1024L
    const val MAX_FIRESTORE_CHUNKED_FILE_BYTES = 5 * 1024 * 1024L
    const val INLINE_FIRESTORE_FILE_BYTES = 550 * 1024
    const val FILE_CHUNK_RAW_BYTES = 450 * 1024
    const val MAX_FILE_CHUNKS = 16

    private const val PIN_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val secureRandom = SecureRandom()
    private val pinRegex = Regex("^[A-Z0-9]{8}$")
    private val idRegex = Regex("^[a-zA-Z0-9_\\-]+$")

    fun generateFriendPin(): String {
        val sb = StringBuilder(8)
        repeat(8) {
            sb.append(PIN_ALPHABET[secureRandom.nextInt(PIN_ALPHABET.length)])
        }
        return sb.toString()
    }

    fun normalizePin(input: String): String {
        return input.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "")
    }

    fun isValidPin(pin: String): Boolean = pinRegex.matches(pin)

    fun isValidFirestoreId(id: String): Boolean = id.length in 1..128 && idRegex.matches(id)

    fun getPrivateChatId(uidA: String, uidB: String): String {
        return listOf(uidA, uidB).sorted().joinToString("_")
    }

    fun sanitizeDisplayName(raw: String, fallback: String = "Penonton"): String {
        val trimmed = raw.trim()
        return if (trimmed.isEmpty()) fallback else trimmed.take(60)
    }

    fun sanitizeStatusText(raw: String): String {
        return raw.trim().take(140)
    }

    fun sanitizeAvatarPhotoUrl(url: String?): String? {
        val clean = url?.trim().orEmpty()
        if (clean.isEmpty()) return null
        if (clean.length > 150_000) return null
        if (clean.startsWith("https://") && clean.length <= 2000) return clean
        if (clean.startsWith("data:image/jpeg;base64,") ||
            clean.startsWith("data:image/png;base64,") ||
            clean.startsWith("data:image/webp;base64,")
        ) {
            return clean
        }
        return null
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.2f MB", mb)
    }

    fun formatMessageClock(millis: Long): String {
        if (millis <= 0L) return ""
        val fmt = SimpleDateFormat("HH:mm", Locale("id", "ID"))
        return fmt.format(Date(millis))
    }

    fun formatRelativeTimeId(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (millis <= 0L) return "Baru saja"
        val diffSec = ((nowMillis - millis) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 45L -> "Baru saja"
            diffSec < 3600L -> "${diffSec / 60L} menit lalu"
            diffSec < 86_400L -> "${diffSec / 3600L} jam lalu"
            diffSec < 7 * 86_400L -> "${diffSec / 86_400L} hari lalu"
            else -> SimpleDateFormat("d MMM", Locale("id", "ID")).format(Date(millis))
        }
    }

    fun formatDurationSec(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}
