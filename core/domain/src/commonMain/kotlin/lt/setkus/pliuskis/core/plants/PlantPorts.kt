package lt.setkus.pliuskis.core.plants

import kotlinx.coroutines.flow.Flow

fun interface AccountPlantsRemover {
    suspend fun deleteAll(accountId: String)
}

interface PlantRepository : AccountPlantsRemover {
    suspend fun add(
        accountId: String,
        plant: NewPlant,
        savedAtMillis: Long,
    ): Plant

    fun observe(accountId: String): Flow<List<Plant>>

    suspend fun photo(
        accountId: String,
        plantId: String,
    ): ByteArray?
}
