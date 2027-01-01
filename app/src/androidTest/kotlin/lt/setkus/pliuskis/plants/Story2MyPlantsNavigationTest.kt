package lt.setkus.pliuskis.plants

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import lt.setkus.pliuskis.feature.plants.navigation.MY_PLANTS_ROUTE
import lt.setkus.pliuskis.feature.signin.navigation.LANDING_ROUTE
import lt.setkus.pliuskis.feature.welcome.navigation.WELCOME_ROUTE
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val FAILED_TITLE = "We couldn't open your plants"
private const val ACCOUNT_MENU = "Account"
private const val SIGN_OUT = "Sign out"
private const val EXPLAINER_TITLE = "Allow the camera to scan your plant"

@RunWith(AndroidJUnit4::class)
class Story2MyPlantsNavigationTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val harness by lazy { MyPlantsAppHarness(composeTestRule) }

    @After
    fun tearDown() = harness.restoreRealStorage()

    private fun openMyPlants() {
        harness.waitForText(MY_PLANTS)
        composeTestRule.onNodeWithText(MY_PLANTS).performScrollTo().performClick()
        composeTestRule.waitForIdle()
    }

    private fun items() = composeTestRule.onAllNodes(hasTestTag(ITEM_TAG))

    private fun itemTop(name: String): Pair<Float, Float> {
        val position =
            composeTestRule
                .onNode(hasTestTag(ITEM_TAG) and hasText(name))
                .fetchSemanticsNode()
                .positionInRoot
        return position.y to position.x
    }

    @Test
    fun testStory2_theHomeShowsMyPlantsBelowScanAndItOpensTheStoredPlantsNewestFirst() {
        harness.savePlant("Older")
        harness.savePlant("Newer", photo = jpegPhoto())
        harness.launch()
        harness.waitForText(MY_PLANTS)
        val scanBottom =
            composeTestRule
                .onNodeWithText(SCAN)
                .fetchSemanticsNode()
                .boundsInRoot.bottom
        val buttonTop =
            composeTestRule
                .onNodeWithText(MY_PLANTS)
                .fetchSemanticsNode()
                .positionInRoot.y
        assertTrue("My plants ($buttonTop) is not below Scan a plant ($scanBottom)", buttonTop >= scanBottom)

        openMyPlants()
        harness.waitForText("2 plants")

        composeTestRule
            .onNode(hasText(MY_PLANTS) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
            .assertIsDisplayed()
        items().assertCountEquals(2)
        val newer = itemTop("Newer")
        val older = itemTop("Older")
        assertTrue(
            "newest first: $newer, $older",
            newer.first < older.first || (newer.first == older.first && newer.second < older.second),
        )
        composeTestRule.waitUntil(TIMEOUT_MILLIS) {
            composeTestRule
                .onAllNodes(hasTestTag(PHOTO_TAG), useUnmergedTree = true)
                .fetchSemanticsNodes()
                .size == 1
        }
        assertEquals(listOf(WELCOME_ROUTE, MY_PLANTS_ROUTE), harness.routes())
    }

    @Test
    fun testStory2_aPlantSavedWhileMyPlantsIsOpenAppears() {
        harness.savePlant("First")
        harness.launch()
        openMyPlants()
        harness.waitForText("1 plant")

        harness.savePlant("Second")

        harness.waitForText("2 plants")
        composeTestRule.onNodeWithText("Second").assertIsDisplayed()
    }

    @Test
    fun testStory2_theMyPlantsButtonIsShownOnlyWhenThereIsAPlant() {
        harness.launch()
        harness.waitForText(SCAN)
        harness.waitForListsRead()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(MY_PLANTS).assertDoesNotExist()

        harness.savePlant("Monty")

        harness.waitForText(MY_PLANTS)
        composeTestRule.onNodeWithText(MY_PLANTS).assertExists()
    }

    @Test
    fun testStory2_whenThePlantsCannotBeReadTheButtonIsShownAndTryAgainReadsAgain() {
        harness.savePlant("Monty")
        harness.plants.failing = true
        harness.launch()

        openMyPlants()
        harness.waitForText(FAILED_TITLE)
        composeTestRule.onNodeWithText("disk-read-exploded", substring = true).assertDoesNotExist()
        harness.plants.failing = false
        composeTestRule.onNodeWithText("Try again").performClick()

        harness.waitForText("Monty")
    }

    @Test
    fun testPlius106_scanOnMyPlantsAsksForTheCameraAndBackReturns() {
        harness.savePlant("Monty")
        harness.launch()
        openMyPlants()
        harness.waitForText("1 plant")

        composeTestRule.onNodeWithText(SCAN).performClick()
        harness.waitForText(EXPLAINER_TITLE)
        composeTestRule.onNodeWithContentDescription(BACK).performClick()

        harness.waitForText("1 plant")
        assertEquals(listOf(WELCOME_ROUTE, MY_PLANTS_ROUTE), harness.routes())
    }

    @Test
    fun testStory2_theBackButtonShowsTheHome() {
        harness.savePlant("Monty")
        harness.launch()
        openMyPlants()
        harness.waitForDescription(BACK)

        composeTestRule.onNodeWithContentDescription(BACK).performClick()
        harness.waitForText(SCAN)

        assertEquals(listOf(WELCOME_ROUTE), harness.routes())
    }

    @Test
    fun testStory2_systemBackShowsTheHome() {
        harness.savePlant("Monty")
        harness.launch()
        openMyPlants()
        harness.waitForText("1 plant")

        Espresso.pressBack()
        harness.waitForText(SCAN)

        assertEquals(listOf(WELCOME_ROUTE), harness.routes())
    }

    @Test
    fun testStory2_scanAndTheAccountMenuStillWorkWithTheMyPlantsButton() {
        harness.savePlant("Monty")
        harness.launch()
        harness.waitForText(MY_PLANTS)

        composeTestRule.onNodeWithContentDescription(ACCOUNT_MENU).performClick()
        composeTestRule.onNodeWithText(SIGN_OUT).assertIsDisplayed()
        Espresso.pressBack()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(SCAN).performScrollTo().performClick()

        harness.waitForText(EXPLAINER_TITLE)
    }

    @Test
    fun testStory2_theHomeButtonsCanBeReachedAt320x640WithLargeText() {
        harness.savePlant("Monty")
        harness.launch(widthDp = 320, heightDp = 640, fontScale = 2f)
        harness.waitForText(MY_PLANTS)

        composeTestRule.onNodeWithText(SCAN).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(MY_PLANTS).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(MY_PLANTS).performClick()

        harness.waitForText("1 plant")
    }

    @Test
    fun testStory2_processRecreationOnMyPlantsShowsThePlantsFromStorageWithoutConnection() {
        harness.savePlant("Monty")
        harness.launch(online = false)
        openMyPlants()
        harness.waitForText("1 plant")
        val readsBefore = harness.plants.listsRead.get()

        harness.recreateProcess(whileGone = { harness.savePlant("Basil") })

        harness.waitForText("2 plants")
        composeTestRule.onNodeWithText("Monty").assertIsDisplayed()
        composeTestRule.onNodeWithText("Basil").assertIsDisplayed()
        assertTrue("the plants were not read again", harness.plants.listsRead.get() > readsBefore)
        assertEquals(listOf(WELCOME_ROUTE, MY_PLANTS_ROUTE), harness.routes())
    }

    @Test
    fun testStory2_sessionEndOnMyPlantsLeavesOnlyTheLandingScreen() {
        harness.savePlant("Monty")
        harness.launch()
        openMyPlants()
        harness.waitForText("Monty")

        runBlocking { harness.tokenStore.clear() }
        harness.waitForText(GOOGLE)

        composeTestRule.onNodeWithText("Monty").assertDoesNotExist()
        assertEquals(listOf(LANDING_ROUTE), harness.routes())
    }

    @Test
    fun testStory2_anotherAccountNeverSeesThePreviousPlantsWhileItsOwnAreSlowToRead() {
        runBlocking { harness.tokenStore.save(tokensFor(harness.accountB)) }
        harness.savePlant("PlantOfB")
        runBlocking { harness.tokenStore.save(tokensFor(harness.accountA)) }
        harness.savePlant("PlantOfA")
        harness.plants.hold(harness.accountB)
        harness.authenticator.outcomes += { tokensFor(harness.accountB) }
        harness.launch()
        openMyPlants()
        harness.waitForText("PlantOfA")

        runBlocking { harness.tokenStore.clear() }
        harness.waitForText(GOOGLE)
        composeTestRule.onNodeWithText(GOOGLE).performScrollTo().performClick()
        harness.waitForText(EXPLAINER_TITLE)
        composeTestRule.onNodeWithContentDescription(BACK).performClick()
        harness.waitForText(SCAN)
        composeTestRule.onNodeWithText(MY_PLANTS).assertDoesNotExist()
        composeTestRule.runOnUiThread { harness.navController.navigate(MY_PLANTS_ROUTE) }
        harness.waitForDescription(LOADING)

        composeTestRule.onNodeWithText("PlantOfA").assertDoesNotExist()
        composeTestRule.onNodeWithText("1 plant").assertDoesNotExist()
        items().assertCountEquals(0)
        harness.plants.release(harness.accountB)
        harness.waitForText("PlantOfB")
        composeTestRule.onNodeWithText("PlantOfA").assertDoesNotExist()
    }
}
