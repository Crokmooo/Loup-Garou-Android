package fr.lynx.loupgarou.ui.common

import androidx.annotation.StringRes
import fr.lynx.loupgarou.R
import fr.lynx.loupgarou.domain.Validation
import fr.lynx.loupgarou.domain.model.GameError
import fr.lynx.loupgarou.domain.model.GameException

@get:StringRes
val GameError.messageRes: Int
    get() = when (this) {
        GameError.ROOM_NOT_FOUND -> R.string.error_room_not_found
        GameError.ROOM_FULL -> R.string.error_room_full
        GameError.GAME_ALREADY_STARTED -> R.string.error_game_already_started
        GameError.NAME_TAKEN -> R.string.error_name_taken
        GameError.INVALID_NAME -> R.string.error_invalid_name
        GameError.NOT_HOST -> R.string.error_not_host
        GameError.NOT_ENOUGH_PLAYERS -> R.string.error_not_enough_players
        GameError.PLAYERS_NOT_READY -> R.string.error_players_not_ready
        GameError.ACTION_NOT_ALLOWED -> R.string.error_action_not_allowed
        GameError.CHAT_CLOSED -> R.string.error_chat_closed
        GameError.INVALID_MESSAGE -> R.string.error_invalid_message
        GameError.UNAUTHORIZED -> R.string.error_unauthorized
        GameError.NETWORK -> R.string.error_network
        GameError.TIMEOUT -> R.string.error_timeout
        GameError.SERVER -> R.string.error_server
        GameError.UNKNOWN -> R.string.error_unknown
    }

fun GameError.toMessage(): UiText = when (this) {
    GameError.INVALID_NAME -> text(messageRes, Validation.PSEUDO_MIN, Validation.PSEUDO_MAX)
    else -> text(messageRes)
}

fun Throwable.toMessage(): UiText = ((this as? GameException)?.error ?: GameError.UNKNOWN).toMessage()

/** Les erreurs qui méritent un bouton « Réessayer ». */
val Throwable.isRetryable: Boolean
    get() = (this as? GameException)?.error in setOf(GameError.NETWORK, GameError.TIMEOUT, GameError.SERVER)
