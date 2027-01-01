package lt.setkus.pliuskis.debug

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.plants.NewPlant
import lt.setkus.pliuskis.core.plants.Plant
import lt.setkus.pliuskis.core.plants.PlantPlace
import lt.setkus.pliuskis.core.plants.PlantRepository
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

internal class DebugPlants : PlantRepository {
    private val plants = MutableStateFlow<List<Plant>>(emptyList())

    override suspend fun add(
        accountId: String,
        plant: NewPlant,
        savedAtMillis: Long,
    ): Plant {
        val saved =
            Plant(
                id = "debug-${plants.value.size + 1}",
                speciesId = plant.speciesId,
                commonName = plant.commonName,
                latinName = plant.latinName,
                basicCareOnly = plant.basicCareOnly,
                nickname = plant.nickname,
                room = plant.room,
                createdAtMillis = savedAtMillis,
                updatedAtMillis = savedAtMillis,
            )
        plants.update { listOf(saved) + it }
        return saved
    }

    override fun observe(accountId: String): Flow<List<Plant>> = plants

    override suspend fun photo(
        accountId: String,
        plantId: String,
    ): ByteArray? = null

    override suspend fun setPlace(
        accountId: String,
        plantId: String,
        place: PlantPlace,
        changedAtMillis: Long,
    ): Plant {
        val changed = plants.value.first { it.id == plantId }.copy(place = place, updatedAtMillis = changedAtMillis)
        plants.update { all -> all.map { if (it.id == plantId) changed else it } }
        return changed
    }

    override suspend fun deleteAll(accountId: String) {
        plants.value = emptyList()
    }
}

@OptIn(ExperimentalEncodingApi::class)
internal class DebugSession : TokenStore {
    private val idToken =
        listOf("""{"alg":"none"}""", """{"sub":"debug-scan"}""")
            .joinToString(
                ".",
            ) { Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(it.encodeToByteArray()) }

    private val tokens = MutableStateFlow<AuthTokens?>(AuthTokens("$idToken.debug", "debug", "debug"))

    override fun observe(): Flow<AuthTokens?> = tokens

    override suspend fun save(tokens: AuthTokens) {
        this.tokens.value = tokens
    }

    override suspend fun clear() {
        tokens.value = null
    }
}
