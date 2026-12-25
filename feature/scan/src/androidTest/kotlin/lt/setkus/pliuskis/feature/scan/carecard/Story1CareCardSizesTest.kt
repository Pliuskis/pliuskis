package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story1CareCardSizesTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private data class SafetyTexts(
        val headline: String,
        val action: String,
    )

    private val reach = "Keep it out of their reach."

    private val safetyCards =
        listOf(
            Triple("MONSTERA", Story1CareCardFixtures.monstera, SafetyTexts("Toxic to cats and dogs", reach)),
            Triple(
                "MINI",
                Story1CareCardFixtures.mini,
                SafetyTexts("Unknown, treat as toxic", "Not known for cats, dogs and children. $reach"),
            ),
            Triple(
                "CALATHEA",
                Story1CareCardFixtures.calathea,
                SafetyTexts("Safe for cats and dogs", "Not known for children, keep it out of their reach."),
            ),
            Triple("LONG", Story1CareCardFixtures.long, SafetyTexts("Toxic to cats, dogs and children", reach)),
        )

    private fun assertSafetyTileInside(
        card: Story1TestCard,
        widthDp: Int,
        heightDp: Int,
        fontScale: Float,
    ) {
        composeTestRule.showCareCard(card, widthDp = widthDp, heightDp = heightDp, fontScale = fontScale)
        val area = composeTestRule.areaBounds()
        val tile = composeTestRule.tile("Pets and children").fetchSemanticsNode()
        assertTrue(
            "safety tile ${tile.unclippedBounds()} is not wholly visible in $area",
            tile.isWhollyVisibleIn(area),
        )
    }

    @Test
    fun testStory1_monsteraSafetyTileFitsSmallPhoneWithoutScrolling() {
        assertSafetyTileInside(Story1CareCardFixtures.monstera, 320, 408, 1f)
    }

    @Test
    fun testStory1_miniSafetyTileFitsSmallPhoneWithoutScrolling() {
        assertSafetyTileInside(Story1CareCardFixtures.mini, 320, 408, 1f)
    }

    @Test
    fun testStory1_calatheaSafetyTileFitsSmallPhoneWithoutScrolling() {
        assertSafetyTileInside(Story1CareCardFixtures.calathea, 320, 408, 1f)
    }

    @Test
    fun testStory1_longSafetyTileFitsSmallPhoneWithoutScrolling() {
        assertSafetyTileInside(Story1CareCardFixtures.long, 320, 408, 1f)
    }

    private fun assertSafetyLinesInside(
        name: String,
        card: Story1TestCard,
        texts: SafetyTexts,
    ) {
        composeTestRule.showCareCard(card, widthDp = 360, heightDp = 568, fontScale = 2f)
        val area = composeTestRule.areaBounds()
        listOf("Pets and children", texts.headline, texts.action).forEach { line ->
            val node = composeTestRule.firstText(line).fetchSemanticsNode()
            assertTrue(
                "$name: '$line' ${node.unclippedBounds()} is not wholly visible in $area",
                node.isWhollyVisibleIn(area),
            )
        }
    }

    @Test
    fun testStory1_monsteraSafetyLinesFitLargeTextWithoutScrolling() {
        val (name, card, texts) = safetyCards[0]
        assertSafetyLinesInside(name, card, texts)
    }

    @Test
    fun testStory1_miniSafetyLinesFitLargeTextWithoutScrolling() {
        val (name, card, texts) = safetyCards[1]
        assertSafetyLinesInside(name, card, texts)
    }

    @Test
    fun testStory1_calatheaSafetyLinesFitLargeTextWithoutScrolling() {
        val (name, card, texts) = safetyCards[2]
        assertSafetyLinesInside(name, card, texts)
    }

    @Test
    fun testStory1_longSafetyLinesFitLargeTextWithoutScrolling() {
        val (name, card, texts) = safetyCards[3]
        assertSafetyLinesInside(name, card, texts)
    }

    private fun assertEveryTextReachableAndComplete(card: Story1TestCard) {
        composeTestRule.showCareCard(card, widthDp = 360, heightDp = 568, fontScale = 2f)
        val count = composeTestRule.unmergedTexts().fetchSemanticsNodes().size
        assertTrue("expected the card to show texts", count >= 8)
        val area = composeTestRule.areaBounds()
        val incomplete =
            (0 until count).mapNotNull { index ->
                val interaction = composeTestRule.unmergedTexts()[index]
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
        assertEquals(emptyList<String>(), incomplete)
    }

    @Test
    fun testStory1_monsteraEveryTextScrollsIntoViewUnclippedAtLargeText() {
        assertEveryTextReachableAndComplete(Story1CareCardFixtures.monstera)
    }

    @Test
    fun testStory1_hydrangeaEveryTextScrollsIntoViewUnclippedAtLargeText() {
        assertEveryTextReachableAndComplete(Story1CareCardFixtures.hydrangea)
    }

    @Test
    fun testStory1_longEveryTextScrollsIntoViewUnclippedAtLargeText() {
        assertEveryTextReachableAndComplete(Story1CareCardFixtures.long)
    }
}
