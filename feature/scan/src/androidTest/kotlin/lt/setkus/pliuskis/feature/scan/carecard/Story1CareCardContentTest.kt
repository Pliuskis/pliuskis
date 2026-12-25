package lt.setkus.pliuskis.feature.scan.carecard

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import lt.setkus.pliuskis.core.carecard.DayRange
import lt.setkus.pliuskis.core.carecard.EaseLevel
import lt.setkus.pliuskis.core.carecard.SafetyLevel
import lt.setkus.pliuskis.core.carecard.SafetyLevel.SAFE
import lt.setkus.pliuskis.core.carecard.SafetyLevel.TOXIC
import lt.setkus.pliuskis.core.carecard.SafetyLevel.UNKNOWN
import lt.setkus.pliuskis.core.carecard.SafetyScope
import lt.setkus.pliuskis.core.carecard.WaterAdvice
import lt.setkus.pliuskis.core.carecard.WaterDays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story1CareCardContentTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val genusSentence = "Known for its genus, not for this exact plant."
    private val reach = "Keep it out of their reach."
    private val generalWater = "Feel the soil before you water. If the top still feels wet, wait a few days."
    private val generalPlacement = "Keep it near a window, away from strong midday sun, heaters and cold draughts."
    private val generalGuidance = "General guidance"
    private val noDescription = "We don't have a description of this plant yet."
    private val noEase = "We can't say yet how easy this plant is."
    private val generalNoticeBody =
        "We don't have sourced advice for this plant yet. " +
            "These tips are for houseplants in general, so check your plant more often at first."
    private val genusNoticeBody =
        "We don't have advice for this exact plant yet. " +
            "This is advice for its genus, so check your plant more often at first."

    private fun safetyLines(
        cats: SafetyLevel,
        dogs: SafetyLevel,
        children: SafetyLevel,
        scope: SafetyScope,
    ) {
        composeTestRule.showCareCard(Story1CareCardFixtures.monstera.withSafety(cats, dogs, children, scope))
    }

    private fun assertSafetyTile(vararg lines: String) {
        assertEquals(listOf("Pets and children") + lines.toList(), composeTestRule.tile("Pets and children").texts())
    }

    @Test
    fun testStory1_monsteraShowsNamesAndTilesInOrder() {
        composeTestRule.showCareCard(Story1CareCardFixtures.monstera)

        assertEquals(
            listOf("What it is", "A climbing plant with split leaves."),
            composeTestRule.tile("What it is").texts(),
        )
        assertEquals(
            listOf("Where to put it", "Bright light, no midday sun."),
            composeTestRule.tile("Where to put it").texts(),
        )
        assertEquals(
            listOf("How easy it is", "Easy", "Forgives a missed watering."),
            composeTestRule.tile("How easy it is").texts(),
        )
        val tops =
            listOf(
                composeTestRule.heading("Monstera").bounds().top,
                composeTestRule.firstText("Monstera deliciosa").bounds().top,
                composeTestRule.tile("Pets and children").bounds().top,
                composeTestRule.tile("What it is").bounds().top,
                composeTestRule.tile("Water").bounds().top,
                composeTestRule.tile("Where to put it").bounds().top,
                composeTestRule.tile("How easy it is").bounds().top,
            )
        assertEquals(tops.sorted(), tops)
        assertEquals(tops.size, tops.toSet().size)
    }

    @Test
    fun testStory1_targetWithoutCommonNameUsesLatinNameAsHeadingOnce() {
        composeTestRule.showCareCard(Story1CareCardFixtures.monstera.withoutCommonName())

        composeTestRule.heading("Monstera deliciosa").assertExists()
        composeTestRule.onAllNodesWithText("Monstera deliciosa", useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun testStory1_safetyToxicToxicUnknown() {
        safetyLines(TOXIC, TOXIC, UNKNOWN, SafetyScope.SPECIES)

        assertSafetyTile("Toxic to cats and dogs", reach, "Unknown for children, treat as toxic.")
    }

    @Test
    fun testStory1_safetyToxicSafeUnknown() {
        safetyLines(TOXIC, SAFE, UNKNOWN, SafetyScope.NONE)

        assertSafetyTile("Toxic to cats", reach, "Safe for dogs. Unknown for children, treat as toxic.")
    }

    @Test
    fun testStory1_safetyAllToxic() {
        safetyLines(TOXIC, TOXIC, TOXIC, SafetyScope.SPECIES)

        assertSafetyTile("Toxic to cats, dogs and children", reach)
    }

    @Test
    fun testStory1_safetyAllUnknown() {
        safetyLines(UNKNOWN, UNKNOWN, UNKNOWN, SafetyScope.NONE)

        assertSafetyTile("Unknown, treat as toxic", "Not known for cats, dogs and children. $reach")
    }

    @Test
    fun testStory1_safetyCatsSafeOthersUnknown() {
        safetyLines(SAFE, UNKNOWN, UNKNOWN, SafetyScope.SPECIES)

        assertSafetyTile("Unknown, treat as toxic", "Not known for dogs and children. $reach", "Safe for cats.")
    }

    @Test
    fun testStory1_safetyPetsSafeChildrenUnknown() {
        safetyLines(SAFE, SAFE, UNKNOWN, SafetyScope.NONE)

        assertSafetyTile("Safe for cats and dogs", "Not known for children, keep it out of their reach.")
    }

    @Test
    fun testStory1_safetyAllSafeHasNoActionAndNoDetail() {
        safetyLines(SAFE, SAFE, SAFE, SafetyScope.SPECIES)

        assertSafetyTile("Safe for cats, dogs and children")
    }

    @Test
    fun testStory1_genusScopeAddsSentenceToDetail() {
        safetyLines(TOXIC, TOXIC, UNKNOWN, SafetyScope.GENUS)
        assertSafetyTile(
            "Toxic to cats and dogs",
            reach,
            "Unknown for children, treat as toxic. $genusSentence",
        )
    }

    @Test
    fun testStory1_genusScopeSafeForPetsShowsOnlyGenusSentence() {
        composeTestRule.showCareCard(Story1CareCardFixtures.calathea)

        assertSafetyTile(
            "Safe for cats and dogs",
            "Not known for children, keep it out of their reach.",
            genusSentence,
        )
    }

    @Test
    fun testStory1_genusScopeAllSafeAndPartlyKnown() {
        safetyLines(SAFE, SAFE, SAFE, SafetyScope.GENUS)
        assertSafetyTile("Safe for cats, dogs and children", genusSentence)
    }

    @Test
    fun testStory1_genusScopeWithCatsSafeJoinsSentencesWithSpace() {
        safetyLines(SAFE, UNKNOWN, UNKNOWN, SafetyScope.GENUS)
        assertSafetyTile(
            "Unknown, treat as toxic",
            "Not known for dogs and children. $reach",
            "Safe for cats. $genusSentence",
        )
    }

    @Test
    fun testStory1_genusScopeAllUnknownHasNoGenusSentence() {
        safetyLines(UNKNOWN, UNKNOWN, UNKNOWN, SafetyScope.GENUS)

        assertSafetyTile("Unknown, treat as toxic", "Not known for cats, dogs and children. $reach")
        composeTestRule.onNodeWithText(genusSentence, substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun testStory1_speciesAndNoneScopeHaveNoGenusSentence() {
        safetyLines(TOXIC, TOXIC, UNKNOWN, SafetyScope.SPECIES)
        composeTestRule.onNodeWithText(genusSentence, substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun testStory1_waterShowsAdviceDepthAndDays() {
        composeTestRule.showCareCard(Story1CareCardFixtures.monstera)

        assertEquals(
            listOf(
                "Water",
                "Water when the top 3 cm of soil is dry.",
                "To check, feel the soil 3 cm down.",
                "About every 7 to 10 days in summer, every 14 to 21 days in winter.",
            ),
            composeTestRule.tile("Water").texts(),
        )
    }

    private fun showWater(
        depth: Int?,
        days: WaterDays?,
    ) {
        composeTestRule.showCareCard(
            Story1CareCardFixtures.monstera.withWater(WaterAdvice("Water when dry.", depth, days)),
        )
    }

    @Test
    fun testStory1_waterWithoutDepthHasNoCheckLine() {
        showWater(null, WaterDays(DayRange(7, 10), DayRange(14, 21)))

        assertEquals(
            listOf(
                "Water",
                "Water when dry.",
                "About every 7 to 10 days in summer, every 14 to 21 days in winter.",
            ),
            composeTestRule.tile("Water").texts(),
        )
    }

    @Test
    fun testStory1_waterWithoutDaysHasNoAboutEveryLine() {
        showWater(3, null)

        assertEquals(
            listOf("Water", "Water when dry.", "To check, feel the soil 3 cm down."),
            composeTestRule.tile("Water").texts(),
        )
    }

    @Test
    fun testStory1_waterWithoutDepthAndDaysShowsOnlyAdvice() {
        showWater(null, null)

        assertEquals(listOf("Water", "Water when dry."), composeTestRule.tile("Water").texts())
    }

    @Test
    fun testStory1_waterEqualSeasonsSaysAllYear() {
        showWater(null, WaterDays(DayRange(7, 10), DayRange(7, 10)))

        assertEquals(
            listOf("Water", "Water when dry.", "About every 7 to 10 days, all year."),
            composeTestRule.tile("Water").texts(),
        )
    }

    @Test
    fun testStory1_waterSingleDayCountsUsePlainDays() {
        showWater(null, WaterDays(DayRange(7, 7), DayRange(14, 14)))

        assertEquals(
            listOf("Water", "Water when dry.", "About every 7 days in summer, every 14 days in winter."),
            composeTestRule.tile("Water").texts(),
        )
    }

    private fun assertNoAboutEveryLine(days: WaterDays) {
        showWater(null, days)

        assertEquals(listOf("Water", "Water when dry."), composeTestRule.tile("Water").texts())
    }

    @Test
    fun testStory1_waterSummerMinZeroGivesNoAboutEveryLine() {
        assertNoAboutEveryLine(WaterDays(DayRange(0, 5), DayRange(14, 21)))
    }

    @Test
    fun testStory1_waterWinterMinZeroGivesNoAboutEveryLine() {
        assertNoAboutEveryLine(WaterDays(DayRange(7, 10), DayRange(0, 0)))
    }

    @Test
    fun testStory1_waterSummerMaxBelowMinGivesNoAboutEveryLine() {
        assertNoAboutEveryLine(WaterDays(DayRange(7, 5), DayRange(14, 21)))
    }

    @Test
    fun testStory1_waterWinterMaxBelowMinGivesNoAboutEveryLine() {
        assertNoAboutEveryLine(WaterDays(DayRange(7, 10), DayRange(21, 14)))
    }

    private fun assertEase(
        level: EaseLevel,
        word: String,
    ) {
        composeTestRule.showCareCard(Story1CareCardFixtures.monstera.withEase(level))

        assertEquals(
            listOf("How easy it is", word, "Forgives a missed watering."),
            composeTestRule.tile("How easy it is").texts(),
        )
    }

    @Test
    fun testStory1_easeEasyShowsEasy() {
        assertEase(EaseLevel.EASY, "Easy")
    }

    @Test
    fun testStory1_easeModerateShowsMedium() {
        assertEase(EaseLevel.MODERATE, "Medium")
    }

    @Test
    fun testStory1_easeDemandingShowsDemanding() {
        assertEase(EaseLevel.DEMANDING, "Demanding")
    }

    @Test
    fun testStory1_hydrangeaShowsReplacementTextsAndTagsOnlyWhereSpecified() {
        composeTestRule.showCareCard(Story1CareCardFixtures.hydrangea)

        assertEquals(listOf("What it is", noDescription), composeTestRule.tile("What it is").texts())
        assertEquals(listOf("How easy it is", noEase), composeTestRule.tile("How easy it is").texts())
        val water = composeTestRule.tile("Water").texts()
        val placement = composeTestRule.tile("Where to put it").texts()
        assertEquals("Water", water.first())
        assertEquals(setOf("Water", generalWater, generalGuidance), water.toSet())
        assertEquals("Where to put it", placement.first())
        assertEquals(setOf("Where to put it", generalPlacement, generalGuidance), placement.toSet())
    }

    @Test
    fun testStory1_onlyMissingPlacementGetsReplacementAndTag() {
        composeTestRule.showCareCard(Story1CareCardFixtures.monstera.withoutPlacement())

        val placement = composeTestRule.tile("Where to put it").texts()
        assertEquals(setOf("Where to put it", generalPlacement, generalGuidance), placement.toSet())
        assertTrue(composeTestRule.tile("Water").texts().none { it == generalGuidance })
        assertTrue(composeTestRule.tile("What it is").texts().none { it == generalGuidance })
        assertTrue(composeTestRule.tile("How easy it is").texts().none { it == generalGuidance })
        composeTestRule.onNodeWithText(generalWater, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun testStory1_generalCardShowsNoticeAndChipBetweenSafetyAndTiles() {
        composeTestRule.showCareCard(Story1CareCardFixtures.hydrangea)

        assertEquals(listOf(generalGuidance, generalNoticeBody), composeTestRule.tile(generalNoticeBody).texts())
        val safetyTop = composeTestRule.tile("Pets and children").bounds().top
        val firstTileTop = composeTestRule.tile("What it is").bounds().top
        val noticeTop = composeTestRule.tile(generalNoticeBody).bounds().top
        val chipTop = composeTestRule.tile("Basic care only").bounds().top
        assertTrue(safetyTop < chipTop && chipTop < firstTileTop)
        assertTrue(safetyTop < noticeTop && noticeTop < firstTileTop)
    }

    @Test
    fun testStory1_genusCardNoticeNamesTheCardLatinName() {
        composeTestRule.showCareCard(Story1CareCardFixtures.calathea)

        assertEquals(
            listOf("Advice for Goeppertia plants", genusNoticeBody),
            composeTestRule.tile(genusNoticeBody).texts(),
        )
        val safetyTop = composeTestRule.tile("Pets and children").bounds().top
        val noticeTop = composeTestRule.tile(genusNoticeBody).bounds().top
        val firstTileTop = composeTestRule.tile("What it is").bounds().top
        assertTrue(safetyTop < noticeTop && noticeTop < firstTileTop)
        composeTestRule.onNodeWithText("Basic care only").assertDoesNotExist()
    }

    @Test
    fun testStory1_genusCardWithoutLatinNameUsesGenericNoticeTitle() {
        composeTestRule.showCareCard(Story1CareCardFixtures.calathea.withLatinName(null))

        assertEquals(
            listOf("Advice for this plant's genus", genusNoticeBody),
            composeTestRule.tile(genusNoticeBody).texts(),
        )
    }

    @Test
    fun testStory1_speciesCardHasNoNoticeAndNoChip() {
        composeTestRule.showCareCard(Story1CareCardFixtures.monstera)

        composeTestRule.onNodeWithText(generalNoticeBody).assertDoesNotExist()
        composeTestRule.onNodeWithText(genusNoticeBody).assertDoesNotExist()
        composeTestRule.onNodeWithText("Basic care only").assertDoesNotExist()
    }
}
