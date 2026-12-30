package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story3CareRowsAccessibilityTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private fun show(card: Story1TestCard = Story2CareRowsCards.feeding) {
        composeTestRule.showCareCard(card, widthDp = 320, heightDp = 640)
    }

    private fun stateDescription(title: String): String? =
        composeTestRule
            .rowNode(title)
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.StateDescription)
            ?.lowercase()

    @Test
    fun testStory3_oneTapDeeperIsAHeading() {
        show()

        composeTestRule.heading(STORY2_DEEPER_HEADING).performScrollTo().assertExists()
    }

    @Test
    fun testStory3_whenNeededIsAHeading() {
        show()

        composeTestRule.heading(STORY2_WHEN_NEEDED_HEADING).performScrollTo().assertExists()
    }

    @Test
    fun testStory3_closedRowIsOneButtonNodeWithTitleThenSummary() {
        show()

        val node = composeTestRule.rowNode("Feeding").performScrollTo().fetchSemanticsNode()

        assertEquals(Role.Button, node.config.getOrNull(SemanticsProperties.Role))
        assertNotNull(node.config.getOrNull(SemanticsActions.OnClick))
        assertEquals(listOf("Feeding", STORY2_FEEDING_SUMMARY), composeTestRule.rowTexts("Feeding"))
    }

    @Test
    fun testStory3_closedRowSaysCollapsed() {
        show()

        composeTestRule.rowNode("Feeding").performScrollTo()

        val described = stateDescription("Feeding")
        assertNotNull(described)
        assertTrue("state was $described", "collapsed" in checkNotNull(described))
    }

    @Test
    fun testStory3_openRowIsTheSameNodeWithTitleAndContent() {
        show()
        composeTestRule.openOrCloseRow("Feeding")

        val node = composeTestRule.rowNode("Feeding").fetchSemanticsNode()

        assertEquals(Role.Button, node.config.getOrNull(SemanticsProperties.Role))
        assertNotNull(node.config.getOrNull(SemanticsActions.OnClick))
        assertEquals(listOf("Feeding", STORY2_FEEDING_FULL), composeTestRule.rowTexts("Feeding"))
    }

    @Test
    fun testStory3_openRowSaysExpanded() {
        show()
        composeTestRule.openOrCloseRow("Feeding")

        val described = stateDescription("Feeding")

        assertNotNull(described)
        assertTrue("state was $described", "expanded" in checkNotNull(described))
        assertTrue("state was $described", "collapsed" !in checkNotNull(described))
    }

    @Test
    fun testStory3_everyRowOfTheCardIsAButtonWithAState() {
        show()

        val missing =
            STORY2_ROW_TITLES.filter { title ->
                composeTestRule.rowNode(title).performScrollTo()
                val node = composeTestRule.rowNode(title).fetchSemanticsNode()
                node.config.getOrNull(SemanticsProperties.Role) != Role.Button ||
                    node.config.getOrNull(SemanticsProperties.StateDescription) == null
            }

        assertEquals(emptyList<String>(), missing)
    }

    @Test
    fun testStory3_eachSymptomWithItsFixIsOneNodeSymptomFirst() {
        show(Story2CareRowsCards.withSymptoms)
        composeTestRule.openOrCloseRow("Symptoms and fixes")

        val pairs =
            listOf("Yellow leaves" to "Water less.", "Brown tips" to "Mist it.").map { (symptom, fix) ->
                val nodes = composeTestRule.onAllNodesWithText(symptom).fetchSemanticsNodes()
                assertEquals("one node holds '$symptom'", 1, nodes.size)
                val texts =
                    nodes
                        .single()
                        .config
                        .getOrNull(SemanticsProperties.Text)
                        .orEmpty()
                        .map { it.text }
                Triple(symptom, fix, texts)
            }

        pairs.forEach { (symptom, fix, texts) ->
            assertEquals(listOf(symptom, fix), texts)
        }
    }

    @Test
    fun testStory3_theSymptomNodeIsNotTheRowNode() {
        show(Story2CareRowsCards.withSymptoms)
        composeTestRule.openOrCloseRow("Symptoms and fixes")

        val rowNode = composeTestRule.rowNode("Symptoms and fixes").fetchSemanticsNode()
        val pairNode = composeTestRule.onAllNodesWithText("Yellow leaves").fetchSemanticsNodes().single()

        assertTrue(rowNode.id != pairNode.id)
    }
}
