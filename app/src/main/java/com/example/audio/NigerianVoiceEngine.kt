package com.example.audio

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import com.example.game.SpecialEffect
import java.util.Locale

enum class VoiceStyle(val code: String, val label: String, val pitch: Float, val rate: Float) {
    NIGERIAN_CLASSIC("NIGERIAN_CLASSIC", "Naija Classic", 1.0f, 1.02f),
    NIGERIAN_HYPE("NIGERIAN_HYPE", "Lagos Hype", 1.12f, 1.14f),
    CALM_GUIDE("CALM_GUIDE", "Calm Guide", 0.94f, 0.92f)
}

/**
 * Nigerian English TTS voice announcer for special cards, turn calls,
 * and live multiplayer lobby events. Prefers en-NG locale when installed
 * and tunes fallback English voices gracefully offline with zero repeated downloads.
 */
class NigerianVoiceEngine(context: Context) {

    private var tts: TextToSpeech? = null
    private var ready = false
    private var lastWaitingKey: String = ""
    private var lastWaitingTimeMs: Long = 0L

    @Volatile var enabled: Boolean = true
    @Volatile var volume: Float = 0.9f
    @Volatile var style: VoiceStyle = VoiceStyle.NIGERIAN_CLASSIC

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    val ngLocale = Locale("en", "NG")
                    val ngResult = engine.setLanguage(ngLocale)
                    if (ngResult == TextToSpeech.LANG_MISSING_DATA || ngResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                        val gbResult = engine.setLanguage(Locale.UK)
                        if (gbResult == TextToSpeech.LANG_MISSING_DATA || gbResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                            engine.setLanguage(Locale.US)
                        }
                    }
                    ready = true
                }
            }
        } catch (_: Exception) {
            ready = false
        }
    }

    fun announceSpecialCard(effect: SpecialEffect) {
        val phrase = when (effect) {
            SpecialEffect.HOLD_ON -> "Hold on!"
            SpecialEffect.PICK_TWO -> "Pick two!"
            SpecialEffect.PICK_THREE -> "Pick three!"
            SpecialEffect.SUSPENSION -> "Suspension!"
            SpecialEffect.GENERAL_MARKET -> "General market!"
            SpecialEffect.WHOT_WILD -> "Whot! Choose your shape!"
            SpecialEffect.NONE -> return
        }
        speak(phrase, flush = true)
    }

    fun announceWhotShape(shapeName: String) {
        speak("I need $shapeName!", flush = true)
    }

    fun announceLastCard() = speak("Last card!", flush = true)
    fun announceSemiLast() = speak("Semi last card!", flush = true)
    fun announceCheckUp(winnerName: String, isLocalWinner: Boolean) {
        if (isLocalWinner) speak("Check up! You win!", flush = true)
        else speak("Game over! $winnerName wins!", flush = true)
    }

    fun announceYourTurn() = speak("Your turn!", flush = false)
    fun announcePlayerJoined(name: String) = speak("$name has joined the game!", flush = true)
    fun announcePlayerLeft(name: String) = speak("$name has left the game!", flush = true)
    fun announceRoomFull() = speak("Room full! Ready to play!", flush = true)
    fun announceGameStarting() = speak("Game starting! Shuffle up!", flush = true)

    fun announceWaiting(remainingSlots: Int) {
        val key = "wait_$remainingSlots"
        val now = System.currentTimeMillis()
        // Never spam identical waiting message repeatedly.
        if (key == lastWaitingKey && now - lastWaitingTimeMs < 15000L) return
        lastWaitingKey = key
        lastWaitingTimeMs = now
        val word = if (remainingSlots == 1) "player" else "players"
        speak("Waiting for $remainingSlots more $word!", flush = true)
    }

    fun resetWaitingGuard() {
        lastWaitingKey = ""
        lastWaitingTimeMs = 0L
    }

    fun speak(text: String, flush: Boolean = true) {
        if (!enabled || !ready || volume <= 0.02f) return
        try {
            val engine = tts ?: return
            engine.setPitch(style.pitch)
            engine.setSpeechRate(style.rate)
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
            }
            val mode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(text, mode, params, "whot_${System.currentTimeMillis()}")
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        ready = false
    }
}
