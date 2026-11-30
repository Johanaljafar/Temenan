package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.model.ChatMessage
import com.example.data.model.ReportReason
import com.example.data.model.StageAttendee
import com.example.data.model.StageSoundOption
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.ChatRepository
import com.example.notification.ActiveChatTracker
import com.example.util.ChatLogic
import com.example.util.FileTransferHelper
import com.example.util.ImageCompressor
import com.example.util.StageSoundPlayer
import com.example.util.VoiceNotePlayer
import com.example.util.VoiceNoteRecorder
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatViewModel(
    application: Application,
    private val uid: String
) : AndroidViewModel(application) {

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        application.getString(R.string.firestore_database_id)
    )
    private val chatRepository = ChatRepository(db)

    private val voiceRecorder = VoiceNoteRecorder(application)
    private val voicePlayer = VoiceNotePlayer(application)

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    private val _activePartnerUid = MutableStateFlow<String?>(null)

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _isRecordingVoice = MutableStateFlow(false)
    val isRecordingVoice: StateFlow<Boolean> = _isRecordingVoice.asStateFlow()

    private val _recordingSeconds = MutableStateFlow(0)
    val recordingSeconds: StateFlow<Int> = _recordingSeconds.asStateFlow()

    private val _playingAudioId = MutableStateFlow<String?>(null)
    val playingAudioId: StateFlow<String?> = _playingAudioId.asStateFlow()

    private val _isAudioPlaying = MutableStateFlow(false)
    val isAudioPlaying: StateFlow<Boolean> = _isAudioPlaying.asStateFlow()

    private val _downloadingFileMessageId = MutableStateFlow<String?>(null)
    val downloadingFileMessageId: StateFlow<String?> = _downloadingFileMessageId.asStateFlow()

    private val _chatNotice = MutableStateFlow<String?>(null)
    val chatNotice: StateFlow<String?> = _chatNotice.asStateFlow()

    private var heartbeatJob: Job? = null
    private var recordTimerJob: Job? = null
    private var lastTypingSentMs: Long = 0L
    private var lastTypingState: Boolean = false
    private var typingResetJob: Job? = null
    private var initializedChatSoundForId: String? = null
    private var lastSeenMessageCount: Int = 0

    @OptIn(ExperimentalCoroutinesApi::class)
    val messagesState: StateFlow<UiState<List<ChatMessage>>> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                chatRepository.observeMessages(chatId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { err ->
                        val root = unwrapFirestoreError(err)
                        emit(UiState.Error(root.localizedMessage ?: "Gagal memuat pesan obrolan."))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val partnerTyping: StateFlow<Boolean> = _activeChatId
        .flatMapLatest { chatId ->
            val partnerUid = _activePartnerUid.value
            if (chatId.isNullOrBlank() || chatId == ChatLogic.MAIN_STAGE_CHAT_ID || partnerUid.isNullOrBlank()) {
                flowOf(false)
            } else {
                chatRepository.observeTypingStatus(chatId, partnerUid)
                    .map { status ->
                        if (status == null || !status.typing) {
                            false
                        } else {
                            val updatedMs = status.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                            System.currentTimeMillis() - updatedMs < ChatLogic.TYPING_TTL_MS
                        }
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    @OptIn(ExperimentalCoroutinesApi::class)
    val stageAttendees: StateFlow<List<StageAttendee>> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId != ChatLogic.MAIN_STAGE_CHAT_ID) {
                flowOf(emptyList())
            } else {
                chatRepository.observeStageAttendees()
                    .map { list ->
                        val now = System.currentTimeMillis()
                        list.filter { attendee ->
                            val activeMs = attendee.lastActiveAt?.toDate()?.time ?: now
                            attendee.online && (now - activeMs < ChatLogic.STAGE_PRESENCE_TTL_MS)
                        }.sortedWith(
                            compareByDescending<StageAttendee> { it.uid == uid }
                                .thenBy { it.name.lowercase() }
                        )
                    }
                    .catch { emit(emptyList()) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun openChat(chatId: String, partnerUid: String?, currentProfile: UserProfile?) {
        if (_activeChatId.value == chatId) return
        stopAudioPlayback()
        _activePartnerUid.value = partnerUid
        _activeChatId.value = chatId
        ActiveChatTracker.activeChatId = chatId
        initializedChatSoundForId = null
        lastSeenMessageCount = 0

        heartbeatJob?.cancel()
        if (chatId == ChatLogic.MAIN_STAGE_CHAT_ID && currentProfile != null) {
            heartbeatJob = viewModelScope.launch {
                while (true) {
                    chatRepository.upsertStagePresence(currentProfile, online = true)
                    delay(ChatLogic.STAGE_PRESENCE_HEARTBEAT_MS)
                }
            }
        }
    }

    fun leaveChat() {
        val currentId = _activeChatId.value
        heartbeatJob?.cancel()
        heartbeatJob = null
        stopAudioPlayback()
        if (_isRecordingVoice.value) {
            cancelVoiceRecording()
        }
        if (currentId != null && currentId != ChatLogic.MAIN_STAGE_CHAT_ID) {
            viewModelScope.launch {
                chatRepository.setTypingStatus(currentId, false)
            }
        }
        if (currentId == ChatLogic.MAIN_STAGE_CHAT_ID) {
            viewModelScope.launch {
                chatRepository.removeStagePresence()
            }
        }
        if (ActiveChatTracker.activeChatId == currentId) {
            ActiveChatTracker.activeChatId = null
        }
        _activeChatId.value = null
        _activePartnerUid.value = null
    }

    fun onMessagesObserved(
        chatId: String,
        messages: List<ChatMessage>,
        blockedUids: Set<String>,
        soundOption: StageSoundOption,
        soundMuted: Boolean
    ) {
        if (chatId != ChatLogic.MAIN_STAGE_CHAT_ID) {
            val hasUnread = messages.any { it.uid != uid && it.read != true }
            if (hasUnread) {
                viewModelScope.launch {
                    chatRepository.markMessagesAsRead(chatId, messages)
                }
            }
        }

        val visibleMessages = messages.filter { it.uid !in blockedUids }
        if (initializedChatSoundForId != chatId) {
            initializedChatSoundForId = chatId
            lastSeenMessageCount = visibleMessages.size
            return
        }

        if (visibleMessages.size > lastSeenMessageCount) {
            val latest = visibleMessages.lastOrNull()
            lastSeenMessageCount = visibleMessages.size
            if (latest != null && latest.uid != uid && !soundMuted && soundOption != StageSoundOption.OFF) {
                viewModelScope.launch {
                    StageSoundPlayer.playCue(soundOption)
                }
            }
        } else {
            lastSeenMessageCount = visibleMessages.size
        }
    }

    fun onDraftChanged(text: String) {
        val chatId = _activeChatId.value ?: return
        if (chatId == ChatLogic.MAIN_STAGE_CHAT_ID) return
        val hasText = text.isNotBlank()
        val now = System.currentTimeMillis()
        if (hasText) {
            if (!lastTypingState || now - lastTypingSentMs >= ChatLogic.TYPING_THROTTLE_MS) {
                lastTypingState = true
                lastTypingSentMs = now
                viewModelScope.launch { chatRepository.setTypingStatus(chatId, true) }
            }
            typingResetJob?.cancel()
            typingResetJob = viewModelScope.launch {
                delay(4_500L)
                lastTypingState = false
                chatRepository.setTypingStatus(chatId, false)
            }
        } else if (lastTypingState) {
            typingResetJob?.cancel()
            lastTypingState = false
            viewModelScope.launch { chatRepository.setTypingStatus(chatId, false) }
        }
    }

    fun sendText(profile: UserProfile, text: String, onSuccess: () -> Unit) {
        val chatId = _activeChatId.value ?: return
        if (text.isBlank() || _isSending.value) return
        viewModelScope.launch {
            _isSending.value = true
            try {
                if (chatId != ChatLogic.MAIN_STAGE_CHAT_ID && lastTypingState) {
                    lastTypingState = false
                    typingResetJob?.cancel()
                    chatRepository.setTypingStatus(chatId, false)
                }
                val res = chatRepository.sendTextMessage(chatId, profile, text)
                if (res.isSuccess) {
                    onSuccess()
                } else {
                    _chatNotice.value =
                        res.exceptionOrNull()?.localizedMessage ?: "Gagal mengirim pesan."
                }
            } finally {
                _isSending.value = false
            }
        }
    }

    fun sendImageFromUri(profile: UserProfile, uri: Uri) {
        val chatId = _activeChatId.value ?: return
        if (_isSending.value) return
        viewModelScope.launch {
            _isSending.value = true
            try {
                val compressed = ImageCompressor.compressChatImageToDataUri(getApplication(), uri)
                if (compressed.isFailure) {
                    _chatNotice.value =
                        compressed.exceptionOrNull()?.localizedMessage ?: "Gagal memproses foto."
                    return@launch
                }
                val res = chatRepository.sendImageMessage(chatId, profile, compressed.getOrThrow())
                if (res.isFailure) {
                    _chatNotice.value =
                        res.exceptionOrNull()?.localizedMessage ?: "Gagal mengirim foto."
                }
            } finally {
                _isSending.value = false
            }
        }
    }

    fun sendFileFromUri(profile: UserProfile, uri: Uri) {
        val chatId = _activeChatId.value ?: return
        if (_isSending.value) return
        viewModelScope.launch {
            _isSending.value = true
            try {
                val fileRes = FileTransferHelper.readPickedFile(getApplication(), uri)
                if (fileRes.isFailure) {
                    _chatNotice.value =
                        fileRes.exceptionOrNull()?.localizedMessage ?: "Gagal membaca file."
                    return@launch
                }
                val sendRes = chatRepository.sendFileMessage(chatId, profile, fileRes.getOrThrow())
                if (sendRes.isFailure) {
                    _chatNotice.value =
                        sendRes.exceptionOrNull()?.localizedMessage ?: "Gagal mengirim file."
                }
            } finally {
                _isSending.value = false
            }
        }
    }

    fun startVoiceRecording() {
        if (_isRecordingVoice.value || _isSending.value) return
        val startRes = voiceRecorder.start()
        if (startRes.isFailure) {
            _chatNotice.value =
                startRes.exceptionOrNull()?.localizedMessage ?: "Gagal memulai perekam suara."
            return
        }
        _isRecordingVoice.value = true
        _recordingSeconds.value = 0
        recordTimerJob?.cancel()
        recordTimerJob = viewModelScope.launch {
            while (_isRecordingVoice.value) {
                delay(1000L)
                val next = _recordingSeconds.value + 1
                _recordingSeconds.value = next
                if (next >= 85) {
                    break
                }
            }
        }
    }

    fun stopAndSendVoiceRecording(profile: UserProfile) {
        val chatId = _activeChatId.value ?: run {
            cancelVoiceRecording()
            return
        }
        if (!_isRecordingVoice.value) return
        _isRecordingVoice.value = false
        recordTimerJob?.cancel()
        recordTimerJob = null

        viewModelScope.launch {
            _isSending.value = true
            try {
                val noteRes = voiceRecorder.stopAndEncode()
                if (noteRes.isFailure) {
                    _chatNotice.value =
                        noteRes.exceptionOrNull()?.localizedMessage ?: "Gagal memproses rekaman."
                    return@launch
                }
                val note = noteRes.getOrThrow()
                val sendRes = chatRepository.sendAudioMessage(
                    chatId = chatId,
                    profile = profile,
                    audioDataUri = note.dataUri,
                    durationSec = note.durationSec
                )
                if (sendRes.isFailure) {
                    _chatNotice.value =
                        sendRes.exceptionOrNull()?.localizedMessage ?: "Gagal mengirim pesan suara."
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isSending.value = false
                _recordingSeconds.value = 0
            }
        }
    }

    fun cancelVoiceRecording() {
        recordTimerJob?.cancel()
        recordTimerJob = null
        _isRecordingVoice.value = false
        _recordingSeconds.value = 0
        voiceRecorder.cancel()
    }

    fun toggleAudioMessage(message: ChatMessage) {
        val data = message.audioData ?: return
        voicePlayer.playOrPause(
            messageId = message.id,
            audioDataUri = data,
            onStateChanged = { id, playing ->
                _playingAudioId.value = id
                _isAudioPlaying.value = playing
            },
            onError = { msg -> _chatNotice.value = msg }
        )
    }

    fun stopAudioPlayback() {
        voicePlayer.stop()
        _playingAudioId.value = null
        _isAudioPlaying.value = false
    }

    fun downloadAndOpenFile(message: ChatMessage) {
        val chatId = _activeChatId.value ?: return
        if (_downloadingFileMessageId.value != null) return
        viewModelScope.launch {
            _downloadingFileMessageId.value = message.id
            try {
                val bytesRes = chatRepository.downloadFileBytes(chatId, message)
                if (bytesRes.isFailure) {
                    _chatNotice.value =
                        bytesRes.exceptionOrNull()?.localizedMessage ?: "Gagal mengunduh file."
                    return@launch
                }
                val openRes = FileTransferHelper.saveAndOpenFile(
                    context = getApplication(),
                    fileName = message.fileName ?: "lampiran",
                    mime = message.fileMime ?: "application/octet-stream",
                    bytes = bytesRes.getOrThrow()
                )
                if (openRes.isFailure) {
                    _chatNotice.value = "File berhasil diunduh, namun tidak ada aplikasi pembuka yang cocok."
                }
            } finally {
                _downloadingFileMessageId.value = null
            }
        }
    }

    fun submitReport(
        reportedUid: String,
        messageId: String,
        reason: ReportReason,
        details: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        val chatId = _activeChatId.value ?: return
        viewModelScope.launch {
            onResult(
                chatRepository.submitContentReport(
                    reportedUid = reportedUid,
                    chatId = chatId,
                    messageId = messageId,
                    reason = reason,
                    details = details
                )
            )
        }
    }

    fun clearNotice() {
        _chatNotice.value = null
    }

    override fun onCleared() {
        super.onCleared()
        if (ActiveChatTracker.activeChatId == _activeChatId.value) {
            ActiveChatTracker.activeChatId = null
        }
        heartbeatJob?.cancel()
        recordTimerJob?.cancel()
        typingResetJob?.cancel()
        voiceRecorder.cancel()
        voicePlayer.stop()
    }
}
