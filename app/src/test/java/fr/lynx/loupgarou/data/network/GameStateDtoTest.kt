package fr.lynx.loupgarou.data.network

import com.google.gson.Gson
import fr.lynx.loupgarou.data.network.dto.SessionDto
import fr.lynx.loupgarou.data.network.dto.SocketMessageDto
import fr.lynx.loupgarou.data.network.dto.toDomainOrNull
import fr.lynx.loupgarou.data.network.dto.toDto
import fr.lynx.loupgarou.data.network.dto.toMessage
import fr.lynx.loupgarou.domain.model.ActionKind
import fr.lynx.loupgarou.domain.model.Camp
import fr.lynx.loupgarou.domain.model.DeathCause
import fr.lynx.loupgarou.domain.model.GameScreen
import fr.lynx.loupgarou.domain.model.Phase
import fr.lynx.loupgarou.domain.model.PlayerAction
import fr.lynx.loupgarou.domain.model.Role
import fr.lynx.loupgarou.domain.model.RoomStatus
import fr.lynx.loupgarou.util.defaultSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GameStateDtoTest {

    private val gson = Gson()

    /** Message tel que le serveur Node l'envoie réellement. */
    private val json = """
        {"type":"STATE","state":{
          "roomCode":"K7P2Q","gameId":"g1","status":"IN_GAME","phase":"NIGHT_WOLVES","day":1,
          "narration":"Les loups se réveillent","remainingMs":42000,"phaseDurationMs":60000,
          "hostId":"p1","minPlayers":6,
          "settings":{"maxPlayers":8,"composition":{"WEREWOLF":2,"SEER":1,"WITCH":1,"HUNTER":0,"VILLAGER":4},
                      "nightSeconds":30,"debateSeconds":120,"voteSeconds":60},
          "you":{"id":"p1","role":"WEREWOLF","alive":true,"isHost":true},
          "players":[
            {"id":"p1","name":"Max","avatarUrl":null,"isHost":true,"isBot":false,"ready":true,"connected":true,"alive":true,"role":"WEREWOLF"},
            {"id":"p2","name":"Léa","avatarUrl":"https://x/y.png","isHost":false,"isBot":false,"ready":true,"connected":true,"alive":true,"role":null},
            {"id":null,"name":"Fantôme"}
          ],
          "action":{"kind":"WOLF_VOTE","targets":["p2"]},
          "myVote":null,
          "wolfVotes":[{"voterId":"p1","targetId":"p2"}],
          "dayVotes":[],"voteCandidates":null,"seerResults":[],"witch":null,"hunterId":null,
          "deaths":[{"day":1,"playerId":"p3","role":"SEER","cause":"DEVOURED"},{"day":1,"playerId":"p4","cause":"???"}],
          "votes":[],"winner":null,
          "chat":[{"id":1,"playerId":"p2","text":"C'est Max !"},{"id":2,"playerId":"p1","text":"  "}],
          "chatOpen":false
        }}
    """.trimIndent()

    @Test
    fun `un etat serveur complet est converti en modele domaine`() {
        val message = gson.fromJson(json, SocketMessageDto::class.java)
        val state = message.state!!.toDomainOrNull(receivedAt = 1_000L)!!

        assertEquals("K7P2Q", state.roomCode)
        assertEquals(RoomStatus.IN_GAME, state.status)
        assertEquals(Phase.NIGHT_WOLVES, state.phase)
        assertEquals(GameScreen.NUIT, state.screen)
        // le temps restant devient une échéance locale
        assertEquals(43_000L, state.phaseDeadline)
        assertEquals(Role.WEREWOLF, state.me.role)
        assertEquals(2, state.settings.composition.werewolves)
        // le joueur sans id est ignoré, le rôle caché reste null
        assertEquals(2, state.players.size)
        assertNull(state.player("p2")!!.role)
        assertEquals(ActionKind.WOLF_VOTE, state.action!!.kind)
        assertEquals(listOf("p2"), state.action!!.targets)
        // la mort avec une cause inconnue est ignorée
        assertEquals(1, state.deaths.size)
        assertEquals(DeathCause.DEVOURED, state.deaths.single().cause)
        assertEquals(listOf("C'est Max !"), state.chat.map { it.text })
        assertEquals(false, state.chatOpen)
    }

    @Test
    fun `un etat incomplet est rejete`() {
        val message = gson.fromJson(json.replace("\"phase\":\"NIGHT_WOLVES\"", "\"phase\":\"INCONNUE\""), SocketMessageDto::class.java)
        assertNull(message.state!!.toDomainOrNull(0))

        val sansJoueur = gson.fromJson(json.replace("\"you\":{\"id\":\"p1\"", "\"you\":{\"id\":\"\""), SocketMessageDto::class.java)
        assertNull(sansJoueur.state!!.toDomainOrNull(0))
    }

    @Test
    fun `ecran de jeu selon statut et phase`() {
        val base = gson.fromJson(json, SocketMessageDto::class.java).state!!.toDomainOrNull(0)!!
        assertEquals(GameScreen.LOBBY, base.copy(status = RoomStatus.LOBBY).screen)
        assertEquals(GameScreen.JOUR, base.copy(phase = Phase.DAY_VOTE).screen)
        assertEquals(GameScreen.JOUR, base.copy(phase = Phase.HUNTER).screen)
        assertEquals(GameScreen.FIN, base.copy(status = RoomStatus.ENDED, winner = Camp.WOLVES).screen)
        assertEquals(true, base.copy(winner = Camp.WOLVES).iWon)
        assertEquals(false, base.copy(winner = Camp.VILLAGE).iWon)
    }

    @Test
    fun `session et reglages aller-retour`() {
        assertNull(SessionDto("K7P2Q", "", "t", null, null).toDomainOrNull())
        assertNotNull(SessionDto("K7P2Q", "p", "t", "LOBBY", true).toDomainOrNull())
        assertEquals(defaultSettings, defaultSettings.toDto().toDomainOrNull())
    }

    @Test
    fun `les actions joueur sont serialisees au format du serveur`() {
        assertEquals("""{"type":"WOLF_VOTE","targetId":"p2"}""", gson.toJson(PlayerAction.WolfVote("p2").toMessage()))
        assertEquals("""{"type":"READY","ready":true}""", gson.toJson(PlayerAction.SetReady(true).toMessage()))
        assertEquals("""{"type":"WITCH","save":true}""", gson.toJson(PlayerAction.Witch(true, null).toMessage()))
        assertEquals("""{"type":"SKIP"}""", gson.toJson(PlayerAction.SkipDebate.toMessage()))
        assertEquals("""{"type":"RESTART"}""", gson.toJson(PlayerAction.Restart.toMessage()))
        assertEquals("KICK", PlayerAction.Kick("x").toMessage()["type"])
        assertEquals("SEER_LOOK", PlayerAction.SeerLook("x").toMessage()["type"])
        assertEquals("DAY_VOTE", PlayerAction.DayVote("x").toMessage()["type"])
        assertEquals("HUNTER_SHOOT", PlayerAction.HunterShoot("x").toMessage()["type"])
        assertEquals("""{"type":"CHAT","text":"Salut"}""", gson.toJson(PlayerAction.SendChat("Salut").toMessage()))
    }
}
