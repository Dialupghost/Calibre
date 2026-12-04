package com.calibre.launcher.platform.audio

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Procedurally synthesized ultra-short mechanical PCM bursts loaded into SoundPool.
 * - OFF by default (controlled by UserPreferences.synthClickAudioEnabled).
 * - Strictly respects system ringer mode (silent/vibrate) and Do Not Disturb.
 */
class SynthClickAudio(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    private var soundPool: SoundPool? = null
    private var tickSoundId: Int = 0
    private var latchSoundId: Int = 0
    private var initialized = false

    private fun ensureInitialized() {
        if (initialized) return
        initialized = true
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val pool = SoundPool.Builder()
                .setMaxStreams(3)
                .setAudioAttributes(attrs)
                .build()

            val tickFile = writeProceduralWav("calibre_tick.wav", freqHz = 2600.0, durationMs = 11, decay = 320.0)
            val latchFile = writeProceduralWav("calibre_latch.wav", freqHz = 1450.0, durationMs = 22, decay = 180.0)

            tickSoundId = pool.load(tickFile.absolutePath, 1)
            latchSoundId = pool.load(latchFile.absolutePath, 1)
            soundPool = pool
        }
    }

    fun playDetentTick(enabled: Boolean) {
        if (!enabled || !canPlayAudibleFeedback()) return
        ensureInitialized()
        if (tickSoundId != 0) {
            soundPool?.play(tickSoundId, 0.35f, 0.35f, 1, 0, 1.0f)
        }
    }

    fun playLatchClick(enabled: Boolean) {
        if (!enabled || !canPlayAudibleFeedback()) return
        ensureInitialized()
        if (latchSoundId != 0) {
            soundPool?.play(latchSoundId, 0.45f, 0.45f, 1, 0, 1.0f)
        }
    }

    private fun canPlayAudibleFeedback(): Boolean {
        val ringer = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_SILENT
        if (ringer != AudioManager.RINGER_MODE_NORMAL) return false
        val filter = notificationManager?.currentInterruptionFilter
            ?: NotificationManager.INTERRUPTION_FILTER_ALL
        return filter == NotificationManager.INTERRUPTION_FILTER_ALL
    }

    private fun writeProceduralWav(
        fileName: String,
        freqHz: Double,
        durationMs: Int,
        decay: Double
    ): File {
        val sampleRate = 22050
        val numSamples = (sampleRate * durationMs) / 1000
        val pcm = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * decay)
            val wave = sin(2.0 * PI * freqHz * t) * 0.7 + sin(2.0 * PI * (freqHz * 1.9) * t) * 0.3
            pcm[i] = (wave * env * Short.MAX_VALUE * 0.65).toInt().coerceIn(
                Short.MIN_VALUE.toInt(),
                Short.MAX_VALUE.toInt()
            ).toShort()
        }

        val outFile = File(context.cacheDir, fileName)
        val dataSize = numSamples * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1) // PCM
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(dataSize)
        }

        FileOutputStream(outFile).use { fos ->
            fos.write(header.array())
            val buf = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            pcm.forEach { buf.putShort(it) }
            fos.write(buf.array())
        }
        return outFile
    }

    fun release() {
        soundPool?.release()
        soundPool = null
        initialized = false
    }
}
