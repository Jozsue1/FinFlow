package com.example.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Plays a subtle, modern harmonic notification bell chime in the Admin app whenever a remote
 * Employee POS records a new sale. Never used on employee devices.
 */
object AdminSaleBellPlayer {
    private const val TAG = "AdminSaleBellPlayer"
    private const val SAMPLE_RATE = 44_100
    private const val COOLDOWN_MS = 1_100L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lastPlayedAt = AtomicLong(0L)

    fun playSubtleChime() {
        val now = System.currentTimeMillis()
        val prev = lastPlayedAt.get()
        if (now - prev < COOLDOWN_MS) return
        if (!lastPlayedAt.compareAndSet(prev, now)) return

        scope.launch {
            runCatching {
                val pcm = generateModernChimePcm()
                val attributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()

                val minBuffer = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val byteSize = maxOf(pcm.size * 2, minBuffer)
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attributes)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(byteSize)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                try {
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    // Wait for the ~460ms gentle decay to finish before releasing
                    Thread.sleep(520L)
                } finally {
                    runCatching { track.stop() }
                    runCatching { track.release() }
                }
            }.onFailure { err ->
                Log.w(TAG, "Unable to play subtle admin sale chime: ${err.message}")
            }
        }
    }

    /**
     * Soft crystalline two-tone chime: warm fundamental C6 (1046.5 Hz) followed 95ms later by
     * airy G6 (1567.98 Hz) with smooth attack and exponential bell decay at subtle ~26% volume.
     */
    private fun generateModernChimePcm(): ShortArray {
        val durationSec = 0.46
        val numSamples = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(numSamples)

        val f1 = 1046.50 // C6
        val f1Overtone = 2093.00 // C7 gentle shimmer
        val f2 = 1567.98 // G6
        val f2Overtone = 3135.96 // G7 gentle shimmer
        val secondNoteDelaySec = 0.095

        for (i in 0 until numSamples) {
            val t = i.toDouble() / SAMPLE_RATE

            // Note 1 envelope (fast smooth attack 6ms, soft exponential bell decay)
            val env1 = (t / 0.006).coerceAtMost(1.0) * exp(-t * 9.5)
            val note1 = env1 * (0.78 * sin(2.0 * PI * f1 * t) + 0.22 * sin(2.0 * PI * f1Overtone * t))

            // Note 2 envelope (enters gracefully at 95ms)
            val t2 = t - secondNoteDelaySec
            val note2 = if (t2 > 0.0) {
                val env2 = (t2 / 0.007).coerceAtMost(1.0) * exp(-t2 * 8.2)
                env2 * (0.80 * sin(2.0 * PI * f2 * t2) + 0.20 * sin(2.0 * PI * f2Overtone * t2))
            } else {
                0.0
            }

            // Soft fade-out tail on last 15ms to guarantee zero click
            val remaining = durationSec - t
            val tailFade = if (remaining < 0.015) (remaining / 0.015).coerceIn(0.0, 1.0) else 1.0

            val mixed = ((note1 + note2 * 0.85) * 0.26 * tailFade).coerceIn(-0.95, 0.95)
            samples[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }
}
