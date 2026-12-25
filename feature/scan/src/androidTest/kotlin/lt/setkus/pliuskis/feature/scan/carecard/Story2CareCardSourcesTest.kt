package lt.setkus.pliuskis.feature.scan.carecard

import android.content.ActivityNotFoundException
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.carecard.CareAdvice
import lt.setkus.pliuskis.core.carecard.CareSource
import lt.setkus.pliuskis.core.presentation.carecard.CardFreshness
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story2CareCardSourcesTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val aiLine = "An AI drafted the care advice from these sources:"
    private val aiNoSourcesLine = "An AI drafted the care advice. Its sources aren't available."
    private val plainLine = "The care advice comes from these sources:"
    private val plainNoSourcesLine = "The sources of the care advice aren't available."
    private val safetyLine = "Pets and children safety comes from:"
    private val allSourceLines = arrayOf(aiLine, aiNoSourcesLine, plainLine, plainNoSourcesLine, safetyLine)

    private fun show(
        card: Story1TestCard,
        uriHandler: RecordingUriHandler? = null,
        fontScale: Float = 1f,
    ) {
        composeTestRule.showCareCard(
            card,
            state = card.stateWith(CardFreshness.CURRENT),
            heightDp = 800,
            fontScale = fontScale,
            uriHandler = uriHandler,
        )
    }

    private val monstera get() = Story1CareCardFixtures.monstera

    @Test
    fun testStory2_monsteraSourcesSectionFollowsTheLastTileInOrder() {
        show(monstera)

        composeTestRule.assertTopsInOrder(
            "How easy it is" to composeTestRule.tile("How easy it is").fetchSemanticsNode(),
            "Sources" to composeTestRule.heading("Sources").fetchSemanticsNode(),
            aiLine to composeTestRule.firstText(aiLine).fetchSemanticsNode(),
            "Monstera deliciosa row" to
                composeTestRule.sourceRow("Monstera deliciosa", "Example Garden").fetchSemanticsNode(),
            "Split leaves row" to composeTestRule.sourceRow("Split leaves", "Example Extension").fetchSemanticsNode(),
            safetyLine to composeTestRule.firstText(safetyLine).fetchSemanticsNode(),
            "Monstera row" to composeTestRule.sourceRow("Monstera", "NC State Extension").fetchSemanticsNode(),
        )
    }

    @Test
    fun testStory2_monsteraSourcesSectionHasNoOtherSourceLines() {
        show(monstera)

        composeTestRule.assertAllAbsent(aiNoSourcesLine, plainLine, plainNoSourcesLine)
        composeTestRule.onAllNodes(HasOpenSourceClick).assertCountEquals(3)
    }

    @Test
    fun testStory2_sourcesSectionWithoutCareSourcesSaysAnAiDraftedIt() {
        show(monstera.withSources(emptyList()))

        composeTestRule.onNode(hasText(aiNoSourcesLine)).assertExists()
        composeTestRule.assertAllAbsent(aiLine, plainLine, plainNoSourcesLine)
    }

    @Test
    fun testStory2_speciesAdviceWithoutSourcesNotDraftedByAiSaysSourcesAreUnavailable() {
        show(monstera.withSources(emptyList()).withDraftedByAi(false))

        composeTestRule.onNode(hasText(plainNoSourcesLine)).assertExists()
        composeTestRule.assertAllAbsent(aiLine, aiNoSourcesLine, plainLine)
    }

    @Test
    fun testStory2_genusAdviceWithoutSourcesNotDraftedByAiSaysSourcesAreUnavailable() {
        show(Story1CareCardFixtures.calathea.withSources(emptyList()).withDraftedByAi(false))

        composeTestRule.onNode(hasText(plainNoSourcesLine)).assertExists()
        composeTestRule.assertAllAbsent(aiLine, aiNoSourcesLine, plainLine)
    }

    @Test
    fun testStory2_sourcesNotDraftedByAiSaysTheAdviceComesFromThem() {
        show(monstera.withDraftedByAi(false))

        composeTestRule.onNode(hasText(plainLine)).assertExists()
        composeTestRule.assertAllAbsent(aiLine, aiNoSourcesLine, plainNoSourcesLine)
        composeTestRule.sourceRow("Monstera deliciosa", "Example Garden").assertExists()
    }

    @Test
    fun testStory2_generalAdviceWithoutSourcesAndSafetySourceHasNoCareSourcesLine() {
        show(
            Story1CareCardFixtures.hydrangea.withSafetySource(story2SafetySource()),
        )

        composeTestRule.heading("Sources").assertExists()
        composeTestRule.assertAllAbsent(aiLine, aiNoSourcesLine, plainLine, plainNoSourcesLine)
        composeTestRule.onNode(hasText(safetyLine)).assertExists()
        composeTestRule.sourceRow("Monstera", "NC State Extension").assertExists()
    }

    @Test
    fun testStory2_generalAdviceDraftedByAiWithoutSourcesStillSaysItsSourcesAreUnavailable() {
        show(Story1CareCardFixtures.hydrangea.withDraftedByAi(true))

        composeTestRule.heading("Sources").assertExists()
        composeTestRule.onNode(hasText(aiNoSourcesLine)).assertExists()
    }

    @Test
    fun testStory2_hydrangeaWithoutAnySourceHasNoSourcesSection() {
        show(Story1CareCardFixtures.hydrangea)

        composeTestRule.assertAbsent("Sources")
        composeTestRule.assertAllAbsent(*allSourceLines)
        composeTestRule.onAllNodes(HasOpenSourceClick).assertCountEquals(0)
    }

    @Test
    fun testStory2_safetySourceIsListedWithoutCareSourcesLinesWhenOnlyItExists() {
        show(
            monstera.withSources(emptyList()).withAdvice(CareAdvice.GENERAL).withDraftedByAi(false),
        )

        composeTestRule.heading("Sources").assertExists()
        composeTestRule.onNode(hasText(safetyLine)).assertExists()
        composeTestRule.onAllNodes(HasOpenSourceClick).assertCountEquals(1)
    }

    @Test
    fun testStory2_cardWithoutSafetySourceHasNoSafetySourceLine() {
        show(monstera.withSafetySource(null))

        composeTestRule.assertAbsent(safetyLine)
        composeTestRule.onAllNodes(HasOpenSourceClick).assertCountEquals(2)
    }

    @Test
    fun testStory2_sourceRowIsOneNodeWithTitlePublisherAndOpenSourceLabel() {
        show(monstera)

        val rows = composeTestRule.onAllNodes(hasText("Monstera deliciosa") and hasText("Example Garden"))
        rows.assertCountEquals(1)
        val row = composeTestRule.sourceRow("Monstera deliciosa", "Example Garden")
        assertEquals(listOf("Monstera deliciosa", "Example Garden"), row.texts())
        assertEquals(
            OPEN_SOURCE_LABEL,
            row
                .fetchSemanticsNode()
                .config
                .getOrNull(SemanticsActions.OnClick)
                ?.label,
        )
    }

    @Test
    fun testStory2_tappingACareSourceOpensItsLinkOnce() {
        val handler = RecordingUriHandler()
        show(monstera, handler)

        composeTestRule.sourceRow("Split leaves", "Example Extension").performScrollTo().performClick()

        assertEquals(listOf("https://example.invalid/split-leaves"), handler.opened)
    }

    @Test
    fun testStory2_tappingTheSafetySourceOpensItsLinkOnce() {
        val handler = RecordingUriHandler()
        show(monstera, handler)

        composeTestRule.sourceRow("Monstera", "NC State Extension").performScrollTo().performClick()

        assertEquals(listOf("https://example.invalid/safety/monstera"), handler.opened)
    }

    @Test
    fun testStory2_aPlainHttpLinkOpens() {
        val handler = RecordingUriHandler()
        val plain = CareSource("Plain http", "Example Garden", "http://example.invalid/a")
        show(monstera.withSources(listOf(plain)), handler)

        composeTestRule.sourceRow("Plain http", "Example Garden").performScrollTo().performClick()

        assertEquals(listOf("http://example.invalid/a"), handler.opened)
    }

    @Test
    fun testStory2_rowsWithBlankOrNonHttpLinksCannotBeTapped() {
        val handler = RecordingUriHandler()
        val unreachable =
            listOf(
                CareSource("Empty link", "Example Garden", ""),
                CareSource("Blank link", "Example Garden", "   "),
                CareSource("Ftp link", "Example Garden", "ftp://example.invalid/a"),
                CareSource("Script link", "Example Garden", "javascript:alert(1)"),
                CareSource("Mail link", "Example Garden", "mailto:a@example.invalid"),
                CareSource("No scheme link", "Example Garden", "example.invalid/a"),
            )
        val reachable = CareSource("Reachable link", "Example Garden", "https://example.invalid/ok")
        show(monstera.withSources(unreachable + reachable), handler)

        unreachable.forEach { source ->
            composeTestRule.firstText(source.title).assertExists()
            composeTestRule.onAllNodes(hasText(source.title) and hasClickAction()).assertCountEquals(0)
        }
        composeTestRule.onAllNodes(hasText("Reachable link") and hasClickAction()).assertCountEquals(1)
        composeTestRule.sourceRow("Ftp link", "Example Garden").assertHasNoClickAction()
        assertEquals(emptyList<String>(), handler.opened)
    }

    @Test
    fun testStory2_safetySourceWithANonHttpLinkCannotBeTapped() {
        show(monstera.withSafetySource(story2SafetySource("ftp://example.invalid/safety")))

        composeTestRule.firstText("NC State Extension").assertExists()
        composeTestRule.onAllNodes(hasText("NC State Extension") and hasClickAction()).assertCountEquals(0)
        composeTestRule.onAllNodes(HasOpenSourceClick).assertCountEquals(2)
    }

    @Test
    fun testStory2_rowWithBlankTitleShowsThePublisherAlone() {
        show(
            monstera.withSources(
                listOf(
                    CareSource("", "Only Publisher", "https://example.invalid/p"),
                    CareSource("  ", "Spaced Publisher", "https://example.invalid/q"),
                ),
            ),
        )

        assertEquals(
            listOf("Only Publisher"),
            composeTestRule.onNode(hasText("Only Publisher") and hasClickAction()).texts(),
        )
        assertEquals(
            listOf("Spaced Publisher"),
            composeTestRule.onNode(hasText("Spaced Publisher") and hasClickAction()).texts(),
        )
    }

    @Test
    fun testStory2_sourceWithBlankTitleAndPublisherHasNoRow() {
        show(
            monstera.withSafetySource(null).withSources(
                listOf(
                    CareSource("", "", "https://example.invalid/none"),
                    CareSource("  ", "  ", "https://example.invalid/none-either"),
                    CareSource("Kept", "Example Garden", "https://example.invalid/kept"),
                ),
            ),
        )

        composeTestRule.onAllNodes(HasOpenSourceClick).assertCountEquals(1)
        composeTestRule.sourceRow("Kept", "Example Garden").assertExists()
    }

    @Test
    fun testStory2_sourcesWithOnlyBlankRowsLeaveTheSectionOutWhenNothingElseIsThere() {
        show(
            Story1CareCardFixtures.hydrangea.withSources(listOf(CareSource(" ", " ", "https://example.invalid/x"))),
        )

        composeTestRule.assertAbsent("Sources")
        composeTestRule.onAllNodes(HasOpenSourceClick).assertCountEquals(0)
    }

    @Test
    fun testStory2_aPhoneWithoutABrowserDoesNotCrashAndTheScreenStays() {
        val handler = RecordingUriHandler(ActivityNotFoundException("no browser"))
        show(monstera, handler)

        composeTestRule.sourceRow("Monstera deliciosa", "Example Garden").performScrollTo().performClick()

        assertEquals(1, handler.opened.size)
        composeTestRule.heading("Sources").assertExists()
        composeTestRule.tile("Pets and children").assertExists()
        composeTestRule.sourceRow("Split leaves", "Example Extension").assertExists()
    }

    @Test
    fun testStory2_aFailingLinkCanBeTappedAgain() {
        val handler = RecordingUriHandler(ActivityNotFoundException("no browser"))
        show(monstera, handler)

        val row = composeTestRule.sourceRow("Split leaves", "Example Extension")
        row.performScrollTo().performClick()
        row.performClick()

        assertEquals(2, handler.opened.size)
    }
}
