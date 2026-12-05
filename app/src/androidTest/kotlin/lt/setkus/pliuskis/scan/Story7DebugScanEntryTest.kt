package lt.setkus.pliuskis.scan

import android.content.Intent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import lt.setkus.pliuskis.AppFakeAuthenticator
import lt.setkus.pliuskis.AppInMemoryTokenStore
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.debug.ScanDebugActivity
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module

private const val SCENARIO_EXTRA = "scenario"
private const val GOOGLE_BUTTON = "Continue with Google"
private const val APPLE_BUTTON = "Sign in with Apple"
private const val TIMEOUT_MILLIS = 5_000L

@RunWith(AndroidJUnit4::class)
class Story7DebugScanEntryTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private var activity: ActivityScenario<ScanDebugActivity>? = null

    @Before
    fun signOut() {
        val authenticator = AppFakeAuthenticator()
        val tokenStore = AppInMemoryTokenStore(initial = null)
        loadKoinModules(
            module {
                single<Authenticator> { authenticator }
                single<TokenStore> { tokenStore }
            }
        )
    }

    @After
    fun closeEntry() {
        activity?.close()
    }

    private fun startEntry(scenario: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(context, ScanDebugActivity::class.java).putExtra(SCENARIO_EXTRA, scenario)
        activity = ActivityScenario.launch(intent)
    }

    private fun assertShownWithoutSignIn(text: String) {
        composeTestRule.waitUntil(TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(composeTestRule.onAllNodesWithText(GOOGLE_BUTTON).fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText(APPLE_BUTTON).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun testStory7_confidentScenarioShowsResultWithoutSignIn() {
        startEntry("confident")

        assertShownWithoutSignIn("Yes, that's it")
    }

    @Test
    fun testStory7_lowConfidenceScenarioShowsListWithoutSignIn() {
        startEntry("lowConfidence")

        assertShownWithoutSignIn("Is it one of these?")
    }

    @Test
    fun testStory7_noPlantScenarioShowsNoPlantWithoutSignIn() {
        startEntry("noPlant")

        assertShownWithoutSignIn("We couldn't find a plant in this photo")
    }

    @Test
    fun testStory7_gardenPlantScenarioShowsGardenNoteWithoutSignIn() {
        startEntry("gardenPlant")

        assertShownWithoutSignIn("This looks like a garden plant")
    }

    @Test
    fun testStory7_queuedOfflineScenarioShowsOfflineWithoutSignIn() {
        startEntry("queuedOffline")

        assertShownWithoutSignIn("You're offline")
    }

    @Test
    fun testStory7_errorScenarioShowsErrorWithoutSignIn() {
        startEntry("error")

        assertShownWithoutSignIn("Retake photo")
    }
}
