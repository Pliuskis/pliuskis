package lt.setkus.pliuskis.data.carecard

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import lt.setkus.pliuskis.core.carecard.CareCardAnswer
import lt.setkus.pliuskis.core.carecard.CareCardAnswerStore
import lt.setkus.pliuskis.core.carecard.CareReasonCode
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.data.auth.sha256
import lt.setkus.pliuskis.data.aws.toHex
import lt.setkus.pliuskis.data.scan.KeptScanFolder

private const val ANSWER_SUFFIX = ".answer.json"
private const val MARK_SUFFIX = ".answered"
private const val MARK_TEXT = "answered"
private const val MARK_SEPARATOR = "\u0000"

private val keptAnswerJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class KeptAnswerJson(
    val id: String,
    val speciesId: String,
    val cardVersion: String,
    val section: String,
    val helped: Boolean,
    val reason: String? = null,
    val recordedAtMillis: Long,
    val reasonCode: String? = null,
)

internal class FolderCareCardAnswerStore(
    private val folder: KeptScanFolder,
    private val io: CoroutineDispatcher,
) : CareCardAnswerStore {
    private val lock = Mutex()

    override suspend fun add(answer: CareCardAnswer): Boolean =
        locked {
            val mark = markName(answer.speciesId, answer.cardVersion, answer.section)
            val fresh = mark !in folder.names()
            if (fresh) {
                folder.write(mark, MARK_TEXT)
                folder.write(answerName(answer.id), encode(answer))
            }
            fresh
        }

    override suspend fun answeredSections(
        speciesId: String,
        cardVersion: String,
    ): Set<CareSection> =
        locked {
            val names = folder.names().toSet()
            CareSection.entries.filter { markName(speciesId, cardVersion, it) in names }.toSet()
        }

    override suspend fun pending(): List<CareCardAnswer> =
        locked {
            folder
                .names()
                .filter { it.endsWith(ANSWER_SUFFIX) }
                .mapNotNull { name -> folder.read(name)?.let(::decode) }
                .sortedWith(compareBy(CareCardAnswer::recordedAtMillis, CareCardAnswer::id))
        }

    override suspend fun remove(id: String) {
        locked { folder.remove(answerName(id)) }
    }

    override suspend fun clear() {
        locked { folder.names().forEach(folder::remove) }
    }

    private suspend fun <T> locked(block: () -> T): T = lock.withLock { withContext(io) { block() } }

    private fun encode(answer: CareCardAnswer): String =
        keptAnswerJson.encodeToString(
            KeptAnswerJson.serializer(),
            KeptAnswerJson(
                id = answer.id,
                speciesId = answer.speciesId,
                cardVersion = answer.cardVersion,
                section = answer.section.name,
                helped = answer.helped,
                reason = answer.reason,
                recordedAtMillis = answer.recordedAtMillis,
                reasonCode = answer.reasonCode?.name,
            ),
        )

    private fun decode(text: String): CareCardAnswer? =
        runCatching {
            val kept = keptAnswerJson.decodeFromString(KeptAnswerJson.serializer(), text)
            CareCardAnswer(
                id = kept.id,
                speciesId = kept.speciesId,
                cardVersion = kept.cardVersion,
                section = CareSection.valueOf(kept.section),
                helped = kept.helped,
                reason = kept.reason,
                recordedAtMillis = kept.recordedAtMillis,
                reasonCode = kept.reasonCode?.let { code -> CareReasonCode.entries.firstOrNull { it.name == code } },
            )
        }.getOrNull()

    private fun answerName(id: String): String = "$id$ANSWER_SUFFIX"

    private fun markName(
        speciesId: String,
        cardVersion: String,
        section: CareSection,
    ): String =
        sha256(listOf(speciesId, cardVersion, section.name).joinToString(MARK_SEPARATOR).encodeToByteArray()).toHex() +
            MARK_SUFFIX
}
