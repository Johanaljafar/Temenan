package com.example.util

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class RecordedVoiceNote(
    val dataUri: String,
    val durationSec: Int
)

class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeMs: Long = 0L

    fun start(): Result<Unit> = runCatching {
        stopInternal(deleteFile = true)
        val file = File(context.cacheDir, "voice_note_${System.currentTimeMillis()}.m4a")
        outputFile = file

        @Suppress("DEPRECATION")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            MediaRecorder()
        }

        mr.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(32_000)
            setAudioSamplingRate(22_050)
            setMaxDuration(90_000)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = mr
        startTimeMs = System.currentTimeMillis()
    }

    suspend fun stopAndEncode(): Result<RecordedVoiceNote> = withContext(Dispatchers.IO) {
        runCatching {
            val file = outputFile ?: error("Rekaman tidak ditemukan.")
            val elapsedSec = (((System.currentTimeMillis() - startTimeMs) / 1000L).toInt())
                .coerceIn(1, 120)

            try {
                recorder?.stop()
            } catch (_: Exception) {
                // Can throw if stopped very quickly
            } finally {
                try {
                    recorder?.release()
                } catch (_: Exception) {
                }
                recorder = null
            }

            if (!file.exists() || file.length() == 0L) {
                error("Rekaman suara terlalu singkat.")
            }
            val bytes = file.readBytes()
            file.delete()
            outputFile = null

            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val uri = "data:audio/mp4;base64,$b64"
            if (uri.length > 450_000) {
                error("Durasi rekaman terlalu panjang untuk dikirim.")
            }
            RecordedVoiceNote(dataUri = uri, durationSec = elapsedSec)
        }
    }

    fun cancel() {
        stopInternal(deleteFile = true)
    }

    private fun stopInternal(deleteFile: Boolean) {
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        if (deleteFile) {
            outputFile?.delete()
            outputFile = null
        }
    }
}

class VoiceNotePlayer(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    private var currentMessageId: String? = null
    private var tempFile: File? = null

    fun playOrPause(
        messageId: String,
        audioDataUri: String,
        onStateChanged: (playingId: String?, isPlaying: Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        val activePlayer = mediaPlayer
        if (currentMessageId == messageId && activePlayer != null) {
            if (activePlayer.isPlaying) {
                activePlayer.pause()
                onStateChanged(messageId, false)
            } else {
                activePlayer.start()
                onStateChanged(messageId, true)
            }
            return
        }

        stop()

        try {
            val bytes = FileTransferHelper.decodeBase64DataOrRaw(audioDataUri)
            val ext = when {
                audioDataUri.contains("audio/webm") -> "webm"
                audioDataUri.contains("audio/ogg") -> "ogg"
                else -> "m4a"
            }
            val file = File(context.cacheDir, "play_${messageId}.$ext").apply {
                writeBytes(bytes)
            }
            tempFile = file

            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    currentMessageId = null
                    onStateChanged(null, false)
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    onStateChanged(null, false)
                    onError("Format audio tidak dapat diputar di perangkat ini.")
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            currentMessageId = messageId
            onStateChanged(messageId, true)
        } catch (e: Exception) {
            stop()
            onStateChanged(null, false)
            onError(e.localizedMessage ?: "Gagal memutar pesan suara.")
        }
    }

    fun stop() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        currentMessageId = null
        tempFile?.delete()
        tempFile = null
    }
}
