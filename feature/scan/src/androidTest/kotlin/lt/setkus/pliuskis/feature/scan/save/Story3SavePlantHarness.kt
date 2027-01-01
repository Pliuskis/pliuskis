package lt.setkus.pliuskis.feature.scan.save

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.carecard.CareCardAnswerSender
import lt.setkus.pliuskis.core.carecard.CareCardAnswerStore
import lt.setkus.pliuskis.core.carecard.CareCardRepository
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.di.coreModule
import lt.setkus.pliuskis.core.plants.NewPlant
import lt.setkus.pliuskis.core.plants.Plant
import lt.setkus.pliuskis.core.plants.PlantPlace
import lt.setkus.pliuskis.core.plants.PlantRepository
import lt.setkus.pliuskis.core.plantsearch.PlantCatalogue
import lt.setkus.pliuskis.core.presentation.camera.ScanAttempts
import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel
import lt.setkus.pliuskis.core.presentation.scan.newScanViewModel
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.KeptScan
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.ScanCandidate
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.wrongplant.SendWrongPlantReportUseCase
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReport
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReportSender
import lt.setkus.pliuskis.feature.scan.ScanFlow
import lt.setkus.pliuskis.feature.scan.Story7FakeScanRepository
import lt.setkus.pliuskis.feature.scan.Story7ScanAnswers
import lt.setkus.pliuskis.feature.scan.carecard.Story3CareCardRepository
import lt.setkus.pliuskis.feature.scan.carecard.Story3MemoryAnswerStore
import lt.setkus.pliuskis.feature.scan.carecard.Story3SettledAnswerApi
import lt.setkus.pliuskis.feature.scan.scanModule
import lt.setkus.pliuskis.feature.scan.search.Story3TestCatalogue
import org.junit.rules.ExternalResource
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.koin.dsl.onClose
import java.io.ByteArrayOutputStream
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

internal const val SAVE_BUTTON_TAG = "saveToMyPlants"
internal const val SHEET_TAG = "savePlantSheet"
internal const val CONFIRM_TAG = "savePlantSave"
internal const val NICKNAME_TAG = "savePlantNickname"
internal const val ROOM_NAME_TAG = "savePlantRoomName"
internal const val PHOTO_TAG = "savePlantPhoto"
internal const val PLACEHOLDER_TAG = "savePlantPlaceholder"
internal const val SHEET_TITLE = "Save to My plants"
internal const val WITH_PHOTO = "Uses the photo from your scan"
internal const val WITHOUT_PHOTO = "No photo for this plant"
internal const val SAVE_FAILED =
    "Couldn't save your plant. Check that your phone has free space and try again."
internal val ROOMS = listOf("Living room", "Bedroom", "Kitchen", "Bathroom", "Office")

private const val WAIT_MILLIS = 10_000L

internal fun jpeg(color: Int): ByteArray {
    val bitmap = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
    bitmap.eraseColor(color)
    val output = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)
    bitmap.recycle()
    return output.toByteArray()
}

internal val FIRST_PHOTO = jpeg(android.graphics.Color.RED)
internal val SECOND_PHOTO = jpeg(android.graphics.Color.BLUE)

internal val UNNAMED_RESULT: ScanResult =
    ScanResult.Identified(
        scanId = "7a7a7a7a-4b7a-4c55-9d8e-0a1b2c3d4e5f",
        provider = IdentificationProvider.PLANT_ID,
        reranked = false,
        candidates =
            listOf(
                ScanCandidate(
                    speciesId = "zamioculcas-zamiifolia",
                    latinName = "Zamioculcas zamiifolia",
                    commonName = null,
                    otherCommonNames = emptyList(),
                    score = 0.92,
                    gardenPlant = false,
                    referencePhotos = emptyList(),
                ),
            ),
    )

internal class RecordingPlants : PlantRepository {
    val stored = MutableStateFlow<List<Plant>>(emptyList())
    val added = mutableListOf<NewPlant>()
    var gate: CompletableDeferred<Unit>? = null
    var failing = false
    var failingPlaces = false
    val places = mutableListOf<PlantPlace>()

    @Volatile
    var attempts = 0

    override suspend fun add(
        accountId: String,
        plant: NewPlant,
        savedAtMillis: Long,
    ): Plant {
        attempts += 1
        gate?.await()
        check(!failing) { "disk-full" }
        added += plant
        val saved =
            Plant(
                id = "saved-${added.size}",
                speciesId = plant.speciesId,
                commonName = plant.commonName,
                latinName = plant.latinName,
                basicCareOnly = plant.basicCareOnly,
                nickname = plant.nickname,
                room = plant.room,
                createdAtMillis = savedAtMillis,
                updatedAtMillis = savedAtMillis,
            )
        stored.update { listOf(saved) + it }
        return saved
    }

