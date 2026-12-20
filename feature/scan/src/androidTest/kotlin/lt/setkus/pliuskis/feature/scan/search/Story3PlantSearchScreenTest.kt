package lt.setkus.pliuskis.feature.scan.search

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.feature.scan.Story7ScanAnswers
import lt.setkus.pliuskis.feature.scan.Story7ScanFlowHarness
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val NO_PLANT_READY = "We couldn't find a plant in this photo"

@RunWith(AndroidJUnit4::class)
class Story3PlantSearchScreenTest {

    @get:Rule
    val koinRule = Story3SearchKoinRule()

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val harness = Story7ScanFlowHarness(composeTestRule)

    private val search = Story3SearchRobot(composeTestRule, harness)

    @After
    fun tearDown() {
        harness.clear()
    }

    private fun launch(result: ScanResult) {
        harness.launch(Story7ScanAnswers.answering(result))
    }

    @Test
    fun testStory3_noPlantSearchByNameOpensFocusedSearchScreen() {
        launch(Story7ScanAnswers.noPlant)
        search.openFromNoPlant()
        search.waitForFocus()

        harness.assertShown("Search by name", SEARCH_HELP_TEXT)
        harness.assertNotShown("Coming soon", NO_PLANT_READY, NO_MATCH_TITLE)
        assertTrue(search.isFieldFocused())
        assertFalse(search.clearButtonShown())
    }

    @Test
    fun testStory3_confidentNotMyPlantSheetSearchByNameOpensSearchScreen() {
        launch(Story7ScanAnswers.confident)
        search.openFromConfidentSheet()
        search.waitForFocus()

        harness.assertShown("Search by name", SEARCH_HELP_TEXT)
        harness.assertNotShown("Coming soon", "Not your plant?")
        assertTrue(search.isFieldFocused())
    }

    @Test
    fun testStory3_lowConfidenceNoneOfTheseSearchByNameOpensSearchScreen() {
        launch(Story7ScanAnswers.lowConfidence)
        search.openFromLowConfidenceSheet()
        search.waitForFocus()

        harness.assertShown("Search by name", SEARCH_HELP_TEXT)
        harness.assertNotShown("Coming soon", "Not your plant?")
        assertTrue(search.isFieldFocused())
    }

    @Test
    fun testStory3_oneLetterShowsNothingTwoLettersShowOrderedRows() {
        launch(Story7ScanAnswers.noPlant)
        search.openFromNoPlant()

        search.type("m")
        harness.assertNotShown(NO_MATCH_TITLE, "Monstera", "Snake plant", "Swiss cheese vine", "Mini monstera")

        search.replaceText("mo")
        search.waitForRow("Monstera", "Monstera deliciosa")
        search.assertRowsInOrder(
            "Monstera" to "Monstera deliciosa",
            "Snake plant" to "Dracaena trifasciata",
            "Swiss cheese vine" to "Monstera adansonii",
            "Mini monstera" to "Rhaphidophora tetrasperma",
        )
        harness.assertNotShown(NO_MATCH_TITLE)

        search.replaceText("m")
        search.waitForNoRow("Monstera", "Monstera deliciosa")
        harness.assertNotShown(NO_MATCH_TITLE)
    }

    @Test
    fun testStory3_typoQueryShowsMonsteraRow() {
        launch(Story7ScanAnswers.noPlant)
        search.openFromNoPlant()

        search.type("monstrea")
        search.waitForRow("Monstera", "Monstera deliciosa")

        harness.assertNotShown(NO_MATCH_TITLE)
        harness.assertNoPercent()
    }

    @Test
    fun testStory3_choosingRowOpensCareCardAndBackReturnsToSearchWithText() {
        launch(Story7ScanAnswers.noPlant)
        search.openFromNoPlant()
        search.type("monstrea")
        search.waitForRow("Monstera", "Monstera deliciosa")

        search.tapRow("Monstera", "Monstera deliciosa")
        harness.waitForText(CARE_CARD_TOXIC_HEADLINE)

        harness.assertShown("Monstera", "Monstera deliciosa", CARE_CARD_TOXIC_HEADLINE)
        harness.assertNotShown("Basic care only", SEARCH_HELP_TEXT)

        search.pressSystemBack()
        harness.waitForText(SEARCH_HELP_TEXT)
        search.waitForRow("Monstera", "Monstera deliciosa")

        assertEquals("monstrea", search.fieldText())
        harness.assertNotShown(CARE_CARD_TOXIC_HEADLINE)
    }

    @Test
    fun testStory3_noMatchShowsMessageAndRetakePhotoLeavesToCapturing() {
        launch(Story7ScanAnswers.noPlant)
        search.openFromNoPlant()

        search.type("spiky tree")
        harness.waitForText(NO_MATCH_TITLE)

        harness.assertShown(NO_MATCH_TITLE, NO_MATCH_TEXT, "Retake photo", SEARCH_HELP_TEXT)
        harness.assertNoPercent()
        harness.assertRetakenNever()

        harness.tap("Retake photo")

        harness.assertRetakenOnce()
    }

    @Test
    fun testStory3_clearSearchButtonEmptiesFieldAndHidesRows() {
        launch(Story7ScanAnswers.noPlant)
        search.openFromNoPlant()
        search.type("mo")
        search.waitForRow("Monstera", "Monstera deliciosa")
        assertTrue(search.clearButtonShown())

        search.tapClear()
        search.waitForNoRow("Monstera", "Monstera deliciosa")

        assertEquals("", search.fieldText())
        assertFalse(search.clearButtonShown())
        harness.assertNotShown(NO_MATCH_TITLE, "Monstera", "Snake plant", "Swiss cheese vine", "Mini monstera")
        harness.assertShown(SEARCH_HELP_TEXT)
    }

    @Test
    fun testStory3_backButtonFromSheetSearchReturnsToSheetOverConfidentResult() {
        launch(Story7ScanAnswers.confident)
        search.openFromConfidentSheet()

        search.tapBackButton()
        harness.waitForText("Not your plant?")

        harness.assertShown("Not your plant?", "Is this your plant?")
        harness.assertNotShown(SEARCH_HELP_TEXT)
        harness.assertRetakenNever()
    }

    @Test
    fun testStory3_systemBackFromSheetSearchReturnsToSheetOverConfidentResult() {
        launch(Story7ScanAnswers.confident)
        search.openFromConfidentSheet()

        search.pressSystemBack()
        harness.waitForText("Not your plant?")

        harness.assertShown("Not your plant?", "Is this your plant?")
        harness.assertNotShown(SEARCH_HELP_TEXT)
        harness.assertRetakenNever()
    }

    @Test
    fun testStory3_backButtonFromNoPlantSearchReturnsToNoPlantResult() {
        launch(Story7ScanAnswers.noPlant)
        search.openFromNoPlant()

        search.tapBackButton()
        harness.waitForText(NO_PLANT_READY)

        harness.assertShown(NO_PLANT_READY)
        harness.assertNotShown(SEARCH_HELP_TEXT)
        harness.assertRetakenNever()
    }

    @Test
    fun testStory3_systemBackFromNoPlantSearchReturnsToNoPlantResult() {
        launch(Story7ScanAnswers.noPlant)
        search.openFromNoPlant()

        search.pressSystemBack()
        harness.waitForText(NO_PLANT_READY)

        harness.assertShown(NO_PLANT_READY)
        harness.assertNotShown(SEARCH_HELP_TEXT)
        harness.assertRetakenNever()
    }
}
