package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.model.StatusPost
import com.example.data.model.UserProfile
import com.example.util.ChatLogic
import com.example.util.ParsedVideoEmbed
import com.google.firebase.Firebase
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
import java.util.UUID

class StatusRepository(private val db: FirebaseFirestore) {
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

    fun observePublicPosts(): Flow<List<StatusPost>> = flow {
        val authedUid = requireUserId()
        val path = "statusPosts"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(StatusPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun createStatusPost(
        profile: UserProfile,
        rawText: String,
        videoEmbed: ParsedVideoEmbed?
    ): Result<Unit> {
        val postId = "st_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val path = "statusPosts/$postId"
        return try {
            val uid = requireUserId()
            val text = rawText.trim().take(600)
            require(text.isNotEmpty() || videoEmbed != null) {
                "Tulis teks status atau tempel tautan video terlebih dahulu."
            }
            val authorName = ChatLogic.sanitizeDisplayName(profile.name, "Penonton")
            val authorPhoto = ChatLogic.sanitizeAvatarPhotoUrl(profile.photoUrl)

            val payload = buildMap<String, Any> {
                put("uid", uid)
                put("authorName", authorName)
                authorPhoto?.let { put("authorPhotoUrl", it) }
                put("text", text)
                if (videoEmbed != null) {
                    put("videoUrl", videoEmbed.canonicalUrl)
                    put("videoPlatform", videoEmbed.platform.key)
                    put("videoId", videoEmbed.videoId)
                    put("videoKind", videoEmbed.kind)
                }
                put("visibility", "public")
                put("createdAt", FieldValue.serverTimestamp())
            }

            db.collection("statusPosts").document(postId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStatusPost(postId: String): Result<Unit> {
        val path = "statusPosts/$postId"
        return try {
            requireUserId()
            require(postId.isNotBlank()) { "ID status tidak valid." }
            db.collection("statusPosts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
