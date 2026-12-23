package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.game.SpecialEffect
import com.example.game.VoiceEvent
import com.example.game.VoiceEventType
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

enum class VoiceStyle(val code: String, val label: String, val pitch: Float, val rate: Float) {
    NIGERIAN_CLASSIC("NIGERIAN_CLASSIC", "Naija Classic", 1.0f, 1.02f),
    NIGERIAN_HYPE("NIGERIAN_HYPE", "Lagos Hype", 1.12f, 1.14f),
    CALM_GUIDE("CALM_GUIDE", "Calm Guide", 0.94f, 0.92f)
}

/**
 * Pure JVM helper that prevents duplicate playback of synchronized [VoiceEvent]s
 * and drops stale pre-reconnect events. Shared by [NigerianVoiceEngine] and unit tests.
 */
class VoiceEventDeduplicator(private val maxTrackedIds: Int = 250) {
    private val seenIds = LinkedHashSet<String>()
    private var minTimestampMs: Long = 0L

    @Synchronized
    fun setReconnectBaseline(timestampMs: Long) {
        minTimestampMs = timestampMs
    }

    @Synchronized
    fun markSeen(eventId: String) {
        if (eventId.isBlank()) return
        if (seenIds.size >= maxTrackedIds) {
            val iterator = seenIds.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            }
        }
        seenIds.add(eventId)
    }

    /**
     * Returns true if the event should be announced now, false if it is duplicate or stale.
     */
    @Synchronized
    fun shouldPlay(event: VoiceEvent, staleToleranceMs: Long = 8_000L): Boolean {
        if (event.eventId.isBlank() || event.phrase.isBlank()) return false
        if (seenIds.contains(event.eventId)) return false
        if (minTimestampMs > 0L && event.timestampMs + staleToleranceMs < minTimestampMs) {
            markSeen(event.eventId)
            return false
        }
        markSeen(event.eventId)
        return true
    }

    @Synchronized
    fun reset() {
        seenIds.clear()
        minTimestampMs = 0L
    }
}

/**
 * Reliable, audio-focus-aware Nigerian English TTS voice announcer for special cards,
 * turn calls, multiplayer lobby events, and game-over announcements.
 *
 * Key guarantees:
 * - Queues phrases until TTS finishes initializing (zero silent drops at launch).
 * - Uses proper AudioAttributes (USAGE_GAME / CONTENT_TYPE_SPEECH) + transient ducking
 *   AudioFocus so Bluetooth headsets and phone speakers route reliably.
 * - Falls back gracefully offline: en-NG -> en-GB -> en-US -> device default.
 * - Deduplicates synchronized [VoiceEvent] IDs so players never hear repeats.
 * - Respects each device's local enabled/volume/style setting independently.
 */
