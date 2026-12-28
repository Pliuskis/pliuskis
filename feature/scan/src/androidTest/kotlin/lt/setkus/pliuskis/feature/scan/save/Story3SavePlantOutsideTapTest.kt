package lt.setkus.pliuskis.feature.scan.save

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story3SavePlantOutsideTapTest {

    @get:Rule(order = 0)
    val koin = Story3SavePlantKoinRule()

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<Story3TallScreenActivity>()

    private val harness by lazy { Story3SavePlantHarness(composeTestRule, koin) }

    @After
    fun tearDown() = harness.clear()

    private fun openSheet() {
        harness.launch()
        harness.openCareCard()
        harness.openSheet()
    }

    private fun tapAboveTheSheet() {
        val sheet = composeTestRule.onNodeWithTag(SHEET_TAG).fetchSemanticsNode()
        val x = composeTestRule.activity.resources.displayMetrics.widthPixels / 2f
        val y = sheet.positionOnScreen.y / 2f
        assertTrue("No scrim above the sheet at $y", y > 40f)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val down = SystemClock.uptimeMillis()
        listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP).forEach { action ->
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0)
            instrumentation.sendPointerSync(event)
            event.recycle()
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun testStory3_aTapOutsideClosesTheSheetAndStoresNothing() {
        openSheet()

        tapAboveTheSheet()

        harness.waitForNoTag(SHEET_TAG)
        assertTrue(harness.has(SAVE_BUTTON_TAG))
        assertEquals(0, koin.plants.attempts)
    }

    @Test
    fun testStory3_aTapOutsideWhileSavingKeepsTheSheetOpen() {
        koin.plants.gate = CompletableDeferred()
        openSheet()
        harness.tapSave()

        tapAboveTheSheet()

        assertTrue(harness.has(SHEET_TAG))
        checkNotNull(koin.plants.gate).complete(Unit)
    }
}
