package lt.setkus.pliuskis.core.carecard

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.plus

enum class PlantLight(
    internal val dryness: Int,
) {
    LOW(0),

    MEDIUM(1),

    BRIGHT(2),
}

enum class PlantWarmth(
    internal val dryness: Int,
) {
    COOL(0),

    NORMAL(1),

    WARM(2),
}

enum class PotSize(
    internal val dryness: Int,
) {
    LARGE(0),

    MEDIUM(1),

    SMALL(2),
}

data class PlantSpot(
    val light: PlantLight,
    val warmth: PlantWarmth,
    val potSize: PotSize,
    val hasDrainageHole: Boolean,
)

sealed interface NextWatering {
    data class Scheduled(
        val nextDate: LocalDate,
        val intervalDays: Int,
        val checkDepthCm: Int,
        val drainageWarning: Boolean,
    ) : NextWatering

    data object NoSourcedRange : NextWatering
}

private const val MAX_DRYNESS_POINTS = 6
private const val DEFAULT_CHECK_DEPTH_CM = 3

fun calculateNextWatering(
    advice: WaterAdvice?,
    spot: PlantSpot,
    lastWatered: LocalDate,
): NextWatering {
    val days = advice?.days
    return if (advice == null || days == null) {
        NextWatering.NoSourcedRange
    } else {
        val isSummer = lastWatered.month in Month.APRIL..Month.SEPTEMBER
        val range = if (isSummer) days.summer else days.winter
        val points = spot.light.dryness + spot.warmth.dryness + spot.potSize.dryness
        val intervalDays = range.max - (range.max - range.min) * points / MAX_DRYNESS_POINTS
        NextWatering.Scheduled(
            nextDate = lastWatered.plus(intervalDays, DateTimeUnit.DAY),
            intervalDays = intervalDays,
            checkDepthCm = advice.checkDepthCm?.takeIf { it >= 1 } ?: DEFAULT_CHECK_DEPTH_CM,
            drainageWarning = !spot.hasDrainageHole,
        )
    }
}
