package lt.setkus.pliuskis.feature.signin

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import lt.setkus.pliuskis.core.analytics.AnalyticsConsent
import lt.setkus.pliuskis.core.analytics.ConsentAnswer
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val TITLE = "Help improve Pliuškis?"
private const val BODY =
    "Share anonymous usage data, like how many scans find a plant. " +
        "Never your photos, name, email or location. You can change this any time in the account menu."
private const val ALLOW = "Allow"
private const val DONT_ALLOW = "Don't allow"
private const val ACCOUNT = "Account"
private const val SHARE_USAGE_DATA = "Share usage data"

private class StoredConsent(
    initial: ConsentAnswer,
) : AnalyticsConsent {
    private val state = MutableStateFlow(initial)

    override val answer: StateFlow<ConsentAnswer> = state

    override fun set(answer: ConsentAnswer) {
        state.value = answer
    }
}

@RunWith(AndroidJUnit4::class)
class Plius120AnalyticsConsentTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private fun renderDialog(consent: AnalyticsConsent) {
        composeTestRule.setContent { PliuskisTheme(darkTheme = false) { AnalyticsConsentDialog(consent) } }
    }

    private fun renderMenu(consent: AnalyticsConsent) {
        composeTestRule.setContent {
            PliuskisTheme(darkTheme = false) {
                AccountMenu(onSignOut = {}, onDeleteAccount = {}, consent = consent)
            }
        }
        composeTestRule.onNodeWithContentDescription(ACCOUNT).performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun testPlius120_dialogShowsTitleBodyAndBothButtonsWhileConsentIsUnknown() {
        renderDialog(StoredConsent(ConsentAnswer.UNKNOWN))

        composeTestRule.onNodeWithText(TITLE).assertIsDisplayed()
        composeTestRule.onNodeWithText(BODY).assertIsDisplayed()
        composeTestRule.onNodeWithText(ALLOW).assertIsDisplayed()
        composeTestRule.onNodeWithText(DONT_ALLOW).assertIsDisplayed()
    }

    @Test
    fun testPlius120_dontAllowStoresDeniedClosesTheDialogAndItStaysClosedAfterRecreation() {
        val consent = StoredConsent(ConsentAnswer.UNKNOWN)
        val restoration = StateRestorationTester(composeTestRule)
        restoration.setContent { PliuskisTheme(darkTheme = false) { AnalyticsConsentDialog(consent) } }

        composeTestRule.onNodeWithText(DONT_ALLOW).performClick()
        composeTestRule.waitForIdle()

        assertEquals(ConsentAnswer.DENIED, consent.answer.value)
        composeTestRule.onAllNodesWithText(TITLE).assertCountEquals(0)
        restoration.emulateSavedInstanceStateRestore()
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithText(TITLE).assertCountEquals(0)
        composeTestRule.onAllNodesWithText(DONT_ALLOW).assertCountEquals(0)
    }

    @Test
    fun testPlius120_allowStoresGrantedAndClosesTheDialog() {
        val consent = StoredConsent(ConsentAnswer.UNKNOWN)
        renderDialog(consent)

        composeTestRule.onNodeWithText(ALLOW).performClick()
        composeTestRule.waitForIdle()

        assertEquals(ConsentAnswer.GRANTED, consent.answer.value)
        composeTestRule.onAllNodesWithText(TITLE).assertCountEquals(0)
    }

    @Test
    fun testPlius120_dialogDoesNotShowWhenConsentIsGranted() {
        renderDialog(StoredConsent(ConsentAnswer.GRANTED))

        composeTestRule.onAllNodesWithText(TITLE).assertCountEquals(0)
    }

    @Test
    fun testPlius120_dialogDoesNotShowWhenConsentIsDenied() {
        renderDialog(StoredConsent(ConsentAnswer.DENIED))

        composeTestRule.onAllNodesWithText(TITLE).assertCountEquals(0)
    }

    @Test
    fun testPlius120_menuToggleIsOnWhenConsentIsGranted() {
        renderMenu(StoredConsent(ConsentAnswer.GRANTED))

        composeTestRule.onNodeWithText(SHARE_USAGE_DATA).assertIsDisplayed().assertIsOn()
    }

    @Test
    fun testPlius120_menuToggleIsOffWhenConsentIsDenied() {
        renderMenu(StoredConsent(ConsentAnswer.DENIED))

        composeTestRule.onNodeWithText(SHARE_USAGE_DATA).assertIsDisplayed().assertIsOff()
    }

    @Test
    fun testPlius120_tappingTheToggleFlipsTheStoredConsent() {
        val consent = StoredConsent(ConsentAnswer.GRANTED)
        renderMenu(consent)

        composeTestRule.onNodeWithText(SHARE_USAGE_DATA).performClick()
        composeTestRule.waitForIdle()
        assertEquals(ConsentAnswer.DENIED, consent.answer.value)
        composeTestRule.onNodeWithText(SHARE_USAGE_DATA).assertIsOff()

        composeTestRule.onNodeWithText(SHARE_USAGE_DATA).performClick()
        composeTestRule.waitForIdle()
        assertEquals(ConsentAnswer.GRANTED, consent.answer.value)
        composeTestRule.onNodeWithText(SHARE_USAGE_DATA).assertIsOn()
    }
}
