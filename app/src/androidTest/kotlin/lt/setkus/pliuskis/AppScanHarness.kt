package lt.setkus.pliuskis

import android.Manifest
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.feature.camera.CameraCapture
import lt.setkus.pliuskis.main.MainActivity
import org.junit.Assert.assertTrue
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module

internal const val SCAN_TIMEOUT_MILLIS = 10_000L
internal const val SLOW_TIMEOUT_MILLIS = 15_000L
internal const val RECREATED_TIMEOUT_MILLIS = 3_000L

private const val SCAN_A_PLANT = "Scan a plant"
private const val TAKE_PHOTO = "Take photo"

internal class AppScanHarness(
    private val rule: ComposeTestRule,
) {
    val repository = AppFakeScanRepository()
    val keptScans = AppInMemoryKeptScans()

    private var scenario: ActivityScenario<MainActivity>? = null

    fun launch(online: Boolean) {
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
                appScanFakesModule(repository, AppFakeScanConnectivity(online), keptScans),
            ),
        )
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName,
            Manifest.permission.CAMERA,
        )
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForText(SCAN_A_PLANT)
    }

    fun close() {
        scenario?.close()
    }

    fun recreate() {
        checkNotNull(scenario) { "launch first" }.recreate()
    }

    fun pressSystemBack() {
        checkNotNull(scenario) { "launch first" }.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    fun waitForText(
        text: String,
        timeoutMillis: Long = SCAN_TIMEOUT_MILLIS,
    ) {
        rule.waitUntil(timeoutMillis) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    fun waitForLabel(label: String) {
        rule.waitUntil(SCAN_TIMEOUT_MILLIS) {
            rule.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty()
        }
    }

    fun waitForRequests(count: Int) {
        rule.waitUntil(SCAN_TIMEOUT_MILLIS) { repository.requestCount >= count }
    }

    fun tapText(text: String) {
        val matcher = hasText(text) and hasClickAction()
        val inScrollingParent =
            rule
                .onAllNodes(matcher and hasAnyAncestor(hasScrollAction()))
                .fetchSemanticsNodes()
                .isNotEmpty()
        val node = rule.onNode(matcher)
        if (inScrollingParent) node.performScrollTo()
        node.performClick()
        rule.waitForIdle()
    }

    fun tapLabel(label: String) {
        rule.onNodeWithContentDescription(label).performClick()
        rule.waitForIdle()
    }

    fun tapBackToCamera() {
        rule.onNode(hasContentDescription("Back to camera") and hasClickAction()).performClick()
        rule.waitForIdle()
    }

    fun openCamera() {
        rule.onNodeWithText(SCAN_A_PLANT).performScrollTo().performClick()
        waitForLabel(TAKE_PHOTO)
    }

    fun takePhotos(count: Int) {
        repeat(count) { index ->
            tapLabel(TAKE_PHOTO)
            waitForText("${index + 1} of 3 photos")
        }
    }

    fun identifyWithPhotos(count: Int) {
        val label = if (count == 1) "Identify (1 photo)" else "Identify ($count photos)"
        tapText(label)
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

    fun assertCameraGone() {
        assertTrue(
            "the camera must be gone",
            rule.onAllNodesWithContentDescription(TAKE_PHOTO).fetchSemanticsNodes().isEmpty(),
        )
    }
}
