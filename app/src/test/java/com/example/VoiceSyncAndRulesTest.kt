package com.example

import com.example.audio.VoiceEventDeduplicator
import com.example.game.HouseRules
import com.example.game.PenaltyRuleMode
import com.example.game.VoiceEvent
import com.example.game.VoiceEventType
import com.example.network.LanProtocol
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VoiceSyncAndRulesTest {

    @Test
    fun voiceDeduplicator_rejectsDuplicatesAndStaleReconnectEvents() {
        val dedup = VoiceEventDeduplicator(maxTrackedIds = 3)
        val e1 = VoiceEvent(eventId = "ev-1", type = VoiceEventType.SPECIAL_CARD, phrase = "Pick two!", timestampMs = 10_000L)
        val e2 = VoiceEvent(eventId = "ev-2", type = VoiceEventType.PENALTY_CANCELLED, phrase = "Cancelled!", timestampMs = 20_000L)
        val stale = VoiceEvent(eventId = "ev-old", type = VoiceEventType.SPECIAL_CARD, phrase = "Old event", timestampMs = 1_000L)

        assertTrue(dedup.shouldPlay(e1))
        assertFalse(dedup.shouldPlay(e1)) // Exact duplicate ID rejected

        dedup.setReconnectBaseline(15_000L)
        assertFalse(dedup.shouldPlay(stale)) // Too old compared to reconnect baseline
        assertTrue(dedup.shouldPlay(e2))

        // Cap eviction check: fill beyond 3 IDs
        val e3 = VoiceEvent(eventId = "ev-3", type = VoiceEventType.LAST_CARD, phrase = "Three", timestampMs = 21_000L)
        val e4 = VoiceEvent(eventId = "ev-4", type = VoiceEventType.CHECK_UP, phrase = "Four", timestampMs = 22_000L)
        assertTrue(dedup.shouldPlay(e3))
        assertTrue(dedup.shouldPlay(e4))
    }

    @Test
    fun lanProtocol_keepsRoomNameSeparateFromHostIdentity() {
        val beacon = LanProtocol.encodeDiscoveryBeacon(
            roomId = "room_999",
            roomName = "Victoria Island Lounge",
            hostUserId = "uid_chimex",
            hostUsername = "ChimexPro",
            port = 45455,
            playerCount = 2,
            maxPlayers = 4,
            modeLabel = "Local Match",
            requiresPassword = false
        )
        val decoded = LanProtocol.decodeDiscoveryBeacon(beacon, "192.168.43.1")
        assertNotNull(decoded)
        assertEquals("room_999", decoded!!.roomId)
        assertEquals("Victoria Island Lounge", decoded.roomName)
        assertEquals("uid_chimex", decoded.hostUserId)
        assertEquals("ChimexPro", decoded.hostUsername)

        val voiceMsg = LanProtocol.encodeVoiceEvent(
            VoiceEvent(
                eventId = "lan-ev-42",
                type = VoiceEventType.ROOM_FULL,
                phrase = "Room is full! Get ready to play.",
                actorName = "ChimexPro",
                timestampMs = 50_000L
            )
        )
        val parsed = JSONObject(voiceMsg)
        assertEquals(LanProtocol.TYPE_VOICE_EVENT, parsed.getString("type"))
        val decodedVoice = VoiceEvent.fromJson(parsed.getJSONObject("voiceEvent"))
        assertNotNull(decodedVoice)
        assertEquals("lan-ev-42", decodedVoice!!.eventId)
        assertEquals(VoiceEventType.ROOM_FULL, decodedVoice.type)
    }

    @Test
    fun houseRulesJson_defaultsToCancelOnDefenseAndRoundTripsStackMode() {
        val defaultDecoded = HouseRules.fromJson(JSONObject())
        assertEquals(PenaltyRuleMode.CANCEL_ON_DEFENSE, defaultDecoded.penaltyRuleMode)

        val stackRules = HouseRules(penaltyRuleMode = PenaltyRuleMode.STACK_PENALTIES)
        val roundTripped = HouseRules.fromJson(stackRules.toJson())
        assertEquals(PenaltyRuleMode.STACK_PENALTIES, roundTripped.penaltyRuleMode)
    }
}
