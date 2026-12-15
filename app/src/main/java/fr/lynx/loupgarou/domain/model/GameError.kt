package fr.lynx.loupgarou.domain.model

/** Erreurs métier et réseau remontées par les repositories, traduites en messages par les ViewModels. */
enum class GameError {
    ROOM_NOT_FOUND,
    ROOM_FULL,
    GAME_ALREADY_STARTED,
    NAME_TAKEN,
    INVALID_NAME,
    NOT_HOST,
    NOT_ENOUGH_PLAYERS,
    PLAYERS_NOT_READY,
    ACTION_NOT_ALLOWED,
    CHAT_CLOSED,
    INVALID_MESSAGE,
    UNAUTHORIZED,
    NETWORK,
    TIMEOUT,
    SERVER,
    UNKNOWN;

    companion object {
        fun fromCode(code: String?): GameError = entries.firstOrNull { it.name == code } ?: UNKNOWN
    }
}

class GameException(val error: GameError, cause: Throwable? = null) : Exception(error.name, cause)
