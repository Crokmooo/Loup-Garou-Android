package fr.lynx.loupgarou.data.repository

import fr.lynx.loupgarou.data.PartieRepository
import fr.lynx.loupgarou.data.local.PartieDao
import fr.lynx.loupgarou.data.local.toDomainOrNull
import fr.lynx.loupgarou.data.local.toEntity
import fr.lynx.loupgarou.domain.model.Partie
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class LocalPartieRepository @Inject constructor(
    private val dao: PartieDao,
) : PartieRepository {

    override val parties: Flow<List<Partie>> =
        dao.observeAll().map { entities -> entities.mapNotNull { it.toDomainOrNull() } }

    override suspend fun record(partie: Partie) = dao.insert(partie.toEntity())
}
