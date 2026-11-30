package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.model.BlockedUser
import com.example.data.model.CallSession
import com.example.data.model.FriendContact
import com.example.data.model.FriendRequest
import com.example.data.model.StageSoundOption
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.AddFriendOutcome
import com.example.data.repository.CallRepository
import com.example.data.repository.FriendRepository
import com.example.data.repository.PreferencesRepository
import com.example.data.repository.UserRepository
import com.example.util.ChatLogic
import com.example.util.ImageCompressor
import com.example.util.NetworkMonitor
import com.example.util.StageSoundPlayer
import com.example.util.WebRtcCallManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.webrtc.PeerConnection

data class ActiveCallUiState(
    val session: CallSession,
    val isOutgoing: Boolean,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = true,
    val elapsedSeconds: Int = 0,
    val connectionLabel: String = "Menghubungkan..."
)

class MainViewModel(
    application: Application,
    private val uid: String
) : AndroidViewModel(application) {

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        application.getString(R.string.firestore_database_id)
    )
    val userRepository = UserRepository(db)
    val friendRepository = FriendRepository(db)
    val callRepository = CallRepository(db)
    val prefsRepository = PreferencesRepository(application)

    val isOnline: StateFlow<Boolean> = NetworkMonitor.observeIsOnline(application)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val stageSoundOption: StateFlow<StageSoundOption> = prefsRepository.stageSoundFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StageSoundOption.BELL)

    val isSoundMuted: StateFlow<Boolean> = prefsRepository.soundMutedFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val privatePushEnabled: StateFlow<Boolean> = prefsRepository.privatePushEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val profileState: StateFlow<UiState<UserProfile?>> = userRepository.observeProfile(uid)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreError(err)
            emit(UiState.Error(root.localizedMessage ?: "Gagal memuat profil"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val friendsState: StateFlow<UiState<List<FriendContact>>> = friendRepository.observeFriends(uid)
        .map<List<FriendContact>, UiState<List<FriendContact>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreError(err)
            emit(UiState.Error(root.localizedMessage ?: "Gagal memuat daftar teman"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val incomingRequests: StateFlow<List<FriendRequest>> = friendRepository.observeIncomingRequests(uid)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val outgoingRequests: StateFlow<List<FriendRequest>> = friendRepository.observeOutgoingRequests(uid)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val blockedUsers: StateFlow<List<BlockedUser>> = userRepository.observeBlockedUsers(uid)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val rawIncomingCalls: StateFlow<List<CallSession>> = callRepository.observeIncomingCalls(uid)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val incomingCall: StateFlow<CallSession?> = combine(
        rawIncomingCalls,
        blockedUsers
    ) { calls, blocked ->
        val blockedSet = blocked.map { it.uid }.toSet()
        calls.firstOrNull { it.callerUid !in blockedSet }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _activeCall = MutableStateFlow<ActiveCallUiState?>(null)
    val activeCall: StateFlow<ActiveCallUiState?> = _activeCall.asStateFlow()

    private val _callBannerError = MutableStateFlow<String?>(null)
    val callBannerError: StateFlow<String?> = _callBannerError.asStateFlow()

    private val _profileStatusMessage = MutableStateFlow<String?>(null)
    val profileStatusMessage: StateFlow<String?> = _profileStatusMessage.asStateFlow()

    private var webRtcManager: WebRtcCallManager? = null
    private var callWatchJob: Job? = null
    private var candidatesWatchJob: Job? = null
    private var callTimerJob: Job? = null
    private var ringTimeoutJob: Job? = null
    private val processedCandidateIds = mutableSetOf<String>()
    private var remoteAnswerApplied = false

    init {
        Firebase.auth.currentUser?.let { ensureUserInitialized(it) }
    }

    fun ensureUserInitialized(user: FirebaseUser) {
        viewModelScope.launch {
            userRepository.ensureUserProfileAndPin(user)
        }
    }

    fun setOnlineStatus(online: Boolean) {
        viewModelScope.launch {
            userRepository.setOnlineStatus(uid, online)
        }
    }

    suspend fun sendFriendRequest(pin: String): Result<AddFriendOutcome> {
        val currentProfile = (profileState.value as? UiState.Success)?.data
            ?: UserProfile(uid = uid, name = Firebase.auth.currentUser?.displayName ?: "Penonton")
        return friendRepository.sendFriendRequestByPin(currentProfile, pin)
    }

    fun acceptFriendRequest(request: FriendRequest, onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            onResult(friendRepository.acceptFriendRequest(request))
        }
    }

    fun declineOrCancelRequest(requestId: String) {
        viewModelScope.launch {
            friendRepository.declineOrCancelRequest(requestId)
        }
    }

    fun updateProfileInfo(name: String, status: String, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = userRepository.updateProfileInfo(name, status)
            _profileStatusMessage.value = if (res.isSuccess) {
                "Profil berhasil diperbarui."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Gagal memperbarui profil."
            }
            onDone(res)
        }
    }

    fun updateQuickStatus(status: String) {
        viewModelScope.launch {
            val res = userRepository.updateQuickStatus(status)
            if (res.isFailure) {
                _profileStatusMessage.value =
                    res.exceptionOrNull()?.localizedMessage ?: "Gagal memperbarui status."
            }
        }
    }

    fun updateAvatarFromUri(uri: Uri, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val compressed = ImageCompressor.compressAvatarToDataUri(getApplication(), uri)
            if (compressed.isFailure) {
                onDone(Result.failure(compressed.exceptionOrNull() ?: IllegalStateException("Gagal memproses foto.")))
                return@launch
            }
            val res = userRepository.updateAvatar(compressed.getOrThrow())
            onDone(res)
        }
    }

    fun removeAvatar(onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onDone(userRepository.updateAvatar(""))
        }
    }

    fun blockUser(targetUid: String, targetName: String, onDone: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            onDone(userRepository.blockUser(targetUid, targetName))
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch {
            userRepository.unblockUser(targetUid)
        }
    }

    fun setStageSound(option: StageSoundOption) {
        viewModelScope.launch {
            prefsRepository.setStageSound(option)
            if (option != StageSoundOption.OFF) {
                prefsRepository.setSoundMuted(false)
                StageSoundPlayer.playCue(option)
            }
        }
    }

    fun toggleSoundMuted() {
        viewModelScope.launch {
            val next = !isSoundMuted.value
            prefsRepository.setSoundMuted(next)
            if (!next && stageSoundOption.value != StageSoundOption.OFF) {
                StageSoundPlayer.playCue(stageSoundOption.value)
            }
        }
    }

    fun previewStageSound(option: StageSoundOption) {
        viewModelScope.launch {
            StageSoundPlayer.playCue(option)
        }
    }

    fun syncFcmToken() {
        viewModelScope.launch {
            if (!privatePushEnabled.value) return@launch
            try {
                val token = FirebaseMessaging.getInstance().token.await()
                if (token.isNotBlank()) {
                    userRepository.upsertFcmToken(token)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("TheaterFCM", "Unable to fetch/sync FCM token: ${e.message}")
            }
        }
    }

    fun setPrivatePushEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setPrivatePushEnabled(enabled)
            if (enabled) {
                syncFcmToken()
            } else {
                userRepository.clearFcmToken()
            }
        }
    }

    fun clearCallError() {
        _callBannerError.value = null
    }

    fun clearProfileMessage() {
        _profileStatusMessage.value = null
    }

    fun startVoiceCall(calleeUid: String, calleeName: String, calleePhotoUrl: String?) {
        if (_activeCall.value != null) return
        val callerProfile = (profileState.value as? UiState.Success)?.data
            ?: UserProfile(uid = uid, name = Firebase.auth.currentUser?.displayName ?: "Penonton")
        val chatId = ChatLogic.getPrivateChatId(uid, calleeUid)

        viewModelScope.launch {
            try {
                cleanupCallResources()
                val bufferedCandidates = mutableListOf<org.webrtc.IceCandidate>()
                var activeCallId: String? = null

                val manager = WebRtcCallManager(
                    context = getApplication(),
                    onLocalIceCandidate = { cand ->
                        val cid = activeCallId
                        if (cid == null) {
                            bufferedCandidates.add(cand)
                        } else {
                            viewModelScope.launch {
                                callRepository.addIceCandidate(
                                    callId = cid,
                                    subcollection = "callerCandidates",
                                    callerUid = uid,
                                    calleeUid = calleeUid,
                                    candidate = cand.sdp,
                                    sdpMid = cand.sdpMid,
                                    sdpMLineIndex = cand.sdpMLineIndex
                                )
                            }
                        }
                    },
                    onConnectionStateChanged = { state ->
                        val label = mapConnectionState(state)
                        _activeCall.value = _activeCall.value?.copy(connectionLabel = label)
                    }
                )
                webRtcManager = manager
                manager.initialize()
                val offerSdp = manager.createAndSetLocalOffer()

                val created = callRepository.createCallSession(
                    callerProfile = callerProfile,
                    calleeUid = calleeUid,
                    calleeName = calleeName,
                    calleePhotoUrl = calleePhotoUrl,
                    chatId = chatId,
                    offerSdp = offerSdp
                )
                if (created.isFailure) {
                    cleanupCallResources()
                    _callBannerError.value =
                        created.exceptionOrNull()?.localizedMessage ?: "Gagal memulai panggilan."
                    return@launch
                }

                val session = created.getOrThrow()
                activeCallId = session.id
                _activeCall.value = ActiveCallUiState(
                    session = session,
                    isOutgoing = true,
                    connectionLabel = "Memanggil..."
                )

                bufferedCandidates.forEach { cand ->
                    callRepository.addIceCandidate(
                        callId = session.id,
                        subcollection = "callerCandidates",
                        callerUid = uid,
                        calleeUid = calleeUid,
                        candidate = cand.sdp,
                        sdpMid = cand.sdpMid,
                        sdpMLineIndex = cand.sdpMLineIndex
                    )
                }
                bufferedCandidates.clear()

                observeActiveCallSession(session.id, isOutgoing = true)
                observeRemoteIceCandidates(
                    callId = session.id,
                    subcollection = "calleeCandidates",
                    filterField = "callerUid"
                )
                startRingTimeout(session.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                cleanupCallResources()
                _callBannerError.value = e.localizedMessage ?: "Gagal memulai panggilan suara."
            }
        }
    }

    fun acceptIncomingCall(call: CallSession) {
        if (_activeCall.value != null) return
        viewModelScope.launch {
            try {
                cleanupCallResources()
                val bufferedCandidates = mutableListOf<org.webrtc.IceCandidate>()
                var answerWritten = false

                val manager = WebRtcCallManager(
                    context = getApplication(),
                    onLocalIceCandidate = { cand ->
                        if (!answerWritten) {
                            bufferedCandidates.add(cand)
                        } else {
                            viewModelScope.launch {
                                callRepository.addIceCandidate(
                                    callId = call.id,
                                    subcollection = "calleeCandidates",
                                    callerUid = call.callerUid,
                                    calleeUid = call.calleeUid,
                                    candidate = cand.sdp,
                                    sdpMid = cand.sdpMid,
                                    sdpMLineIndex = cand.sdpMLineIndex
                                )
                            }
                        }
                    },
                    onConnectionStateChanged = { state ->
                        val label = mapConnectionState(state)
                        _activeCall.value = _activeCall.value?.copy(connectionLabel = label)
                    }
                )
                webRtcManager = manager
                manager.initialize()
                val answerSdp = manager.setRemoteOfferAndCreateAnswer(call.offer.sdp)

                val updateRes = callRepository.updateCallAnswer(call.id, answerSdp)
                if (updateRes.isFailure) {
                    cleanupCallResources()
                    _callBannerError.value =
                        updateRes.exceptionOrNull()?.localizedMessage ?: "Gagal menjawab panggilan."
                    return@launch
                }
                answerWritten = true

                _activeCall.value = ActiveCallUiState(
                    session = call.copy(status = "active"),
                    isOutgoing = false,
                    connectionLabel = "Tersambung"
                )
                startCallTimer()

                bufferedCandidates.forEach { cand ->
                    callRepository.addIceCandidate(
                        callId = call.id,
                        subcollection = "calleeCandidates",
                        callerUid = call.callerUid,
                        calleeUid = call.calleeUid,
                        candidate = cand.sdp,
                        sdpMid = cand.sdpMid,
                        sdpMLineIndex = cand.sdpMLineIndex
                    )
                }
                bufferedCandidates.clear()

                observeActiveCallSession(call.id, isOutgoing = false)
                observeRemoteIceCandidates(
                    callId = call.id,
                    subcollection = "callerCandidates",
                    filterField = "calleeUid"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                cleanupCallResources()
                _callBannerError.value = e.localizedMessage ?: "Gagal menjawab panggilan."
            }
        }
    }

    fun declineIncomingCall(callId: String) {
        viewModelScope.launch {
            callRepository.updateCallStatus(callId, "declined")
        }
    }

    fun endActiveCall(terminalStatus: String = "ended") {
        val current = _activeCall.value ?: return
        viewModelScope.launch {
            callRepository.updateCallStatus(current.session.id, terminalStatus)
            cleanupCallResources()
        }
    }

    fun toggleCallMute() {
        val current = _activeCall.value ?: return
        val next = !current.isMuted
        webRtcManager?.setMuted(next)
        _activeCall.value = current.copy(isMuted = next)
    }

    fun toggleSpeaker() {
        val current = _activeCall.value ?: return
        val next = !current.isSpeakerOn
        webRtcManager?.setSpeakerEnabled(next)
        _activeCall.value = current.copy(isSpeakerOn = next)
    }

    private fun observeActiveCallSession(callId: String, isOutgoing: Boolean) {
        callWatchJob?.cancel()
        callWatchJob = viewModelScope.launch {
            callRepository.observeCallSession(callId)
                .catch { /* Ignore listener noise on teardown */ }
                .collect { session ->
                    if (session == null) return@collect
                    val currentState = _activeCall.value ?: return@collect
                    _activeCall.value = currentState.copy(session = session)

                    if (isOutgoing && session.answer != null && !remoteAnswerApplied) {
                        remoteAnswerApplied = true
                        ringTimeoutJob?.cancel()
                        webRtcManager?.setRemoteAnswer(session.answer.sdp)
                        startCallTimer()
                        _activeCall.value = _activeCall.value?.copy(connectionLabel = "Tersambung")
                    }

                    if (session.status in setOf("ended", "declined", "missed")) {
                        cleanupCallResources()
                    }
                }
        }
    }

    private fun observeRemoteIceCandidates(
        callId: String,
        subcollection: String,
        filterField: String
    ) {
        candidatesWatchJob?.cancel()
        candidatesWatchJob = viewModelScope.launch {
            callRepository.observeRemoteCandidates(callId, subcollection, filterField, uid)
                .collect { candidates ->
                    candidates.forEach { cand ->
                        if (processedCandidateIds.add(cand.id)) {
                            webRtcManager?.addRemoteIceCandidate(
                                cand.candidate,
                                cand.sdpMid,
                                cand.sdpMLineIndex
                            )
                        }
                    }
                }
        }
    }

    private fun startRingTimeout(callId: String) {
        ringTimeoutJob?.cancel()
        ringTimeoutJob = viewModelScope.launch {
            delay(45_000L)
            val current = _activeCall.value
            if (current != null && current.session.id == callId && current.session.status == "ringing") {
                callRepository.updateCallStatus(callId, "missed")
                cleanupCallResources()
            }
        }
    }

    private fun startCallTimer() {
        if (callTimerJob?.isActive == true) return
        callTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val current = _activeCall.value ?: break
                _activeCall.value = current.copy(elapsedSeconds = current.elapsedSeconds + 1)
            }
        }
    }

    private fun mapConnectionState(state: PeerConnection.PeerConnectionState): String {
        return when (state) {
            PeerConnection.PeerConnectionState.CONNECTED -> "Suara aktif"
            PeerConnection.PeerConnectionState.CONNECTING -> "Menyambungkan audio..."
            PeerConnection.PeerConnectionState.DISCONNECTED -> "Koneksi terputus sementara"
            PeerConnection.PeerConnectionState.FAILED -> "Koneksi audio gagal"
            PeerConnection.PeerConnectionState.CLOSED -> "Panggilan selesai"
            else -> "Menghubungkan..."
        }
    }

    private fun cleanupCallResources() {
        callWatchJob?.cancel()
        candidatesWatchJob?.cancel()
        callTimerJob?.cancel()
        ringTimeoutJob?.cancel()
        callWatchJob = null
        candidatesWatchJob = null
        callTimerJob = null
        ringTimeoutJob = null
        remoteAnswerApplied = false
        processedCandidateIds.clear()
        webRtcManager?.release()
        webRtcManager = null
        _activeCall.value = null
    }

    fun signOut(credentialManager: CredentialManager, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                cleanupCallResources()
                try {
                    userRepository.clearFcmToken()
                } catch (_: Exception) {
                }
                try {
                    userRepository.setOnlineStatus(uid, false)
                } catch (_: Exception) {
                }
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                    onComplete()
                }
            }
        }
    }

    fun deleteAccount(credentialManager: CredentialManager, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            cleanupCallResources()
            val pin = (profileState.value as? UiState.Success)?.data?.pin
            val res = userRepository.deleteAccountAndData(pin)
            if (res.isSuccess) {
                withContext(NonCancellable) {
                    try {
                        credentialManager.clearCredentialState(ClearCredentialStateRequest())
                    } catch (_: Exception) {
                    }
                    Firebase.auth.signOut()
                }
            }
            onResult(res)
        }
    }

    override fun onCleared() {
        super.onCleared()
        cleanupCallResources()
    }
}
