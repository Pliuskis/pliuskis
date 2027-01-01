package lt.setkus.pliuskis.feature.scan.save

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.plants.DrainageHole
import lt.setkus.pliuskis.core.plants.PlantHome
import lt.setkus.pliuskis.core.plants.PlantPlace
import lt.setkus.pliuskis.core.plants.RoomWarmth
import lt.setkus.pliuskis.core.plants.WindowDirection
import lt.setkus.pliuskis.core.plants.WindowDistance
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

private const val FAILED = "Couldn't save your answers. Check that your phone has free space and try again."

@RunWith(AndroidJUnit4::class)
class Plius106PlantPlaceTest {
    private val koin = Story3SavePlantKoinRule()
    private val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(koin).around(composeTestRule)

    private val harness by lazy { Story3SavePlantHarness(composeTestRule, koin) }

    @After
    fun tearDown() {
        harness.clear()
    }

    private fun savePlant() {
        harness.openCareCard()
        harness.openSheet()
        harness.tapSave()
        harness.waitForQuestion(1)
    }

    private fun answer(text: String): SemanticsNodeInteraction =
        composeTestRule.onNode(hasText(text) and hasClickAction())

    @Test
    fun testPlius106_allFourAnswersAreStoredWithThePlant() {
        harness.launch()
        savePlant()
        composeTestRule
            .onNodeWithText("Pick the way it faces. It tells us how much sun your Monstera gets.")
            .assertExists()
        harness.tapText("South")
        harness.tapText("1–2 m")
        harness.tapText("Next")
        harness.waitForQuestion(2)
        harness.tapText("Warm")
        harness.tapText("Near a radiator or heater")
        answer("Near a radiator or heater").assertIsOn()
        harness.tapText("Next")
        harness.waitForQuestion(3)
        harness.tapText("No hole")
        harness.tapText("Next")
        harness.waitForQuestion(4)
        harness.tapText("Dogs")
        harness.tapText("Children")
        assertTrue(harness.savedNames.isEmpty())
        harness.tapText("Make my plan")

        composeTestRule.waitUntil(5_000L) { harness.savedNames.isNotEmpty() }
        assertEquals(listOf("Monstera"), harness.savedNames)
        assertEquals(
            listOf(
                PlantPlace(
                    window = WindowDirection.SOUTH,
                    distance = WindowDistance.ONE_TO_TWO_METRES,
                    warmth = RoomWarmth.WARM,
                    nearHeater = true,
                    drainageHole = DrainageHole.NO,
                    home = PlantHome(dogs = true, children = true),
                ),
            ),
            koin.plants.places.toList(),
        )
    }

    @Test
    fun testPlius106_skippingEveryQuestionStoresNoAnswers() {
        harness.launch()
        savePlant()

        harness.skipQuestions()

        assertEquals(listOf("Monstera"), harness.savedNames)
        assertTrue(koin.plants.places.isEmpty())
    }

    @Test
    fun testPlius106_systemBackGoesToTheQuestionBeforeAndThenLeaves() {
        harness.launch()
        savePlant()
        harness.tapText("East")
        harness.tapText("Next")
        harness.waitForQuestion(2)
        composeTestRule.onNodeWithContentDescription("Back").assertIsDisplayed()

        Espresso.pressBack()

        harness.waitForQuestion(1)
        answer("East").assertIsSelected()
        composeTestRule.onNodeWithContentDescription("Close").assertIsDisplayed()
        Espresso.pressBack()
        composeTestRule.waitUntil(5_000L) { harness.savedNames.isNotEmpty() }
        assertEquals(listOf(PlantPlace(window = WindowDirection.EAST)), koin.plants.places.toList())
    }

    @Test
    fun testPlius106_noneOfTheseTurnsTheOthersOff() {
        harness.launch()
        savePlant()
        for (number in 2..4) {
            harness.tapText("Next")
            harness.waitForQuestion(number)
        }

        harness.tapText("Cats")
        answer("Cats").performScrollTo().assertIsOn()
        harness.tapText("None of these")

        answer("Cats").performScrollTo().assertIsOff()
        answer("None of these").performScrollTo().assertIsOn()
    }

    @Test
    fun testPlius106_aFailedStoreIsSaidAndDoneTriesAgain() {
        koin.plants.failingPlaces = true
        harness.launch()
        savePlant()
        harness.tapText("West")
        for (number in 2..4) {
            harness.tapText("Next")
            harness.waitForQuestion(number)
        }
        harness.tapText("Make my plan")
        harness.waitForText(FAILED)
        assertTrue(harness.savedNames.isEmpty())

        koin.plants.failingPlaces = false
        harness.tapText("Make my plan")

        composeTestRule.waitUntil(5_000L) { harness.savedNames.isNotEmpty() }
        assertEquals(
            WindowDirection.WEST,
            koin.plants.places
                .single()
                .window,
        )
    }

    @Test
    fun testPlius106_afterProcessRecreationTheQuestionAndItsAnswersAreKept() {
        harness.launch()
        savePlant()
        harness.tapText("North")
        harness.tapText("Next")
        harness.waitForQuestion(2)
        harness.tapText("Cool")

        harness.recreateProcess()

        harness.waitForQuestion(2)
        answer("Cool").assertIsSelected()
        for (number in 3..4) {
            harness.tapText("Next")
            harness.waitForQuestion(number)
        }
        harness.tapText("Make my plan")
        composeTestRule.waitUntil(5_000L) { harness.savedNames.isNotEmpty() }
        assertEquals(
            PlantPlace(window = WindowDirection.NORTH, warmth = RoomWarmth.COOL, nearHeater = false),
            koin.plants.places.single(),
        )
    }
}
