package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.presentation.carecard.CareCardError
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story2CareRowsTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val allHeadingsAndTitles = listOf(STORY2_DEEPER_HEADING, STORY2_WHEN_NEEDED_HEADING) + STORY2_ROW_TITLES

    private fun top(text: String): Float = composeTestRule.firstText(text).bounds().top

    @Test
    fun testStory2_contentShowsBothListsInOrderBetweenTheEaseTileAndSources() {
        composeTestRule.showCareCard(Story2CareRowsCards.allGeneral)

        val expectedOrder =
            listOf("How easy it is", STORY2_DEEPER_HEADING) +
                STORY2_DEEPER_TITLES +
                listOf(STORY2_WHEN_NEEDED_HEADING) +
                STORY2_WHEN_NEEDED_TITLES +
                listOf("Sources")
        val tops = expectedOrder.map { top(it) }
        assertEquals(expectedOrder.joinToString(), tops.sorted(), tops)
        assertEquals(tops.size, tops.toSet().size)
        composeTestRule.heading(STORY2_DEEPER_HEADING).assertExists()
        composeTestRule.heading(STORY2_WHEN_NEEDED_HEADING).assertExists()
    }

    @Test
    fun testStory2_loadingShowsNoRowsAndNoListHeadings() {
        composeTestRule.showCareCard(Story2CareRowsCards.allGeneral, state = CareCardState.Loading)

        allHeadingsAndTitles.forEach { assertEquals(it, 0, composeTestRule.countOfText(it)) }
    }

    @Test
    fun testStory2_offlineErrorShowsNoRowsAndNoListHeadings() {
        composeTestRule.showCareCard(
            Story2CareRowsCards.allGeneral,
            state = CareCardState.Error(CareCardError.OFFLINE),
        )

        allHeadingsAndTitles.forEach { assertEquals(it, 0, composeTestRule.countOfText(it)) }
    }

    @Test
    fun testStory2_failedErrorShowsNoRowsAndNoListHeadings() {
        composeTestRule.showCareCard(
            Story2CareRowsCards.allGeneral,
            state = CareCardState.Error(CareCardError.FAILED),
        )

        allHeadingsAndTitles.forEach { assertEquals(it, 0, composeTestRule.countOfText(it)) }
    }

    @Test
    fun testStory2_aSourcedRowShowsItsFirstSentenceThenTheWholeTextThenTheSentenceAgain() {
        composeTestRule.showCareCard(Story2CareRowsCards.feeding)

        composeTestRule.rowNode("Feeding").performScrollTo()
        assertTrue(composeTestRule.rowTexts("Feeding").contains(STORY2_FEEDING_SUMMARY))
        assertTrue(composeTestRule.rowTexts("Feeding").none { it.contains(STORY2_FEEDING_SECOND_SENTENCE) })
        assertEquals("collapsed", composeTestRule.rowState("Feeding"))

        composeTestRule.openOrCloseRow("Feeding")

        assertTrue(composeTestRule.rowTexts("Feeding").contains(STORY2_FEEDING_FULL))
        assertFalse(composeTestRule.rowTexts("Feeding").contains(STORY2_FEEDING_SUMMARY))
        assertEquals("expanded", composeTestRule.rowState("Feeding"))

        composeTestRule.openOrCloseRow("Feeding")

        assertTrue(composeTestRule.rowTexts("Feeding").contains(STORY2_FEEDING_SUMMARY))
        assertTrue(composeTestRule.rowTexts("Feeding").none { it.contains(STORY2_FEEDING_SECOND_SENTENCE) })
        assertEquals("collapsed", composeTestRule.rowState("Feeding"))
    }

    @Test
    fun testStory2_everyRowStartsClosed() {
        composeTestRule.showCareCard(Story2CareRowsCards.withSymptoms)

        STORY2_ROW_TITLES.forEach {
            composeTestRule.rowNode(it).performScrollTo()
            assertEquals(it, "collapsed", composeTestRule.rowState(it))
        }
    }

    @Test
    fun testStory2_rowsWithoutSourcedAdviceSayGeneralGuidanceWhenClosed() {
        composeTestRule.showCareCard(Story2CareRowsCards.allGeneral)

        STORY2_ROW_TITLES.forEach {
            composeTestRule.rowNode(it).performScrollTo()
            assertTrue(it, composeTestRule.rowTexts(it).contains(STORY2_GENERAL_GUIDANCE))
        }
    }

    @Test
    fun testStory2_openingRowsWithoutSourcedAdviceShowsTheTagThenTheGeneralTip() {
        composeTestRule.showCareCard(Story2CareRowsCards.allGeneral)

        STORY2_GENERAL_TIPS.forEach { (title, tip) ->
            composeTestRule.openOrCloseRow(title)

            assertEquals(title, 1, composeTestRule.countOfText(tip))
            composeTestRule.assertTagBetween(title, tip)
        }
    }

    @Test
    fun testStory2_openingSymptomsWithoutSourcedAdviceShowsTheThreeGeneralPairs() {
        composeTestRule.showCareCard(Story2CareRowsCards.allGeneral)

        composeTestRule.openOrCloseRow("Symptoms and fixes")

        val (firstSymptom, _) = STORY2_GENERAL_PAIRS.first()
        composeTestRule.assertTagBetween("Symptoms and fixes", firstSymptom)
        val tops =
            STORY2_GENERAL_PAIRS.flatMap { (symptom, fix) ->
                assertEquals(symptom, 1, composeTestRule.countOfText(symptom))
                assertEquals(fix, 1, composeTestRule.countOfText(fix))
                listOf(top(symptom), top(fix))
            }
        assertEquals(tops.sorted(), tops)
        assertEquals(tops.size, tops.toSet().size)
    }

    @Test
    fun testStory2_sourcedSymptomsShowTheirNamesClosedAndBothPairsInOrderOpen() {
        composeTestRule.showCareCard(Story2CareRowsCards.withSymptoms)

        composeTestRule.rowNode("Symptoms and fixes").performScrollTo()
        assertTrue(composeTestRule.rowTexts("Symptoms and fixes").contains("Yellow leaves, Brown tips"))

        composeTestRule.openOrCloseRow("Symptoms and fixes")

        val tops = listOf("Yellow leaves", "Water less.", "Brown tips", "Mist it.").map { top(it) }
        assertEquals(tops.sorted(), tops)
        assertEquals(tops.size, tops.toSet().size)
        assertEquals(0, composeTestRule.countOfText(STORY2_GENERAL_GUIDANCE))
        assertEquals(0, composeTestRule.countOfText("Yellow leaves, Brown tips"))
    }

    @Test
    fun testStory2_noOpenTextHoldsLuxMlOrPercent() {
        composeTestRule.showCareCard(Story2CareRowsCards.allGeneral)

        STORY2_ROW_TITLES.forEach { composeTestRule.openOrCloseRow(it) }

        val texts =
            composeTestRule
                .unmergedTexts()
                .fetchSemanticsNodes()
                .flatMap { node ->
                    node.config[SemanticsProperties.Text].map { it.text }
                }
        assertTrue(texts.any { it == STORY2_GENERAL_TIPS.getValue("Humidity") })
        texts.forEach {
            assertFalse(it, it.contains("lux"))
            assertFalse(it, it.contains(" ml"))
            assertFalse(it, it.contains("%"))
        }
    }
}
