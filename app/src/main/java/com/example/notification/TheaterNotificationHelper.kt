package com.example.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.repository.PreferencesRepository
import com.example.util.ChatLogic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

data class NotificationChatTarget(
    val chatId: String,
    val partnerUid: String?
)

object ActiveChatTracker {
    @Volatile
    var activeChatId: String? = null
}

object NotificationDeepLinkRouter {
    private val _pendingTarget = MutableStateFlow<NotificationChatTarget?>(null)
    val pendingTarget: StateFlow<NotificationChatTarget?> = _pendingTarget.asStateFlow()

    fun emitFromIntent(intent: Intent?) {
        if (intent == null) return
        val chatId = intent.getStringExtra(TheaterNotificationHelper.EXTRA_CHAT_ID)
            ?.takeIf { it.isNotBlank() } ?: return
        val partnerUid = intent.getStringExtra(TheaterNotificationHelper.EXTRA_PARTNER_UID)
            ?.takeIf { it.isNotBlank() }
        _pendingTarget.value = NotificationChatTarget(chatId = chatId, partnerUid = partnerUid)
        intent.removeExtra(TheaterNotificationHelper.EXTRA_CHAT_ID)
        intent.removeExtra(TheaterNotificationHelper.EXTRA_PARTNER_UID)
    }

    fun clear() {
        _pendingTarget.value = null
    }
}

object TheaterNotificationHelper {
    const val EXTRA_CHAT_ID = "extra_chat_id"
    const val EXTRA_PARTNER_UID = "extra_partner_uid"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channelId = context.getString(R.string.notification_channel_private_id)
        val channelName = context.getString(R.string.notification_channel_private_name)
        val channelDesc = context.getString(R.string.notification_channel_private_desc)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (manager.getNotificationChannel(channelId) != null) return

        val channel = NotificationChannel(
            channelId,
            channelName,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = channelDesc
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    suspend fun showPrivateMessageNotification(
        context: Context,
        chatId: String,
        senderUid: String?,
        senderName: String,
        previewBody: String
    ) {
        if (chatId.isBlank() || chatId == ChatLogic.MAIN_STAGE_CHAT_ID) return
        if (ActiveChatTracker.activeChatId == chatId) return
        if (!hasNotificationPermission(context)) return

        val enabled = runCatching {
            PreferencesRepository(context).privatePushEnabledFlow.first()
        }.getOrDefault(true)
        if (!enabled) return

        ensureChannel(context)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CHAT_ID, chatId)
            if (!senderUid.isNullOrBlank()) {
                putExtra(EXTRA_PARTNER_UID, senderUid)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            chatId.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = context.getString(R.string.notification_channel_private_id)
        val safeTitle = senderName.trim().ifBlank { "Pesan Pribadi" }
        val safeBody = previewBody.trim().ifBlank { "Mengirim pesan baru" }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_theater)
            .setColor(ContextCompat.getColor(context, R.color.notification_indigo))
            .setContentTitle(safeTitle)
            .setContentText(safeBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(safeBody))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(chatId.hashCode(), notification)
        }
    }
}
