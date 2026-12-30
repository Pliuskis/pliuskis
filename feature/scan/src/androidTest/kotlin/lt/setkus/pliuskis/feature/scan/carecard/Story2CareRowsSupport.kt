package lt.setkus.pliuskis.feature.scan.carecard

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import lt.setkus.pliuskis.core.carecard.CareCard
import lt.setkus.pliuskis.core.carecard.CareDeep
import lt.setkus.pliuskis.core.carecard.CareDetail
import lt.setkus.pliuskis.core.carecard.CheckedCareCard
import lt.setkus.pliuskis.core.carecard.PlantSymptom
import org.junit.Assert.assertEquals

internal const val STORY2_DEEPER_HEADING = "One tap deeper"
internal const val STORY2_WHEN_NEEDED_HEADING = "When needed"
internal const val STORY2_GENERAL_GUIDANCE = "General guidance"

internal val STORY2_DEEPER_TITLES = listOf("Humidity", "Temperature", "Feeding", "Repotting", "Soil and pot")
internal val STORY2_WHEN_NEEDED_TITLES = listOf("Seasons", "Symptoms and fixes", "Propagation", "Pruning and size")
internal val STORY2_ROW_TITLES = STORY2_DEEPER_TITLES + STORY2_WHEN_NEEDED_TITLES

internal const val STORY2_FEEDING_FULL = "Feed once a month in spring and summer. Use half strength."
internal const val STORY2_FEEDING_SUMMARY = "Feed once a month in spring and summer."
internal const val STORY2_FEEDING_SECOND_SENTENCE = "Use half strength."
internal const val STORY2_FEEDING_V2_FULL = "Feed every two weeks in summer. Skip it in winter."
internal const val STORY2_SEASONS_FULL = "Grows in summer. Rests in winter."

internal val STORY2_GENERAL_TIPS: Map<String, String> =
    mapOf(
        "Humidity" to
            "Normal room air suits most houseplants. Keep it away from heaters. If leaf tips turn brown and " +
            "crisp, the air is too dry: group it with other plants or move it to a bright bathroom.",
        "Temperature" to
            "Keep it where you feel comfortable yourself, away from heaters, open windows and cold draughts. " +
            "If leaves droop or drop suddenly, look for a draught or a heater nearby.",
        "Feeding" to
            "Feed it in spring and summer with houseplant fertiliser at half the strength on the label. " +
            "Don't feed it in winter. If new leaves come out small and pale in summer, it may need feeding.",
        "Repotting" to
            "Repot in spring when roots grow out of the drainage holes or the soil dries out much faster than " +
            "before. Choose a pot only a little bigger, with a drainage hole.",
        "Soil and pot" to
            "Use houseplant potting mix in a pot with a drainage hole. If water stays on top or the soil stays " +
            "wet for days, the mix is too dense.",
        "Seasons" to
            "Most houseplants grow in spring and summer and rest in winter. In winter, water less often and " +
            "don't feed it. Feel the soil before you water.",
        "Propagation" to
            "Many houseplants grow from a stem cutting with a few leaves, put in water or moist potting mix in " +
            "spring. When you see new roots or new leaves, it has taken.",
        "Pruning and size" to
            "Indoors, most houseplants grow slower and stay smaller than in nature. When it outgrows its spot, " +
            "trim it in spring just above a leaf, or repot it.",
    )

internal val STORY2_GENERAL_PAIRS: List<Pair<String, String>> =
    listOf(
        "Yellow, soft leaves" to "Often too much water. Let the top of the soil dry before you water again.",
        "Brown, crisp leaf edges" to
            "Often dry air or too little water. Feel the soil more often and keep it away from heaters.",
        "Long, pale stems" to "Too little light. Move it closer to a window.",
    )

internal object Story2CareRowsCards {
    val allGeneral: Story1TestCard get() = Story1CareCardFixtures.monstera

    val feeding: Story1TestCard
        get() = allGeneral.withCard { it.copy(detail = it.detail.copy(feeding = STORY2_FEEDING_FULL)) }

    private val sourcedDetail =
        CareDetail(
            humidity = "Likes humid air. Mist it.",
            temperature = "Keep it warm. Avoid draughts.",
            feeding = STORY2_FEEDING_FULL,
            repotting = "Repot every two years. Use a bigger pot.",
            soil = "Use a loose mix. Add bark.",
        )

    private fun sourcedDeep(symptoms: List<PlantSymptom>?) =
        CareDeep(
            seasons = STORY2_SEASONS_FULL,
            symptoms = symptoms,
            propagation = "Take a stem cutting. Root it in water.",
            size = "Trim it in spring. Repot when needed.",
        )

    val withSymptoms: Story1TestCard
        get() =
            allGeneral.withCard {
                it.copy(
                    detail = sourcedDetail,
                    deep =
                        sourcedDeep(
                            listOf(
                                PlantSymptom("Yellow leaves", "Water less."),
                                PlantSymptom("Brown tips", "Mist it."),
                            ),
                        ),
                )
            }

    private fun kept(
        card: CareCard,
        version: String,
        feedingText: String,
    ): CheckedCareCard =
        CheckedCareCard(
            card.copy(
                version = version,
                detail = card.detail.copy(feeding = feedingText),
                deep = card.deep.copy(seasons = STORY2_SEASONS_FULL),
            ),
            STORY2_CHECKED_AT_MILLIS,
        )

    val keptVersion1: CheckedCareCard get() = kept(allGeneral.card, "1", STORY2_FEEDING_FULL)

    val newVersion2: CheckedCareCard get() = kept(allGeneral.card, "2", STORY2_FEEDING_V2_FULL)
}

internal fun ComposeContentTestRule.rowNode(title: String): SemanticsNodeInteraction =
    onNode(hasText(title) and hasClickAction())

internal fun ComposeContentTestRule.openOrCloseRow(title: String) {
    rowNode(title).performScrollTo().performClick()
    waitForIdle()
}

internal fun ComposeContentTestRule.rowTexts(title: String): List<String> = rowNode(title).texts()

internal fun ComposeContentTestRule.rowState(title: String): String {
    val node = rowNode(title).fetchSemanticsNode()
    val described = node.config.getOrNull(SemanticsProperties.StateDescription)?.lowercase()
    val state =
        when {
            described != null && "expanded" in described -> "expanded"
            described != null && "collapsed" in described -> "collapsed"
            node.config.contains(SemanticsActions.Collapse) -> "expanded"
            node.config.contains(SemanticsActions.Expand) -> "collapsed"
            else -> "none"
        }
    return state
}

internal fun ComposeContentTestRule.countOfText(text: String): Int =
    onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().size

internal fun ComposeContentTestRule.assertTagBetween(
    title: String,
    content: String,
) {
    val titleBottom = firstText(title).bounds().bottom
    val contentTop = firstText(content).bounds().top
    val tags =
        onAllNodesWithText(STORY2_GENERAL_GUIDANCE, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .map { it.unclippedBounds() }
            .filter { it.top >= titleBottom - 1f && it.bottom <= contentTop + 1f }
    assertEquals("General guidance tag between $title and its content", 1, tags.size)
}
