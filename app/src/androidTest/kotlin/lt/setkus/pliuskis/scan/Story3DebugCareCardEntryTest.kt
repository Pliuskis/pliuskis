package lt.setkus.pliuskis.scan

import android.content.Intent
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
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
private const val GOOGLE_BUTTON = "Sign in with Google"
private const val APPLE_BUTTON = "Sign in with Apple"
private const val TIMEOUT_MILLIS = 5_000L
private const val ERROR_TITLE = "We couldn't open this care card"

@RunWith(AndroidJUnit4::class)
class Story3DebugCareCardEntryTest {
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
            },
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

    private fun isShown(text: String): Boolean =
        composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun waitForText(text: String) {
        composeTestRule.waitUntil(TIMEOUT_MILLIS) { isShown(text) }
    }

    private fun tap(text: String) {
        composeTestRule.onNode(hasText(text) and hasClickAction()).performClick()
        composeTestRule.waitForIdle()
    }

    private fun assertShown(vararg texts: String) {
        texts.forEach { assertTrue("Missing text: $it", isShown(it)) }
    }

    private fun assertNoSignInAndNoError() {
        assertTrue(!isShown(GOOGLE_BUTTON))
        assertTrue(!isShown(APPLE_BUTTON))
        assertTrue("The fixture card showed an error", !isShown(ERROR_TITLE))
    }

    @Test
    fun testStory3_confidentScenarioThenYesThatsItShowsTheMonsteraFixtureWithoutASession() {
        startEntry("confident")
        waitForText("Yes, that's it")

        tap("Yes, that's it")
        waitForText("Toxic to cats and dogs")

        assertShown("Monstera", "Monstera deliciosa", "Toxic to cats and dogs")
        assertNoSignInAndNoError()
    }

    @Test
    fun testStory3_lowConfidenceScenarioThenMiniMonsteraShowsUnknownTreatAsToxic() {
        startEntry("lowConfidence")
        waitForText("Is it one of these?")

        tap("Mini monstera")
        waitForText("Unknown, treat as toxic")

        assertShown("Mini monstera", "Rhaphidophora tetrasperma", "Unknown, treat as toxic")
        assertNoSignInAndNoError()
    }

    @Test
    fun testStory3_gardenPlantScenarioThenSaveWithBasicCareShowsGeneralGuidanceAndBasicCareOnly() {
        startEntry("gardenPlant")
        waitForText("Save with basic care")

        tap("Save with basic care")
        waitForText("General guidance")

        assertShown("Hydrangea", "Hydrangea macrophylla", "General guidance", "Basic care only")
        assertNoSignInAndNoError()
    }

    @Test
    fun testStory3_recreatingTheDebugActivityKeepsTheOpenFixtureCard() {
        startEntry("confident")
        waitForText("Yes, that's it")
        tap("Yes, that's it")
        waitForText("Toxic to cats and dogs")

        checkNotNull(activity).recreate()
        waitForText("Toxic to cats and dogs")

        assertShown("Monstera", "Monstera deliciosa", "Toxic to cats and dogs")
        assertNoSignInAndNoError()
    }
}
