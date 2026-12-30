package lt.setkus.pliuskis.feature.scan.search

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import lt.setkus.pliuskis.core.carecard.CareCardAnswerSender
import lt.setkus.pliuskis.core.carecard.CareCardAnswerStore
import lt.setkus.pliuskis.core.carecard.CareCardRepository
import lt.setkus.pliuskis.core.carecard.OpenCareCardUseCase
import lt.setkus.pliuskis.core.plantsearch.Plant
import lt.setkus.pliuskis.core.plantsearch.PlantCatalogue
import lt.setkus.pliuskis.core.plantsearch.SearchPlantsByNameUseCase
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.data.plantsearch.BundledPlantCatalogue
import lt.setkus.pliuskis.feature.scan.ScanComposeRule
import lt.setkus.pliuskis.feature.scan.Story7Online
import lt.setkus.pliuskis.feature.scan.Story7ScanFlowHarness
import lt.setkus.pliuskis.feature.scan.carecard.Story3CareCardRepository
import lt.setkus.pliuskis.feature.scan.carecard.Story3MemoryAnswerStore
import lt.setkus.pliuskis.feature.scan.carecard.Story3SettledAnswerApi
import lt.setkus.pliuskis.feature.scan.scanModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.rules.ExternalResource
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.koin.dsl.onClose

const val SEARCH_HELP_TEXT = "Common or Latin name. Small typos are fine."
internal const val NO_MATCH_TITLE = "No match"
internal const val NO_MATCH_TEXT = "Try the Latin name or retake the photo."
internal const val CARE_CARD_TOXIC_HEADLINE = "Toxic to cats and dogs"

internal object Story3TestCatalogue : PlantCatalogue {
    private fun plant(
        latinName: String,
        commonName: String,
        otherNames: List<String> = emptyList(),
        oldLatinNames: List<String> = emptyList(),
    ) = Plant(
        speciesId = latinName.lowercase().replace(' ', '-'),
        latinName = latinName,
        commonName = commonName,
        otherNames = otherNames,
        oldLatinNames = oldLatinNames,
        reviewed = false,
        photoUrl = null,
    )

    private val plants =
        listOf(
            plant(
                "Monstera deliciosa",
                "Monstera",
                otherNames = listOf("Swiss cheese plant", "Thai Constellation"),
            ),
            plant("Monstera adansonii", "Swiss cheese vine"),
            plant("Rhaphidophora tetrasperma", "Mini monstera"),
            plant(
                "Thaumatophyllum bipinnatifidum",
                "Split-leaf philodendron",
                oldLatinNames = listOf("Philodendron bipinnatifidum"),
            ),
            plant(
                "Dracaena trifasciata",
                "Snake plant",
                otherNames = listOf("Mother-in-law's tongue"),
                oldLatinNames = listOf("Sansevieria trifasciata"),
            ),
            plant("Zamioculcas zamiifolia", "ZZ plant"),
            plant("Ficus lyrata", "Fiddle-leaf fig"),
            plant("Ficus elastica", "Rubber plant"),
            plant(
                "Epipremnum aureum",
                "Pothos",
                otherNames = listOf("Devil's ivy"),
                oldLatinNames = listOf("Scindapsus aureus"),
            ),
            plant("Spathiphyllum wallisii", "Peace lily"),
        )

    override suspend fun plants(): List<Plant> = plants
}

class Story3SearchKoinRule(
    private val useShippedList: Boolean = false,
    val careCards: Story3CareCardRepository = Story3CareCardRepository(),
) : ExternalResource() {
    override fun before() {
        val repository = careCards
        val catalogue: PlantCatalogue = if (useShippedList) BundledPlantCatalogue() else Story3TestCatalogue
        startKoin {
            modules(
                module {
                    single<PlantCatalogue> { catalogue }
                    factory { SearchPlantsByNameUseCase(get()) }
                    single<CareCardRepository> { repository }
                    single<ScanConnectivity> { Story7Online }
                    factory { OpenCareCardUseCase(get(), get()) }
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
                },
                scanModule,
            )
        }
    }

    override fun after() {
        stopKoin()
    }
}

