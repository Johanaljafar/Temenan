package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val name: String = "",
    val status: String = "",
    val pin: String? = null,
    val photoUrl: String? = null,
    val online: Boolean = false,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendLink(
    @DocumentId val docId: String = "",
    val uid: String = "",
    @ServerTimestamp val addedAt: Timestamp? = null
)

data class FriendContact(
    val profile: UserProfile,
    val addedAtMillis: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val fromName: String = "",
    val fromStatus: String = "",
    val fromPhotoUrl: String? = null,
    val toPin: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val uid: String = "",
    val senderName: String = "",
    val type: String = "text",
    val text: String? = null,
    val image: String? = null,
    val fileName: String? = null,
    val fileMime: String? = null,
    val fileSize: Long? = null,
    val fileUrl: String? = null,
    val fileData: String? = null,
    val fileId: String? = null,
    val fileChunkCount: Int? = null,
    val audioData: String? = null,
    val audioDurationSec: Int? = null,
    val read: Boolean? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StageAttendee(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val name: String = "",
    val status: String = "",
    val photoUrl: String? = null,
    val online: Boolean = false,
    @ServerTimestamp val lastActiveAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TypingStatus(
    @DocumentId val docId: String = "",
    val uid: String = "",
    @get:PropertyName("isTyping")
    @PropertyName("isTyping")
    val typing: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val uid: String = "",
    val blockedName: String = "",
    @ServerTimestamp val blockedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StatusPost(
    @DocumentId val id: String = "",
    val uid: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String? = null,
    val text: String = "",
    val videoUrl: String? = null,
    val videoPlatform: String? = null,
    val videoId: String? = null,
    val videoKind: String? = null,
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class CallSdp(
    val type: String = "offer",
    val sdp: String = ""
)

data class CallSession(
    val id: String = "",
    val callerUid: String = "",
    val callerName: String = "",
    val callerPhotoUrl: String? = null,
    val calleeUid: String = "",
    val calleeName: String = "",
    val calleePhotoUrl: String? = null,
    val chatId: String = "",
    val status: String = "ended",
    val offer: CallSdp = CallSdp(),
    val answer: CallSdp? = null,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

enum class ReportReason(val key: String, val label: String) {
    SPAM("spam", "Spam atau promosi berulang"),
    HARASSMENT("harassment", "Pelecehan atau perundungan"),
    INAPPROPRIATE("inappropriate", "Konten tidak pantas / SARA"),
    OTHER("other", "Pelanggaran lainnya")
}

enum class StageSoundOption(val key: String, val label: String, val description: String) {
    BELL("bell", "Bel Panggung", "Nada dering teater klasik dua ketukan"),
    CLAPPER("clapper", "Ketukan Clapper", "Ketukan cepat seperti papan adegan"),
    GONG("gong", "Gong Pembuka", "Gema hangat lembut khas pembukaan"),
    OFF("off", "Senyap", "Matikan seluruh suara notifikasi panggung");

    companion object {
        fun fromKey(raw: String?): StageSoundOption {
            return entries.firstOrNull { it.key == raw } ?: BELL
        }
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