    override suspend fun setPlace(
        accountId: String,
        plantId: String,
        place: PlantPlace,
        changedAtMillis: Long,
    ): Plant {
        check(!failingPlaces) { "disk-full" }
        places += place
        val changed = stored.value.first { it.id == plantId }.copy(place = place, updatedAtMillis = changedAtMillis)
        stored.update { all -> all.map { if (it.id == plantId) changed else it } }
        return changed
    }

    override fun observe(accountId: String): Flow<List<Plant>> = stored

    override suspend fun photo(
        accountId: String,
        plantId: String,
    ): ByteArray? = null

    override suspend fun deleteAll(accountId: String) = Unit
}

internal class SwitchableConnectivity : ScanConnectivity {
    override val isOnline = MutableStateFlow(true)
}

@OptIn(ExperimentalEncodingApi::class)
private fun signedIn(): TokenStore {
    val encoder = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)
    val idToken =
        listOf("""{"alg":"none"}""", """{"sub":"sheet-account"}""")
            .joinToString(".") { encoder.encode(it.encodeToByteArray()) } + ".sig"
    val tokens = MutableStateFlow<AuthTokens?>(AuthTokens(idToken, "access", "refresh"))
    return object : TokenStore {
        override fun observe(): Flow<AuthTokens?> = tokens

        override suspend fun save(tokens: AuthTokens) = Unit

        override suspend fun clear() {
            tokens.value = null
        }
    }
}

class Story3SavePlantKoinRule : ExternalResource() {
    internal val plants = RecordingPlants()
    val careCards = Story3CareCardRepository()
    internal val connectivity = SwitchableConnectivity()

    override fun before() {
        val fakes =
            module {
                single<PlantRepository> { plants }
                single<CareCardRepository> { careCards }
                single<ScanConnectivity> { connectivity }
                single<PlantCatalogue> { Story3TestCatalogue }
                single<TokenStore> { signedIn() }
                single<ScanClock> { ScanClock { System.currentTimeMillis() } }
                single<CareCardAnswerStore> { Story3MemoryAnswerStore() }
                single {
                    CareCardAnswerSender(
                        store = get(),
                        api = Story3SettledAnswerApi,
                        connectivity = get(),
                        clock = { System.currentTimeMillis() },
                        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
                    )
                } onClose { it?.stop() }
            }
        startKoin { modules(coreModule, fakes, scanModule) }
    }

    override fun after() {
        stopKoin()
    }
}

private class SheetOwner : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
}

private class ReadyScans(
    result: ScanResult?,
    photos: List<ByteArray>,
) : KeptScanStore {
    private val entries =
        result?.let {
            mutableListOf(
                KeptScan(
                    "kept-1",
                    photos,
                    System.currentTimeMillis(),
                    KeptScanState.Ready(KeptScanOutcome.Answer(it)),
                ),
            )
        } ?: mutableListOf()

    override suspend fun add(
        photos: List<ByteArray>,
        keptAtMillis: Long,
    ): KeptScan = error("Nothing is kept")

    override suspend fun all(): List<KeptScan> = entries.toList()

    override suspend fun markReady(
        id: String,
        outcome: KeptScanOutcome,
    ) = Unit

    override suspend fun delete(id: String) {
        entries.removeAll { it.id == id }
    }
}

private object NoReports : WrongPlantReportSender {
    override suspend fun send(report: WrongPlantReport) = Unit
}

internal val isRoom =
    SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected) and hasAnyAncestor(hasTestTag(SHEET_TAG))

