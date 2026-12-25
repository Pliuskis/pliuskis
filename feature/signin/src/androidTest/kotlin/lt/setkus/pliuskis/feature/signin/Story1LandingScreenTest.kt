package lt.setkus.pliuskis.feature.signin

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.auth.AuthProvider
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.signin.SignInError
import lt.setkus.pliuskis.core.presentation.signin.SignInState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val BRAND = "Pliuškis"
private const val TITLE = "Find out what your plant needs"
private const val MESSAGE = "Take a photo of any houseplant. We'll name it and show you simple care steps."
private const val FREE_TO_START = "Free to start. Sign in to scan your first plant."
private const val APPLE = "Sign in with Apple"
private const val GOOGLE = "Sign in with Google"
private const val LEGAL = "By continuing you agree to the Terms and the Privacy Policy."
private const val SCAN = "Scan a plant"
private const val SIGN_IN_FAILED = "Couldn't sign in. Check your connection and try again."
private const val TERMS = "Terms"
private const val PRIVACY_POLICY = "Privacy Policy"
private const val TERMS_URL = "https://setkus.lt/pliuskis-terms/"
private const val PRIVACY_URL = "https://setkus.lt/pliuskis-privacy-policy/"

@RunWith(AndroidJUnit4::class)
class Story1LandingScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private var googleClicks = 0
    private var appleClicks = 0
    private val openedUris = mutableListOf<String>()

    private val recordingUriHandler =
        object : UriHandler {
            override fun openUri(uri: String) {
                openedUris += uri
            }
        }

    private fun render(state: SignInState) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalUriHandler provides recordingUriHandler) {
                PliuskisTheme(darkTheme = false) {
                    LandingScreen(
                        state = state,
                        onGoogleClick = { googleClicks++ },
                        onAppleClick = { appleClicks++ },
                    )
                }
            }
        }
    }

    private fun assertShown(text: String) {
        composeTestRule.onNodeWithText(text).performScrollTo().assertIsDisplayed()
    }

    private fun tapLink(link: String) {
        val legal = composeTestRule.onNodeWithText(LEGAL).performScrollTo()
        val layouts = mutableListOf<TextLayoutResult>()
        legal.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val start = LEGAL.indexOf(link)
        val box = layouts.first().getBoundingBox(start + link.length / 2)
        legal.performTouchInput { click(box.center) }
        composeTestRule.waitForIdle()
    }

    @Test
    fun testStory1_signedOutShowsTheLandingTextsAndNoScanAction() {
        render(SignInState.SignedOut)

        listOf(BRAND, TITLE, MESSAGE, FREE_TO_START, APPLE, GOOGLE, LEGAL).forEach(::assertShown)
        composeTestRule.onNodeWithText(SCAN).assertDoesNotExist()
        composeTestRule.onNodeWithText(SIGN_IN_FAILED).assertDoesNotExist()
    }

    @Test
    fun testStory1_failedSignInShowsTheBannerInPlaceOfFreeToStartAndKeepsButtonsEnabled() {
        render(SignInState.Error(SignInError.FAILED))

        assertShown(SIGN_IN_FAILED)
        composeTestRule.onNodeWithText(FREE_TO_START).assertDoesNotExist()
        composeTestRule.onNodeWithText(APPLE).assertIsEnabled()
        composeTestRule.onNodeWithText(GOOGLE).assertIsEnabled()
    }

    @Test
    fun testStory1_offlineSignInShowsTheSameBanner() {
        render(SignInState.Error(SignInError.NETWORK))

        assertShown(SIGN_IN_FAILED)
        composeTestRule.onNodeWithText(FREE_TO_START).assertDoesNotExist()
        composeTestRule.onNodeWithText(APPLE).assertIsEnabled()
        composeTestRule.onNodeWithText(GOOGLE).assertIsEnabled()
    }

    @Test
    fun testStory1_signingInDisablesBothButtons() {
        render(SignInState.SigningIn(AuthProvider.GOOGLE))

        composeTestRule.onNodeWithText(APPLE).assertIsNotEnabled()
        composeTestRule.onNodeWithText(GOOGLE).assertIsNotEnabled()
    }

    @Test
    fun testStory1_tappingGoogleCallsOnlyTheGoogleCallback() {
        render(SignInState.SignedOut)

        composeTestRule.onNodeWithText(GOOGLE).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, googleClicks)
        assertEquals(0, appleClicks)
    }

    @Test
    fun testStory1_tappingAppleCallsOnlyTheAppleCallback() {
        render(SignInState.SignedOut)

        composeTestRule.onNodeWithText(APPLE).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, appleClicks)
        assertEquals(0, googleClicks)
    }

    @Test
    fun testStory1_tappingTermsOpensTheTermsPage() {
        render(SignInState.SignedOut)

        tapLink(TERMS)

        assertEquals(listOf(TERMS_URL), openedUris)
    }

    @Test
    fun testStory1_tappingPrivacyPolicyOpensThePrivacyPolicyPage() {
        render(SignInState.SignedOut)

        tapLink(PRIVACY_POLICY)

        assertEquals(listOf(PRIVACY_URL), openedUris)
    }
}
