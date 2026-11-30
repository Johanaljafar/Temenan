package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.model.BlockedUser
import com.example.data.model.UserProfile
import com.example.util.ChatLogic
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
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

class UserRepository(private val db: FirebaseFirestore) {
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

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        val currentUid = requireUserId()
        require(uid.isNotBlank() && ChatLogic.isValidFirestoreId(uid)) { "UID tidak valid." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (unwrapped is FirebaseFirestoreException && auth.currentUser?.uid == currentUid) {
                        handleFirestoreError(unwrapped, OperationType.GET, path)
                    }
                    throw unwrapped
                }
        )
    }

    fun observeBlockedUsers(uid: String): Flow<List<BlockedUser>> = flow {
        val currentUid = requireUserId()
        require(uid == currentUid) { "Akses daftar blokir hanya untuk pemilik akun." }
        val path = "users/$uid/blocked"
        emitAll(
            db.collection("users").document(uid).collection("blocked")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BlockedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (unwrapped is FirebaseFirestoreException && auth.currentUser?.uid == currentUid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, path)
                    }
                    throw unwrapped
                }
        )
    }

    suspend fun ensureUserProfileAndPin(user: FirebaseUser): Result<UserProfile> {
        val uid = user.uid
        val userPath = "users/$uid"
        return try {
            val userRef = db.collection("users").document(uid)
            val privateRef = userRef.collection("private").document("info")
            val existingSnap = userRef.get().await()

            val emailClean = (user.email ?: "").trim().take(200)
            val fallbackName = ChatLogic.sanitizeDisplayName(
                user.displayName ?: emailClean.substringBefore("@").ifBlank { "Penonton" }
            )
            val fallbackPhoto = ChatLogic.sanitizeAvatarPhotoUrl(user.photoUrl?.toString())

            if (!existingSnap.exists()) {
                val pinCode = claimUniquePin(uid)
                val profileMap = buildMap<String, Any> {
                    put("uid", uid)
                    put("name", fallbackName)
                    put("status", "Siap naik panggung \uD83C\uDFAD")
                    put("pin", pinCode)
                    fallbackPhoto?.let { put("photoUrl", it) }
                    put("online", true)
                    put("lastSeen", FieldValue.serverTimestamp())
                    put("createdAt", FieldValue.serverTimestamp())
                }
                val privateMap = mapOf(
                    "uid" to uid,
                    "email" to emailClean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val batch = db.batch()
                batch.set(userRef, profileMap)
                batch.set(privateRef, privateMap)
                batch.commit().await()
            } else {
                val existing = existingSnap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existing != null && existing.pin.isNullOrBlank()) {
                    val newPin = claimUniquePin(uid)
                    userRef.update(
                        mapOf(
                            "pin" to newPin,
                            "lastSeen" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                userRef.update(
                    mapOf(
                        "online" to true,
                        "lastSeen" to FieldValue.serverTimestamp()
                    )
                ).await()

                val privSnap = privateRef.get().await()
                if (!privSnap.exists()) {
                    privateRef.set(
                        mapOf(
                            "uid" to uid,
                            "email" to emailClean,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            val finalSnap = userRef.get().await()
            val finalProfile = finalSnap.toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: UserProfile(uid = uid, name = fallbackName, online = true)
            Result.success(finalProfile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    private suspend fun claimUniquePin(uid: String): String {
        repeat(12) {
            val candidate = ChatLogic.generateFriendPin()
            val pinRef = db.collection("pins").document(candidate)
            val created = db.runTransaction { tx ->
                val snap = tx.get(pinRef)
                if (snap.exists()) {
                    false
                } else {
                    tx.set(
                        pinRef,
                        mapOf(
                            "uid" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    true
                }
            }.await()
            if (created) return candidate
        }
        throw IllegalStateException("Gagal membuat PIN unik. Silakan coba lagi.")
    }

    suspend fun setOnlineStatus(uid: String, online: Boolean): Result<Unit> {
        val path = "users/$uid"
        return try {
            val currentUid = auth.currentUser?.uid ?: return Result.success(Unit)
            if (currentUid != uid) return Result.success(Unit)
            db.collection("users").document(uid).update(
                mapOf(
                    "online" to online,
                    "lastSeen" to FieldValue.serverTimestamp()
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

    suspend fun updateProfileInfo(name: String, status: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid"
        return try {
            val authedUid = requireUserId()
            val cleanName = name.trim()
            require(cleanName.length in 1..60) { "Nama tampilan harus 1 sampai 60 karakter." }
            val cleanStatus = ChatLogic.sanitizeStatusText(status)
            db.collection("users").document(authedUid).update(
                mapOf(
                    "name" to cleanName,
                    "status" to cleanStatus,
                    "lastSeen" to FieldValue.serverTimestamp()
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

    suspend fun updateQuickStatus(status: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid"
        return try {
            val authedUid = requireUserId()
            val cleanStatus = ChatLogic.sanitizeStatusText(status)
            db.collection("users").document(authedUid).update(
                mapOf(
                    "status" to cleanStatus,
                    "lastSeen" to FieldValue.serverTimestamp()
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

    suspend fun updateAvatar(photoDataUriOrEmpty: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid"
        return try {
            val authedUid = requireUserId()
            val sanitized = if (photoDataUriOrEmpty.isBlank()) {
                ""
            } else {
                ChatLogic.sanitizeAvatarPhotoUrl(photoDataUriOrEmpty)
                    ?: throw IllegalArgumentException("Format foto profil tidak valid.")
            }
            db.collection("users").document(authedUid).update(
                mapOf(
                    "photoUrl" to sanitized,
                    "lastSeen" to FieldValue.serverTimestamp()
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

    suspend fun blockUser(targetUid: String, targetName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/blocked/$targetUid"
        return try {
            val authedUid = requireUserId()
            require(targetUid != authedUid && ChatLogic.isValidFirestoreId(targetUid)) {
                "ID pengguna target tidak valid."
            }
            val cleanName = ChatLogic.sanitizeDisplayName(targetName, "Pengguna")
            db.collection("users").document(authedUid)
                .collection("blocked").document(targetUid)
                .set(
                    mapOf(
                        "uid" to targetUid,
                        "blockedName" to cleanName,
                        "blockedAt" to FieldValue.serverTimestamp()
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

    suspend fun unblockUser(targetUid: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/blocked/$targetUid"
        return try {
            val authedUid = requireUserId()
            db.collection("users").document(authedUid)
                .collection("blocked").document(targetUid)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertFcmToken(token: String): Result<Unit> {
        val cleanToken = token.trim()
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/private/fcm"
        return try {
            val authedUid = requireUserId()
            require(cleanToken.length in 10..4096) { "Token FCM tidak valid." }
            db.collection("users").document(authedUid)
                .collection("private").document("fcm")
                .set(
                    mapOf(
                        "uid" to authedUid,
                        "token" to cleanToken,
                        "platform" to "android",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearFcmToken(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "users/$uid/private/fcm"
        return try {
            db.collection("users").document(uid)
                .collection("private").document("fcm")
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountAndData(pin: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid"
        return try {
            val currentUser = auth.currentUser
                ?: throw IllegalStateException("Pengguna tidak terautentikasi.")
            val authedUid = currentUser.uid
            val userRef = db.collection("users").document(authedUid)

            val friendsSnap = userRef.collection("friends").get().await()
            val blockedSnap = userRef.collection("blocked").get().await()
            val incomingReqSnap = db.collection("friendRequests")
                .whereEqualTo("toUid", authedUid).get().await()
            val outgoingReqSnap = db.collection("friendRequests")
                .whereEqualTo("fromUid", authedUid).get().await()
            val publicPostsSnap = db.collection("statusPosts")
                .whereEqualTo("visibility", "public").get().await()

            val refsToDelete = buildList {
                friendsSnap.documents.forEach { add(it.reference) }
                blockedSnap.documents.forEach { add(it.reference) }
                incomingReqSnap.documents.forEach { add(it.reference) }
                outgoingReqSnap.documents.forEach { add(it.reference) }
                publicPostsSnap.documents
                    .filter { it.getString("uid") == authedUid }
                    .forEach { add(it.reference) }
                add(userRef.collection("private").document("info"))
                add(userRef.collection("private").document("fcm"))
                add(
                    db.collection("chats").document(ChatLogic.MAIN_STAGE_CHAT_ID)
                        .collection("presence").document(authedUid)
                )
                if (!pin.isNullOrBlank() && ChatLogic.isValidPin(pin)) {
                    add(db.collection("pins").document(pin))
                }
                add(userRef)
            }

            refsToDelete.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }

            currentUser.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
