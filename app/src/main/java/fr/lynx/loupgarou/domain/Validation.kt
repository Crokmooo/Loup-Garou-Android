package fr.lynx.loupgarou.domain

/** Règles de saisie de l'app (vérifiées aussi côté serveur). */
object Validation {
    const val PSEUDO_MIN = 3
    const val PSEUDO_MAX = 16
    const val ROOM_CODE_LENGTH = 5
    private const val ROOM_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val CHAT_MAX_LENGTH = 200

    enum class PseudoError { TOO_SHORT, TOO_LONG }

    fun validatePseudo(raw: String): PseudoError? {
        val pseudo = raw.trim()
        return when {
            pseudo.length < PSEUDO_MIN -> PseudoError.TOO_SHORT
            pseudo.length > PSEUDO_MAX -> PseudoError.TOO_LONG
            else -> null
        }
    }

    /** Met en majuscules et ne garde que les caractères possibles d'un code, 5 au maximum. */
    fun normalizeRoomCode(raw: String): String =
        raw.uppercase().filter { it in ROOM_CODE_ALPHABET }.take(ROOM_CODE_LENGTH)

    fun normalizeChatMessage(raw: String): String? =
        raw.replace(Regex("\\s+"), " ").trim().takeIf { it.isNotEmpty() && it.length <= CHAT_MAX_LENGTH }

    fun isValidRoomCode(code: String): Boolean =
        code.length == ROOM_CODE_LENGTH && code.all { it in ROOM_CODE_ALPHABET }
}
