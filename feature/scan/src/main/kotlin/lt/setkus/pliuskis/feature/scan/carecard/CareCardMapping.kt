package lt.setkus.pliuskis.feature.scan.carecard

import lt.setkus.pliuskis.core.carecard.CareAdvice
import lt.setkus.pliuskis.core.carecard.CareCard
import lt.setkus.pliuskis.core.carecard.CareSafety
import lt.setkus.pliuskis.core.carecard.DayRange
import lt.setkus.pliuskis.core.carecard.SafetyLevel
import lt.setkus.pliuskis.core.carecard.SafetyScope
import lt.setkus.pliuskis.core.carecard.SafetySummary
import lt.setkus.pliuskis.core.carecard.WaterDays
import lt.setkus.pliuskis.feature.scan.R

internal enum class SafetyGroup { CATS, DOGS, CHILDREN }

internal enum class SafetyLook { WARNING, POSITIVE, NEUTRAL }

internal data class SafetyTileModel(
    val look: SafetyLook,
    val summary: SafetySummary,
    val toxic: List<SafetyGroup>,
    val unknown: List<SafetyGroup>,
    val safe: List<SafetyGroup>,
    val showSafeDetail: Boolean,
    val showUnknownDetail: Boolean,
    val showGenusDetail: Boolean,
)

private const val MAX_PARTIAL_GROUPS = 2

internal fun safetyTileModel(safety: CareSafety): SafetyTileModel {
    val levels =
        listOf(
            SafetyGroup.CATS to safety.cats,
            SafetyGroup.DOGS to safety.dogs,
            SafetyGroup.CHILDREN to safety.children,
        )

    fun groupsWith(level: SafetyLevel) = levels.filter { it.second == level }.map { it.first }
    val toxic = groupsWith(SafetyLevel.TOXIC)
    val unknown = groupsWith(SafetyLevel.UNKNOWN)
    val safe = groupsWith(SafetyLevel.SAFE)
    val summary = safety.summary
    val look =
        when (summary) {
            SafetySummary.TOXIC, SafetySummary.UNKNOWN -> SafetyLook.WARNING
            SafetySummary.SAFE -> SafetyLook.POSITIVE
            SafetySummary.SAFE_FOR_PETS -> SafetyLook.NEUTRAL
        }
    val showSafe =
        summary in listOf(SafetySummary.TOXIC, SafetySummary.UNKNOWN) &&
            safe.size in 1..MAX_PARTIAL_GROUPS
    val showUnknown = summary == SafetySummary.TOXIC && unknown.size in 1..MAX_PARTIAL_GROUPS
    val showGenus = safety.appliesTo == SafetyScope.GENUS && unknown.size < levels.size
    return SafetyTileModel(look, summary, toxic, unknown, safe, showSafe, showUnknown, showGenus)
}

internal sealed interface AdviceNotice {
    data class ForGenus(
        val latinName: String?,
    ) : AdviceNotice

    data object General : AdviceNotice
}

internal fun adviceNotice(
    advice: CareAdvice,
    latinName: String?,
): AdviceNotice? =
    when (advice) {
        CareAdvice.SPECIES -> null
        CareAdvice.GENUS -> AdviceNotice.ForGenus(latinName)
        CareAdvice.GENERAL -> AdviceNotice.General
    }

internal sealed interface DaysLine {
    data class Seasonal(
        val summer: DayRange,
        val winter: DayRange,
    ) : DaysLine

    data class AllYear(
        val range: DayRange,
    ) : DaysLine
}

internal fun daysLine(days: WaterDays?): DaysLine? {
    val valid = days != null && days.summer.isValid() && days.winter.isValid()
    return when {
        !valid || days == null -> null
        days.summer == days.winter -> DaysLine.AllYear(days.summer)
        else -> DaysLine.Seasonal(days.summer, days.winter)
    }
}

private fun DayRange.isValid(): Boolean = min >= 1 && max >= min

internal fun checkDepthShown(depthCm: Int?): Int? = depthCm?.takeIf { it >= 1 }

internal data class SourceRowModel(
    val texts: List<String>,
    val url: String?,
)

internal data class SourcesModel(
    val careLine: Int?,
    val careRows: List<SourceRowModel>,
    val safetyRow: SourceRowModel?,
)

internal fun sourcesModel(card: CareCard): SourcesModel? {
    val careRows = card.sources.mapNotNull { sourceRow(it.title, it.publisher, it.url) }
    val safetyRow = card.safety.source?.let { sourceRow(it.title, it.publisher, it.url) }
    val careLine =
        when {
            careRows.isNotEmpty() && card.draftedByAi -> R.string.care_card_sources_ai
            careRows.isNotEmpty() -> R.string.care_card_sources_plain
            card.draftedByAi -> R.string.care_card_sources_ai_unavailable
            card.advice != CareAdvice.GENERAL -> R.string.care_card_sources_plain_unavailable
            else -> null
        }
    val present = careLine != null || safetyRow != null
    return if (present) SourcesModel(careLine, careRows, safetyRow) else null
}

private fun sourceRow(
    title: String,
    publisher: String,
    url: String,
): SourceRowModel? {
    val texts = listOf(title, publisher).map { it.trim() }.filter { it.isNotEmpty() }
    return if (texts.isEmpty()) null else SourceRowModel(texts, url.trim().takeIf { it.isOpenableLink() })
}

private fun String.isOpenableLink(): Boolean =
    startsWith("https://", ignoreCase = true) || startsWith("http://", ignoreCase = true)
