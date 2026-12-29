package lt.setkus.pliuskis

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.di.coreModule
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState
import lt.setkus.pliuskis.core.presentation.carecard.CareCardViewModel
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.data.di.androidDataModule
import lt.setkus.pliuskis.data.di.dataModule
import lt.setkus.pliuskis.feature.scan.scanModule
import lt.setkus.pliuskis.scan.scanSettingsModule
import lt.setkus.pliuskis.signin.signInSettingsModule
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import java.io.File

private const val WAIT_MILLIS = 20_000L

private val TARGET =
    CareCardTarget(
        speciesId = "monstera-deliciosa",
        commonName = "Monstera",
        latinName = "Monstera deliciosa",
        basicCareOnly = false,
    )

@RunWith(AndroidJUnit4::class)
class Story4CareCardGraphTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val folder = File(instrumentation.targetContext.noBackupFilesDir, "care-cards")
    private val app =
        koinApplication {
            androidContext(instrumentation.targetContext)
            modules(signInSettingsModule, scanSettingsModule, dataModule, androidDataModule, coreModule, scanModule)
        }

    @After
    fun tearDown() = app.close()

    @Test
    fun testStory4_theAppCreatesACareCardViewModelThatEndsInAnErrorWithoutASession() {
        var created: CareCardViewModel? = null
        instrumentation.runOnMainSync { created = app.koin.get { parametersOf(TARGET) } }
        val viewModel = checkNotNull(created)

        val ended =
            runBlocking {
                withTimeout(WAIT_MILLIS) { viewModel.state.first { it != CareCardState.Loading } }
            }

        assertEquals(TARGET, viewModel.target)
        assertTrue("Expected an error, got $ended", ended is CareCardState.Error)
        assertTrue(folder.isDirectory)
    }

    @Test
    fun testStory4_removingTheStoredSessionDeletesTheKeptCards() {
        val session = app.koin.get<TokenStore>()
        folder.mkdirs()
        File(folder, "kept.json").writeText("a kept card")

        runBlocking { session.clear() }

        assertEquals(emptyList<String>(), folder.list().orEmpty().toList())
    }
}
