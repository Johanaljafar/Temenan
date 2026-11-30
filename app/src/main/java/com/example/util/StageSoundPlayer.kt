package com.example.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.model.StageSoundOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object StageSoundPlayer {
    private const val SAMPLE_RATE = 22_050

    suspend fun playCue(option: StageSoundOption) {
        if (option == StageSoundOption.OFF) return
        withContext(Dispatchers.Default) {
            runCatching {
                val samples = when (option) {
                    StageSoundOption.BELL -> synthesizeBell()
                    StageSoundOption.CLAPPER -> synthesizeClapper()
                    StageSoundOption.GONG -> synthesizeGong()
                    StageSoundOption.OFF -> return@runCatching
                }
                playPcm(samples)
            }
        }
    }

    private fun synthesizeBell(): ShortArray {
        val durationSec = 0.55
        val count = (SAMPLE_RATE * durationSec).toInt()
        val buffer = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val chime1 = if (t < 0.28) exp(-t * 10.0) * sin(2.0 * PI * 880.0 * t) else 0.0
            val chime2 = if (t >= 0.16) {
                val dt = t - 0.16
                exp(-dt * 8.5) * sin(2.0 * PI * 1174.66 * dt)
            } else 0.0
            val mixed = ((chime1 + chime2) * 0.45 * Short.MAX_VALUE).toInt()
            buffer[i] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buffer
    }

    private fun synthesizeClapper(): ShortArray {
        val durationSec = 0.25
        val count = (SAMPLE_RATE * durationSec).toInt()
        val buffer = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val snap1 = if (t < 0.06) exp(-t * 55.0) * sin(2.0 * PI * 420.0 * t) else 0.0
            val snap2 = if (t in 0.09..0.22) {
                val dt = t - 0.09
                exp(-dt * 45.0) * sin(2.0 * PI * 540.0 * dt)
            } else 0.0
            val mixed = ((snap1 + snap2) * 0.55 * Short.MAX_VALUE).toInt()
            buffer[i] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buffer
    }

    private fun synthesizeGong(): ShortArray {
        val durationSec = 0.9
        val count = (SAMPLE_RATE * durationSec).toInt()
        val buffer = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 3.6)
            val fundamental = sin(2.0 * PI * 196.0 * t)
            val overtone1 = 0.5 * sin(2.0 * PI * 294.0 * t)
            val overtone2 = 0.25 * sin(2.0 * PI * 440.0 * t)
            val mixed = (env * (fundamental + overtone1 + overtone2) * 0.35 * Short.MAX_VALUE).toInt()
            buffer[i] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buffer
    }

    private fun playPcm(samples: ShortArray) {
        val byteLen = samples.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(byteLen)
            .build()

        try {
            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep((samples.size * 1000L) / SAMPLE_RATE + 50L)
        } finally {
            try {
                track.stop()
            } catch (_: Exception) {
            }
            track.release()
        }
    }
}
