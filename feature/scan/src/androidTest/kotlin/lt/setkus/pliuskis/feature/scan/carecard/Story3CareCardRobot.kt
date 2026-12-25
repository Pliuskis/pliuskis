package lt.setkus.pliuskis.feature.scan.carecard

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import lt.setkus.pliuskis.feature.scan.ScanComposeRule
import lt.setkus.pliuskis.feature.scan.Story7ScanFlowHarness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

private const val WAIT_MILLIS = 5_000L

internal class Story3CareCardRobot(
    private val rule: ScanComposeRule,
    val harness: Story7ScanFlowHarness,
    private val repository: Story3CareCardRepository,
) {
    fun tapBackButton() {
        rule.onAllNodesWithContentDescription("Back").onFirst().performClick()
        rule.waitForIdle()
    }

    fun pressSystemBack() {
        Espresso.closeSoftKeyboard()
        Espresso.pressBack()
        rule.waitForIdle()
    }

    fun isProgressShown(): Boolean =
        rule
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
            .fetchSemanticsNodes()
            .isNotEmpty()

    fun assertNoProgressIndicator() {
        assertTrue("A progress indicator is on screen", !isProgressShown())
    }

    fun waitForChecks(count: Int) {
        rule.waitUntil(WAIT_MILLIS) { repository.checks.size >= count }
        rule.waitForIdle()
    }

    fun assertChecks(vararg speciesIds: String) {
        rule.waitForIdle()
        assertEquals(speciesIds.toList(), repository.checks)
    }
}
