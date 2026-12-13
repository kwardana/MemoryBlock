package com.example.memoryblock.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.sin

class StreakSoundPlayer(
    private val sampleRate: Int = 22050
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()
    private val isReleased = AtomicBoolean(false)

    private val scaleNotesHz = listOf(
        523.25, // Do
        587.33, // Re
        659.25, // Mi
        698.46, // Fa
        783.99, // Sol
        880.00, // La
        987.77, // Si
        1046.50 // Do tinggi
    )

    private val streakBuffers: List<ShortArray> = scaleNotesHz.map { freq ->
        synthesizeTone(freqHz = freq, durationMs = 155, amplitude = 0.28)
    }
    private val mismatchBuffer: ShortArray = synthesizeTone(
        freqHz = 220.0,
        durationMs = 180,
        amplitude = 0.22
    )

    private val audioTrack: AudioTrack? = createAudioTrack()

    private fun createAudioTrack(): AudioTrack? {
        val minBufferBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferSizeBytes = maxOf(minBufferBytes, sampleRate / 2)

        return runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferSizeBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
                .apply {
                    play()
                }
        }.getOrNull()
    }

    fun playMatchStreak(streak: Int) {
        if (isReleased.get()) return
        val noteIndex = (streak.coerceAtLeast(1) - 1).coerceIn(0, streakBuffers.lastIndex)
        enqueueBuffer(streakBuffers[noteIndex])
    }

    fun playMismatch() {
        if (isReleased.get()) return
        enqueueBuffer(mismatchBuffer)
    }

    private fun enqueueBuffer(pcmData: ShortArray) {
        scope.launch {
            if (isReleased.get()) return@launch
            synchronized(lock) {
                if (isReleased.get()) return@synchronized
                val track = audioTrack ?: return@synchronized
                runCatching {
                    if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                        track.play()
                    }
                    track.write(pcmData, 0, pcmData.size, AudioTrack.WRITE_BLOCKING)
                }
            }
        }
    }

    private fun synthesizeTone(
        freqHz: Double,
        durationMs: Int,
        amplitude: Double
    ): ShortArray {
        val numSamples = ((sampleRate * durationMs) / 1000.0).toInt().coerceAtLeast(1)
        val samples = ShortArray(numSamples)
        val fadeSamples = (numSamples * 0.15f).toInt().coerceAtLeast(1)

        for (i in 0 until numSamples) {
            val angle = 2.0 * PI * i * freqHz / sampleRate
            val envelope = when {
                i < fadeSamples -> i.toDouble() / fadeSamples.toDouble()
                i > numSamples - fadeSamples -> (numSamples - i).toDouble() / fadeSamples.toDouble()
                else -> 1.0
            }
            val value = sin(angle) * amplitude * envelope
            samples[i] = (value * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return samples
    }

    fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        scope.cancel()
        synchronized(lock) {
            runCatching {
                audioTrack?.pause()
                audioTrack?.flush()
                audioTrack?.stop()
                audioTrack?.release()
            }
        }
    }
}