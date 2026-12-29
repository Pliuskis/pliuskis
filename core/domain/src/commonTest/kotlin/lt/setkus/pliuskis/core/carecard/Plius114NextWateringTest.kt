package lt.setkus.pliuskis.core.carecard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.comparables.shouldBeLessThanOrEqualTo
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.datetime.LocalDate

private val SUMMER = DayRange(min = 7, max = 10)
private val WINTER = DayRange(min = 14, max = 21)

private fun advice(
    summer: DayRange = SUMMER,
    winter: DayRange = WINTER,
    checkDepthCm: Int? = 3,
) = WaterAdvice(text = "Water", checkDepthCm = checkDepthCm, days = WaterDays(summer = summer, winter = winter))

private fun spot(
    light: PlantLight = PlantLight.LOW,
    warmth: PlantWarmth = PlantWarmth.COOL,
    potSize: PotSize = PotSize.LARGE,
    hasDrainageHole: Boolean = true,
) = PlantSpot(light = light, warmth = warmth, potSize = potSize, hasDrainageHole = hasDrainageHole)

private fun scheduled(
    advice: WaterAdvice?,
    spot: PlantSpot,
    lastWatered: LocalDate,
): NextWatering.Scheduled {
    val result = calculateNextWatering(advice, spot, lastWatered)
    result.shouldBeInstanceOf<NextWatering.Scheduled>()
    return result
}

private val allSpots =
    PlantLight.entries.flatMap { light ->
        PlantWarmth.entries.flatMap { warmth ->
            PotSize.entries.flatMap { pot ->
                listOf(true, false).map { drainage -> spot(light, warmth, pot, drainage) }
            }
        }
    }

private val summerDate = LocalDate(2026, 6, 1)
private val winterDate = LocalDate(2026, 12, 1)

