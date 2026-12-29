package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050

    @Volatile
    var enabled: Boolean = true

    fun playPickup() = playTone(startHz = 360.0, endHz = 520.0, durationMs = 55, volume = 0.14)

    fun playPlace() = playTone(startHz = 210.0, endHz = 120.0, durationMs = 80, volume = 0.22)

    fun playInvalid() = playTone(startHz = 170.0, endHz = 110.0, durationMs = 110, volume = 0.16)

    fun playClear(combo: Int) {
        val boost = (combo.coerceIn(1, 6) - 1) * 55.0
        playChord(
            freqs = listOf(440.0 + boost, 554.37 + boost, 659.25 + boost),
            durationMs = 210,
            volume = 0.18
        )
    }

    fun playBossHit() = playTone(startHz = 150.0, endHz = 52.0, durationMs = 220, volume = 0.30)

    fun playBomb() = playTone(startHz = 260.0, endHz = 42.0, durationMs = 310, volume = 0.32)

    fun playVictory() {
        scope.launch {
            if (!enabled) return@launch
            val notes = listOf(523.25, 659.25, 783.99, 1046.5)
            notes.forEachIndexed { idx, hz ->
                playRaw(startHz = hz, endHz = hz * 1.01, durationMs = 120 + idx * 35, volume = 0.18)
            }
        }
    }

    fun playGameOver() = playTone(startHz = 330.0, endHz = 140.0, durationMs = 360, volume = 0.22)

    private fun playTone(startHz: Double, endHz: Double, durationMs: Int, volume: Double) {
        if (!enabled) return
        scope.launch { playRaw(startHz, endHz, durationMs, volume) }
    }

    private fun playChord(freqs: List<Double>, durationMs: Int, volume: Double) {
        if (!enabled) return
        scope.launch {
            try {
                val samples = (sampleRate * durationMs / 1000)
                val buffer = ShortArray(samples)
                for (i in 0 until samples) {
                    val t = i.toDouble() / sampleRate
                    val env = exp(-t * 8.5)
                    var sum = 0.0
                    for (f in freqs) sum += sin(2.0 * PI * f * t)
                    val value = (sum / freqs.size) * env * volume * Short.MAX_VALUE
                    buffer[i] = value.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                emitPcm(buffer)
            } catch (_: Exception) {
            }
        }
    }

    private fun playRaw(startHz: Double, endHz: Double, durationMs: Int, volume: Double) {
        try {
            val samples = (sampleRate * durationMs / 1000)
            val buffer = ShortArray(samples)
            var phase = 0.0
            for (i in 0 until samples) {
                val progress = i.toDouble() / samples
                val freq = startHz + (endHz - startHz) * progress
                phase += 2.0 * PI * freq / sampleRate
                val env = (1.0 - progress).let { it * it }
                val value = sin(phase) * env * volume * Short.MAX_VALUE
                buffer[i] = value.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            emitPcm(buffer)
        } catch (_: Exception) {
        }
    }

    private fun emitPcm(buffer: ShortArray) {
        val byteLen = buffer.size * 2
        val track = AudioTrack.Builder()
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
            .setBufferSizeInBytes(byteLen.coerceAtLeast(AudioTrack.getMinBufferSize(
                sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
            )))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(buffer, 0, buffer.size)
        track.play()
        val sleepMs = (buffer.size * 1000L / sampleRate) + 30L
        Thread.sleep(sleepMs)
        track.release()
    }
}
