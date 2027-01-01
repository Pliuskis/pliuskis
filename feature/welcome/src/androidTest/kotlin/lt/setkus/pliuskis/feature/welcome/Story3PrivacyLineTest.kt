package lt.setkus.pliuskis.feature.welcome

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val PRIVACY_LINE =
    "We use your photo to name your plant and delete it after 30 days, unless you choose to share it. " +
        "Plants you save keep their photo on your phone. Privacy Policy"
private const val LINK_TEXT = "Privacy Policy"
private const val POLICY_URL = "https://setkus.lt/pliuskis-privacy-policy/"
private const val OLD_BULLET = "We don't keep your photos unless you say so"
private const val SCAN = "Scan a plant"

private class RecordingUriHandler : UriHandler {
    val opened = mutableListOf<String>()

    override fun openUri(uri: String) {
        opened += uri
    }
}

@RunWith(AndroidJUnit4::class)
class Story3PrivacyLineTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val uriHandler = RecordingUriHandler()

    private fun render(
        fontScale: Float? = null,
        content: @Composable () -> Unit,
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalUriHandler provides uriHandler) {
                PliuskisTheme(darkTheme = false) {
                    if (fontScale == null) {
                        content()
                    } else {
                        val density = Density(LocalDensity.current.density, fontScale)
                        CompositionLocalProvider(LocalDensity provides density) {
                            Box(modifier = Modifier.requiredSize(320.dp, 640.dp)) { content() }
                        }
                    }
                }
            }
        }
    }

    private fun renderWelcome(fontScale: Float? = null) = render(fontScale) { WelcomeScreen(onScanPlant = {}) }

    private fun renderExplainer(fontScale: Float? = null) =
        render(fontScale) {
            CameraExplainerScreen(onAllowCamera = {}, onChooseFromGallery = {}, onBack = {})
        }

    private fun SemanticsNode.textLayout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        return checkNotNull(results.firstOrNull()) { "the privacy line has no text layout" }
    }

    private fun tapPrivacyPolicyLink() {
        val line = composeTestRule.onNode(hasText(PRIVACY_LINE))
        line.performScrollTo()
        val layout = line.fetchSemanticsNode().textLayout()
        val offset = PRIVACY_LINE.length - LINK_TEXT.length + 2
        val target = layout.getBoundingBox(offset).center
        line.performTouchInput { click(target) }
        composeTestRule.waitForIdle()
    }

    private fun assertLinkAnnotationCoversPrivacyPolicy() {
        val layout = composeTestRule.onNode(hasText(PRIVACY_LINE)).fetchSemanticsNode().textLayout()
        val start = PRIVACY_LINE.length - LINK_TEXT.length
        val links = layout.layoutInput.text.getLinkAnnotations(start, PRIVACY_LINE.length)
        val coversLink = links.any { it.start <= start && it.end >= PRIVACY_LINE.length }
        assertTrue("'$LINK_TEXT' must be a link annotation", coversLink)
        val linksBefore =
            layout.layoutInput.text
                .getLinkAnnotations(0, start - 1)
        assertEquals("only the words 'Privacy Policy' are the link", 0, linksBefore.size)
    }

    @Test
    fun testStory3_homeShowsThePrivacyLineUnderScanAPlant() {
        renderWelcome()

        composeTestRule.onNodeWithText(SCAN).performScrollTo().assertIsDisplayed()
        val line = composeTestRule.onNode(hasText(PRIVACY_LINE)).performScrollTo()
        line.assertIsDisplayed()
        val scanNode = composeTestRule.onNodeWithText(SCAN).fetchSemanticsNode()
        val scanBottom = scanNode.boundsInRoot.bottom
        val lineNode = line.fetchSemanticsNode()
        val lineTop = lineNode.boundsInRoot.top
        assertTrue("the privacy line must be under 'Scan a plant'", lineTop >= scanBottom - 1f)
    }

    @Test
    fun testStory3_tappingPrivacyPolicyOnTheHomeOpensThePolicyOnce() {
        renderWelcome()

        tapPrivacyPolicyLink()

        assertEquals(listOf(POLICY_URL), uriHandler.opened)
    }

    @Test
    fun testStory3_explainerShowsThePrivacyLineAndNotTheOldBullet() {
        renderExplainer()

        composeTestRule.onNode(hasText(PRIVACY_LINE)).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(OLD_BULLET).assertDoesNotExist()
    }

    @Test
    fun testStory3_tappingPrivacyPolicyOnTheExplainerOpensThePolicyOnce() {
        renderExplainer()

        tapPrivacyPolicyLink()

        assertEquals(listOf(POLICY_URL), uriHandler.opened)
    }

    @Test
    fun testStory3_homePrivacyPolicyIsALinkForTalkBack() {
        renderWelcome()

        composeTestRule.onNode(hasText(PRIVACY_LINE)).performScrollTo()
        assertLinkAnnotationCoversPrivacyPolicy()
    }

    @Test
    fun testStory3_explainerPrivacyPolicyIsALinkForTalkBack() {
        renderExplainer()

        composeTestRule.onNode(hasText(PRIVACY_LINE)).performScrollTo()
        assertLinkAnnotationCoversPrivacyPolicy()
    }

    @Test
    fun testStory3_homePrivacyLineIsReachableAndTappableAtFontScale2() {
        renderWelcome(fontScale = 2f)

        composeTestRule.onNode(hasText(PRIVACY_LINE)).performScrollTo().assertIsDisplayed()
        tapPrivacyPolicyLink()

        assertEquals(listOf(POLICY_URL), uriHandler.opened)
    }

    @Test
    fun testStory3_explainerPrivacyLineIsReachableAndTappableAtFontScale2() {
        renderExplainer(fontScale = 2f)

        composeTestRule.onNode(hasText(PRIVACY_LINE)).performScrollTo().assertIsDisplayed()
        tapPrivacyPolicyLink()

        assertEquals(listOf(POLICY_URL), uriHandler.opened)
    }
}
