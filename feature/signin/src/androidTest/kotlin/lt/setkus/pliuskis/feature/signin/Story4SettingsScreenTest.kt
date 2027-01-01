package lt.setkus.pliuskis.feature.signin

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import lt.setkus.pliuskis.core.analytics.AnalyticsConsent
import lt.setkus.pliuskis.core.analytics.ConsentAnswer
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.scan.PhotoTrainingChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val ACCOUNT = "Account"
private const val MY_DEVICES = "My devices"
private const val SETTINGS = "Settings"
private const val SHARE_USAGE_DATA = "Share usage data"
private const val SIGN_OUT = "Sign out"
private const val DELETE_ACCOUNT = "Delete account"
private const val PRIVACY = "Privacy"
private const val YOUR_PHOTOS = "Your photos"
private const val YOUR_PHOTOS_BODY =
    "Scan photos are used to name your plant and are deleted after 30 days, unless you choose to share them. " +
        "Plants you save keep their photo on your phone. " +
        "Photos waiting on your phone are deleted when you delete your account."
private const val AI_TITLE = "AI in Pliuškis"
private const val AI_BODY =
    "Pliuškis uses AI to name plants from your photos and to help draft care advice. " +
        "Each care card lists its sources."
private const val TRAINING_LABEL = "Use my photos to improve plant identification"
private const val TRAINING_HELP =
    "Off unless you turn it on. When it's off, your photos are never used to train anything."
private const val PRIVACY_POLICY = "Privacy Policy"
private const val PRIVACY_POLICY_URL = "https://setkus.lt/pliuskis-privacy-policy/"
private const val BACK = "Back"
private const val SMALL_WIDTH_DP = 320
private const val SMALL_HEIGHT_DP = 640
private const val LARGE_FONT_SCALE = 2f

private class StoredPhotoTraining(
    initial: Boolean = false,
) : PhotoTrainingChoice {
    private val state = MutableStateFlow(initial)

    override val allowed: StateFlow<Boolean> = state

    override fun set(allowed: Boolean) {
        state.value = allowed
    }
}

private class SettingsStoredConsent : AnalyticsConsent {
    private val state = MutableStateFlow(ConsentAnswer.DENIED)

    override val answer: StateFlow<ConsentAnswer> = state

    override fun set(answer: ConsentAnswer) {
        state.value = answer
    }
}

private class RecordingUriHandler : UriHandler {
    val opened = mutableListOf<String>()

    override fun openUri(uri: String) {
        opened += uri
    }
}

