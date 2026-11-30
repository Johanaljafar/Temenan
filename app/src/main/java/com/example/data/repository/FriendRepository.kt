package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.model.FriendContact
import com.example.data.model.FriendLink
import com.example.data.model.FriendRequest
import com.example.data.model.UserProfile
import com.example.util.ChatLogic
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

sealed interface AddFriendOutcome {
    data class RequestSent(val toPin: String) : AddFriendOutcome
    data class AutoAccepted(val friendName: String) : AddFriendOutcome
}

class FriendRepository(private val db: FirebaseFirestore) {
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

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeFriends(uid: String): Flow<List<FriendContact>> = flow {
        val authedUid = requireUserId()
        require(uid == authedUid) { "Akses teman hanya untuk pemilik akun." }
        val friendsPath = "users/$uid/friends"

        emitAll(
            db.collection("users").document(uid).collection("friends")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FriendLink::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.uid.isNotBlank() }
                }
                .flatMapLatest { links ->
                    if (links.isEmpty()) {
                        flowOf(emptyList())
                    } else {
                        val profileFlows = links.map { link ->
                            db.collection("users").document(link.uid)
                                .snapshots()
                                .map { doc ->
                                    val profile = if (doc.exists()) {
                                        doc.toObject(
                                            UserProfile::class.java,
                                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                        )
                                    } else null
                                    if (profile != null) {
                                        FriendContact(
                                            profile = profile,
                                            addedAtMillis = link.addedAt?.toDate()?.time ?: 0L
                                        )
                                    } else null
                                }
                                .catch { err ->
                                    val unwrapped = unwrapFirestoreError(err)
                                    if (unwrapped is CancellationException) throw unwrapped
                                    emit(null)
                                }
                        }
                        combine(profileFlows) { contacts ->
                            contacts.filterNotNull()
                                .sortedWith(
                                    compareByDescending<FriendContact> { it.profile.online }
                                        .thenBy { it.profile.name.lowercase() }
                                )
                        }
                    }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (unwrapped is FirebaseFirestoreException && auth.currentUser?.uid == authedUid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, friendsPath)
                    }
                    throw unwrapped
                }
        )
    }

    fun observeIncomingRequests(uid: String): Flow<List<FriendRequest>> = flow {
        val authedUid = requireUserId()
        require(uid == authedUid) { "UID tidak cocok." }
        val path = "friendRequests"
        emitAll(
            db.collection(path)
                .whereEqualTo("toUid", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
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

    fun observeOutgoingRequests(uid: String): Flow<List<FriendRequest>> = flow {
        val authedUid = requireUserId()
        require(uid == authedUid) { "UID tidak cocok." }
        val path = "friendRequests"
        emitAll(
            db.collection(path)
                .whereEqualTo("fromUid", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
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

    suspend fun sendFriendRequestByPin(
        myProfile: UserProfile,
        rawPin: String
    ): Result<AddFriendOutcome> {
        val pin = ChatLogic.normalizePin(rawPin)
        var opPath = "pins/$pin"
        return try {
            val authedUid = requireUserId()
            require(ChatLogic.isValidPin(pin)) {
                "PIN harus terdiri dari 8 karakter huruf/angka."
            }

            val pinSnap = db.collection("pins").document(pin).get().await()
            if (!pinSnap.exists()) {
                return Result.failure(IllegalArgumentException("Pengguna dengan PIN $pin tidak ditemukan."))
            }
            val targetUid = pinSnap.getString("uid").orEmpty()
            if (targetUid.isBlank()) {
                return Result.failure(IllegalStateException("Data PIN tidak valid."))
            }
            if (targetUid == authedUid) {
                return Result.failure(IllegalArgumentException("Ini adalah PIN Anda sendiri."))
            }

            opPath = "users/$authedUid/friends/$targetUid"
            val existingFriend = db.collection("users").document(authedUid)
                .collection("friends").document(targetUid).get().await()
            if (existingFriend.exists()) {
                return Result.failure(IllegalStateException("Pengguna ini sudah ada di daftar kontak Anda."))
            }

            // Check if reverse friend request already exists -> auto-accept atomically
            val reverseReqId = "${targetUid}_${authedUid}"
            opPath = "friendRequests/$reverseReqId"
            val reverseSnap = db.collection("friendRequests").document(reverseReqId).get().await()
            if (reverseSnap.exists()) {
                val reverseReq = reverseSnap.toObject(
                    FriendRequest::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val batch = db.batch()
                batch.set(
                    db.collection("users").document(authedUid).collection("friends").document(targetUid),
                    mapOf("uid" to targetUid, "addedAt" to FieldValue.serverTimestamp())
                )
                batch.set(
                    db.collection("users").document(targetUid).collection("friends").document(authedUid),
                    mapOf("uid" to authedUid, "addedAt" to FieldValue.serverTimestamp())
                )
                batch.delete(db.collection("friendRequests").document(reverseReqId))
                batch.commit().await()
                return Result.success(
                    AddFriendOutcome.AutoAccepted(reverseReq?.fromName?.ifBlank { "Teman" } ?: "Teman")
                )
            }

            val forwardReqId = "${authedUid}_${targetUid}"
            opPath = "friendRequests/$forwardReqId"
            val forwardSnap = db.collection("friendRequests").document(forwardReqId).get().await()
            if (forwardSnap.exists()) {
                return Result.failure(IllegalStateException("Permintaan pertemanan sudah dikirim sebelumnya."))
            }

            val cleanName = ChatLogic.sanitizeDisplayName(myProfile.name, "Penonton")
            val cleanStatus = ChatLogic.sanitizeStatusText(myProfile.status)
            val cleanPhoto = ChatLogic.sanitizeAvatarPhotoUrl(myProfile.photoUrl)
            val payload = buildMap<String, Any> {
                put("fromUid", authedUid)
                put("toUid", targetUid)
                put("fromName", cleanName)
                put("fromStatus", cleanStatus)
                cleanPhoto?.let { put("fromPhotoUrl", it) }
                put("toPin", pin)
                put("createdAt", FieldValue.serverTimestamp())
            }
            db.collection("friendRequests").document(forwardReqId).set(payload).await()
            Result.success(AddFriendOutcome.RequestSent(pin))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, opPath)
            Result.failure(e)
        }
    }

    suspend fun acceptFriendRequest(request: FriendRequest): Result<Unit> {
        val path = "friendRequests/${request.id}"
        return try {
            val myUid = requireUserId()
            require(request.id.isNotBlank() && request.toUid == myUid && request.fromUid.isNotBlank()) {
                "Permintaan pertemanan tidak valid."
            }
            val batch = db.batch()
            batch.set(
                db.collection("users").document(myUid).collection("friends").document(request.fromUid),
                mapOf("uid" to request.fromUid, "addedAt" to FieldValue.serverTimestamp())
            )
            batch.set(
                db.collection("users").document(request.fromUid).collection("friends").document(myUid),
                mapOf("uid" to myUid, "addedAt" to FieldValue.serverTimestamp())
            )
            batch.delete(db.collection("friendRequests").document(request.id))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun declineOrCancelRequest(requestId: String): Result<Unit> {
        val path = "friendRequests/$requestId"
        return try {
            requireUserId()
            require(requestId.isNotBlank()) { "ID permintaan tidak valid." }
            db.collection("friendRequests").document(requestId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
