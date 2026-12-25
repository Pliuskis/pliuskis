package lt.setkus.pliuskis.data.carecard

import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf
import lt.setkus.pliuskis.data.scan.KeptScanFolder
import lt.setkus.pliuskis.data.scan.SCAN_ID_TOKEN

internal open class MemoryCopyFolder(
    val files: MutableMap<String, String> = mutableMapOf(),
) : KeptScanFolder {
    override fun names(): List<String> = files.keys.toList()

    override fun read(name: String): String? = files[name]

    override fun write(
        name: String,
        text: String,
    ) {
        files[name] = text
    }

    override fun remove(name: String) {
        files.remove(name)
    }
}

internal class CareCardRig(
    val backend: FakeCareCardBackend = FakeCareCardBackend(),
    val folder: KeptScanFolder = MemoryCopyFolder(),
    val tokens: TokenStore = InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)),
    io: CoroutineDispatcher = Dispatchers.Default,
) {
    var nowMillis = 1_000L
    val copies = CareCardCopies(folder, io)
    val repository =
        CopyKeepingCareCardRepository(
            api = careCardApi(backend, tokenStore = tokens),
            copies = copies,
            clock = ScanClock { nowMillis },
        )

    fun reopened() = CareCardCopies(folder, Dispatchers.Default)
}

private val ODD_IDS = listOf("begonia-'rex'", "nepenthes-spp.", "../../x")

internal suspend fun checkCopiesSurviveANewStore(
    open: () -> CareCardCopies,
    fileNames: () -> List<String>,
) {
    val first = open()
    first.keep("monstera-deliciosa", monsteraBody(), 1_000L, first.clearings())
    ODD_IDS.forEachIndexed { index, id -> first.keep(id, generalBody(id), 2_000L + index, first.clearings()) }

    val second = open()

    second.read("monstera-deliciosa")?.card shouldBe decodeCareCard(monsteraBody())
    second.read("monstera-deliciosa")?.checkedAtMillis shouldBe 1_000L
    ODD_IDS.forEachIndexed { index, id ->
        second.read(id)?.card shouldBe decodeCareCard(generalBody(id))
        second.read(id)?.checkedAtMillis shouldBe 2_000L + index
    }
    fileNames() shouldHaveSize 4
    fileNames().all { Regex("[0-9a-f]{64}\\.json").matches(it) } shouldBe true
}

internal suspend fun checkClearedCopiesStayAway(
    open: () -> CareCardCopies,
    fileNames: () -> List<String>,
) {
    val copies = open()
    copies.keep("monstera-deliciosa", monsteraBody(), 1_000L, copies.clearings())
    copies.clear()

    fileNames() shouldBe emptyList()
    open().read("monstera-deliciosa").shouldBeNull()
}