class Plius114NextWateringTest :
    FunSpec({
        test("coolest dimmest largest pot waters at the longest summer interval") {
            val result = scheduled(advice(), spot(), LocalDate(2026, 6, 1))

            result.intervalDays shouldBe 10
            result.nextDate shouldBe LocalDate(2026, 6, 11)
            result.drainageWarning shouldBe false
        }

        test("brightest warmest smallest pot waters at the shortest summer interval") {
            val result =
                scheduled(
                    advice(),
                    spot(PlantLight.BRIGHT, PlantWarmth.WARM, PotSize.SMALL),
                    LocalDate(2026, 6, 1),
                )

            result.intervalDays shouldBe 7
            result.nextDate shouldBe LocalDate(2026, 6, 8)
        }

        test("middle spot gives nine days and bright warm large gives eight") {
            val middle =
                scheduled(
                    advice(),
                    spot(PlantLight.MEDIUM, PlantWarmth.NORMAL, PotSize.MEDIUM),
                    LocalDate(2026, 6, 1),
                )
            val bright =
                scheduled(
                    advice(),
                    spot(PlantLight.BRIGHT, PlantWarmth.WARM, PotSize.LARGE),
                    LocalDate(2026, 6, 1),
                )

            middle.intervalDays shouldBe 9
            middle.nextDate shouldBe LocalDate(2026, 6, 10)
            bright.intervalDays shouldBe 8
        }

        test("a December date uses the winter range") {
            val result = scheduled(advice(), spot(), LocalDate(2026, 12, 1))

            result.intervalDays shouldBe 21
            result.nextDate shouldBe LocalDate(2026, 12, 22)
        }

        test("30 September uses summer and 1 October uses winter") {
            scheduled(advice(), spot(), LocalDate(2026, 9, 30)).intervalDays shouldBe 10
            scheduled(advice(), spot(), LocalDate(2026, 10, 1)).intervalDays shouldBe 21
        }

        test("March uses winter and April uses summer") {
            scheduled(advice(), spot(), LocalDate(2026, 3, 31)).intervalDays shouldBe 21
            scheduled(advice(), spot(), LocalDate(2026, 4, 1)).intervalDays shouldBe 10
        }

        test("interval stays within the range for every combination") {
            val ranges = listOf(DayRange(7, 10), DayRange(14, 21), DayRange(5, 5))
            for (range in ranges) {
                for (spot in allSpots) {
                    for (date in listOf(summerDate, winterDate)) {
                        val result = scheduled(advice(summer = range, winter = range), spot, date)

                        result.intervalDays shouldBeGreaterThanOrEqualTo range.min
                        result.intervalDays shouldBeLessThanOrEqualTo range.max
                    }
                }
            }
        }

        test("drier light never lengthens the interval") {
            val ordered = listOf(PlantLight.LOW, PlantLight.MEDIUM, PlantLight.BRIGHT)
            for (warmth in PlantWarmth.entries) {
                for (pot in PotSize.entries) {
                    for (drainage in listOf(true, false)) {
                        for (date in listOf(summerDate, winterDate)) {
                            val intervals =
                                ordered.map {
                                    scheduled(advice(), spot(it, warmth, pot, drainage), date).intervalDays
                                }
                            intervals shouldContainExactly intervals.sortedDescending()
                        }
                    }
                }
            }
        }

        test("warmer spot never lengthens the interval") {
            val ordered = listOf(PlantWarmth.COOL, PlantWarmth.NORMAL, PlantWarmth.WARM)
            for (light in PlantLight.entries) {
                for (pot in PotSize.entries) {
                    for (drainage in listOf(true, false)) {
                        for (date in listOf(summerDate, winterDate)) {
                            val intervals =
                                ordered.map {
                                    scheduled(advice(), spot(light, it, pot, drainage), date).intervalDays
                                }
                            intervals shouldContainExactly intervals.sortedDescending()
                        }
                    }
                }
            }
        }

        test("smaller pot never lengthens the interval") {
            val ordered = listOf(PotSize.LARGE, PotSize.MEDIUM, PotSize.SMALL)
            for (light in PlantLight.entries) {
                for (warmth in PlantWarmth.entries) {
                    for (drainage in listOf(true, false)) {
                        for (date in listOf(summerDate, winterDate)) {
                            val intervals =
                                ordered.map {
                                    scheduled(advice(), spot(light, warmth, it, drainage), date).intervalDays
                                }
                            intervals shouldContainExactly intervals.sortedDescending()
                        }
                    }
                }
            }
        }

        test("no drainage hole keeps the interval and date and only sets the warning") {
            for (light in PlantLight.entries) {
                for (warmth in PlantWarmth.entries) {
                    for (pot in PotSize.entries) {
                        for (date in listOf(summerDate, winterDate)) {
                            val withHole = scheduled(advice(), spot(light, warmth, pot, true), date)
                            val withoutHole = scheduled(advice(), spot(light, warmth, pot, false), date)

                            withoutHole.intervalDays shouldBe withHole.intervalDays
                            withoutHole.nextDate shouldBe withHole.nextDate
                            withoutHole.drainageWarning shouldBe true
                            withHole.drainageWarning shouldBe false
                        }
                    }
                }
            }
        }

        test("check depth is taken from the card") {
            scheduled(advice(checkDepthCm = 3), spot(), summerDate).checkDepthCm shouldBe 3
            scheduled(advice(checkDepthCm = 5), spot(), summerDate).checkDepthCm shouldBe 5
        }

        test("check depth falls back to three when missing or zero") {
            scheduled(advice(checkDepthCm = null), spot(), summerDate).checkDepthCm shouldBe 3
            scheduled(advice(checkDepthCm = 0), spot(), summerDate).checkDepthCm shouldBe 3
        }

        test("no water advice gives no sourced range") {
            calculateNextWatering(null, spot(), summerDate) shouldBe NextWatering.NoSourcedRange
        }

        test("water advice without days gives no sourced range") {
            val noDays = WaterAdvice(text = "Water", checkDepthCm = 3, days = null)

            calculateNextWatering(noDays, spot(), summerDate) shouldBe NextWatering.NoSourcedRange
        }
    })
