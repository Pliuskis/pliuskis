package lt.setkus.pliuskis.plants

import android.content.Intent
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import lt.setkus.pliuskis.AppFakeAuthenticator
import lt.setkus.pliuskis.AppInMemoryTokenStore
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.plants.ObservePlantsUseCase
import lt.setkus.pliuskis.core.plants.Plant
import lt.setkus.pliuskis.debug.ScanDebugActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import java.io.File

private const val SAVE_FAILED = "Couldn't save your plant. Check that your phone has free space and try again."

@RunWith(AndroidJUnit4::class)
class Story3SavePlantDebugEntryTest {
    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val folder = File(context.noBackupFilesDir, "plants")
    private var activity: ActivityScenario<ScanDebugActivity>? = null

    @After
    fun closeEntry() {
        activity?.close()
    }

    private fun session(tokens: AuthTokens?) {
        val authenticator = AppFakeAuthenticator()
        val store = AppInMemoryTokenStore(initial = tokens)
        loadKoinModules(
            module {
                single<Authenticator> { authenticator }
                single<TokenStore> { store }
            },
        )
    }

    private fun storedFiles(): Map<String, List<Byte>> =
        folder
            .walkTopDown()
            .filter { it.isFile }
            .associate { it.relativeTo(folder).path to it.readBytes().toList() }

    private fun appPlants(): List<Plant> =
        runBlocking {
            withTimeout(TIMEOUT_MILLIS) {
                GlobalContext
                    .get()
                    .get<ObservePlantsUseCase>()(Unit)
                    .first()
                    .fold({ throw it }, { it })
            }
        }

    private fun exists(tag: String) = composeTestRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    private fun saveInScenario(scenario: String) {
        val intent = Intent(context, ScanDebugActivity::class.java).putExtra("scenario", scenario)
        activity = ActivityScenario.launch(intent)
        val yes = hasText("Yes, that's it") and hasClickAction()
        composeTestRule.waitUntil(TIMEOUT_MILLIS) {
            composeTestRule.onAllNodes(yes).fetchSemanticsNodes().isNotEmpty()
        }
        val scrolls =
            composeTestRule
                .onAllNodes(yes and hasAnyAncestor(hasScrollAction()))
                .fetchSemanticsNodes()
                .isNotEmpty()
        val confirm = composeTestRule.onNode(yes)
        if (scrolls) confirm.performScrollTo()
        confirm.performClick()
        composeTestRule.waitUntil(TIMEOUT_MILLIS) { exists("saveToMyPlants") }
        composeTestRule.onNodeWithTag("saveToMyPlants").performClick()
        composeTestRule.waitUntil(TIMEOUT_MILLIS) { exists("savePlantSheet") }
        composeTestRule.onNodeWithTag("savePlantSave").performScrollTo().performClick()
        composeTestRule.waitUntil(TIMEOUT_MILLIS) {
            checkNotNull(activity).state == Lifecycle.State.DESTROYED ||
                runCatching { !exists("savePlantSheet") }.getOrDefault(false)
        }
        if (checkNotNull(activity).state != Lifecycle.State.DESTROYED) {
            assertEquals(0, composeTestRule.onAllNodesWithText(SAVE_FAILED).fetchSemanticsNodes().size)
        }
    }

    @Test
    fun testStory3_aPlantSavesInTheDebugEntryWithoutSignIn() {
        session(null)
        val before = storedFiles()

        saveInScenario("confident")

        assertEquals(before, storedFiles())
    }

    @Test
    fun testStory3_savingInTheDebugEntryLeavesTheSignedInAccountsPlantsAlone() {
        session(tokensFor("story3-debug-${System.nanoTime()}"))
        val before = storedFiles()

        saveInScenario("confident")

        assertEquals(before, storedFiles())
        assertEquals(emptyList<Plant>(), appPlants())
    }
}
