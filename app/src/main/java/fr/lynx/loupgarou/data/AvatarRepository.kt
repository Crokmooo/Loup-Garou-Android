package fr.lynx.loupgarou.data

import fr.lynx.loupgarou.domain.model.Avatar

interface AvatarRepository {
    /** Propose [count] avatars DiceBear ; avatars par défaut (url null) si l'API ne répond pas. */
    suspend fun suggestAvatars(count: Int): List<Avatar>
}
