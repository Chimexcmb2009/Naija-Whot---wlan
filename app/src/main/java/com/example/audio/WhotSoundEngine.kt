package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.game.SoundHint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Self-contained synthesized PCM audio & haptic feedback engine.
 * Works offline with zero external audio assets or licensing concerns.
 */
class WhotSoundEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050

    @Volatile var sfxEnabled: Boolean = true
    @Volatile var sfxVolume: Float = 0.85f
    @Volatile var hapticsEnabled: Boolean = true

    fun playButtonClick() {
        playToneSequence(listOf(640.0 to 35), gain = 0.25f)
        vibrate(12L)
    }

    fun playSound(hint: SoundHint) {
        when (hint) {
            SoundHint.CARD_DEAL -> playNoiseClick(45, 0.22f)
            SoundHint.CARD_PLAY -> {
                playNoiseClick(60, 0.35f)
                playToneSequence(listOf(320.0 to 40, 480.0 to 45), 0.2f)
                vibrate(18L)
            }
            SoundHint.CARD_DRAW -> {
                playNoiseClick(75, 0.28f)
                playToneSequence(listOf(280.0 to 50), 0.16f)
                vibrate(15L)
            }
            SoundHint.HOLD_ON -> {
                playToneSequence(listOf(523.25 to 70, 659.25 to 90), 0.32f)
                vibrate(30L)
            }
            SoundHint.ATTACK -> {
                playToneSequence(listOf(220.0 to 90, 165.0 to 130), 0.42f)
                vibrate(55L)
            }
            SoundHint.DEFENSE_CANCEL -> {
                playToneSequence(listOf(440.0 to 60, 587.33 to 70, 783.99 to 110), 0.36f)
                vibrate(35L)
            }
            SoundHint.SUSPENSION -> {
                playToneSequence(listOf(392.0 to 90, 293.66 to 120), 0.35f)
                vibrate(40L)
            }
            SoundHint.GENERAL_MARKET -> {
                playToneSequence(listOf(392.0 to 65, 493.88 to 65, 587.33 to 110), 0.35f)
                vibrate(45L)
            }
            SoundHint.WHOT_CALL -> {
                playToneSequence(listOf(440.0 to 65, 554.37 to 65, 659.25 to 80, 880.0 to 120), 0.35f)
                vibrate(35L)
            }
            SoundHint.ANNOUNCEMENT -> {
                playToneSequence(listOf(784.0 to 70, 1046.5 to 120), 0.36f)
                vibrate(25L)
            }
            SoundHint.PENALTY -> {
                playToneSequence(listOf(180.0 to 110, 140.0 to 160), 0.4f)
                vibrate(70L)
            }
            SoundHint.VICTORY -> {
                playToneSequence(
                    listOf(523.25 to 95, 659.25 to 95, 783.99 to 95, 1046.5 to 220),
                    0.42f
                )
                vibrate(90L)
            }
            SoundHint.DEFEAT -> {
                playToneSequence(listOf(329.63 to 130, 261.63 to 150, 220.0 to 210), 0.35f)
                vibrate(60L)
            }
            SoundHint.DRAW -> {
                playToneSequence(listOf(392.0 to 110, 440.0 to 110, 392.0 to 160), 0.34f)
                vibrate(45L)
            }
        }
    }

    private fun playToneSequence(notes: List<Pair<Double, Int>>, gain: Float) {
        if (!sfxEnabled || sfxVolume <= 0.01f) return
        scope.launch {
            try {
                val totalSamples = notes.sumOf { (sampleRate * it.second) / 1000 }
                val pcm = ShortArray(totalSamples)
                var offset = 0
                val volume = (gain * sfxVolume).coerceIn(0f, 1f)
                for ((freq, durationMs) in notes) {
                    val count = (sampleRate * durationMs) / 1000
                    for (i in 0 until count) {
                        val t = i.toDouble() / sampleRate
                        val env = exp(-5.0 * i / count)
                        val wave = sin(2.0 * PI * freq * t) * 0.75 + sin(4.0 * PI * freq * t) * 0.25
                        pcm[offset + i] = (wave * env * volume * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    offset += count
                }
                writePcm(pcm)
            } catch (_: Exception) {
            }
        }
    }

    private fun playNoiseClick(durationMs: Int, gain: Float) {
        if (!sfxEnabled || sfxVolume <= 0.01f) return
        scope.launch {
            try {
                val count = (sampleRate * durationMs) / 1000
                val pcm = ShortArray(count)
                val volume = (gain * sfxVolume).coerceIn(0f, 1f)
                var prev = 0.0
                for (i in 0 until count) {
                    val env = exp(-7.0 * i / count)
                    val white = Random.nextDouble(-1.0, 1.0)
                    // Gentle low-pass filter makes it sound like a crisp cardstock snap.
                    prev = prev * 0.55 + white * 0.45
                    pcm[i] = (prev * env * volume * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                writePcm(pcm)
            } catch (_: Exception) {
            }
        }
    }

    private fun writePcm(pcm: ShortArray) {
        val byteSize = pcm.size * 2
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
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(byteSize)
            .build()
        track.write(pcm, 0, pcm.size)
        track.play()
        Thread.sleep((pcm.size * 1000L / sampleRate) + 30L)
        track.stop()
        track.release()
    }

    private fun vibrate(durationMs: Long) {
        if (!hapticsEnabled) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(durationMs)
                }
            }
        } catch (_: Exception) {
        }
    }
}
