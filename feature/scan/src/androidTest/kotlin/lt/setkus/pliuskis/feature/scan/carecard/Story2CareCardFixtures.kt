package lt.setkus.pliuskis.feature.scan.carecard

import lt.setkus.pliuskis.core.carecard.CareAdvice
import lt.setkus.pliuskis.core.carecard.CareSource
import lt.setkus.pliuskis.core.carecard.SafetySource
import lt.setkus.pliuskis.core.presentation.carecard.CardFreshness
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

internal fun story2Millis(isoInstant: String): Long = Instant.parse(isoInstant).toEpochMilli()

internal val STORY2_CHECKED_AT_MILLIS: Long = story2Millis("2026-12-19T12:00:00Z")

internal val STORY2_SAME_DAY_MILLIS: Long = story2Millis("2026-12-19T18:00:00Z")

internal val STORY2_NEXT_DAY_MILLIS: Long = story2Millis("2026-12-20T09:00:00Z")

internal val STORY2_OTHER_YEAR_MILLIS: Long = story2Millis("2027-01-05T09:00:00Z")

internal fun story2Formatter(
    nowMillis: Long = STORY2_SAME_DAY_MILLIS,
    zone: ZoneId = ZoneId.of("UTC"),
    locale: Locale = Locale.ENGLISH,
): CheckedAtFormatter = CheckedAtFormatter(nowMillis = { nowMillis }, zone = zone, locale = locale)

internal fun Story1TestCard.stateWith(
    freshness: CardFreshness,
    checkedAtMillis: Long = STORY2_CHECKED_AT_MILLIS,
): CareCardState.Content = CareCardState.Content(card, freshness, checkedAtMillis)

internal fun Story1TestCard.withSources(sources: List<CareSource>): Story1TestCard =
    withCard {
        it.copy(sources = sources)
    }

internal fun Story1TestCard.withDraftedByAi(draftedByAi: Boolean): Story1TestCard =
    withCard {
        it.copy(draftedByAi = draftedByAi)
    }

internal fun Story1TestCard.withAdvice(advice: CareAdvice): Story1TestCard = withCard { it.copy(advice = advice) }

internal fun Story1TestCard.withSafetySource(source: SafetySource?): Story1TestCard =
    withCard { it.copy(safety = it.safety.copy(source = source)) }

internal fun story2SafetySource(url: String = "https://example.invalid/safety/monstera"): SafetySource =
    SafetySource(title = "Monstera", publisher = "NC State Extension", url = url, importedOn = "2026-12-01")