internal class Story3SavePlantHarness(
    private val rule: AndroidComposeTestRule<*, *>,
    private val koin: Story3SavePlantKoinRule,
) {
    val savedNames = mutableListOf<String>()
    private val restoration = StateRestorationTester(rule)
    private var owner = SheetOwner()
    private val scanStore = ViewModelStore()
    private lateinit var scan: ScanViewModel
    private var scans = 0

    private fun newScan(
        result: ScanResult?,
        kept: ReadyScans,
    ): ScanViewModel {
        scans += 1
        val repository =
            Story7FakeScanRepository(
                Story7ScanAnswers.answering(result ?: Story7ScanAnswers.confident),
            )
        return ViewModelProvider.create(
            scanStore,
            viewModelFactory {
                addInitializer(ScanViewModel::class) {
                    newScanViewModel(
                        identifyPlant = IdentifyPlantUseCase(repository),
                        scanAttempts = ScanAttempts(),
                        keptScans = kept,
                        connectivity = koin.connectivity,
                        clock = ScanClock { 0L },
                        sendWrongPlantReport = SendWrongPlantReportUseCase(NoReports),
                    )
                }
            },
        )["scan-$scans", ScanViewModel::class]
    }

    fun launch(
        result: ScanResult = Story7ScanAnswers.confident,
        openedFromKept: Boolean = false,
        photos: List<ByteArray> = listOf(FIRST_PHOTO, SECOND_PHOTO),
    ) {
        scan = newScan(result, ReadyScans(result.takeIf { openedFromKept }, photos))
        rule.runOnUiThread { if (openedFromKept) scan.openReady("kept-1") else scan.scan(photos) }
        restoration.setContent {
            CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                PliuskisTheme(darkTheme = false) {
                    ScanFlow(viewModel = scan, onRetake = {}, onPlantSaved = { savedNames += it })
                }
            }
        }
    }

    fun recreateProcess() {
        rule.runOnIdle {
            owner.viewModelStore.clear()
            owner = SheetOwner()
            scanStore.clear()
            scan = newScan(null, ReadyScans(null, emptyList()))
        }
        restoration.emulateSavedInstanceStateRestore()
    }

    fun clear() {
        rule.runOnUiThread {
            owner.viewModelStore.clear()
            scanStore.clear()
        }
    }

    fun waitForText(text: String) =
        rule.waitUntil(WAIT_MILLIS) {
            rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }

    fun waitForTag(tag: String) =
        rule.waitUntil(WAIT_MILLIS) {
            rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }

    fun waitForNoTag(tag: String) =
        rule.waitUntil(WAIT_MILLIS) {
            rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty()
        }

    fun has(tag: String): Boolean =
        rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    fun isShown(text: String): Boolean = rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    fun tapText(text: String) {
        val matcher = hasText(text) and hasClickAction()
        val scrolls =
            rule
                .onAllNodes(matcher and hasAnyAncestor(hasScrollAction()))
                .fetchSemanticsNodes()
                .isNotEmpty()
        val node = rule.onNode(matcher)
        if (scrolls) node.performScrollTo()
        node.performClick()
        rule.waitForIdle()
    }

    fun openCareCard() {
        waitForText("Yes, that's it")
        tapText("Yes, that's it")
        waitForTag(SAVE_BUTTON_TAG)
    }

    fun openCareCardFromSearch() {
        waitForText("We couldn't find a plant in this photo")
        tapText("Search by name")
        rule.waitUntil(WAIT_MILLIS) { rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        rule.onNode(hasSetTextAction()).performTextInput("Monstera")
        val row =
            hasClickAction() and (
                hasContentDescription("Monstera, Monstera deliciosa") or
                    (hasText("Monstera") and hasText("Monstera deliciosa"))
            )
        rule.waitUntil(WAIT_MILLIS) { rule.onAllNodes(row).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodes(row)[0].performClick()
        waitForTag(SAVE_BUTTON_TAG)
    }

    fun openSheet() {
        rule.onNode(hasTestTag(SAVE_BUTTON_TAG)).performClick()
        waitForTag(SHEET_TAG)
        rule.waitForIdle()
    }

    fun room(name: String): SemanticsNodeInteraction = rule.onNode(hasText(name) and isRoom)

    fun tapRoom(name: String) {
        room(name).performScrollTo().performClick()
        rule.waitForIdle()
    }

    fun type(
        tag: String,
        text: String,
    ) {
        rule.onNode(hasTestTag(tag)).performScrollTo().performTextInput(text)
        rule.waitForIdle()
    }

    fun typed(tag: String): String =
        rule
            .onNode(hasTestTag(tag))
            .fetchSemanticsNode()
            .config[SemanticsProperties.EditableText]
            .text

    fun tapSave() {
        rule.onNode(hasTestTag(CONFIRM_TAG)).performScrollTo().performClick()
        rule.waitForIdle()
    }

    fun save(): NewPlant {
        tapSave()
        skipQuestions()
        return koin.plants.added.single()
    }

    fun waitForQuestion(number: Int) = waitForText("Where it lives · $number of 4")

    fun skipQuestions() {
        for (number in 1..4) {
            waitForQuestion(number)
            rule.onNode(hasTestTag("plantPlaceSkip")).performClick()
        }
        rule.waitUntil(WAIT_MILLIS) { savedNames.isNotEmpty() }
    }
}
