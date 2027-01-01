package lt.setkus.pliuskis.feature.plants

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.presentation.plants.MyPlantsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val TITLE = "My plants"
private const val LOADING = "Opening your plants…"
private const val FAILED_TITLE = "We couldn't open your plants"
private const val FAILED_TEXT = "Please try again."
private const val TRY_AGAIN = "Try again"
private const val BACK = "Back"

@RunWith(AndroidJUnit4::class)
class Story2MyPlantsScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private fun items() = composeTestRule.onAllNodes(hasTestTag(ITEM_TAG))

    @Test
    fun testStory2_showsTheHeadingTheCountAndEveryPlantInOrder() {
        composeTestRule.showMyPlants({ content(MONTY, SNAKE) })

        composeTestRule.onNode(hasText(TITLE) and isHeading).assertIsDisplayed()
        composeTestRule.onNodeWithText("2 plants").assertIsDisplayed()
        items().assertCountEquals(2)
        val first = composeTestRule.itemBounds("Monty")
        val second = composeTestRule.itemBounds("Snake plant")
        assertTrue("$first must come before $second", first.top < second.top || first.left < second.left)
    }

    @Test
    fun testPlius106_theScanButtonIsInEveryStateAndScans() {
        var scans = 0
        var state by mutableStateOf<MyPlantsState>(MyPlantsState.Loading)
        composeTestRule.showMyPlants({ state }, widthDp = 320, heightDp = 640, onScanPlant = { scans++ })

        listOf(MyPlantsState.Loading, MyPlantsState.Error, content(MONTY, SNAKE)).forEach { next ->
            composeTestRule.runOnUiThread { state = next }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("Scan a plant").assertIsDisplayed().performClick()
        }

        assertEquals(3, scans)
    }

    @Test
    fun testStory2_countsOnePlantInTheSingular() {
        composeTestRule.showMyPlants({ content(MONTY) })

        composeTestRule.onNodeWithText("1 plant").assertIsDisplayed()
    }

    @Test
    fun testStory2_eachPlantIsOneItemWithItsNameAndSecondLineAndNoClickAction() {
        composeTestRule.showMyPlants({ content(MONTY, ZAMIA) })

        val texts =
            items().fetchSemanticsNodes().map { node ->
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .map { it.text }
            }
        assertEquals(listOf(listOf("Monty", "Monstera"), listOf("Zamioculcas zamiifolia")), texts)
        items().fetchSemanticsNodes().forEach { node ->
            assertEquals(null, node.config.getOrNull(SemanticsActions.OnClick))
            assertEquals(null, node.config.getOrNull(SemanticsProperties.Role))
        }
        composeTestRule.onAllNodes(hasClickAction()).assertCountEquals(2)
        composeTestRule.onNodeWithContentDescription(BACK).assertHasClickAction()
        composeTestRule.onNodeWithText("Scan a plant").assertHasClickAction()
    }

    @Test
    fun testStory2_photosAndPlaceholdersHaveNoDescription() {
        composeTestRule.showMyPlants(
            state = { content(MONTY, SNAKE) },
            loadPhoto = { id -> if (id == "monty") imageBytes(64, 64, android.graphics.Color.RED) else null },
        )
        composeTestRule.waitUntil(TIMEOUT_MILLIS) { tagged(PHOTO_TAG) == 1 }

        val described =
            composeTestRule
                .onAllNodes(
                    SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription),
                    useUnmergedTree = true,
                ).fetchSemanticsNodes()
                .flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
        assertEquals(listOf(BACK), described)
    }

    @Test
    fun testStory2_backIsDescribedAsBackIsLargeEnoughAndGoesBack() {
        var backs = 0
        composeTestRule.showMyPlants({ content(MONTY) }, onBack = { backs++ })

        composeTestRule
            .onNodeWithContentDescription(BACK)
            .assertHasClickAction()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, backs)
    }

    @Test
    fun testStory2_showsAProgressIndicatorWhileLoading() {
        composeTestRule.showMyPlants({ MyPlantsState.Loading })

        composeTestRule.onNode(hasContentDescription(LOADING)).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(BACK).assertIsDisplayed()
        items().assertCountEquals(0)
        composeTestRule.onNodeWithText(FAILED_TITLE).assertDoesNotExist()
    }

    @Test
    fun testStory2_aFailureShowsTheMessageAndTryAgainReadsAgain() {
        var state by mutableStateOf<MyPlantsState>(MyPlantsState.Error)
        var retries = 0
        composeTestRule.showMyPlants({ state }, onRetry = {
            retries++
            state = content(MONTY)
        })

        composeTestRule.onNodeWithText(FAILED_TITLE).assertIsDisplayed()
        composeTestRule.onNodeWithText(FAILED_TEXT).assertIsDisplayed()
        composeTestRule.onNodeWithText("Exception", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText(TRY_AGAIN).performClick()

        assertEquals(1, retries)
        composeTestRule.onNodeWithText("Monty").assertIsDisplayed()
        composeTestRule.onNodeWithText(FAILED_TITLE).assertDoesNotExist()
    }

    private fun tagged(tag: String): Int =
        composeTestRule.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().size
}

internal const val TIMEOUT_MILLIS = 10_000L
