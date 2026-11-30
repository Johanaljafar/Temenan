package com.example.util

import android.content.Context
import android.media.AudioManager
import android.util.Log
import kotlinx.coroutines.suspendCancellableCoroutine
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class WebRtcCallManager(
    private val context: Context,
    private val onLocalIceCandidate: (IceCandidate) -> Unit,
    private val onConnectionStateChanged: (PeerConnection.PeerConnectionState) -> Unit
) {
    private var factory: PeerConnectionFactory? = null
    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var previousAudioMode: Int? = null
    private var previousSpeakerOn: Boolean? = null

    private val iceServers = listOf(
        PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer()
    )

    fun initialize() {
        if (factory != null) return
        val appContext = context.applicationContext

        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(appContext)
                .createInitializationOptions()
        )

        val adm = JavaAudioDeviceModule.builder(appContext)
            .setUseHardwareAcousticEchoCanceler(true)
            .setUseHardwareNoiseSuppressor(true)
            .createAudioDeviceModule()
        audioDeviceModule = adm

        val pcf = PeerConnectionFactory.builder()
            .setAudioDeviceModule(adm)
            .createPeerConnectionFactory()
        factory = pcf

        configureAudioForCall(speakerOn = true)

        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
        }
        val source = pcf.createAudioSource(constraints)
        audioSource = source
        val track = pcf.createAudioTrack("theater_audio_track", source).apply {
            setEnabled(true)
        }
        localAudioTrack = track

        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }

        val pc = pcf.createPeerConnection(
            rtcConfig,
            object : PeerConnection.Observer {
                override fun onSignalingChange(state: PeerConnection.SignalingState?) {}
                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {}
                override fun onIceConnectionReceivingChange(receiving: Boolean) {}
                override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}
                override fun onIceCandidate(candidate: IceCandidate?) {
                    candidate?.let { onLocalIceCandidate(it) }
                }

                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
                override fun onAddStream(stream: MediaStream?) {}
                override fun onRemoveStream(stream: MediaStream?) {}
                override fun onDataChannel(channel: DataChannel?) {}
                override fun onRenegotiationNeeded() {}
                override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {}
                override fun onConnectionChange(newState: PeerConnection.PeerConnectionState?) {
                    newState?.let { onConnectionStateChanged(it) }
                }
            }
        ) ?: error("Gagal menginisialisasi koneksi WebRTC.")

        pc.addTrack(track, listOf("theater_audio_stream"))
        peerConnection = pc
    }

    suspend fun createAndSetLocalOffer(): String {
        val pc = peerConnection ?: error("PeerConnection belum siap.")
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }
        val offer = suspendCreateOffer(pc, constraints)
        suspendSetLocalDescription(pc, offer)
        return offer.description
    }

    suspend fun setRemoteOfferAndCreateAnswer(offerSdp: String): String {
        val pc = peerConnection ?: error("PeerConnection belum siap.")
        suspendSetRemoteDescription(pc, SessionDescription(SessionDescription.Type.OFFER, offerSdp))
        val answer = suspendCreateAnswer(pc, MediaConstraints())
        suspendSetLocalDescription(pc, answer)
        return answer.description
    }

    suspend fun setRemoteAnswer(answerSdp: String) {
        val pc = peerConnection ?: return
        if (pc.remoteDescription != null) return
        suspendSetRemoteDescription(pc, SessionDescription(SessionDescription.Type.ANSWER, answerSdp))
    }

    fun addRemoteIceCandidate(candidate: String, sdpMid: String?, sdpMLineIndex: Int?) {
        val pc = peerConnection ?: return
        val ice = IceCandidate(sdpMid ?: "", sdpMLineIndex ?: 0, candidate)
        pc.addIceCandidate(ice)
    }

    fun setMuted(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
    }

    @Suppress("DEPRECATION")
    fun setSpeakerEnabled(enabled: Boolean) {
        try {
            val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.isSpeakerphoneOn = enabled
        } catch (e: Exception) {
            Log.w("WebRtcCallManager", "Failed to toggle speakerphone: ${e.message}")
        }
    }

    @Suppress("DEPRECATION")
    private fun configureAudioForCall(speakerOn: Boolean) {
        try {
            val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (previousAudioMode == null) previousAudioMode = am.mode
            if (previousSpeakerOn == null) previousSpeakerOn = am.isSpeakerphoneOn
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            am.isSpeakerphoneOn = speakerOn
        } catch (e: Exception) {
            Log.w("WebRtcCallManager", "AudioManager setup failed: ${e.message}")
        }
    }

    @Suppress("DEPRECATION")
    fun release() {
        try {
            peerConnection?.close()
            peerConnection?.dispose()
        } catch (_: Exception) {
        }
        peerConnection = null

        try {
            localAudioTrack?.dispose()
        } catch (_: Exception) {
        }
        localAudioTrack = null

        try {
            audioSource?.dispose()
        } catch (_: Exception) {
        }
        audioSource = null

        try {
            audioDeviceModule?.release()
        } catch (_: Exception) {
        }
        audioDeviceModule = null

        try {
            factory?.dispose()
        } catch (_: Exception) {
        }
        factory = null

        try {
            val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            previousAudioMode?.let { am.mode = it }
            previousSpeakerOn?.let { am.isSpeakerphoneOn = it }
        } catch (_: Exception) {
        }
        previousAudioMode = null
        previousSpeakerOn = null
    }

    private suspend fun suspendCreateOffer(
        pc: PeerConnection,
        constraints: MediaConstraints
    ): SessionDescription = suspendCancellableCoroutine { cont ->
        pc.createOffer(object : SdpObserverAdapter() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc != null) cont.resume(desc)
                else cont.resumeWithException(IllegalStateException("SDP offer kosong."))
            }

            override fun onCreateFailure(err: String?) {
                cont.resumeWithException(IllegalStateException(err ?: "Gagal membuat offer panggilan."))
            }
        }, constraints)
    }

    private suspend fun suspendCreateAnswer(
        pc: PeerConnection,
        constraints: MediaConstraints
    ): SessionDescription = suspendCancellableCoroutine { cont ->
        pc.createAnswer(object : SdpObserverAdapter() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc != null) cont.resume(desc)
                else cont.resumeWithException(IllegalStateException("SDP answer kosong."))
            }

            override fun onCreateFailure(err: String?) {
                cont.resumeWithException(IllegalStateException(err ?: "Gagal membuat jawaban panggilan."))
            }
        }, constraints)
    }

    private suspend fun suspendSetLocalDescription(
        pc: PeerConnection,
        desc: SessionDescription
    ) = suspendCancellableCoroutine { cont ->
        pc.setLocalDescription(object : SdpObserverAdapter() {
            override fun onSetSuccess() {
                cont.resume(Unit)
            }

            override fun onSetFailure(err: String?) {
                cont.resumeWithException(IllegalStateException(err ?: "Gagal menerapkan local SDP."))
            }
        }, desc)
    }

    private suspend fun suspendSetRemoteDescription(
        pc: PeerConnection,
        desc: SessionDescription
    ) = suspendCancellableCoroutine { cont ->
        pc.setRemoteDescription(object : SdpObserverAdapter() {
            override fun onSetSuccess() {
                cont.resume(Unit)
            }

            override fun onSetFailure(err: String?) {
                cont.resumeWithException(IllegalStateException(err ?: "Gagal menerapkan remote SDP."))
            }
        }, desc)
    }

    private open class SdpObserverAdapter : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(err: String?) {}
        override fun onSetFailure(err: String?) {}
    }
}
