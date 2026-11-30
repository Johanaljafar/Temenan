package com.example.service

import android.util.Log
import com.example.data.repository.PreferencesRepository
import com.example.data.repository.UserRepository
import com.example.notification.TheaterNotificationHelper
import com.example.util.ChatLogic
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class TheaterMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (token.isBlank()) return
        val currentUser = Firebase.auth.currentUser ?: return
        serviceScope.launch {
            val enabled = runCatching {
                PreferencesRepository(applicationContext).privatePushEnabledFlow.first()
            }.getOrDefault(true)
            if (!enabled) return@launch

            UserRepository(applicationContext).upsertFcmToken(token).onFailure { err ->
                Log.w("TheaterFCM", "Failed to save refreshed FCM token for ${currentUser.uid}: ${err.message}")
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val myUid = Firebase.auth.currentUser?.uid
        val senderUid = data["senderUid"]?.takeIf { it.isNotBlank() }

        if (!myUid.isNullOrBlank() && senderUid == myUid) return

        val rawChatId = data["chatId"]?.takeIf { it.isNotBlank() }
        if (rawChatId == ChatLogic.MAIN_STAGE_CHAT_ID) return

        val resolvedChatId = rawChatId ?: if (!myUid.isNullOrBlank() && !senderUid.isNullOrBlank()) {
            ChatLogic.getPrivateChatId(myUid, senderUid)
        } else {
            return
        }

        val senderName = data["senderName"]?.takeIf { it.isNotBlank() }
            ?: remoteMessage.notification?.title?.takeIf { it.isNotBlank() }
            ?: "Teman Theater"

        val messageType = data["messageType"] ?: data["type"]
        val previewBody = data["body"]?.takeIf { it.isNotBlank() }
            ?: remoteMessage.notification?.body?.takeIf { it.isNotBlank() }
            ?: when (messageType) {
                "image" -> "\uD83D\uDCF7 Mengirim foto"
                "audio" -> "\uD83C\uDF99\uFE0F Mengirim pesan suara"
                "file" -> "\uD83D\uDCCE Mengirim lampiran file"
                else -> "Mengirim pesan baru"
            }

        serviceScope.launch {
            TheaterNotificationHelper.showPrivateMessageNotification(
                context = applicationContext,
                chatId = resolvedChatId,
                senderUid = senderUid,
                senderName = senderName,
                previewBody = previewBody
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
