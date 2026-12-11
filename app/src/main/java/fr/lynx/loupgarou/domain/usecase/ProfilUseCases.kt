package fr.lynx.loupgarou.domain.usecase

import fr.lynx.loupgarou.data.AvatarRepository
import fr.lynx.loupgarou.data.ProfilRepository
import fr.lynx.loupgarou.domain.Validation
import fr.lynx.loupgarou.domain.model.Avatar
import fr.lynx.loupgarou.domain.model.Profil
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

// Usecase OBSERVE PROFIL
class ObserveProfilUseCase @Inject constructor(private val repository: ProfilRepository) {
    operator fun invoke(): Flow<Profil?> = repository.profil
}

// Usecase SAVE PROFIL : valide le pseudo avant d'écrire dans Room
class SaveProfilUseCase @Inject constructor(private val repository: ProfilRepository) {
    suspend operator fun invoke(pseudo: String, avatar: Avatar): Validation.PseudoError? {
        val error = Validation.validatePseudo(pseudo)
        if (error == null) repository.saveProfil(Profil(pseudo.trim(), avatar))
        return error
    }
}

// Usecase SUGGEST AVATARS (API externe DiceBear)
class SuggestAvatarsUseCase @Inject constructor(private val repository: AvatarRepository) {
    suspend operator fun invoke(count: Int = DEFAULT_COUNT): List<Avatar> = repository.suggestAvatars(count)

    companion object {
        const val DEFAULT_COUNT = 5
    }
}