@RunWith(AndroidJUnit4::class)
class Story4SettingsScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private fun renderSettings(
        choice: PhotoTrainingChoice = StoredPhotoTraining(),
        uriHandler: UriHandler? = null,
        onBack: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            val handler = uriHandler ?: LocalUriHandler.current
            CompositionLocalProvider(LocalUriHandler provides handler) {
                PliuskisTheme(darkTheme = false) {
                    SettingsScreen(photoTraining = choice, onBack = onBack)
                }
            }
        }
    }

    private fun renderMenu(
        onMyDevices: (() -> Unit)?,
        onSettings: (() -> Unit)?,
    ) {
        composeTestRule.setContent {
            PliuskisTheme(darkTheme = false) {
                AccountMenu(
                    onSignOut = {},
                    onDeleteAccount = {},
                    onMyDevices = onMyDevices,
                    onSettings = onSettings,
                    consent = SettingsStoredConsent(),
                )
            }
        }
        composeTestRule.onNodeWithContentDescription(ACCOUNT).performClick()
        composeTestRule.waitForIdle()
    }

    private fun topOf(text: String): Float =
        composeTestRule
            .onNodeWithText(text, useUnmergedTree = true)
            .fetchSemanticsNode()
            .positionInRoot.y

    private fun assertTopsAscend(texts: List<String>) {
        val tops = texts.map(::topOf)
        assertEquals("Order on screen: $texts at $tops", tops.sorted(), tops)
        assertEquals(tops.distinct().size, tops.size)
    }

    @Test
    fun testStory4_homeMenuListsSettingsBetweenMyDevicesAndShareUsageData() {
        renderMenu(onMyDevices = {}, onSettings = {})

        composeTestRule.onNodeWithText(MY_DEVICES).assertIsDisplayed()
        composeTestRule.onNodeWithText(SETTINGS).assertIsDisplayed()
        composeTestRule.onNodeWithText(SHARE_USAGE_DATA).assertIsDisplayed()
        assertTopsAscend(listOf(MY_DEVICES, SETTINGS, SHARE_USAGE_DATA, SIGN_OUT, DELETE_ACCOUNT))
    }

    @Test
    fun testStory4_deviceListMenuListsSettingsAboveShareUsageDataWithoutMyDevices() {
        renderMenu(onMyDevices = null, onSettings = {})

        composeTestRule.onAllNodesWithText(MY_DEVICES).assertCountEquals(0)
        composeTestRule.onNodeWithText(SETTINGS).assertIsDisplayed()
        assertTopsAscend(listOf(SETTINGS, SHARE_USAGE_DATA, SIGN_OUT, DELETE_ACCOUNT))
    }

    @Test
    fun testStory4_tappingSettingsInTheMenuOpensSettingsOnceAndClosesTheMenu() {
        var opened = 0
        renderMenu(onMyDevices = {}, onSettings = { opened++ })

        composeTestRule.onNodeWithText(SETTINGS).performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, opened)
        composeTestRule.onAllNodesWithText(SETTINGS).assertCountEquals(0)
    }

    @Test
    fun testStory4_settingsShowsTitleHeadingAndItemsInOrder() {
        renderSettings()

        composeTestRule.onNodeWithText(SETTINGS).assertIsDisplayed()
        composeTestRule.onNodeWithText(PRIVACY).assertIsDisplayed()
        val items =
            listOf(
                PRIVACY,
                YOUR_PHOTOS,
                YOUR_PHOTOS_BODY,
                AI_TITLE,
                AI_BODY,
                TRAINING_LABEL,
                TRAINING_HELP,
                PRIVACY_POLICY,
            )
        items.forEach { text -> composeTestRule.onNodeWithText(text).performScrollTo().assertIsDisplayed() }
        composeTestRule.onNodeWithText(PRIVACY_POLICY).performScrollTo()
        assertTopsAscend(items)
    }

    @Test
    fun testStory4_trainingSwitchIsOffOnAFreshInstall() {
        renderSettings(choice = StoredPhotoTraining())

        composeTestRule.onNodeWithText(TRAINING_LABEL).performScrollTo().assertIsOff()
    }

    @Test
    fun testStory4_trainingSwitchReflectsAChoiceThatIsAlreadyOn() {
        renderSettings(choice = StoredPhotoTraining(initial = true))

        composeTestRule.onNodeWithText(TRAINING_LABEL).performScrollTo().assertIsOn()
    }

    @Test
    fun testStory4_tappingTheTrainingRowTurnsTheSharedChoiceOnAndOffAgain() {
        val choice = StoredPhotoTraining()
        renderSettings(choice = choice)

        composeTestRule.onNodeWithText(TRAINING_LABEL).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(choice.allowed.value)
        composeTestRule.onNodeWithText(TRAINING_LABEL).assertIsOn()

        composeTestRule.onNodeWithText(TRAINING_LABEL).performClick()
        composeTestRule.waitForIdle()
        assertEquals(false, choice.allowed.value)
        composeTestRule.onNodeWithText(TRAINING_LABEL).assertIsOff()
    }

    @Test
    fun testStory4_trainingRowIsOneSwitchItemWithItsHelpLine() {
        renderSettings()

        composeTestRule.onAllNodes(isToggleable()).assertCountEquals(1)
        composeTestRule
            .onNodeWithText(TRAINING_LABEL)
            .performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        val labelId = composeTestRule.onNodeWithText(TRAINING_LABEL).fetchSemanticsNode().id
        val helpId = composeTestRule.onNodeWithText(TRAINING_HELP).fetchSemanticsNode().id
        assertEquals(labelId, helpId)
    }

    @Test
    fun testStory4_privacyPolicyRowHandsThePolicyAddressToTheUriHandlerOnce() {
        val handler = RecordingUriHandler()
        renderSettings(uriHandler = handler)

        composeTestRule.onNodeWithText(PRIVACY_POLICY).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf(PRIVACY_POLICY_URL), handler.opened)
    }

    @Test
    fun testStory4_topBarBackInvokesOnBackOnce() {
        var backs = 0
        renderSettings(onBack = { backs++ })

        composeTestRule.onNodeWithContentDescription(BACK).performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, backs)
    }

    @Test
    fun testStory4_everyItemStaysReachableAtFontScaleTwoOnA320By640Screen() {
        val choice = StoredPhotoTraining()
        val handler = RecordingUriHandler()
        composeTestRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(base.density, LARGE_FONT_SCALE),
                LocalUriHandler provides handler,
            ) {
                PliuskisTheme(darkTheme = false) {
                    SettingsScreen(
                        photoTraining = choice,
                        onBack = {},
                        modifier = Modifier.size(SMALL_WIDTH_DP.dp, SMALL_HEIGHT_DP.dp),
                    )
                }
            }
        }

        listOf(YOUR_PHOTOS, YOUR_PHOTOS_BODY, AI_TITLE, AI_BODY, TRAINING_LABEL, TRAINING_HELP).forEach { text ->
            composeTestRule.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        }
        composeTestRule.onNodeWithText(TRAINING_LABEL).performClick()
        composeTestRule.waitForIdle()
        assertTrue(choice.allowed.value)
        composeTestRule.onNodeWithText(PRIVACY_POLICY).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(PRIVACY_POLICY).performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(PRIVACY_POLICY_URL), handler.opened)
    }
}
