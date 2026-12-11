package fr.lynx.loupgarou.domain.model

/** Avatar DiceBear identifié par sa graine. [url] est null quand l'API est injoignable : on affiche l'avatar par défaut. */
data class Avatar(val seed: String, val url: String?)

data class Profil(
    val pseudo: String,
    val avatar: Avatar,
)
