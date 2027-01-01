package lt.setkus.pliuskis.data.plants

import lt.setkus.pliuskis.core.auth.DeleteAccountUseCase
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.plants.ObservePlantsUseCase
import lt.setkus.pliuskis.core.plants.ReadPlantPhotoUseCase
import lt.setkus.pliuskis.core.plants.SavePlantUseCase
import lt.setkus.pliuskis.core.plants.SetPlantPlaceUseCase
import lt.setkus.pliuskis.core.scan.ScanClock

internal class FaultyPlantFolder(
    private val delegate: PlantFolder,
    private val fault: PlantFault?,
) : PlantFolder by delegate {
    val reads = mutableListOf<String>()

    override fun read(path: String): ByteArray? {
        reads += path
        return delegate.read(path)
    }

    override fun write(
        path: String,
        bytes: ByteArray,
    ) {
        val failing =
            when (fault) {
                PlantFault.PHOTO_WRITE -> path.endsWith(".jpg")
                PlantFault.PLANT_WRITE -> path.endsWith(".json")
                else -> false
            }
        check(!failing) { "Write failed (test)" }
        delegate.write(path, bytes)
    }

    override fun delete(path: String) {
        check(fault != PlantFault.DELETE) { "Delete failed (test)" }
        delegate.delete(path)
    }
}

internal fun plantStorage(
    reads: List<String>,
    repository: FilePlantRepository,
    session: TokenStore,
    clock: ScanClock,
): PlantStorage =
    PlantStorage(
        save = SavePlantUseCase(repository, session, clock),
        observe = ObservePlantsUseCase(repository, session),
        photo = ReadPlantPhotoUseCase(repository, session),
        reads = reads,
        setPlace = SetPlantPlaceUseCase(repository, session, clock),
        session = session,
        deleteAccount = { authenticator, apple, revoker ->
            DeleteAccountUseCase(authenticator, session, apple, revoker, repository)
        },
        close = {},
    )
