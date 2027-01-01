package lt.setkus.pliuskis.data.plants

import lt.setkus.pliuskis.core.BaseUseCase
import lt.setkus.pliuskis.core.auth.AppleAuthorization
import lt.setkus.pliuskis.core.auth.AppleTokenRevoker
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.plants.NewPlant
import lt.setkus.pliuskis.core.plants.Plant
import lt.setkus.pliuskis.core.plants.PlantPlaceChange
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.ScanClock

internal enum class PlantFault { PHOTO_WRITE, PLANT_WRITE, DELETE }

@Suppress("LongParameterList")
internal class PlantStorage(
    val save: BaseUseCase<NewPlant, Plant>,
    val observe: BaseUseCase<Unit, List<Plant>>,
    val photo: BaseUseCase<String, ByteArray?>,
    val reads: List<String>,
    val setPlace: BaseUseCase<PlantPlaceChange, Plant>,
    val session: TokenStore,
    val deleteAccount: (Authenticator, AppleAuthorization, AppleTokenRevoker) -> BaseUseCase<Unit, Unit>,
    val close: () -> Unit,
)

internal expect fun openPlantStorage(
    folder: String,
    tokens: TokenStore,
    clock: ScanClock,
    fault: PlantFault?,
): PlantStorage

internal expect suspend fun leaveInterruptedSavePhoto(
    folder: String,
    accountId: String,
    photo: ByteArray,
)

internal expect fun writeVersion1Fixture(folder: String)

internal expect fun newPlantFolder(): String

internal expect fun deletePlantFolder(folder: String)

internal expect fun plantFiles(folder: String): List<String>

internal expect fun readPlantFile(path: String): ByteArray?

internal expect fun removePlantFile(path: String)

internal expect fun makePlantFileUnreadable(path: String)

internal expect fun openKeptScanStore(folder: String): KeptScanStore