internal class Story3SearchRobot(
    private val rule: ScanComposeRule,
    private val harness: Story7ScanFlowHarness,
) {
    private val field = hasSetTextAction()

    fun openFromNoPlant() {
        harness.waitForText("We couldn't find a plant in this photo")
        harness.tap("Search by name")
        waitForSearchScreen()
    }

    fun openFromConfidentSheet() {
        harness.waitForText("Yes, that's it")
        harness.tap("Not my plant")
        harness.waitForText("Not your plant?")
        harness.tap("Search by name")
        waitForSearchScreen()
    }

    fun openFromLowConfidenceSheet() {
        harness.waitForText("Is it one of these?")
        harness.tap("None of these")
        harness.waitForText("Not your plant?")
        harness.tap("Search by name")
        waitForSearchScreen()
    }

    fun waitForSearchScreen() {
        harness.waitForText(SEARCH_HELP_TEXT)
    }

    fun type(text: String) {
        rule.onNode(field).performTextInput(text)
        rule.waitForIdle()
    }

    fun replaceText(text: String) {
        rule.onNode(field).performTextReplacement(text)
        rule.waitForIdle()
    }

    fun fieldText(): String =
        rule
            .onNode(field)
            .fetchSemanticsNode()
            .config[SemanticsProperties.EditableText]
            .text

    fun isFieldFocused(): Boolean =
        rule
            .onAllNodes(field)
            .fetchSemanticsNodes()
            .firstOrNull()
            ?.config
            ?.let { config -> SemanticsProperties.Focused in config && config[SemanticsProperties.Focused] }
            ?: false

    fun waitForFocus() {
        rule.waitUntil(5_000L) { isFieldFocused() }
    }

    fun rowMatcher(
        heading: String,
        latinName: String,
    ): SemanticsMatcher =
        hasClickAction() and (
            hasContentDescription("$heading, $latinName") or (hasText(heading) and hasText(latinName))
        )

    fun rowCount(
        heading: String,
        latinName: String,
    ): Int = rule.onAllNodes(rowMatcher(heading, latinName)).fetchSemanticsNodes().size

    fun waitForRow(
        heading: String,
        latinName: String,
    ) {
        rule.waitUntil(5_000L) { rowCount(heading, latinName) > 0 }
    }

    fun waitForNoRow(
        heading: String,
        latinName: String,
    ) {
        rule.waitUntil(5_000L) { rowCount(heading, latinName) == 0 }
    }

    fun rowTop(
        heading: String,
        latinName: String,
    ): Float =
        rule
            .onAllNodes(rowMatcher(heading, latinName))
            .fetchSemanticsNodes()
            .first()
            .boundsInRoot.top

    fun assertRowsInOrder(vararg rows: Pair<String, String>) {
        val tops =
            rows.map { (heading, latinName) ->
                assertTrue("Missing row: $heading", rowCount(heading, latinName) > 0)
                rowTop(heading, latinName)
            }
        assertEquals("Rows are not in the expected order from the top", tops.sorted(), tops)
        assertEquals("A row repeats", tops.size, tops.toSet().size)
    }

    fun tapRow(
        heading: String,
        latinName: String,
    ) {
        rule.onAllNodes(rowMatcher(heading, latinName)).onFirst().performClick()
        rule.waitForIdle()
    }

    fun tapClear() {
        rule.onAllNodesWithContentDescription("Clear search").onFirst().performClick()
        rule.waitForIdle()
    }

    fun clearButtonShown(): Boolean =
        rule.onAllNodesWithContentDescription("Clear search").fetchSemanticsNodes().isNotEmpty()

    fun tapBackButton() {
        rule.onAllNodesWithContentDescription("Back").onFirst().performClick()
        rule.waitForIdle()
    }

    fun pressSystemBack() {
        Espresso.closeSoftKeyboard()
        Espresso.pressBack()
        rule.waitForIdle()
    }

    fun noMatchShown(): Boolean = rule.onAllNodesWithText(NO_MATCH_TITLE).fetchSemanticsNodes().isNotEmpty()
}
