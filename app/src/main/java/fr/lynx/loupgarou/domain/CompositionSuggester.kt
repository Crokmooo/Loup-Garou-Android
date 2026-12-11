package fr.lynx.loupgarou.domain

import fr.lynx.loupgarou.domain.model.RoleComposition

/**
 * Composition de rôles proposée à la création d'une room.
 * Seule règle calculée dans l'app : ce n'est qu'une suggestion, le serveur reste l'arbitre.
 */
object CompositionSuggester {
    const val MIN_PLAYERS = 6
    const val MAX_PLAYERS = 16

    enum class CompositionError { NO_WEREWOLF, TOO_MANY_WEREWOLVES, TOO_MANY_ROLES }

    fun suggest(playerCount: Int): RoleComposition {
        val n = playerCount.coerceIn(MIN_PLAYERS, MAX_PLAYERS)
        val werewolves = maxOf(1, n / 4)
        val seer = true
        val witch = n >= 7
        val hunter = n >= 9
        val specials = listOf(seer, witch, hunter).count { it }
        return RoleComposition(
            werewolves = werewolves,
            seer = seer,
            witch = witch,
            hunter = hunter,
            villagers = n - werewolves - specials,
        )
    }

    /** Recalcule les villageois pour que le total corresponde au nombre de joueurs. */
    fun rebalance(composition: RoleComposition, playerCount: Int): RoleComposition {
        val specials = listOf(composition.seer, composition.witch, composition.hunter).count { it }
        return composition.copy(villagers = playerCount - composition.werewolves - specials)
    }

    fun validate(composition: RoleComposition, playerCount: Int): CompositionError? = when {
        composition.werewolves < 1 -> CompositionError.NO_WEREWOLF
        composition.villagers < 0 || composition.total != playerCount -> CompositionError.TOO_MANY_ROLES
        composition.werewolves * 2 >= playerCount -> CompositionError.TOO_MANY_WEREWOLVES
        else -> null
    }
}
