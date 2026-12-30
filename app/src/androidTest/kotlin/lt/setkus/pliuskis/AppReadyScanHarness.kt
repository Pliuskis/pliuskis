package lt.setkus.pliuskis

import android.Manifest
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.scan.KEPT_SCAN_LIFETIME_MILLIS
import lt.setkus.pliuskis.core.scan.KeptScan
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.feature.camera.CameraCapture
import lt.setkus.pliuskis.main.MainActivity
import org.junit.Assert.assertTrue
import org.koin.core.context.GlobalContext
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module

internal const val READY_WAIT_MILLIS = 10_000L

internal class AppReadyScanHarness(
    private val rule: ComposeTestRule,
) {
    val repository = AppFakeScanRepository()
    val keptScans = AppInMemoryKeptScans()

    private var scenario: ActivityScenario<MainActivity>? = null

    init {
        val authenticator = AppFakeAuthenticator()
        val tokenStore = AppInMemoryTokenStore(initial = APP_TEST_TOKENS)
        val camera = AppSequencedCameraCapture()
        loadKoinModules(
            listOf(
                module {
                    single<Authenticator> { authenticator }
                    single<TokenStore> { tokenStore }
                    single<CameraCapture> { camera }
                },
                appScanFakesModule(repository, AppFakeScanConnectivity(online = true), keptScans),
            ),
        )
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName,
            Manifest.permission.CAMERA,
        )
    }

    fun keepReady(result: ScanResult): KeptScan = keepReadyAged(result, ageMillis = 0L)

    fun keepExpiredReady(result: ScanResult): KeptScan =
        keepReadyAged(result, ageMillis = KEPT_SCAN_LIFETIME_MILLIS + 1)

    private fun keepReadyAged(
        result: ScanResult,
        ageMillis: Long,
    ): KeptScan =
        runBlocking {
            val keptAt = GlobalContext.get().get<ScanClock>().nowMillis() - ageMillis
            val scan = keptScans.add(listOf(appSolidJpeg(android.graphics.Color.RED)), keptAt)
            keptScans.markReady(scan.id, KeptScanOutcome.Answer(result))
            scan
        }

    fun storedScans(): List<KeptScan> = runBlocking { keptScans.all() }

    fun launch(intent: android.content.Intent? = null) {
        scenario?.close()
        val target =
            intent ?: android.content.Intent(
                InstrumentationRegistry.getInstrumentation().targetContext,
                MainActivity::class.java,
            )
        scenario = ActivityScenario.launch(target)
    }

    fun close() {
        scenario?.close()
        scenario = null
    }

    fun pressSystemBack() {
        checkNotNull(scenario) { "launch first" }.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    fun waitForText(text: String) {
        rule.waitUntil(READY_WAIT_MILLIS) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    fun tapBackToCamera() {
        rule.onNode(hasContentDescription("Back to camera") and hasClickAction()).performClick()
        rule.waitForIdle()
    }

    fun assertShown(vararg texts: String) {
        texts.forEach { text ->
            assertTrue("Missing text: $text", rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty())
        }
    }

    fun assertNotShown(vararg texts: String) {
        texts.forEach { text ->
            assertTrue("Unexpected text: $text", rule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty())
        }
    }
}