class NigerianVoiceEngine(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val deduplicator = VoiceEventDeduplicator()
    private val pendingQueue = ConcurrentLinkedQueue<QueuedPhrase>()
    private val utteranceCounter = AtomicLong(1L)
    private val activeUtterances = AtomicInteger(0)

    private var tts: TextToSpeech? = null
    @Volatile private var ready = false
    @Volatile private var initializing = false
    @Volatile private var initAttempts = 0
    private var focusRequest: AudioFocusRequest? = null
    private var lastWaitingKey: String = ""
    private var lastWaitingTimeMs: Long = 0L
    private var lastPhraseText: String = ""
    private var lastPhraseAtMs: Long = 0L

    @Volatile var enabled: Boolean = true
    @Volatile var volume: Float = 0.9f
    @Volatile var style: VoiceStyle = VoiceStyle.NIGERIAN_CLASSIC

    private data class QueuedPhrase(
        val text: String,
        val flush: Boolean
    )

    private val gameAudioAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    }

    init {
        initializeTts()
    }

    private fun initializeTts() {
        if (initializing || ready || initAttempts >= 3) return
        initializing = true
        initAttempts++
        try {
            tts = TextToSpeech(appContext) { status ->
                initializing = false
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    configureLocale(engine)
                    try {
                        engine.setAudioAttributes(gameAudioAttributes)
                    } catch (_: Exception) {}
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            activeUtterances.incrementAndGet()
                        }

                        override fun onDone(utteranceId: String?) {
                            if (activeUtterances.decrementAndGet() <= 0) {
                                activeUtterances.set(0)
                                abandonAudioFocus()
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            if (activeUtterances.decrementAndGet() <= 0) {
                                activeUtterances.set(0)
                                abandonAudioFocus()
                            }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            if (activeUtterances.decrementAndGet() <= 0) {
                                activeUtterances.set(0)
                                abandonAudioFocus()
                            }
                        }
                    })
                    ready = true
                    flushPendingQueue()
                } else {
                    ready = false
                }
            }
        } catch (_: Exception) {
            initializing = false
            ready = false
        }
    }

    private fun configureLocale(engine: TextToSpeech) {
        val candidates = listOf(
            Locale.forLanguageTag("en-NG"),
            Locale.UK,
            Locale.US,
            Locale.getDefault()
        )
        for (locale in candidates) {
            val result = try {
                engine.setLanguage(locale)
            } catch (_: Exception) {
                TextToSpeech.LANG_NOT_SUPPORTED
            }
            if (result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED) {
                break
            }
        }
    }

    private fun flushPendingQueue() {
        while (pendingQueue.isNotEmpty()) {
            val next = pendingQueue.poll() ?: break
            speakInternal(next.text, flush = next.flush)
        }
    }

    fun setReconnectBaseline(timestampMs: Long) {
        deduplicator.setReconnectBaseline(timestampMs)
    }

    fun markEventSeen(eventId: String) {
        deduplicator.markSeen(eventId)
    }

    fun resetSessionGuards() {
        deduplicator.reset()
        lastWaitingKey = ""
        lastWaitingTimeMs = 0L
        lastPhraseText = ""
        lastPhraseAtMs = 0L
    }

    fun resetWaitingGuard() {
        lastWaitingKey = ""
        lastWaitingTimeMs = 0L
    }

    /**
     * Plays a synchronized [VoiceEvent] once per unique [VoiceEvent.eventId].
     * Respects local mute/volume settings while still recording the eventId so
     * unmuting later does not replay old announcements.
     */
    fun playVoiceEvent(
        event: VoiceEvent,
        localPlayerId: String? = null,
        winnerId: String? = null
    ): Boolean {
        if (!deduplicator.shouldPlay(event)) return false
        if (!enabled || volume <= 0.02f) return false

        val resolvedPhrase = when (event.type) {
            VoiceEventType.GAME_OVER -> {
                when {
                    winnerId != null && localPlayerId != null && winnerId == localPlayerId ->
                        "Check up! You win!"
                    event.actorName.isNotBlank() ->
                        "Game over! ${event.actorName} wins!"
                    else -> event.phrase
                }
            }
            VoiceEventType.DRAW_RESULT -> "Game over! Match ended in a draw!"
            else -> event.phrase
        }
        val flush = event.type == VoiceEventType.GAME_OVER || event.type == VoiceEventType.DRAW_RESULT
        speak(resolvedPhrase, flush = flush)
        return true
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
        speak(phrase, flush = false)
    }

    fun announcePenaltyCancelled() = speak("Penalty cancelled!", flush = false)
    fun announceWhotShape(shapeName: String) = speak("I need $shapeName!", flush = false)
    fun announceLastCard() = speak("Last card!", flush = false)
    fun announceSemiLast() = speak("Semi last card!", flush = false)
    fun announceDraw() = speak("Game over! Match ended in a draw!", flush = true)

    fun announceCheckUp(winnerName: String, isLocalWinner: Boolean) {
        if (isLocalWinner) speak("Check up! You win!", flush = true)
        else speak("Game over! $winnerName wins!", flush = true)
    }

    fun announceYourTurn() = speak("Your turn!", flush = false)
    fun announcePlayerJoined(name: String) = speak("$name has joined!", flush = false)
    fun announcePlayerLeft(name: String) = speak("$name has left!", flush = false)
    fun announceRoomFull() = speak("Room full! Ready to play!", flush = false)
    fun announceGameStarting() = speak("Game starting! Shuffle up!", flush = true)

    fun announceWaiting(remainingSlots: Int) {
        val key = "wait_$remainingSlots"
        val now = System.currentTimeMillis()
        if (key == lastWaitingKey && now - lastWaitingTimeMs < 15000L) return
        lastWaitingKey = key
        lastWaitingTimeMs = now
        val word = if (remainingSlots == 1) "player" else "players"
        speak("Waiting for $remainingSlots more $word!", flush = false)
    }

    fun speak(text: String, flush: Boolean = false) {
        val clean = text.trim()
        if (clean.isEmpty() || !enabled || volume <= 0.02f) return

        // Suppress identical rapid-fire duplicate speech within 900ms.
        val now = System.currentTimeMillis()
        if (clean.equals(lastPhraseText, ignoreCase = true) && now - lastPhraseAtMs < 900L) {
            return
        }
        lastPhraseText = clean
        lastPhraseAtMs = now

        if (!ready) {
            if (pendingQueue.size > 6) pendingQueue.poll()
            pendingQueue.offer(QueuedPhrase(clean, flush))
            initializeTts()
            return
        }
        speakInternal(clean, flush)
    }

    private fun speakInternal(text: String, flush: Boolean) {
        try {
            val engine = tts ?: return
            requestAudioFocus()
            engine.setPitch(style.pitch)
            engine.setSpeechRate(style.rate)
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
                putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            }
            val mode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val uttId = "whot_${utteranceCounter.getAndIncrement()}"
            engine.speak(text, mode, params, uttId)
        } catch (_: Exception) {
            abandonAudioFocus()
        }
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(gameAudioAttributes)
                    .setWillPauseWhenDucked(false)
                    .build()
                    .also { focusRequest = it }
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            }
        } catch (_: Exception) {}
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(null)
            }
        } catch (_: Exception) {}
    }

    fun shutdown() {
        pendingQueue.clear()
        abandonAudioFocus()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {}
        tts = null
        ready = false
        initializing = false
    }
}
