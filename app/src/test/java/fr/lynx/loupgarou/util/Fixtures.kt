package fr.lynx.loupgarou.util

import fr.lynx.loupgarou.domain.CompositionSuggester
import fr.lynx.loupgarou.domain.model.AvailableAction
import fr.lynx.loupgarou.domain.model.Camp
import fr.lynx.loupgarou.domain.model.ChatMessage
import fr.lynx.loupgarou.domain.model.Death
import fr.lynx.loupgarou.domain.model.GameState
import fr.lynx.loupgarou.domain.model.Me
import fr.lynx.loupgarou.domain.model.Phase
import fr.lynx.loupgarou.domain.model.Player
import fr.lynx.loupgarou.domain.model.Role
import fr.lynx.loupgarou.domain.model.RoomSettings
import fr.lynx.loupgarou.domain.model.RoomStatus
import fr.lynx.loupgarou.domain.model.SeerResult
import fr.lynx.loupgarou.domain.model.Vote
import fr.lynx.loupgarou.domain.model.VoteOutcome
import fr.lynx.loupgarou.domain.model.WitchInfo

val defaultSettings = RoomSettings(
    maxPlayers = 8,
    composition = CompositionSuggester.suggest(8),
    nightSeconds = 30,
    debateSeconds = 120,
    voteSeconds = 60,
)

fun player(
    id: String,
    role: Role? = null,
    alive: Boolean = true,
    isHost: Boolean = false,
    ready: Boolean = false,
    connected: Boolean = true,
) = Player(
    id = id,
    name = id.replaceFirstChar { it.uppercase() },
    avatarUrl = null,
    isHost = isHost,
    isBot = false,
    ready = ready,
    connected = connected,
    alive = alive,
    role = role,
)

fun gameState(
    me: Player,
    players: List<Player>,
    status: RoomStatus = RoomStatus.IN_GAME,
    phase: Phase = Phase.NIGHT_WOLVES,
    day: Int = 1,
    action: AvailableAction? = null,
    myVote: String? = null,
    wolfVotes: List<Vote> = emptyList(),
    dayVotes: List<Vote> = emptyList(),
    voteCandidates: List<String>? = null,
    seerResults: List<SeerResult> = emptyList(),
    witch: WitchInfo? = null,
    deaths: List<Death> = emptyList(),
    votes: List<VoteOutcome> = emptyList(),
    winner: Camp? = null,
    gameId: String? = "game-1",
    minPlayers: Int = 6,
    settings: RoomSettings = defaultSettings,
    chat: List<ChatMessage> = emptyList(),
    chatOpen: Boolean = false,
) = GameState(
    roomCode = "K7P2Q",
    gameId = gameId,
    status = status,
    phase = phase,
    day = day,
    narration = "narration",
    phaseDeadline = 10_000L,
    phaseDurationMs = 30_000L,
    hostId = players.firstOrNull { it.isHost }?.id,
    minPlayers = minPlayers,
    settings = settings,
    me = Me(me.id, me.role, me.alive, me.isHost),
    players = players,
    action = action,
    myVote = myVote,
    wolfVotes = wolfVotes,
    dayVotes = dayVotes,
    voteCandidates = voteCandidates,
    seerResults = seerResults,
    witch = witch,
    hunterId = null,
    deaths = deaths,
    votes = votes,
    winner = winner,
    chat = chat,
    chatOpen = chatOpen,
)
