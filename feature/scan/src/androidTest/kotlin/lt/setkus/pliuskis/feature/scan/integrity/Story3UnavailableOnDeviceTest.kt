package lt.setkus.pliuskis.feature.scan.integrity

import androidx.activity.ComponentActivity
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.scan.ScanError
import lt.setkus.pliuskis.core.presentation.scan.ScanState
import lt.setkus.pliuskis.feature.scan.ScanScreen
import lt.setkus.pliuskis.feature.scan.ScanScreenActions
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val TITLE = "Scanning isn't available on this device."
private const val TRY_AGAIN = "Try again"
private const val RETAKE_PHOTO = "Retake photo"
private const val BACK_TO_CAMERA = "Back to camera"
private const val VERY_LIKELY = "Very likely"

@RunWith(AndroidJUnit4::class)
class Story3UnavailableOnDeviceTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val flow = Story3NotGenuineFlow(composeTestRule)

    private var retries = 0
    private var retakes = 0

    @After
    fun tearDown() {
        flow.clear()
    }

    private fun showScreen() {
        val state =
            ScanState.Error(
                photos = listOf(Story3Photos.userPhoto),
                reason = ScanError.UNAVAILABLE_ON_DEVICE,
            )
        composeTestRule.setContent {
            PliuskisTheme(darkTheme = false) {
                Surface {
                    ScanScreen(
                        state = state,
                        actions = ScanScreenActions(onRetry = { retries += 1 }, onRetake = { retakes += 1 }),
                    )
                }
            }
        }
    }

    @Test
    fun testStory3_tryAgainCallsOnRetryOnceAndNotOnRetake() {
        showScreen()

        composeTestRule.onNodeWithText(TITLE).assertExists()
        composeTestRule.onNodeWithText(TRY_AGAIN).performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, retries)
        assertEquals(0, retakes)
    }

    @Test
    fun testStory3_backArrowCallsOnRetakeOnce() {
        showScreen()

        composeTestRule.onNodeWithContentDescription(BACK_TO_CAMERA).performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, retakes)
        assertEquals(0, retries)
    }

    @Test
    fun testStory3_noRetakePhotoButtonAndTryAgainIsTheOnlyAction() {
        showScreen()

        assertTrue(composeTestRule.onAllNodesWithText(RETAKE_PHOTO).fetchSemanticsNodes().isEmpty())
        val actionTexts =
            composeTestRule
                .onAllNodes(hasClickAction())
                .fetchSemanticsNodes()
                .filter { node -> node.config.getOrNull(SemanticsProperties.Text) != null }
        assertEquals(1, actionTexts.size)
    }

    @Test
    fun testStory3_systemBackCallsOnRetakeOnce() {
        flow.launch(Story3Answers.notGenuineThenConfident)
        flow.waitForText(TITLE)

        Espresso.pressBack()
        composeTestRule.waitForIdle()

        assertEquals(1, flow.retakes)
        assertEquals(ScanState.Capturing, flow.viewModel.state.value)
    }

    @Test
    fun testStory3_notGenuineShowsTheScreenAndTryAgainShowsTheConfidentResultWithTheSamePhotos() {
        flow.launch(Story3Answers.notGenuineThenConfident)
        flow.waitForText(TITLE)

        assertTrue(composeTestRule.onAllNodesWithText(RETAKE_PHOTO).fetchSemanticsNodes().isEmpty())

        composeTestRule.onNodeWithText(TRY_AGAIN).performClick()
        flow.waitForText(VERY_LIKELY)

        assertEquals(2, flow.repository.photoRequests.size)
        flow.repository.photoRequests.forEach { sent ->
            assertEquals(1, sent.size)
            assertTrue(Story3Photos.userPhoto.contentEquals(sent.single()))
        }
        assertTrue(composeTestRule.onAllNodesWithText(TITLE).fetchSemanticsNodes().isEmpty())
    }
}
