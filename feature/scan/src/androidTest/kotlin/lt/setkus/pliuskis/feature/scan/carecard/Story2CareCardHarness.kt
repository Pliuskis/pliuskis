package lt.setkus.pliuskis.feature.scan.carecard

import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

internal const val OPEN_SOURCE_LABEL = "Open source"

internal const val MIN_TOUCH_TARGET_DP = 48

internal class RecordingUriHandler(
    private val failure: Throwable? = null,
) : UriHandler {
    val opened = mutableListOf<String>()

    override fun openUri(uri: String) {
        opened += uri
        if (failure != null) throw failure
    }
}

internal val HasOpenSourceClick: SemanticsMatcher =
    SemanticsMatcher("has the click label '$OPEN_SOURCE_LABEL'") {
        it.config.getOrNull(SemanticsActions.OnClick)?.label == OPEN_SOURCE_LABEL
    }

internal val IsBackButton: SemanticsMatcher = hasContentDescription("Back") and hasClickAction()

internal fun ComposeContentTestRule.sourceRow(
    title: String,
    publisher: String,
) = onNode(hasText(title) and hasText(publisher))

internal fun ComposeContentTestRule.assertAbsent(text: String) {
    onAllNodes(hasText(text)).assertCountEquals(0)
}

internal fun ComposeContentTestRule.assertAbsentContaining(fragment: String) {
    onAllNodes(hasText(fragment, substring = true), useUnmergedTree = true).assertCountEquals(0)
}

internal fun ComposeContentTestRule.assertAllAbsent(vararg texts: String) {
    texts.forEach { assertAbsent(it) }
}

internal fun SemanticsNode.liveRegionMode(): LiveRegionMode? =
    generateSequence(this) { it.parent }
        .firstNotNullOfOrNull { it.config.getOrNull(SemanticsProperties.LiveRegion) }

internal fun ComposeContentTestRule.assertTopsInOrder(vararg labelsAndNodes: Pair<String, SemanticsNode>) {
    val nodes = labelsAndNodes.toList()
    nodes.zipWithNext().forEach { (upper, lower) ->
        val upperBounds = upper.second.unclippedBounds()
        val lowerBounds = lower.second.unclippedBounds()
        assertTrue(
            "'${upper.first}' $upperBounds must end above '${lower.first}' $lowerBounds",
            upperBounds.bottom <= lowerBounds.top + 1f,
        )
    }
}

internal fun ComposeContentTestRule.assertEverythingReachableUnclipped(minTexts: Int) {
    val count = unmergedTexts().fetchSemanticsNodes().size
    assertTrue("expected at least $minTexts texts, found $count", count >= minTexts)
    val area = areaBounds()
    val problems =
        (0 until count).mapNotNull { index ->
            val interaction = unmergedTexts()[index]
            interaction.performScrollTo()
            val node = interaction.fetchSemanticsNode()
            val layout = checkNotNull(node.textLayout()) { "text node $index has no text layout" }
            val text = layout.layoutInput.text.text
            when {
                layout.isCutOff() -> "'$text' is shortened or clipped"
                !node.isWhollyVisibleIn(area) -> "'$text' ${node.unclippedBounds()} can't be scrolled into $area"
                else -> null
            }
        }
    assertEquals(emptyList<String>(), problems)
}

internal fun ComposeContentTestRule.assertButtonsReachableAndTallEnough(minButtons: Int) {
    val clickable = onAllNodes(hasClickAction())
    val count = clickable.fetchSemanticsNodes().size
    assertTrue("expected at least $minButtons clickable nodes, found $count", count >= minButtons)
    val area = areaBounds()
    val problems =
        (0 until count).mapNotNull { index ->
            val interaction = onAllNodes(hasClickAction())[index]
            val isBack = IsBackButton.matches(interaction.fetchSemanticsNode())
            if (!isBack) interaction.performScrollTo()
            val node = interaction.fetchSemanticsNode()
            val minPx = MIN_TOUCH_TARGET_DP * node.layoutInfo.density.density
            val label =
                node.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }
                    ?: node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
            when {
                node.size.height < minPx - 1f -> "'$label' is ${node.size.height} px high, less than $minPx px"
                !isBack && !node.isWhollyVisibleIn(area) -> "'$label' ${node.unclippedBounds()} is not inside $area"
                else -> null
            }
        }
    assertEquals(emptyList<String>(), problems)
}
