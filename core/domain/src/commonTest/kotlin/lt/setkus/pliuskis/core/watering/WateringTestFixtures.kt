package lt.setkus.pliuskis.core.watering

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import lt.setkus.pliuskis.core.carecard.DayRange
import lt.setkus.pliuskis.core.carecard.WaterAdvice
import lt.setkus.pliuskis.core.carecard.WaterDays

internal val ALL_SPOTS: List<PlantSpot> =
    PlantLight.entries.flatMap { light ->
        PlantWarmth.entries.flatMap { warmth ->
            PotSize.entries.flatMap { pot ->
                Drainage.entries.map { drainage -> PlantSpot(light, warmth, pot, drainage) }
            }
        }
    }

internal fun adviceOf(
    summer: DayRange,
    winter: DayRange,
    checkDepthCm: Int? = 3,
): WaterAdvice =
    WaterAdvice(
        text = "Water when the top soil is dry.",
        checkDepthCm = checkDepthCm,
        days = WaterDays(summer = summer, winter = winter),
    )

internal fun card7to10And14to21(): WaterAdvice = adviceOf(DayRange(7, 10), DayRange(14, 21))

internal fun spotOf(
    light: PlantLight = PlantLight.MEDIUM,
    warmth: PlantWarmth = PlantWarmth.NORMAL,
    potSize: PotSize = PotSize.MEDIUM,
    drainage: Drainage = Drainage.YES,
): PlantSpot = PlantSpot(light, warmth, potSize, drainage)

internal val DRIEST_SPOT = spotOf(PlantLight.BRIGHT, PlantWarmth.WARM, PotSize.SMALL)

internal val WETTEST_SPOT = spotOf(PlantLight.LOW, PlantWarmth.COOL, PotSize.LARGE)

internal fun date(
    year: Int,
    month: Int,
    day: Int,
): LocalDate = LocalDate(year, month, day)

internal fun LocalDate.plusDays(days: Int): LocalDate = this + DatePeriod(days = days)

internal fun WateringResult.nextDate(): LocalDate? = (this as? NextWatering)?.date
