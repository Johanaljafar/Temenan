package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.model.ChatMessage
import com.example.data.model.ReportReason
import com.example.data.model.StageAttendee
import com.example.data.model.TypingStatus
import com.example.data.model.UserProfile
import com.example.util.ChatLogic
import com.example.util.FileTransferHelper
import com.example.util.PickedFilePayload
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class ChatRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    }

    fun observeMessages(chatId: String): Flow<List<ChatMessage>> = flow {
        val authedUid = requireUserId()
        require(chatId.isNotBlank()) { "Chat ID tidak boleh kosong." }
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(150)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (unwrapped is FirebaseFirestoreException && auth.currentUser?.uid == authedUid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, path)
                    }
                    throw unwrapped
                }
        )
    }

    fun observeTypingStatus(chatId: String, otherUid: String): Flow<TypingStatus?> = flow {
        val authedUid = requireUserId()
        if (chatId == ChatLogic.MAIN_STAGE_CHAT_ID || otherUid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "chats/$chatId/typing/$otherUid"
        emitAll(
            db.collection("chats").document(chatId)
                .collection("typing").document(otherUid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(TypingStatus::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (unwrapped is CancellationException) throw unwrapped
                    if (unwrapped is FirebaseFirestoreException && auth.currentUser?.uid == authedUid) {
                        handleFirestoreError(unwrapped, OperationType.GET, path)
                    }
                    emit(null)
                }
        )
    }

    fun observeStageAttendees(): Flow<List<StageAttendee>> = flow {
        val authedUid = requireUserId()
        val path = "chats/${ChatLogic.MAIN_STAGE_CHAT_ID}/presence"
        emitAll(
            db.collection("chats").document(ChatLogic.MAIN_STAGE_CHAT_ID)
                .collection("presence")
                .whereEqualTo("online", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StageAttendee::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (unwrapped is FirebaseFirestoreException && auth.currentUser?.uid == authedUid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, path)
                    }
                    throw unwrapped
                }
        )
    }

    suspend fun upsertStagePresence(profile: UserProfile, online: Boolean): Result<Unit> {
        val uid = profile.uid.ifBlank { auth.currentUser?.uid ?: "unauthenticated" }
        val path = "chats/${ChatLogic.MAIN_STAGE_CHAT_ID}/presence/$uid"
        return try {
            val authedUid = requireUserId()
            val cleanName = ChatLogic.sanitizeDisplayName(profile.name, "Penonton")
            val cleanStatus = ChatLogic.sanitizeStatusText(profile.status)
            val cleanPhoto = ChatLogic.sanitizeAvatarPhotoUrl(profile.photoUrl)
            val payload = buildMap<String, Any> {
                put("uid", authedUid)
                put("name", cleanName)
                put("status", cleanStatus)
                cleanPhoto?.let { put("photoUrl", it) }
                put("online", online)
                put("lastActiveAt", FieldValue.serverTimestamp())
            }
            db.collection("chats").document(ChatLogic.MAIN_STAGE_CHAT_ID)
                .collection("presence").document(authedUid)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeStagePresence(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "chats/${ChatLogic.MAIN_STAGE_CHAT_ID}/presence/$uid"
        return try {
            db.collection("chats").document(ChatLogic.MAIN_STAGE_CHAT_ID)
                .collection("presence").document(uid)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun setTypingStatus(chatId: String, isTyping: Boolean): Result<Unit> {
        if (chatId == ChatLogic.MAIN_STAGE_CHAT_ID) return Result.success(Unit)
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "chats/$chatId/typing/$uid"
        return try {
            db.collection("chats").document(chatId)
                .collection("typing").document(uid)
                .set(
                    mapOf(
                        "uid" to uid,
                        "isTyping" to isTyping,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun sendTextMessage(chatId: String, profile: UserProfile, rawText: String): Result<Unit> {
        val path = "chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            val text = rawText.trim()
            require(text.length in 1..2000) { "Pesan harus 1 sampai 2000 karakter." }
            val senderName = ChatLogic.sanitizeDisplayName(profile.name, "Penonton")
            val payload = buildMap<String, Any> {
                put("uid", uid)
                put("senderName", senderName)
                put("type", "text")
                put("text", text)
                if (chatId != ChatLogic.MAIN_STAGE_CHAT_ID) put("read", false)
                put("createdAt", FieldValue.serverTimestamp())
            }
            db.collection("chats").document(chatId).collection("messages")
                .document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendImageMessage(chatId: String, profile: UserProfile, imageDataUri: String): Result<Unit> {
        val path = "chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            require(imageDataUri.length in 1..450_000) { "Ukuran foto melebihi batas Firestore." }
            val senderName = ChatLogic.sanitizeDisplayName(profile.name, "Penonton")
            val payload = buildMap<String, Any> {
                put("uid", uid)
                put("senderName", senderName)
                put("type", "image")
                put("image", imageDataUri)
                if (chatId != ChatLogic.MAIN_STAGE_CHAT_ID) put("read", false)
                put("createdAt", FieldValue.serverTimestamp())
            }
            db.collection("chats").document(chatId).collection("messages")
                .document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendAudioMessage(
        chatId: String,
        profile: UserProfile,
        audioDataUri: String,
        durationSec: Int
    ): Result<Unit> {
        val path = "chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            require(audioDataUri.length in 1..450_000) { "Ukuran rekaman suara terlalu besar." }
            require(durationSec in 0..120) { "Durasi rekaman suara tidak valid." }
            val senderName = ChatLogic.sanitizeDisplayName(profile.name, "Penonton")
            val payload = buildMap<String, Any> {
                put("uid", uid)
                put("senderName", senderName)
                put("type", "audio")
                put("audioData", audioDataUri)
                put("audioDurationSec", durationSec)
                if (chatId != ChatLogic.MAIN_STAGE_CHAT_ID) put("read", false)
                put("createdAt", FieldValue.serverTimestamp())
            }
            db.collection("chats").document(chatId).collection("messages")
                .document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendFileMessage(
        chatId: String,
        profile: UserProfile,
        file: PickedFilePayload
    ): Result<Unit> {
        var path = "chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            val senderName = ChatLogic.sanitizeDisplayName(profile.name, "Penonton")
            val payload = buildMap<String, Any> {
                put("uid", uid)
                put("senderName", senderName)
                put("type", "file")
                put("fileName", file.fileName)
                put("fileMime", file.fileMime)
                put("fileSize", file.fileSize)
                if (chatId != ChatLogic.MAIN_STAGE_CHAT_ID) put("read", false)
                put("createdAt", FieldValue.serverTimestamp())

                if (file.bytes.size <= ChatLogic.INLINE_FIRESTORE_FILE_BYTES) {
                    val dataUri = FileTransferHelper.encodeInlineFileDataUri(file.bytes, file.fileMime)
                    require(dataUri.length <= 800_000) { "Ukuran file terlalu besar." }
                    put("fileData", dataUri)
                } else {
                    val chunks = FileTransferHelper.splitBytesToBase64Chunks(file.bytes)
                    require(chunks.size in 1..ChatLogic.MAX_FILE_CHUNKS) {
                        "File melebihi batas maksimum potongan Firestore."
                    }
                    val fileId = "f_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                    path = "chats/$chatId/fileChunks"
                    val batch = db.batch()
                    chunks.forEachIndexed { idx, chunkB64 ->
                        val chunkDocId = "${fileId}_$idx"
                        val chunkRef = db.collection("chats").document(chatId)
                            .collection("fileChunks").document(chunkDocId)
                        batch.set(
                            chunkRef,
                            mapOf(
                                "uid" to uid,
                                "fileId" to fileId,
                                "chunkIndex" to idx,
                                "totalChunks" to chunks.size,
                                "data" to chunkB64,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    batch.commit().await()
                    put("fileId", fileId)
                    put("fileChunkCount", chunks.size)
                }
            }

            path = "chats/$chatId/messages"
            db.collection("chats").document(chatId).collection("messages")
                .document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun downloadFileBytes(chatId: String, message: ChatMessage): Result<ByteArray> {
        var path = "chats/$chatId/messages/${message.id}"
        return try {
            requireUserId()
            val inline = message.fileData
            if (!inline.isNullOrBlank()) {
                return Result.success(FileTransferHelper.decodeBase64DataOrRaw(inline))
            }

            val fileId = message.fileId
            val chunkCount = message.fileChunkCount ?: 0
            if (!fileId.isNullOrBlank() && chunkCount > 0) {
                val out = ByteArrayOutputStream()
                for (idx in 0 until chunkCount) {
                    val chunkDocId = "${fileId}_$idx"
                    path = "chats/$chatId/fileChunks/$chunkDocId"
                    val snap = db.collection("chats").document(chatId)
                        .collection("fileChunks").document(chunkDocId)
                        .get().await()
                    val chunkB64 = snap.getString("data")
                        ?: error("Potongan file #$idx tidak ditemukan.")
                    out.write(FileTransferHelper.decodeBase64DataOrRaw(chunkB64))
                }
                return Result.success(out.toByteArray())
            }

            val remoteUrl = message.fileUrl
            if (!remoteUrl.isNullOrBlank() && remoteUrl.startsWith("https://")) {
                val downloaded = withContext(Dispatchers.IO) {
                    val conn = (URL(remoteUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 12_000
                        readTimeout = 20_000
                    }
                    try {
                        conn.inputStream.use { it.readBytes() }
                    } finally {
                        conn.disconnect()
                    }
                }
                return Result.success(downloaded)
            }

            error("Data lampiran tidak tersedia.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun markMessagesAsRead(chatId: String, messages: List<ChatMessage>): Result<Unit> {
        if (chatId == ChatLogic.MAIN_STAGE_CHAT_ID) return Result.success(Unit)
        val path = "chats/$chatId/messages"
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            val unread = messages.filter { it.id.isNotBlank() && it.uid != uid && it.read != true }
            if (unread.isEmpty()) return Result.success(Unit)

            unread.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { msg ->
                    val ref = db.collection("chats").document(chatId)
                        .collection("messages").document(msg.id)
                    batch.update(ref, mapOf("read" to true))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitContentReport(
        reportedUid: String,
        chatId: String,
        messageId: String,
        reason: ReportReason,
        details: String
    ): Result<Unit> {
        val reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "reports/$reportId"
        return try {
            val reporterUid = requireUserId()
            require(reportedUid != reporterUid) { "Anda tidak dapat melaporkan diri sendiri." }
            val cleanDetails = details.trim().take(500)
            require(reason != ReportReason.OTHER || cleanDetails.isNotEmpty()) {
                "Harap isi keterangan tambahan untuk alasan lainnya."
            }
            db.collection("reports").document(reportId).set(
                mapOf(
                    "reporterUid" to reporterUid,
                    "reportedUid" to reportedUid,
                    "chatId" to chatId,
                    "messageId" to messageId,
                    "reason" to reason.key,
                    "details" to cleanDetails,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
