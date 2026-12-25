package lt.setkus.pliuskis.core.watering

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.datetime.LocalDate
import lt.setkus.pliuskis.core.carecard.DayRange
import lt.setkus.pliuskis.core.carecard.WaterAdvice

private fun expectDate(
    result: WateringResult,
    expected: LocalDate,
) {
    result.shouldBeInstanceOf<NextWatering>().date shouldBe expected
}

class Story1WateringDatesTest :
    FunSpec({
        test("testStory1_summerDriestSpotGivesSummerMinWithCheckDepthAndNoWarning") {
            val result = nextWatering(card7to10And14to21(), date(2026, 7, 1), DRIEST_SPOT)

            result shouldBe NextWatering(date(2026, 7, 8), checkDepthCm = 3, warnings = emptySet())
        }

        test("testStory1_summerWettestSpotGivesSummerMax") {
            expectDate(nextWatering(card7to10And14to21(), date(2026, 7, 1), WETTEST_SPOT), date(2026, 7, 11))
        }

        test("testStory1_winterDriestSpotGivesWinterMin") {
            expectDate(nextWatering(card7to10And14to21(), date(2026, 1, 10), DRIEST_SPOT), date(2026, 1, 24))
        }

        test("testStory1_winterWettestSpotGivesWinterMax") {
            expectDate(nextWatering(card7to10And14to21(), date(2026, 1, 10), WETTEST_SPOT), date(2026, 1, 31))
        }

        test("testStory1_march31IsWinter") {
            expectDate(nextWatering(card7to10And14to21(), date(2026, 3, 31), WETTEST_SPOT), date(2026, 4, 21))
        }

        test("testStory1_april1IsSummer") {
            expectDate(nextWatering(card7to10And14to21(), date(2026, 4, 1), WETTEST_SPOT), date(2026, 4, 11))
        }

        test("testStory1_september30IsSummer") {
            expectDate(nextWatering(card7to10And14to21(), date(2026, 9, 30), WETTEST_SPOT), date(2026, 10, 10))
        }

        test("testStory1_october1IsWinter") {
            expectDate(nextWatering(card7to10And14to21(), date(2026, 10, 1), WETTEST_SPOT), date(2026, 10, 22))
        }

        listOf(5 to 5, 3 to 3, null to 3, 0 to 3, -2 to 3).forEach { (given, expected) ->
            test("testStory1_checkDepth${given}Gives$expected") {
                val advice = adviceOf(DayRange(7, 10), DayRange(14, 21), checkDepthCm = given)

                val result = nextWatering(advice, date(2026, 7, 1), spotOf())

                result.shouldBeInstanceOf<NextWatering>().checkDepthCm shouldBe expected
            }
        }

        test("testStory1_everyResultWithDateHasCheckDepthOfAtLeastOne") {
            listOf(null, 0, -2, 1, 5).forEach { depth ->
                ALL_SPOTS.forEach { spot ->
                    val advice = adviceOf(DayRange(7, 10), DayRange(14, 21), checkDepthCm = depth)
                    val result = nextWatering(advice, date(2026, 7, 1), spot)

                    (result.shouldBeInstanceOf<NextWatering>().checkDepthCm >= 1) shouldBe true
                }
            }
        }

        test("testStory1_noWaterAdviceGivesNoSourcedRange") {
            nextWatering(null, date(2026, 7, 1), spotOf()) shouldBe NoSourcedRange
        }

        test("testStory1_noDaysGivesNoSourcedRange") {
            val advice = WaterAdvice(text = "Water often.", checkDepthCm = 3, days = null)

            nextWatering(advice, date(2026, 7, 1), spotOf()) shouldBe NoSourcedRange
        }

        test("testStory1_summerRangeWithMinZeroGivesNoSourcedRangeInSummer") {
            val advice = adviceOf(DayRange(0, 10), DayRange(14, 21))

            nextWatering(advice, date(2026, 7, 1), spotOf()) shouldBe NoSourcedRange
        }

        test("testStory1_summerRangeWithMaxBelowMinGivesNoSourcedRangeInSummer") {
            val advice = adviceOf(DayRange(10, 7), DayRange(14, 21))

            nextWatering(advice, date(2026, 7, 1), spotOf()) shouldBe NoSourcedRange
        }

        test("testStory1_winterRangeWithMinZeroGivesNoSourcedRangeInWinter") {
            val advice = adviceOf(DayRange(7, 10), DayRange(0, 5))

            nextWatering(advice, date(2026, 1, 10), spotOf()) shouldBe NoSourcedRange
        }

        test("testStory1_winterRangeWithMaxBelowMinGivesNoSourcedRangeInWinter") {
            val advice = adviceOf(DayRange(7, 10), DayRange(21, 14))

            nextWatering(advice, date(2026, 1, 10), spotOf()) shouldBe NoSourcedRange
        }

        test("testStory1_validSummerStillGivesDateWhenWinterIsInvalid") {
            val advice = adviceOf(DayRange(7, 10), DayRange(0, 5))

            expectDate(nextWatering(advice, date(2026, 7, 1), WETTEST_SPOT), date(2026, 7, 11))
            nextWatering(advice, date(2026, 1, 10), WETTEST_SPOT) shouldBe NoSourcedRange
        }

        test("testStory1_winterRangeOfOneValueCrossesYearEnd") {
            val advice = adviceOf(DayRange(7, 10), DayRange(14, 14))

            expectDate(nextWatering(advice, date(2026, 12, 28), spotOf()), date(2027, 1, 11))
        }

        test("testStory1_summerRangeOfOneValueGivesExactlyThatIntervalForEverySpot") {
            val advice = adviceOf(DayRange(5, 5), DayRange(14, 21))
            val last = date(2026, 7, 1)

            ALL_SPOTS.forEach { spot ->
                expectDate(nextWatering(advice, last, spot), last.plusDays(5))
            }
        }
    })
