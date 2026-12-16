package fr.lynx.loupgarou.ui.common

import fr.lynx.loupgarou.R
import fr.lynx.loupgarou.domain.model.GameState

/** Nom d'un joueur pour un texte, ou « ? » s'il n'est plus dans la room. */
fun GameState.nameOf(playerId: String?): UiText =
    player(playerId)?.name?.let { UiText.Raw(it) } ?: text(R.string.common_unknown)
