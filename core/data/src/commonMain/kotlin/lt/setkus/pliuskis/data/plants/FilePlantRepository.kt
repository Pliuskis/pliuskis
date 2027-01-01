package lt.setkus.pliuskis.data.plants

import arrow.core.Either
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import lt.setkus.pliuskis.core.plants.NewPlant
import lt.setkus.pliuskis.core.plants.Plant
import lt.setkus.pliuskis.core.plants.PlantPlace
import lt.setkus.pliuskis.core.plants.PlantRepository
import lt.setkus.pliuskis.data.auth.sha256
import lt.setkus.pliuskis.data.aws.toHex
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private const val PLANT_SUFFIX = ".json"
private const val PHOTO_SUFFIX = ".jpg"
private const val TAG = "Plants"

internal fun plantAccountDirectory(accountId: String): String = sha256(accountId.encodeToByteArray()).toHex()

internal fun plantPhotoPath(
    accountId: String,
    plantId: String,
): String = "${plantAccountDirectory(accountId)}/$plantId$PHOTO_SUFFIX"

private fun plantPath(
    accountId: String,
    plantId: String,
): String = "${plantAccountDirectory(accountId)}/$plantId$PLANT_SUFFIX"

internal class FilePlantRepository(
    private val folder: PlantFolder,
    private val io: CoroutineDispatcher,
) : PlantRepository {
    private val lock = Mutex()
    private val changes = MutableStateFlow(0)

    @OptIn(ExperimentalUuidApi::class)
    override suspend fun add(
        accountId: String,
        plant: NewPlant,
        savedAtMillis: Long,
    ): Plant =
        locked {
            val saved =
                Plant(
                    id = Uuid.random().toString(),
                    speciesId = plant.speciesId,
                    commonName = plant.commonName,
                    latinName = plant.latinName,
                    basicCareOnly = plant.basicCareOnly,
                    nickname = plant.nickname,
                    room = plant.room,
                    createdAtMillis = savedAtMillis,
                    updatedAtMillis = savedAtMillis,
                )
            write(accountId, saved, plant.photo)
            changes.update { it + 1 }
            saved
        }

    override suspend fun setPlace(
        accountId: String,
        plantId: String,
        place: PlantPlace,
        changedAtMillis: Long,
    ): Plant =
        locked {
            val path = plantPath(accountId, plantId)
            val stored = checkNotNull(folder.read(path)?.let(::decodePlant)) { "No stored plant to change" }
            val changed = stored.copy(place = place, updatedAtMillis = changedAtMillis)
            folder.write(path, encodePlant(changed))
            changes.update { it + 1 }
            changed
        }

    override fun observe(accountId: String): Flow<List<Plant>> = changes.map { locked { list(accountId) } }

    override suspend fun photo(
        accountId: String,
        plantId: String,
    ): ByteArray? = locked { folder.read(plantPhotoPath(accountId, plantId)) }

    override suspend fun deleteAll(accountId: String) =
        locked {
            folder.delete(plantAccountDirectory(accountId))
            changes.update { it + 1 }
        }

    private fun write(
        accountId: String,
        plant: Plant,
        photo: ByteArray?,
    ) {
        var written = false
        try {
            photo?.let { folder.write(plantPhotoPath(accountId, plant.id), it) }
            folder.write(plantPath(accountId, plant.id), encodePlant(plant))
            written = true
        } finally {
            if (!written) discard(plantPhotoPath(accountId, plant.id))
        }
    }

    private fun discard(path: String) {
        Either
            .catch { folder.delete(path) }
            .onLeft { Logger.withTag(TAG).w { "The photo of a failed save could not be deleted" } }
    }

    private fun list(accountId: String): List<Plant> {
        val directory = plantAccountDirectory(accountId)
        return folder
            .names(directory)
            .filter { it.endsWith(PLANT_SUFFIX) }
            .mapNotNull { name -> read("$directory/$name") }
            .sortedWith(compareByDescending<Plant> { it.createdAtMillis }.thenByDescending { it.id })
    }

    private fun read(path: String): Plant? =
        Either
            .catch { folder.read(path)?.let(::decodePlant) }
            .onLeft { Logger.withTag(TAG).w { "A stored plant could not be read" } }
            .getOrNull()

    private suspend fun <T> locked(block: () -> T): T = lock.withLock { withContext(io) { block() } }
}
