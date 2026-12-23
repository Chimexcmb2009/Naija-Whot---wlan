package com.example.online

import android.content.Context
import com.example.R
import com.example.game.AiDifficulty
import com.example.game.GameMode
import com.example.game.GamePhase
import com.example.game.GameState
import com.example.game.HouseRules
import com.example.game.PenaltyRuleMode
import com.example.game.PlayerState
import com.example.game.RankingSystem
import com.example.game.SpecialEffect
import com.example.game.VoiceEvent
import com.example.game.VoiceEventType
import com.example.game.WhotCard
import com.example.game.WhotEngine
import com.example.game.WhotShape
import com.example.game.CardPlayEvent
import com.example.game.GameEventBanner
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.random.Random

/**
 * Cloud Firestore repository for online multiplayer profiles, leaderboards,
 * rooms, and private per-player hands.
 * Strictly binds to the custom named database from `R.string.firestore_database_id`.
 */
class OnlineMultiplayerRepository(private val context: Context) {

    private val db: FirebaseFirestore by lazy {
        val dbId = context.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(dbId)
    }

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    private fun currentUid(): String? = try { auth.currentUser?.uid } catch (_: Exception) { null }

    private fun isFirestorePermissionError(error: Throwable): Boolean =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull() != null

    // --- PROFILES & LEADERBOARDS ---

