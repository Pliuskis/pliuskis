package lt.setkus.pliuskis.feature.scan.save

import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.Rect
import android.view.accessibility.AccessibilityWindowInfo
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import lt.setkus.pliuskis.feature.scan.carecard.AnyText
import lt.setkus.pliuskis.feature.scan.carecard.isCutOff
import lt.setkus.pliuskis.feature.scan.carecard.textLayout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private fun keyboardTop(): Int? {
    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    automation.serviceInfo =
        automation.serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
    return automation.windows
        .firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
        ?.let { window -> Rect().also(window::getBoundsInScreen).takeIf { !it.isEmpty }?.top }
}

@RunWith(AndroidJUnit4::class)
class Story3SavePlantSizesTest {
    @get:Rule(order = 0)
    val keyboardSetting = Story3SavePlantKeyboardRule()

    @get:Rule(order = 1)
    val koin = Story3SavePlantKoinRule()

    @get:Rule(order = 2)
    val composeTestRule = createAndroidComposeRule<Story3LargeTextActivity>()

    private val harness by lazy { Story3SavePlantHarness(composeTestRule, koin) }

    @After
    fun tearDown() = harness.clear()

    private fun assertWhollyAboveTheKeyboard(
        name: String,
        matcher: androidx.compose.ui.test.SemanticsMatcher,
    ) {
        composeTestRule.onNode(matcher).performScrollTo()
        composeTestRule.waitForIdle()
        val node = composeTestRule.onNode(matcher).fetchSemanticsNode()
        assertTrue("$name is clipped", node.boundsInRoot.height >= node.size.height - 1f)
        val keyboard = checkNotNull(keyboardTop()) { "The keyboard is not open at $name" }
        val bottom = node.positionOnScreen.y + node.size.height
        assertTrue("$name ends at $bottom, under the keyboard at $keyboard", bottom <= keyboard + 1f)
    }

    @Test
    fun testStory3_everyFieldAndSaveScrollIntoViewWithTheKeyboardOpenAndNoTextIsCut() {
        harness.launch()
        harness.openCareCard()
        harness.openSheet()
        val sheet =
            composeTestRule
                .onNodeWithTag(SHEET_TAG)
                .fetchSemanticsNode()
                .layoutInfo.density
        val screenWidth = composeTestRule.activity.resources.displayMetrics.widthPixels
        assertEquals(LARGE_TEXT_FONT_SCALE, sheet.fontScale, 0f)
        assertEquals(LARGE_TEXT_WIDTH_DP.toFloat(), screenWidth / sheet.density, 1f)
        composeTestRule.onNodeWithTag(NICKNAME_TAG).performScrollTo().performClick()
        composeTestRule.waitUntil(10_000L) { keyboardTop() != null }
        harness.tapText("Add room")
        composeTestRule.onNodeWithTag(ROOM_NAME_TAG).performScrollTo().performClick()
        composeTestRule.waitUntil(10_000L) { keyboardTop() != null }
        val inSheet = hasAnyAncestor(hasTestTag(SHEET_TAG))

        assertWhollyAboveTheKeyboard("Nickname", hasTestTag(NICKNAME_TAG))
        assertWhollyAboveTheKeyboard("Room name", hasTestTag(ROOM_NAME_TAG))
        ROOMS.forEach { assertWhollyAboveTheKeyboard(it, hasText(it) and isRoom) }
        assertWhollyAboveTheKeyboard("Save", hasTestTag(CONFIRM_TAG))

        val texts =
            composeTestRule
                .onAllNodes(AnyText and inSheet, useUnmergedTree = true)
                .fetchSemanticsNodes()
        assertTrue(texts.size >= ROOMS.size + 5)
        texts.forEach { node ->
            val layout = node.textLayout()
            if (layout != null) assertFalse("Cut off: ${node.config}", layout.isCutOff())
        }
    }
}
