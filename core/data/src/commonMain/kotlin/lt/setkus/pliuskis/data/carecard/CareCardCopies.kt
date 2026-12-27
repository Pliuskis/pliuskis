package lt.setkus.pliuskis.data.carecard

import arrow.core.Either
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import lt.setkus.pliuskis.core.carecard.CareCard
import lt.setkus.pliuskis.data.auth.sha256
import lt.setkus.pliuskis.data.aws.toHex
import lt.setkus.pliuskis.data.scan.KeptScanFolder

private const val COPY_SUFFIX = ".json"
private const val TAG = "CareCardCopies"

internal class CareCardCopy(
    val card: CareCard,
    val body: String,
    val checkedAtMillis: Long,
)

internal class CareCardCopies(
    private val folder: KeptScanFolder,
    private val io: CoroutineDispatcher,
) {
    private val lock = Mutex()
    private var clearings = 0

    suspend fun clearings(): Int = lock.withLock { clearings }

    suspend fun read(speciesId: String): CareCardCopy? =
        locked {
            Either.catch { folder.read(copyName(speciesId))?.let { decode(speciesId, it) } }.getOrNull()
        }

    suspend fun keep(
        speciesId: String,
        body: String,
        checkedAtMillis: Long,
        knownClearings: Int,
    ) {
        val text = careCardJson.encodeToString(CopyJson.serializer(), CopyJson(speciesId, checkedAtMillis, body))
        locked {
            if (knownClearings == clearings) {
                Either
                    .catch { folder.write(copyName(speciesId), text) }
                    .onLeft { Logger.withTag(TAG).w { "A care card copy could not be written" } }
            }
        }
    }

    suspend fun clear() {
        locked {
            clearings += 1
            folder.names().forEach(folder::remove)
        }
    }

    private suspend fun <T> locked(block: () -> T): T = lock.withLock { withContext(io) { block() } }

    private fun decode(
        speciesId: String,
        text: String,
    ): CareCardCopy? {
        val copy = careCardJson.decodeFromString(CopyJson.serializer(), text)
        val card = decodeCareCard(copy.answer)
        return CareCardCopy(card, copy.answer, copy.checkedAtMillis)
            .takeIf { copy.speciesId == speciesId && card.speciesId == speciesId }
    }

    private fun copyName(speciesId: String): String = sha256(speciesId.encodeToByteArray()).toHex() + COPY_SUFFIX
}

@Serializable
private class CopyJson(
    val speciesId: String,
    val checkedAtMillis: Long,
    val answer: String,
)
