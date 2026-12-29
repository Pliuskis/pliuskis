package lt.setkus.pliuskis.feature.plants

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.presentation.plants.PlantListItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

private val LONG =
    PlantListItem(
        id = "long",
        name = "My grandmother's enormous Swiss cheese",
        secondLine = "Zamioculcas zamiifolia",
    )

@RunWith(AndroidJUnit4::class)
class Story2MyPlantsSizesTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val plants = arrayOf(MONTY, SNAKE, ZAMIA, LONG)

    @Test
    fun testStory2_usesTwoColumnsAt390dpWithNormalText() {
        composeTestRule.showMyPlants({ content(*plants) }, widthDp = 390, heightDp = 800)

        val first = composeTestRule.itemBounds(MONTY.name)
        val second = composeTestRule.itemBounds(SNAKE.name)
        val third = composeTestRule.itemBounds(ZAMIA.name)
        assertTrue("$first and $second are not side by side", abs(first.top - second.top) < 1f)
        assertTrue("$second is not to the right of $first", second.left >= first.right)
        assertTrue("$third is not below $first", third.top >= first.bottom && abs(third.left - first.left) < 1f)
    }

    @Test
    fun testStory2_usesOneColumnAt320dpWithLargeText() {
        composeTestRule.showMyPlants({ content(*plants) }, widthDp = 320, heightDp = 640, fontScale = 2f)

        val first = composeTestRule.itemBounds(MONTY.name)
        composeTestRule.scrollToItem(SNAKE.name)
        val second = composeTestRule.itemBounds(SNAKE.name)
        val area = composeTestRule.areaBounds()
        assertTrue("$first and $second are not in one column", abs(first.left - second.left) < 1f)
        assertTrue("one column must take most of the width: $second in $area", second.width > area.width * 0.8f)
    }

    @Test
    fun testStory2_everyPlantScrollsIntoViewWithNoTextCutOffAt320dpWithLargeText() {
        composeTestRule.showMyPlants({ content(*plants) }, widthDp = 320, heightDp = 640, fontScale = 2f)
        assertNoTextCutOff()

        plants.forEach { plant ->
            composeTestRule.scrollToItem(plant.name)
            val area = composeTestRule.areaBounds()
            listOfNotNull(plant.name, plant.secondLine).forEach { text ->
                val node =
                    composeTestRule
                        .onAllNodesWithText(text, useUnmergedTree = true)
                        .fetchSemanticsNodes()
                        .first()
                assertTrue("'$text' can't be scrolled into view", node.isWhollyVisibleIn(area))
            }
            assertNoTextCutOff()
        }
        val last =
            composeTestRule
                .onNode(hasTestTag(ITEM_TAG) and hasText(LONG.name))
                .fetchSemanticsNode()
        assertTrue("the last plant is not fully in view", last.isWhollyVisibleIn(composeTestRule.areaBounds()))
    }

    private fun assertNoTextCutOff() {
        val cut =
            composeTestRule
                .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
                .fetchSemanticsNodes()
                .mapNotNull { it.textLayout() }
                .filter { it.isCutOff() }
                .map { it.layoutInput.text.text }
        assertEquals(emptyList<String>(), cut)
    }
}
