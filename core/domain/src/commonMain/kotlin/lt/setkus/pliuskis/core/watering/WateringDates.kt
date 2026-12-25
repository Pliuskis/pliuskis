package lt.setkus.pliuskis.core.watering

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import lt.setkus.pliuskis.core.carecard.DayRange
import lt.setkus.pliuskis.core.carecard.WaterAdvice

enum class PlantLight { LOW, MEDIUM, BRIGHT, UNKNOWN }

enum class PlantWarmth { COOL, NORMAL, WARM, UNKNOWN }

enum class PotSize { SMALL, MEDIUM, LARGE, UNKNOWN }

enum class Drainage { YES, NO, UNKNOWN }

data class PlantSpot(
    val light: PlantLight,
    val warmth: PlantWarmth,
    val potSize: PotSize,
    val drainage: Drainage,
)

enum class WateringWarning { NO_DRAINAGE }

sealed interface WateringResult

data class NextWatering(
    val date: LocalDate,
    val checkDepthCm: Int,
    val warnings: Set<WateringWarning>,
) : WateringResult

object NoSourcedRange : WateringResult

private const val DEFAULT_CHECK_DEPTH_CM = 3
private const val APRIL_INDEX = 3
private const val SEPTEMBER_INDEX = 8
private const val MIDDLE_STEP = 1
private const val MAX_DRYNESS_STEPS = 6

fun nextWatering(
    water: WaterAdvice?,
    lastWatered: LocalDate,
    spot: PlantSpot,
): WateringResult {
    val range = water?.days?.let { days -> if (lastWatered.isSummer()) days.summer else days.winter }
    val result =
        if (water != null && range != null && range.isValid()) {
            NextWatering(
                date = lastWatered + DatePeriod(days = intervalIn(range, spot)),
                checkDepthCm = water.checkDepthCm?.takeIf { it >= 1 } ?: DEFAULT_CHECK_DEPTH_CM,
                warnings = if (spot.drainage == Drainage.NO) setOf(WateringWarning.NO_DRAINAGE) else emptySet(),
            )
        } else {
            NoSourcedRange
        }
    return result
}

private fun LocalDate.isSummer(): Boolean = month.ordinal in APRIL_INDEX..SEPTEMBER_INDEX

private fun DayRange.isValid(): Boolean = min >= 1 && max >= min

private fun intervalIn(
    range: DayRange,
    spot: PlantSpot,
): Int {
    val wetSteps = lightSteps(spot.light) + warmthSteps(spot.warmth) + potSteps(spot.potSize)
    return range.min + ((range.max - range.min) * wetSteps + MAX_DRYNESS_STEPS / 2) / MAX_DRYNESS_STEPS
}

private fun lightSteps(light: PlantLight): Int =
    when (light) {
        PlantLight.BRIGHT -> 0
        PlantLight.LOW -> 2
        PlantLight.MEDIUM, PlantLight.UNKNOWN -> MIDDLE_STEP
    }

private fun warmthSteps(warmth: PlantWarmth): Int =
    when (warmth) {
        PlantWarmth.WARM -> 0
        PlantWarmth.COOL -> 2
        PlantWarmth.NORMAL, PlantWarmth.UNKNOWN -> MIDDLE_STEP
    }

private fun potSteps(potSize: PotSize): Int =
    when (potSize) {
        PotSize.SMALL -> 0
        PotSize.LARGE -> 2
        PotSize.MEDIUM, PotSize.UNKNOWN -> MIDDLE_STEP
    }
