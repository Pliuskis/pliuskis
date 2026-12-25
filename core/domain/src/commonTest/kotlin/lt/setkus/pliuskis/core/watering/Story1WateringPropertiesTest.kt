package lt.setkus.pliuskis.core.watering

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import lt.setkus.pliuskis.core.carecard.DayRange
import lt.setkus.pliuskis.core.carecard.WaterAdvice

private val FIRST_OF_EACH_MONTH: List<LocalDate> = (1..12).map { month -> date(2026, month, 1) }

private val ORDER_CARDS: List<WaterAdvice> =
    listOf(
        card7to10And14to21(),
        adviceOf(DayRange(1, 60), DayRange(1, 60)),
    )

private fun dateOf(
    advice: WaterAdvice,
    last: LocalDate,
    spot: PlantSpot,
): LocalDate? = nextWatering(advice, last, spot).nextDate()

private fun noLaterThan(
    earlier: LocalDate?,
    later: LocalDate?,
): Boolean = earlier != null && later != null && earlier <= later

private fun forEverySpotAndMonth(block: (WaterAdvice, LocalDate, PlantSpot) -> Unit) {
    ORDER_CARDS.forEach { advice ->
        FIRST_OF_EACH_MONTH.forEach { last ->
            ALL_SPOTS.forEach { spot -> block(advice, last, spot) }
        }
    }
}

class Story1WateringPropertiesTest :
    FunSpec({
        test("testStory1_nextDateStaysInsideRangeForEveryRangeSpotAndMonth") {
            var violations = 0
            var checked = 0
            for (min in 1..60) {
                for (max in min..60) {
                    val advice = adviceOf(DayRange(min, max), DayRange(min, max))
                    for (last in FIRST_OF_EACH_MONTH) {
                        val earliest = last.plusDays(min)
                        val latest = last.plusDays(max)
                        for (spot in ALL_SPOTS) {
                            val next = dateOf(advice, last, spot)
                            checked += 1
                            if (next == null || next < earliest || next > latest) violations += 1
                        }
                    }
                }
            }

            checked shouldBe 1830 * 12 * 192
            violations shouldBe 0
        }

        test("testStory1_containmentUsesSummerRangeInSummerAndWinterRangeInWinter") {
            val advice = adviceOf(DayRange(3, 4), DayRange(40, 50))

            FIRST_OF_EACH_MONTH.forEach { last ->
                val range = if (last.month.number in 4..9) 3..4 else 40..50
                ALL_SPOTS.forEach { spot ->
                    val next = checkNotNull(dateOf(advice, last, spot)) { "no date for $last $spot" }
                    (next >= last.plusDays(range.first) && next <= last.plusDays(range.last)) shouldBe true
                }
            }
        }

        test("testStory1_brighterLightNeverGivesLaterDate") {
            forEverySpotAndMonth { advice, last, spot ->
                val low = dateOf(advice, last, spot.copy(light = PlantLight.LOW))
                val medium = dateOf(advice, last, spot.copy(light = PlantLight.MEDIUM))
                val bright = dateOf(advice, last, spot.copy(light = PlantLight.BRIGHT))

                noLaterThan(bright, medium) shouldBe true
                noLaterThan(medium, low) shouldBe true
            }
        }

        test("testStory1_warmerSpotNeverGivesLaterDate") {
            forEverySpotAndMonth { advice, last, spot ->
                val cool = dateOf(advice, last, spot.copy(warmth = PlantWarmth.COOL))
                val normal = dateOf(advice, last, spot.copy(warmth = PlantWarmth.NORMAL))
                val warm = dateOf(advice, last, spot.copy(warmth = PlantWarmth.WARM))

                noLaterThan(warm, normal) shouldBe true
                noLaterThan(normal, cool) shouldBe true
            }
        }

        test("testStory1_smallerPotNeverGivesLaterDate") {
            forEverySpotAndMonth { advice, last, spot ->
                val large = dateOf(advice, last, spot.copy(potSize = PotSize.LARGE))
                val medium = dateOf(advice, last, spot.copy(potSize = PotSize.MEDIUM))
                val small = dateOf(advice, last, spot.copy(potSize = PotSize.SMALL))

                noLaterThan(small, medium) shouldBe true
                noLaterThan(medium, large) shouldBe true
            }
        }

        test("testStory1_unknownAnswersGiveSameDateAsMiddleAnswers") {
            forEverySpotAndMonth { advice, last, spot ->
                dateOf(advice, last, spot.copy(light = PlantLight.UNKNOWN)) shouldBe
                    dateOf(advice, last, spot.copy(light = PlantLight.MEDIUM))
                dateOf(advice, last, spot.copy(warmth = PlantWarmth.UNKNOWN)) shouldBe
                    dateOf(advice, last, spot.copy(warmth = PlantWarmth.NORMAL))
                dateOf(advice, last, spot.copy(potSize = PotSize.UNKNOWN)) shouldBe
                    dateOf(advice, last, spot.copy(potSize = PotSize.MEDIUM))
            }
        }

        test("testStory1_noDrainageKeepsDateAndWarnsOnlyForNo") {
            forEverySpotAndMonth { advice, last, spot ->
                val withHole = nextWatering(advice, last, spot.copy(drainage = Drainage.YES))
                val withoutHole = nextWatering(advice, last, spot.copy(drainage = Drainage.NO))
                val unknownHole = nextWatering(advice, last, spot.copy(drainage = Drainage.UNKNOWN))

                withoutHole.nextDate() shouldBe withHole.nextDate()
                (withoutHole as NextWatering).warnings shouldBe setOf(WateringWarning.NO_DRAINAGE)
                (withHole as NextWatering).warnings shouldBe emptySet()
                (unknownHole as NextWatering).warnings shouldBe emptySet()
            }
        }
    })
