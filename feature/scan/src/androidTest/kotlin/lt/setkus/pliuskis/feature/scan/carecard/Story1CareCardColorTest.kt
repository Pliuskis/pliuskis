package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.designsystem.theme.DarkFloraColorScheme
import lt.setkus.pliuskis.core.designsystem.theme.LightFloraColorScheme
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story1CareCardColorTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val minimumContrast = 4.5

    private fun assertEveryTextContrasts(
        card: Story1TestCard,
        darkTheme: Boolean,
    ) {
        composeTestRule.showCareCard(card, widthDp = 360, heightDp = 640, darkTheme = darkTheme)
        val count = composeTestRule.unmergedTexts().fetchSemanticsNodes().size
        assertTrue("expected the card to show texts", count >= 8)
        for (index in 0 until count) {
            val interaction = composeTestRule.unmergedTexts()[index]
            interaction.scrollToUnlessPinned()
            val node = interaction.fetchSemanticsNode()
            val layout = node.textLayout()
            assertNotNull("text node $index has no text layout", layout)
            val text = layout?.layoutInput?.text?.text
            val textColor = layout?.layoutInput?.style?.color ?: Color.Unspecified
            assertTrue("'$text' has no resolved color", textColor != Color.Unspecified)
            val background = interaction.dominantColor()
            val contrast = textColor.contrastAgainst(background)
            assertTrue(
                "'$text' ${if (darkTheme) "dark" else "light"}: $textColor on $background is $contrast:1",
                contrast >= minimumContrast,
            )
        }
    }

    private val cards =
        listOf(
            Story1CareCardFixtures.monstera,
            Story1CareCardFixtures.mini,
            Story1CareCardFixtures.calathea,
            Story1CareCardFixtures.spider,
            Story1CareCardFixtures.hydrangea,
        )

    @Test
    fun testStory1_monsteraTextContrastLight() {
        assertEveryTextContrasts(cards[0], darkTheme = false)
    }

    @Test
    fun testStory1_monsteraTextContrastDark() {
        assertEveryTextContrasts(cards[0], darkTheme = true)
    }

    @Test
    fun testStory1_miniTextContrastLight() {
        assertEveryTextContrasts(cards[1], darkTheme = false)
    }

    @Test
    fun testStory1_miniTextContrastDark() {
        assertEveryTextContrasts(cards[1], darkTheme = true)
    }

    @Test
    fun testStory1_calatheaTextContrastLight() {
        assertEveryTextContrasts(cards[2], darkTheme = false)
    }

    @Test
    fun testStory1_calatheaTextContrastDark() {
        assertEveryTextContrasts(cards[2], darkTheme = true)
    }

    @Test
    fun testStory1_spiderTextContrastLight() {
        assertEveryTextContrasts(cards[3], darkTheme = false)
    }

    @Test
    fun testStory1_spiderTextContrastDark() {
        assertEveryTextContrasts(cards[3], darkTheme = true)
    }

    @Test
    fun testStory1_hydrangeaTextContrastLight() {
        assertEveryTextContrasts(cards[4], darkTheme = false)
    }

    @Test
    fun testStory1_hydrangeaTextContrastDark() {
        assertEveryTextContrasts(cards[4], darkTheme = true)
    }

    private fun assertSafetyTileBackground(
        card: Story1TestCard,
        darkTheme: Boolean,
        expected: (ColorScheme) -> Color,
    ) {
        composeTestRule.showCareCard(card, widthDp = 360, heightDp = 640, darkTheme = darkTheme)
        val tile = composeTestRule.tile("Pets and children")
        tile.performScrollTo()
        val actual = tile.dominantColor()
        val scheme = if (darkTheme) DarkFloraColorScheme else LightFloraColorScheme
        assertTrue(
            "safety tile background $actual, expected ${expected(scheme)}",
            actual.isCloseTo(expected(scheme)),
        )
    }

    @Test
    fun testStory1_toxicSafetyTileUsesTertiaryContainerLight() {
        assertSafetyTileBackground(Story1CareCardFixtures.monstera, false) { it.tertiaryContainer }
    }

    @Test
    fun testStory1_toxicSafetyTileUsesTertiaryContainerDark() {
        assertSafetyTileBackground(Story1CareCardFixtures.monstera, true) { it.tertiaryContainer }
    }

    @Test
    fun testStory1_unknownSafetyTileUsesTertiaryContainer() {
        assertSafetyTileBackground(Story1CareCardFixtures.mini, false) { it.tertiaryContainer }
    }

    @Test
    fun testStory1_safeForPetsSafetyTileUsesSurfaceContainerHigh() {
        assertSafetyTileBackground(Story1CareCardFixtures.calathea, false) { it.surfaceContainerHigh }
    }

    @Test
    fun testStory1_safeSafetyTileUsesPrimaryContainerLight() {
        assertSafetyTileBackground(Story1CareCardFixtures.spider, false) { it.primaryContainer }
    }

    @Test
    fun testStory1_safeSafetyTileUsesPrimaryContainerDark() {
        assertSafetyTileBackground(Story1CareCardFixtures.spider, true) { it.primaryContainer }
    }
}
