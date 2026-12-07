package com.joduextended.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

/**
 * Pitch-modulated sine-wave audio beeper for Outdoor Antenna Alignment Mode,
 * matching `playAimingBeep(rsrp)` in `status.js`:
 *   - RSRP clamped to [-120, -60] dBm
 *   - Frequency mapped linearly from 350 Hz to 1300 Hz
 *   - 130 ms pulse with smooth attack/release envelope
 */
class AimingBeeper {

    suspend fun playBeep(rsrp: Int?) = withContext(Dispatchers.Default) {
        if (rsrp == null) return@withContext
        val clamped = rsrp.coerceIn(-120, -60)
        val frac = (clamped + 120.0) / 60.0
        val freqHz = 350.0 + frac * 950.0

        val sampleRate = 22_050
        val durationSec = 0.13
        val numSamples = (sampleRate * durationSec).toInt()
        val samples = ShortArray(numSamples)
        val attackSamples = (sampleRate * 0.015).toInt()
        val releaseStart = (sampleRate * 0.04).toInt()

        for (i in 0 until numSamples) {
            val env = when {
                i < attackSamples -> i.toDouble() / attackSamples
                i > releaseStart -> ((numSamples - i).toDouble() / (numSamples - releaseStart)).coerceIn(0.0, 1.0)
                else -> 1.0
            }
            val angle = 2.0 * PI * i * freqHz / sampleRate
            samples[i] = (sin(angle) * env * 0.28 * Short.MAX_VALUE).toInt().toShort()
        }

        runCatching {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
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
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(samples.size * 2)
                .build()
            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep(150)
            track.stop()
            track.release()
        }
    }
}