    suspend fun upsertProfile(
        nickname: String,
        avatarIndex: Int,
        photoBase64: String?,
        photoUrl: String? = null,
        regionCode: String,
        eloRating: Int,
        wins: Int,
        losses: Int,
        tournamentsWon: Int,
        level: Int,
        clearPhotoFields: Boolean = false
    ): Result<OnlineProfile> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "online_profiles/$uid"
        return try {
            val docRef = db.collection("online_profiles").document(uid)
            val snap = docRef.get().await()
            val cleanNick = nickname.trim().take(24).ifEmpty { "Naija Champ" }.let {
                if (it.length < 2) "${it}_" else it
            }
            val cleanRegion = regionCode.trim().uppercase().take(6).ifEmpty { "NG" }.let {
                if (it.length < 2) "NG" else it
            }
            val safePhotoUrl = photoUrl?.trim()?.takeIf {
                it.startsWith("https://", ignoreCase = true) && it.length <= 512
            }
            if (!snap.exists()) {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "nickname" to cleanNick,
                    "avatarIndex" to avatarIndex.coerceIn(0, 3),
                    "region" to cleanRegion,
                    "eloRating" to eloRating.coerceIn(100, 4000),
                    "wins" to wins.coerceIn(0, 100000),
                    "losses" to losses.coerceIn(0, 100000),
                    "tournamentsWon" to tournamentsWon.coerceIn(0, 10000),
                    "level" to level.coerceIn(1, 500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!clearPhotoFields && photoBase64 != null) payload["photoBase64"] = photoBase64.take(42000)
                if (!clearPhotoFields && safePhotoUrl != null) payload["photoUrl"] = safePhotoUrl
                docRef.set(payload).await()
            } else {
                val update = mutableMapOf<String, Any?>(
                    "nickname" to cleanNick,
                    "avatarIndex" to avatarIndex.coerceIn(0, 3),
                    "region" to cleanRegion,
                    "eloRating" to eloRating.coerceIn(100, 4000),
                    "wins" to wins.coerceIn(0, 100000),
                    "losses" to losses.coerceIn(0, 100000),
                    "tournamentsWon" to tournamentsWon.coerceIn(0, 10000),
                    "level" to level.coerceIn(1, 500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (clearPhotoFields) {
                    update["photoBase64"] = null
                    update["photoUrl"] = null
                } else {
                    if (photoBase64 != null) update["photoBase64"] = photoBase64.take(42000)
                    if (safePhotoUrl != null) update["photoUrl"] = safePhotoUrl
                }
                docRef.update(update).await()
            }
            val fresh = docRef.get().await()
            Result.success(OnlineProfile.fromMap(fresh.id, fresh.data ?: emptyMap()))
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, path))
        }
    }

    fun observeLeaderboard(regionFilter: String?): Flow<List<OnlineProfile>> {
        if (currentUid() == null) return flowOf(emptyList())
        val baseQuery: Query = db.collection("online_profiles")
            .orderBy("eloRating", Query.Direction.DESCENDING)
            .limit(50)
        return baseQuery.snapshots()
            .map { snapshot ->
                val list = snapshot.documents.mapNotNull { doc ->
                    doc.data?.let { OnlineProfile.fromMap(doc.id, it) }
                }
                if (regionFilter.isNullOrBlank() || regionFilter == "GLOBAL") {
                    list
                } else {
                    list.filter { it.region.equals(regionFilter, ignoreCase = true) }
                }
            }
            .catch { error ->
                if (isFirestorePermissionError(error)) {
                    handleFirestoreError(error, OperationType.LIST, "online_profiles")
                }
                emit(emptyList())
            }
    }

    // --- ROOMS & MATCHMAKING ---

    fun observeWaitingRooms(): Flow<List<OnlineRoom>> {
        if (currentUid() == null) return flowOf(emptyList())
        return db.collection("online_rooms")
            .whereEqualTo("status", "WAITING")
            .limit(30)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.data?.let { OnlineRoom.fromMap(doc.id, it) }
                }.filter { it.isPublic }
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .catch { error ->
                if (isFirestorePermissionError(error)) {
                    handleFirestoreError(error, OperationType.LIST, "online_rooms")
                }
                emit(emptyList())
            }
    }

    fun observeRoom(roomId: String): Flow<OnlineRoom?> {
        if (roomId.isBlank() || currentUid() == null) return flowOf(null)
        return db.collection("online_rooms").document(roomId)
            .snapshots()
            .map { doc ->
                if (doc.exists() && doc.data != null) OnlineRoom.fromMap(doc.id, doc.data!!) else null
            }
            .catch { error ->
                if (isFirestorePermissionError(error)) {
                    handleFirestoreError(error, OperationType.GET, "online_rooms/$roomId")
                }
                emit(null)
            }
    }

    fun observeMyHand(roomId: String): Flow<List<WhotCard>> {
        val uid = currentUid() ?: return flowOf(emptyList())
        if (roomId.isBlank()) return flowOf(emptyList())
        return db.collection("online_rooms").document(roomId)
            .collection("hands").document(uid)
            .snapshots()
            .map { doc ->
                val rawCards = doc.data?.get("cards") as? List<*> ?: return@map emptyList()
                rawCards.mapNotNull { cardFromFirestoreMap(it) }
            }
            .catch { error ->
                if (isFirestorePermissionError(error)) {
                    handleFirestoreError(error, OperationType.GET, "online_rooms/$roomId/hands/$uid")
                }
                emit(emptyList())
            }
    }

    suspend fun createRoom(
        roomName: String,
        nickname: String,
        avatarIndex: Int,
        photoBase64: String?,
        photoUrl: String? = null,
        eloRating: Int,
        maxPlayers: Int,
        isPublic: Boolean,
        isRanked: Boolean,
        roomPassword: String,
        penaltyRuleMode: PenaltyRuleMode = PenaltyRuleMode.CANCEL_ON_DEFENSE
    ): Result<OnlineRoom> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Sign in with Google first."))
        val roomId = "room_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "online_rooms/$roomId"
        return try {
            val code = generateRoomCode()
            // Room name is strictly independent of the host's username.
            val cleanName = roomName.trim().take(40).ifEmpty { "Online Whot Room" }
            val cleanHostName = nickname.trim().take(24).ifEmpty { "Host" }
            val passHash = roomPassword.trim().takeIf { it.isNotEmpty() }?.let { RankingSystem.sha256Hex(it) }
            val hostSummary = OnlinePlayerSummary(
                uid = uid,
                name = cleanHostName,
                avatarIndex = avatarIndex.coerceIn(0, 3),
                photoBase64 = photoBase64?.take(42000),
                photoUrl = sanitizePhotoUrl(photoUrl),
                eloRating = eloRating.coerceIn(100, 4000),
                cardCount = 0,
                isHost = true,
                isAi = false,
                isConnected = true
            )
            val payload = mapOf(
                "roomName" to cleanName,
                "roomCode" to code,
                "hostId" to uid,
                "hostName" to cleanHostName,
                "hostUserId" to uid,
                "hostUsername" to cleanHostName,
                "status" to "WAITING",
                "isPublic" to isPublic,
                "isRanked" to isRanked,
                "passwordHash" to passHash,
                "maxPlayers" to maxPlayers.coerceIn(2, 5),
                "memberUids" to listOf(uid),
                "playersData" to listOf(hostSummary.toMap()),
                "activeShape" to WhotShape.CIRCLE.name,
                "topCardShape" to WhotShape.CIRCLE.name,
                "topCardNumber" to 1,
                "currentPlayerIndex" to 0,
                "marketCount" to 54,
                "pendingPickCount" to 0,
                "pendingAttackType" to "NONE",
                "penaltyRuleMode" to penaltyRuleMode.name,
                "roundNumber" to 1,
                "eventSequence" to 1L,
                "bannerTitle" to "Waiting for players",
                "bannerSubtitle" to "Room code: $code",
                "bannerEffect" to "NONE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            db.collection("online_rooms").document(roomId).set(payload).await()
            val fresh = db.collection("online_rooms").document(roomId).get().await()
            Result.success(OnlineRoom.fromMap(fresh.id, fresh.data ?: emptyMap()))
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.CREATE, path))
        }
    }

    suspend fun findQuickMatch(
        nickname: String,
        avatarIndex: Int,
        photoBase64: String?,
        photoUrl: String? = null,
        eloRating: Int,
        isRanked: Boolean
    ): Result<OnlineRoom> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Sign in with Google first."))
        return try {
            val snap = db.collection("online_rooms")
                .whereEqualTo("status", "WAITING")
                .limit(25)
                .get()
                .await()
            val candidate = snap.documents
                .mapNotNull { doc -> doc.data?.let { OnlineRoom.fromMap(doc.id, it) } }
                .firstOrNull { room ->
                    room.isPublic &&
                        !room.requiresPassword &&
                        room.isRanked == isRanked &&
                        room.memberUids.size < room.maxPlayers &&
                        !room.memberUids.contains(uid)
                }

            if (candidate != null) {
                joinRoomInternal(candidate, nickname, avatarIndex, photoBase64, photoUrl, eloRating, "")
            } else {
                createRoom(
                    roomName = if (isRanked) "Ranked Arena" else "Casual Table",
                    nickname = nickname,
                    avatarIndex = avatarIndex,
                    photoBase64 = photoBase64,
                    photoUrl = photoUrl,
                    eloRating = eloRating,
                    maxPlayers = 4,
                    isPublic = true,
                    isRanked = isRanked,
                    roomPassword = ""
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.LIST, "online_rooms"))
        }
    }

    suspend fun joinRoomByCode(
        roomCode: String,
        roomPassword: String,
        nickname: String,
        avatarIndex: Int,
        photoBase64: String?,
        photoUrl: String? = null,
        eloRating: Int
    ): Result<OnlineRoom> {
        val cleanCode = roomCode.trim().uppercase()
        if (cleanCode.length < 4) return Result.failure(IllegalArgumentException("Enter a valid room code."))
        return try {
            val snap = db.collection("online_rooms")
                .whereEqualTo("status", "WAITING")
                .whereEqualTo("roomCode", cleanCode)
                .limit(5)
                .get()
                .await()
            val doc = snap.documents.firstOrNull()
                ?: return Result.failure(IllegalStateException("No open room found with code $cleanCode."))
            val room = OnlineRoom.fromMap(doc.id, doc.data ?: emptyMap())
            joinRoomInternal(room, nickname, avatarIndex, photoBase64, photoUrl, eloRating, roomPassword)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.LIST, "online_rooms"))
        }
    }

    suspend fun joinExistingRoom(
        room: OnlineRoom,
        roomPassword: String,
        nickname: String,
        avatarIndex: Int,
        photoBase64: String?,
        photoUrl: String? = null,
        eloRating: Int
    ): Result<OnlineRoom> = joinRoomInternal(room, nickname, avatarIndex, photoBase64, photoUrl, eloRating, roomPassword)

    private suspend fun joinRoomInternal(
        room: OnlineRoom,
        nickname: String,
        avatarIndex: Int,
        photoBase64: String?,
        photoUrl: String?,
        eloRating: Int,
        roomPassword: String
    ): Result<OnlineRoom> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Sign in with Google first."))
        if (room.status != "WAITING") return Result.failure(IllegalStateException("Room already started."))
        if (room.requiresPassword && !room.memberUids.contains(uid)) {
            val providedHash = RankingSystem.sha256Hex(roomPassword.trim())
            if (providedHash != room.passwordHash) {
                return Result.failure(IllegalStateException("Incorrect room password."))
            }
        }
        val path = "online_rooms/${room.id}"
        return try {
            if (room.memberUids.contains(uid)) return Result.success(room)
            if (room.memberUids.size >= room.maxPlayers) {
                return Result.failure(IllegalStateException("Room is already full."))
            }
            val cleanName = nickname.trim().take(24).ifEmpty { "Player" }
            val newMemberUids = (room.memberUids + uid).distinct().take(room.maxPlayers)
            val newPlayers = room.playersData.toMutableList()
            if (newPlayers.none { it.uid == uid }) {
                newPlayers.add(
                    OnlinePlayerSummary(
                        uid = uid,
                        name = cleanName,
                        avatarIndex = avatarIndex.coerceIn(0, 3),
                        photoBase64 = photoBase64?.take(42000),
                        photoUrl = sanitizePhotoUrl(photoUrl),
                        eloRating = eloRating.coerceIn(100, 4000),
                        cardCount = 0,
                        isHost = false,
                        isAi = false,
                        isConnected = true
                    )
                )
            }
            val isFullNow = newPlayers.size >= room.maxPlayers
            val bannerTitle = if (isFullNow) "ROOM FULL!" else "$cleanName joined"
            val bannerSubtitle = if (isFullNow) "Ready to start match" else "${room.maxPlayers - newPlayers.size} slot(s) remaining"
            val nextSeq = room.eventSequence + 1L
            val nowMs = System.currentTimeMillis()
            db.collection("online_rooms").document(room.id).update(
                mapOf(
                    "memberUids" to newMemberUids,
                    "playersData" to newPlayers.map { it.toMap() },
                    "bannerTitle" to bannerTitle,
                    "bannerSubtitle" to bannerSubtitle,
                    "bannerEffect" to "NONE",
                    "voiceEventId" to "${room.id}_${nextSeq}_${if (isFullNow) "ROOM_FULL" else "PLAYER_JOINED"}",
                    "voiceEventType" to if (isFullNow) VoiceEventType.ROOM_FULL.name else VoiceEventType.PLAYER_JOINED.name,
                    "voiceEventPhrase" to if (isFullNow) "Room full! Ready to play!" else "$cleanName has joined!",
                    "voiceEventActor" to cleanName,
                    "voiceEventTimeMs" to nowMs,
                    "eventSequence" to nextSeq,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val fresh = db.collection("online_rooms").document(room.id).get().await()
            Result.success(OnlineRoom.fromMap(fresh.id, fresh.data ?: emptyMap()))
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, path))
        }
    }

    // --- GAME START & MOVES ---

    suspend fun startOnlineMatch(
        room: OnlineRoom,
        fillEmptyWithAi: Boolean,
        aiDifficulty: AiDifficulty
    ): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not signed in."))
        if (room.hostId != uid) return Result.failure(IllegalStateException("Only the host can start the match."))
        val path = "online_rooms/${room.id}"
        return try {
            val participants = room.playersData.toMutableList()
            if (fillEmptyWithAi && participants.size < room.maxPlayers) {
                val aiRoster = listOf(
                    Triple("Adaeze", 1, RankingSystem.aiEloForDifficulty(aiDifficulty) + 20),
                    Triple("Chinedu", 2, RankingSystem.aiEloForDifficulty(aiDifficulty) - 10),
                    Triple("Zainab", 3, RankingSystem.aiEloForDifficulty(aiDifficulty) + 35),
                    Triple("Tunde", 0, RankingSystem.aiEloForDifficulty(aiDifficulty))
                )
                var idx = 0
                while (participants.size < room.maxPlayers) {
                    val (name, av, elo) = aiRoster[idx % aiRoster.size]
                    participants.add(
                        OnlinePlayerSummary(
                            uid = "ai_${idx + 1}",
                            name = "$name (AI)",
                            avatarIndex = av,
                            eloRating = elo,
                            cardCount = 0,
                            isHost = false,
                            isAi = true,
                            isConnected = true
                        )
                    )
                    idx++
                }
            }
            if (participants.size < 2) {
                return Result.failure(IllegalStateException("At least 2 players are required."))
            }

            val enginePlayers = participants.map { p ->
                PlayerState(
                    id = p.uid,
                    name = p.name,
                    avatarIndex = p.avatarIndex,
                    photoBase64 = p.photoBase64,
                    photoUrl = p.photoUrl,
                    eloRating = p.eloRating,
                    isAi = p.isAi,
                    difficulty = aiDifficulty,
                    isHost = p.isHost
                )
            }
            val rules = HouseRules(penaltyRuleMode = PenaltyRuleMode.fromName(room.penaltyRuleMode))
            val started = WhotEngine.startNewGame(enginePlayers, GameMode.ONLINE_MULTIPLAYER, rules)
            val top = started.topCard ?: WhotCard("init_1", WhotShape.CIRCLE, 1)
            val nextSeq = room.eventSequence + 1L
            val nowMs = System.currentTimeMillis()

            val batch = db.batch()
            val roomRef = db.collection("online_rooms").document(room.id)
            val updatedSummaries = started.players.map { ps ->
                OnlinePlayerSummary(
                    uid = ps.id,
                    name = ps.name,
                    avatarIndex = ps.avatarIndex,
                    photoBase64 = ps.photoBase64,
                    photoUrl = ps.photoUrl,
                    eloRating = ps.eloRating,
                    cardCount = ps.hand.size,
                    isHost = ps.isHost,
                    isAi = ps.isAi,
                    isConnected = true,
                    announcedLastCard = false
                ).toMap()
            }
            batch.update(
                roomRef,
                mapOf(
                    "status" to "PLAYING",
                    "playersData" to updatedSummaries,
                    "activeShape" to started.activeShape.name,
                    "topCardShape" to top.shape.name,
                    "topCardNumber" to top.number,
                    "currentPlayerIndex" to started.currentPlayerIndex,
                    "marketCount" to started.marketCount,
                    "pendingPickCount" to 0,
                    "pendingAttackType" to "NONE",
                    "penaltyRuleMode" to rules.penaltyRuleMode.name,
                    "roundNumber" to started.roundNumber,
                    "eventSequence" to nextSeq,
                    "bannerTitle" to "Match Started!",
                    "bannerSubtitle" to "${started.currentPlayer.name} goes first",
                    "bannerEffect" to "NONE",
                    "lastMoveIsDraw" to false,
                    "lastMoveDrawCount" to 1,
                    "voiceEventId" to "${room.id}_${nextSeq}_GAME_STARTING",
                    "voiceEventType" to VoiceEventType.GAME_STARTING.name,
                    "voiceEventPhrase" to "Game starting! Shuffle up!",
                    "voiceEventActor" to started.currentPlayer.name,
                    "voiceEventTimeMs" to nowMs,
                    "matchStartTimeMs" to nowMs,
                    "matchDurationMs" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            // Write each human player's private hand doc (AI hands are kept off-table on host)
            started.players.filter { !it.isAi }.forEach { ps ->
                val handRef = roomRef.collection("hands").document(ps.id)
                batch.set(
                    handRef,
                    mapOf(
                        "ownerId" to ps.id,
                        "roomId" to room.id,
                        "memberUids" to room.memberUids,
                        "cards" to ps.hand.map { cardToFirestoreMap(it) },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, path))
        }
    }

    suspend fun playOnlineCard(
        room: OnlineRoom,
        myHand: List<WhotCard>,
        card: WhotCard,
        chosenShape: WhotShape?
    ): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not signed in."))
        val myIdx = room.playersData.indexOfFirst { it.uid == uid }
        if (myIdx < 0 || room.currentPlayerIndex != myIdx) {
            return Result.failure(IllegalStateException("Wait for your turn."))
        }
        val topCard = WhotCard("top", WhotShape.fromName(room.topCardShape), room.topCardNumber)
        val activeShape = WhotShape.fromName(room.activeShape)
        val pendingAttack = SpecialEffect.entries.firstOrNull { it.name == room.pendingAttackType } ?: SpecialEffect.NONE
        val cancelOnDefense = PenaltyRuleMode.fromName(room.penaltyRuleMode) == PenaltyRuleMode.CANCEL_ON_DEFENSE

        val legal = if (room.pendingPickCount > 0) {
            (pendingAttack == SpecialEffect.PICK_TWO && card.number == 2) ||
                (pendingAttack == SpecialEffect.PICK_THREE && card.number == 5)
        } else {
            card.shape == WhotShape.WHOT || card.shape == activeShape || card.number == topCard.number
        }
        if (!legal) return Result.failure(IllegalStateException("Match ${activeShape.displayName} or ${topCard.number}."))

        val remainingHand = myHand.filterNot { it.id == card.id }
        val newActiveShape = if (card.shape == WhotShape.WHOT) chosenShape ?: WhotShape.CIRCLE else card.shape
        val n = room.playersData.size
        val actorName = room.playersData[myIdx].name
        val nextSeq = room.eventSequence + 1L
        val nowMs = System.currentTimeMillis()

        var nextIdx = (myIdx + 1) % n
        var pendingPick = room.pendingPickCount
        var nextAttack = pendingAttack
        var bannerTitle = actorName
        var bannerSubtitle = "${card.shape.displayName} ${card.number}"
        var bannerEffect = card.effect
        var status = "PLAYING"
        var winnerId: String? = null
        var durationMs = room.matchDurationMs
        var voiceType: VoiceEventType? = null
        var voicePhrase = ""
        val isDefendingPenalty = room.pendingPickCount > 0 &&
            (card.effect == SpecialEffect.PICK_TWO || card.effect == SpecialEffect.PICK_THREE)

        if (remainingHand.isEmpty()) {
            status = "ROUND_OVER"
            winnerId = uid
            durationMs = if (room.matchStartTimeMs > 0L) (nowMs - room.matchStartTimeMs).coerceAtLeast(1000L) else 1000L
            bannerTitle = "Check Up!"
            bannerSubtitle = "$actorName won the match!"
            voiceType = VoiceEventType.GAME_OVER
            voicePhrase = "Game over! $actorName wins!"
        } else {
            when (card.effect) {
                SpecialEffect.HOLD_ON -> {
                    nextIdx = myIdx
                    bannerTitle = "Hold On!"
                    bannerSubtitle = "$actorName plays again"
                    voiceType = VoiceEventType.SPECIAL_CARD
                    voicePhrase = "Hold on!"
                }
                SpecialEffect.PICK_TWO -> {
                    if (isDefendingPenalty && cancelOnDefense) {
                        pendingPick = 0
                        nextAttack = SpecialEffect.NONE
                        bannerEffect = SpecialEffect.NONE
                        bannerTitle = "Defended! Cancelled!"
                        bannerSubtitle = "$actorName cancelled the penalty!"
                        voiceType = VoiceEventType.PENALTY_CANCELLED
                        voicePhrase = "Penalty cancelled!"
                    } else if (isDefendingPenalty) {
                        pendingPick += 2
                        nextAttack = SpecialEffect.PICK_TWO
                        bannerTitle = "Pick $pendingPick!"
                        bannerSubtitle = "Penalty stacked: $pendingPick"
                        voiceType = VoiceEventType.SPECIAL_CARD
                        voicePhrase = "Pick $pendingPick!"
                    } else {
                        pendingPick = 2
                        nextAttack = SpecialEffect.PICK_TWO
                        bannerTitle = "Pick Two!"
                        bannerSubtitle = "$actorName attacks with Pick Two"
                        voiceType = VoiceEventType.SPECIAL_CARD
                        voicePhrase = "Pick two!"
                    }
                }
                SpecialEffect.PICK_THREE -> {
                    if (isDefendingPenalty && cancelOnDefense) {
                        pendingPick = 0
                        nextAttack = SpecialEffect.NONE
                        bannerEffect = SpecialEffect.NONE
                        bannerTitle = "Defended! Cancelled!"
                        bannerSubtitle = "$actorName cancelled the penalty!"
                        voiceType = VoiceEventType.PENALTY_CANCELLED
                        voicePhrase = "Penalty cancelled!"
                    } else if (isDefendingPenalty) {
                        pendingPick += 3
                        nextAttack = SpecialEffect.PICK_THREE
                        bannerTitle = "Pick $pendingPick!"
                        bannerSubtitle = "Penalty stacked: $pendingPick"
                        voiceType = VoiceEventType.SPECIAL_CARD
                        voicePhrase = "Pick $pendingPick!"
                    } else {
                        pendingPick = 3
                        nextAttack = SpecialEffect.PICK_THREE
                        bannerTitle = "Pick Three!"
                        bannerSubtitle = "$actorName attacks with Pick Three"
                        voiceType = VoiceEventType.SPECIAL_CARD
                        voicePhrase = "Pick three!"
                    }
                }
                SpecialEffect.SUSPENSION -> {
                    nextIdx = (myIdx + 2) % n
                    bannerTitle = "Suspension!"
                    bannerSubtitle = "${room.playersData[(myIdx + 1) % n].name} skipped"
                    voiceType = VoiceEventType.SPECIAL_CARD
                    voicePhrase = "Suspension!"
                }
                SpecialEffect.GENERAL_MARKET -> {
                    nextIdx = myIdx
                    bannerTitle = "General Market!"
                    bannerSubtitle = "Everyone else picks 1"
                    voiceType = VoiceEventType.SPECIAL_CARD
                    voicePhrase = "General market!"
                }
                SpecialEffect.WHOT_WILD -> {
                    bannerTitle = "Whot!"
                    bannerSubtitle = "I need ${newActiveShape.displayName}!"
                    voiceType = VoiceEventType.WHOT_SHAPE_CHOSEN
                    voicePhrase = "Whot! I need ${newActiveShape.displayName}!"
                }
                SpecialEffect.NONE -> Unit
            }
        }

        val updatedPlayers = room.playersData.mapIndexed { idx, p ->
            if (idx == myIdx) p.copy(cardCount = remainingHand.size, announcedLastCard = remainingHand.size == 1)
            else p
        }.map { it.toMap() }

        val path = "online_rooms/${room.id}"
        return try {
            val batch = db.batch()
            val roomRef = db.collection("online_rooms").document(room.id)
            val handRef = roomRef.collection("hands").document(uid)
            batch.update(
                handRef,
                mapOf(
                    "cards" to remainingHand.map { cardToFirestoreMap(it) },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val roomUpdate = mutableMapOf<String, Any>(
                "status" to status,
                "playersData" to updatedPlayers,
                "activeShape" to newActiveShape.name,
                "topCardShape" to card.shape.name,
                "topCardNumber" to card.number,
                "currentPlayerIndex" to nextIdx,
                "pendingPickCount" to pendingPick,
                "pendingAttackType" to nextAttack.name,
                "eventSequence" to nextSeq,
                "bannerTitle" to bannerTitle.take(60),
                "bannerSubtitle" to bannerSubtitle.take(120),
                "bannerEffect" to bannerEffect.name,
                "lastMoverId" to uid,
                "lastMovedCardShape" to card.shape.name,
                "lastMovedCardNumber" to card.number,
                "lastMoveIsDraw" to false,
                "lastMoveDrawCount" to 1,
                "matchDurationMs" to durationMs,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (voiceType != null && voicePhrase.isNotEmpty()) {
                roomUpdate["voiceEventId"] = "${room.id}_${nextSeq}_${voiceType.name}"
                roomUpdate["voiceEventType"] = voiceType.name
                roomUpdate["voiceEventPhrase"] = voicePhrase.take(120)
                roomUpdate["voiceEventActor"] = actorName.take(24)
                roomUpdate["voiceEventTimeMs"] = nowMs
            }
            if (winnerId != null) roomUpdate["winnerId"] = winnerId
            batch.update(roomRef, roomUpdate)
            batch.commit().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, path))
        }
    }

    suspend fun drawOnlineMarket(
        room: OnlineRoom,
        myHand: List<WhotCard>
    ): Result<Unit> {
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Not signed in."))
        val myIdx = room.playersData.indexOfFirst { it.uid == uid }
        if (myIdx < 0 || room.currentPlayerIndex != myIdx) {
            return Result.failure(IllegalStateException("Wait for your turn."))
        }
        val drawCount = if (room.pendingPickCount > 0) room.pendingPickCount else 1
        val freshDeck = WhotEngine.createStandardDeck().shuffled(Random(System.nanoTime()))
        val drawn = freshDeck.take(drawCount).mapIndexed { i, c ->
            c.copy(id = "d_${System.currentTimeMillis()}_${i}_${c.shape.name}_${c.number}")
        }
        val updatedHand = myHand + drawn
        val n = room.playersData.size
        val nextIdx = (myIdx + 1) % n
        val updatedPlayers = room.playersData.mapIndexed { idx, p ->
            if (idx == myIdx) p.copy(cardCount = updatedHand.size, announcedLastCard = false)
            else p
        }.map { it.toMap() }
        val newMarketCount = (room.marketCount - drawCount).coerceAtLeast(10)

        val path = "online_rooms/${room.id}"
        return try {
            val batch = db.batch()
            val roomRef = db.collection("online_rooms").document(room.id)
            batch.update(
                roomRef.collection("hands").document(uid),
                mapOf(
                    "cards" to updatedHand.map { cardToFirestoreMap(it) },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                roomRef,
                mapOf(
                    "playersData" to updatedPlayers,
                    "currentPlayerIndex" to nextIdx,
                    "marketCount" to newMarketCount,
                    "pendingPickCount" to 0,
                    "pendingAttackType" to "NONE",
                    "eventSequence" to room.eventSequence + 1L,
                    "bannerTitle" to if (drawCount > 1) "Picked $drawCount" else "Market",
                    "bannerSubtitle" to "${room.playersData[myIdx].name} drew $drawCount card(s)",
                    "bannerEffect" to "NONE",
                    "lastMoverId" to uid,
                    "lastMoveIsDraw" to true,
                    "lastMoveDrawCount" to drawCount.coerceIn(1, 10),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, path))
        }
    }

    suspend fun executeOnlineAiTurn(
        room: OnlineRoom,
        aiDifficulty: AiDifficulty
    ): Result<Unit> {
        val uid = currentUid() ?: return Result.success(Unit)
        if (room.hostId != uid || room.status != "PLAYING") return Result.success(Unit)
        val idx = room.currentPlayerIndex.coerceIn(0, (room.playersData.size - 1).coerceAtLeast(0))
        val aiPlayer = room.playersData.getOrNull(idx) ?: return Result.success(Unit)
        if (!aiPlayer.isAi) return Result.success(Unit)

        val n = room.playersData.size
        val topCard = WhotCard("top", WhotShape.fromName(room.topCardShape), room.topCardNumber)
        val activeShape = WhotShape.fromName(room.activeShape)
        val pendingAttack = SpecialEffect.entries.firstOrNull { it.name == room.pendingAttackType } ?: SpecialEffect.NONE

        val deck = WhotEngine.createStandardDeck().shuffled(Random(System.nanoTime()))
        val canDefend = room.pendingPickCount > 0 && Random.nextFloat() < when (aiDifficulty) {
            AiDifficulty.EASY -> 0.1f
            AiDifficulty.NORMAL -> 0.25f
            AiDifficulty.HARD -> 0.4f
        }
        val playCard: WhotCard? = when {
            room.pendingPickCount > 0 && canDefend -> {
                val targetNum = if (pendingAttack == SpecialEffect.PICK_THREE) 5 else 2
                deck.firstOrNull { it.number == targetNum }
            }
            room.pendingPickCount > 0 -> null
            Random.nextFloat() < 0.72f -> {
                deck.firstOrNull { it.shape == activeShape || it.number == topCard.number }
            }
            else -> null
        }

        val roomRef = db.collection("online_rooms").document(room.id)
        val cancelOnDefense = PenaltyRuleMode.fromName(room.penaltyRuleMode) == PenaltyRuleMode.CANCEL_ON_DEFENSE
        val nextSeq = room.eventSequence + 1L
        val nowMs = System.currentTimeMillis()
        return try {
            if (playCard == null) {
                val drawCount = if (room.pendingPickCount > 0) room.pendingPickCount else 1
                val newCount = (aiPlayer.cardCount + drawCount).coerceAtMost(20)
                val updatedPlayers = room.playersData.mapIndexed { i, p ->
                    if (i == idx) p.copy(cardCount = newCount, announcedLastCard = false) else p
                }.map { it.toMap() }
                roomRef.update(
                    mapOf(
                        "playersData" to updatedPlayers,
                        "currentPlayerIndex" to (idx + 1) % n,
                        "marketCount" to (room.marketCount - drawCount).coerceAtLeast(10),
                        "pendingPickCount" to 0,
                        "pendingAttackType" to "NONE",
                        "eventSequence" to nextSeq,
                        "bannerTitle" to aiPlayer.name,
                        "bannerSubtitle" to if (drawCount > 1) "Picked $drawCount cards" else "Picked from Market",
                        "bannerEffect" to "NONE",
                        "lastMoverId" to aiPlayer.uid,
                        "lastMoveIsDraw" to true,
                        "lastMoveDrawCount" to drawCount.coerceIn(1, 10),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val newCount = (aiPlayer.cardCount - 1).coerceAtLeast(0)
                val chosenShape = if (playCard.shape == WhotShape.WHOT) {
                    WhotShape.selectableShapes.random()
                } else playCard.shape
                var nextIdx = (idx + 1) % n
                var pendingPick = room.pendingPickCount
                var nextAttack = pendingAttack
                var bannerEffect = playCard.effect
                var status = "PLAYING"
                var winnerId: String? = null
                var durationMs = room.matchDurationMs
                var title = aiPlayer.name
                var sub = "${playCard.shape.displayName} ${playCard.number}"
                var voiceType: VoiceEventType? = null
                var voicePhrase = ""
                val isDefendingPenalty = room.pendingPickCount > 0 &&
                    (playCard.effect == SpecialEffect.PICK_TWO || playCard.effect == SpecialEffect.PICK_THREE)

                if (newCount == 0) {
                    status = "ROUND_OVER"
                    winnerId = aiPlayer.uid
                    durationMs = if (room.matchStartTimeMs > 0L) (nowMs - room.matchStartTimeMs).coerceAtLeast(1000L) else 1000L
                    title = "Check Up!"
                    sub = "${aiPlayer.name} won!"
                    voiceType = VoiceEventType.GAME_OVER
                    voicePhrase = "Game over! ${aiPlayer.name} wins!"
                } else when (playCard.effect) {
                    SpecialEffect.HOLD_ON -> {
                        nextIdx = idx; title = "Hold On!"
                        voiceType = VoiceEventType.SPECIAL_CARD; voicePhrase = "Hold on!"
                    }
                    SpecialEffect.PICK_TWO -> {
                        if (isDefendingPenalty && cancelOnDefense) {
                            pendingPick = 0; nextAttack = SpecialEffect.NONE; bannerEffect = SpecialEffect.NONE
                            title = "Defended! Cancelled!"; sub = "${aiPlayer.name} cancelled the penalty!"
                            voiceType = VoiceEventType.PENALTY_CANCELLED; voicePhrase = "Penalty cancelled!"
                        } else if (isDefendingPenalty) {
                            pendingPick += 2; nextAttack = SpecialEffect.PICK_TWO; title = "Pick $pendingPick!"
                            voiceType = VoiceEventType.SPECIAL_CARD; voicePhrase = "Pick $pendingPick!"
                        } else {
                            pendingPick = 2; nextAttack = SpecialEffect.PICK_TWO; title = "Pick Two!"
                            voiceType = VoiceEventType.SPECIAL_CARD; voicePhrase = "Pick two!"
                        }
                    }
                    SpecialEffect.PICK_THREE -> {
                        if (isDefendingPenalty && cancelOnDefense) {
                            pendingPick = 0; nextAttack = SpecialEffect.NONE; bannerEffect = SpecialEffect.NONE
                            title = "Defended! Cancelled!"; sub = "${aiPlayer.name} cancelled the penalty!"
                            voiceType = VoiceEventType.PENALTY_CANCELLED; voicePhrase = "Penalty cancelled!"
                        } else if (isDefendingPenalty) {
                            pendingPick += 3; nextAttack = SpecialEffect.PICK_THREE; title = "Pick $pendingPick!"
                            voiceType = VoiceEventType.SPECIAL_CARD; voicePhrase = "Pick $pendingPick!"
                        } else {
                            pendingPick = 3; nextAttack = SpecialEffect.PICK_THREE; title = "Pick Three!"
                            voiceType = VoiceEventType.SPECIAL_CARD; voicePhrase = "Pick three!"
                        }
                    }
                    SpecialEffect.SUSPENSION -> {
                        nextIdx = (idx + 2) % n; title = "Suspension!"
                        voiceType = VoiceEventType.SPECIAL_CARD; voicePhrase = "Suspension!"
                    }
                    SpecialEffect.GENERAL_MARKET -> {
                        nextIdx = idx; title = "General Market!"
                        voiceType = VoiceEventType.SPECIAL_CARD; voicePhrase = "General market!"
                    }
                    SpecialEffect.WHOT_WILD -> {
                        title = "Whot!"; sub = "Needs ${chosenShape.displayName}"
                        voiceType = VoiceEventType.WHOT_SHAPE_CHOSEN; voicePhrase = "Whot! I need ${chosenShape.displayName}!"
                    }
                    SpecialEffect.NONE -> Unit
                }
                val updatedPlayers = room.playersData.mapIndexed { i, p ->
                    if (i == idx) p.copy(cardCount = newCount, announcedLastCard = newCount == 1) else p
                }.map { it.toMap() }
                val update = mutableMapOf<String, Any>(
                    "status" to status,
                    "playersData" to updatedPlayers,
                    "activeShape" to chosenShape.name,
                    "topCardShape" to playCard.shape.name,
                    "topCardNumber" to playCard.number,
                    "currentPlayerIndex" to nextIdx,
                    "pendingPickCount" to pendingPick,
                    "pendingAttackType" to nextAttack.name,
                    "eventSequence" to nextSeq,
                    "bannerTitle" to title.take(60),
                    "bannerSubtitle" to sub.take(120),
                    "bannerEffect" to bannerEffect.name,
                    "lastMoverId" to aiPlayer.uid,
                    "lastMovedCardShape" to playCard.shape.name,
                    "lastMovedCardNumber" to playCard.number,
                    "lastMoveIsDraw" to false,
                    "lastMoveDrawCount" to 1,
                    "matchDurationMs" to durationMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (voiceType != null && voicePhrase.isNotEmpty()) {
                    update["voiceEventId"] = "${room.id}_${nextSeq}_${voiceType.name}"
                    update["voiceEventType"] = voiceType.name
                    update["voiceEventPhrase"] = voicePhrase.take(120)
                    update["voiceEventActor"] = aiPlayer.name.take(24)
                    update["voiceEventTimeMs"] = nowMs
                }
                if (winnerId != null) update["winnerId"] = winnerId
                roomRef.update(update).await()
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "online_rooms/${room.id}"))
        }
    }

    suspend fun closeRoomAsHost(roomId: String): Result<Unit> {
        val uid = currentUid() ?: return Result.success(Unit)
        return try {
            val roomRef = db.collection("online_rooms").document(roomId)
            val snap = roomRef.get().await()
            if (snap.exists() && snap.getString("hostId") == uid) {
                roomRef.update(
                    mapOf(
                        "status" to "CLOSED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.UPDATE, "online_rooms/$roomId"))
        }
    }

    fun mapRoomToGameState(room: OnlineRoom, myHand: List<WhotCard>): GameState {
        val uid = currentUid() ?: ""
        val players = room.playersData.map { summary ->
            val hand = if (summary.uid == uid) myHand else emptyList()
            PlayerState(
                id = summary.uid,
                name = summary.name,
                avatarIndex = summary.avatarIndex,
                photoBase64 = summary.photoBase64,
                photoUrl = summary.photoUrl,
                eloRating = summary.eloRating,
                isAi = summary.isAi,
                hand = hand,
                hiddenCardCount = if (summary.uid == uid) -1 else summary.cardCount,
                isConnected = summary.isConnected,
                announcedLastCard = summary.announcedLastCard,
                isHost = summary.isHost
            )
        }
        val topCard = WhotCard("online_top_${room.eventSequence}", WhotShape.fromName(room.topCardShape), room.topCardNumber)
        val lastCard = if (room.lastMovedCardShape != null && room.lastMovedCardNumber != null) {
            WhotCard("online_mv_${room.eventSequence}", WhotShape.fromName(room.lastMovedCardShape), room.lastMovedCardNumber)
        } else null
        val bannerEffect = SpecialEffect.entries.firstOrNull { it.name == room.bannerEffect } ?: SpecialEffect.NONE
        val voiceEvent = if (!room.voiceEventId.isNullOrBlank() && !room.voiceEventPhrase.isNullOrBlank()) {
            VoiceEvent(
                eventId = room.voiceEventId,
                type = VoiceEventType.fromName(room.voiceEventType),
                phrase = room.voiceEventPhrase,
                actorName = room.voiceEventActor.orEmpty(),
                detail = room.voiceEventDetail.orEmpty(),
                timestampMs = if (room.voiceEventTimeMs > 0L) room.voiceEventTimeMs else System.currentTimeMillis()
            )
        } else null
        return GameState(
            gameId = room.id,
            mode = GameMode.ONLINE_MULTIPLAYER,
            phase = when (room.status) {
                "ROUND_OVER" -> GamePhase.ROUND_OVER
                "WAITING" -> GamePhase.WAITING
                else -> GamePhase.PLAYING
            },
            players = players,
            currentPlayerIndex = room.currentPlayerIndex.coerceIn(0, (players.size - 1).coerceAtLeast(0)),
            market = List(room.marketCount) { WhotCard("om_$it", WhotShape.CIRCLE, 0) },
            discardPile = listOf(topCard),
            activeShape = WhotShape.fromName(room.activeShape),
            pendingPickCount = room.pendingPickCount,
            pendingAttackType = SpecialEffect.entries.firstOrNull { it.name == room.pendingAttackType } ?: SpecialEffect.NONE,
            houseRules = HouseRules(penaltyRuleMode = PenaltyRuleMode.fromName(room.penaltyRuleMode)),
            winnerId = room.winnerId,
            roundNumber = room.roundNumber,
            lastActionBanner = if (room.bannerTitle.isNotEmpty()) {
                GameEventBanner(
                    id = room.eventSequence,
                    title = room.bannerTitle,
                    subtitle = room.bannerSubtitle,
                    effect = bannerEffect
                )
            } else null,
            lastMoveEvent = if (room.lastMoverId != null && (lastCard != null || room.lastMoveIsDraw)) {
                CardPlayEvent(
                    sequence = room.eventSequence,
                    playerId = room.lastMoverId,
                    card = lastCard ?: WhotCard("draw_${room.eventSequence}", WhotShape.CIRCLE, 0),
                    isDraw = room.lastMoveIsDraw,
                    drawCount = room.lastMoveDrawCount.coerceAtLeast(1),
                    effect = bannerEffect
                )
            } else null,
            lastVoiceEvent = voiceEvent,
            matchStartTimeMs = if (room.matchStartTimeMs > 0L) room.matchStartTimeMs else System.currentTimeMillis(),
            matchDurationMs = room.matchDurationMs,
            eventSequence = room.eventSequence
        )
    }

    private fun sanitizePhotoUrl(raw: String?): String? =
        raw?.trim()?.takeIf { it.startsWith("https://", ignoreCase = true) && it.length <= 512 }

    private fun generateRoomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { alphabet[Random.nextInt(alphabet.length)] }.joinToString("")
    }
}
