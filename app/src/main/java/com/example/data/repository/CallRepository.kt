package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.model.CallSdp
import com.example.data.model.CallSession
import com.example.data.model.UserProfile
import com.example.util.ChatLogic
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class RemoteIceCandidate(
    val id: String,
    val candidate: String,
    val sdpMid: String?,
    val sdpMLineIndex: Int?
)

class CallRepository(private val db: FirebaseFirestore) {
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

    fun observeIncomingCalls(myUid: String): Flow<List<CallSession>> = flow {
        val authedUid = requireUserId()
        require(myUid == authedUid) { "UID panggilan tidak cocok." }
        val path = "calls"
        emitAll(
            db.collection(path)
                .whereEqualTo("calleeUid", myUid)
                .snapshots()
                .map { snap ->
                    val now = System.currentTimeMillis()
                    snap.documents.mapNotNull { doc -> parseCallSession(doc) }
                        .filter { call ->
                            call.status == "ringing" &&
                                (call.createdAtMillis == 0L || now - call.createdAtMillis < 65_000L)
                        }
                        .sortedByDescending { it.createdAtMillis }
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

    fun observeCallSession(callId: String): Flow<CallSession?> = flow {
        val authedUid = requireUserId()
        val path = "calls/$callId"
        emitAll(
            db.collection("calls").document(callId)
                .snapshots()
                .map { snap -> if (snap.exists()) parseCallSession(snap) else null }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (unwrapped is FirebaseFirestoreException && auth.currentUser?.uid == authedUid) {
                        handleFirestoreError(unwrapped, OperationType.GET, path)
                    }
                    throw unwrapped
                }
        )
    }

    fun observeRemoteCandidates(
        callId: String,
        subcollection: String,
        filterField: String,
        myUid: String
    ): Flow<List<RemoteIceCandidate>> = flow {
        val authedUid = requireUserId()
        val path = "calls/$callId/$subcollection"
        emitAll(
            db.collection("calls").document(callId)
                .collection(subcollection)
                .whereEqualTo(filterField, myUid)
                .snapshots()
                .map { snap ->
                    snap.documentChanges
                        .filter { it.type == DocumentChange.Type.ADDED }
                        .mapNotNull { change ->
                            val data = change.document.data
                            val cand = data["candidate"] as? String ?: return@mapNotNull null
                            if (cand.isBlank()) return@mapNotNull null
                            RemoteIceCandidate(
                                id = change.document.id,
                                candidate = cand,
                                sdpMid = data["sdpMid"] as? String,
                                sdpMLineIndex = (data["sdpMLineIndex"] as? Number)?.toInt()
                            )
                        }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (unwrapped is CancellationException) throw unwrapped
                    if (unwrapped is FirebaseFirestoreException && auth.currentUser?.uid == authedUid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun createCallSession(
        callerProfile: UserProfile,
        calleeUid: String,
        calleeName: String,
        calleePhotoUrl: String?,
        chatId: String,
        offerSdp: String
    ): Result<CallSession> {
        val callId = "call_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val path = "calls/$callId"
        return try {
            val authedUid = requireUserId()
            require(offerSdp.isNotBlank() && offerSdp.length <= 20_000) {
                "Data sinyal panggilan tidak valid."
            }
            val cleanCallerName = ChatLogic.sanitizeDisplayName(callerProfile.name, "Penonton")
            val cleanCalleeName = ChatLogic.sanitizeDisplayName(calleeName, "Teman")
            val cleanCallerPhoto = ChatLogic.sanitizeAvatarPhotoUrl(callerProfile.photoUrl)
            val cleanCalleePhoto = ChatLogic.sanitizeAvatarPhotoUrl(calleePhotoUrl)

            val payload = buildMap<String, Any> {
                put("callerUid", authedUid)
                put("callerName", cleanCallerName)
                cleanCallerPhoto?.let { put("callerPhotoUrl", it) }
                put("calleeUid", calleeUid)
                put("calleeName", cleanCalleeName)
                cleanCalleePhoto?.let { put("calleePhotoUrl", it) }
                put("chatId", chatId)
                put("status", "ringing")
                put("offer", mapOf("type" to "offer", "sdp" to offerSdp))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            db.collection("calls").document(callId).set(payload).await()
            val now = System.currentTimeMillis()
            Result.success(
                CallSession(
                    id = callId,
                    callerUid = authedUid,
                    callerName = cleanCallerName,
                    callerPhotoUrl = cleanCallerPhoto,
                    calleeUid = calleeUid,
                    calleeName = cleanCalleeName,
                    calleePhotoUrl = cleanCalleePhoto,
                    chatId = chatId,
                    status = "ringing",
                    offer = CallSdp("offer", offerSdp),
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallAnswer(callId: String, answerSdp: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            require(answerSdp.isNotBlank() && answerSdp.length <= 20_000) {
                "Data jawaban panggilan tidak valid."
            }
            db.collection("calls").document(callId).update(
                mapOf(
                    "answer" to mapOf("type" to "answer", "sdp" to answerSdp),
                    "status" to "active",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallStatus(callId: String, terminalStatus: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            require(terminalStatus in setOf("ended", "declined", "missed")) {
                "Status panggilan tidak valid."
            }
            db.collection("calls").document(callId).update(
                mapOf(
                    "status" to terminalStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addIceCandidate(
        callId: String,
        subcollection: String,
        callerUid: String,
        calleeUid: String,
        candidate: String,
        sdpMid: String?,
        sdpMLineIndex: Int?
    ): Result<Unit> {
        val candidateId = "c_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "calls/$callId/$subcollection/$candidateId"
        return try {
            val uid = requireUserId()
            val payload = buildMap<String, Any> {
                put("uid", uid)
                put("callerUid", callerUid)
                put("calleeUid", calleeUid)
                put("candidate", candidate.take(2000))
                if (sdpMid != null) put("sdpMid", sdpMid.take(64))
                if (sdpMLineIndex != null && sdpMLineIndex in 0..32) put("sdpMLineIndex", sdpMLineIndex)
                put("createdAt", FieldValue.serverTimestamp())
            }
            db.collection("calls").document(callId)
                .collection(subcollection).document(candidateId)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseCallSession(doc: DocumentSnapshot): CallSession? {
        val data = doc.data ?: return null
        val offerMap = data["offer"] as? Map<String, Any?> ?: return null
        val offerSdp = offerMap["sdp"] as? String ?: return null
        val offerType = offerMap["type"] as? String ?: "offer"

        val answerMap = data["answer"] as? Map<String, Any?>
        val answer = if (answerMap != null) {
            val aSdp = answerMap["sdp"] as? String
            val aType = answerMap["type"] as? String ?: "answer"
            if (!aSdp.isNullOrBlank()) CallSdp(aType, aSdp) else null
        } else null

        val createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: 0L
        val updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: 0L

        return CallSession(
            id = doc.id,
            callerUid = (data["callerUid"] as? String).orEmpty(),
            callerName = (data["callerName"] as? String).orEmpty().ifBlank { "Penonton" },
            callerPhotoUrl = (data["callerPhotoUrl"] as? String)?.takeIf { it.isNotBlank() },
            calleeUid = (data["calleeUid"] as? String).orEmpty(),
            calleeName = (data["calleeName"] as? String).orEmpty().ifBlank { "Teman" },
            calleePhotoUrl = (data["calleePhotoUrl"] as? String)?.takeIf { it.isNotBlank() },
            chatId = (data["chatId"] as? String).orEmpty(),
            status = (data["status"] as? String).orEmpty().ifBlank { "ended" },
            offer = CallSdp(offerType, offerSdp),
            answer = answer,
            createdAtMillis = createdAt,
            updatedAtMillis = updatedAt
        )
    }
}
