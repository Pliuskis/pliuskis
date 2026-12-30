package lt.setkus.pliuskis.core.presentation.carecard

import lt.setkus.pliuskis.core.carecard.CareCard
import lt.setkus.pliuskis.core.carecard.PlantSymptom

enum class CareRowList {
    DEEPER,

    WHEN_NEEDED,
}

enum class CareRowKind {
    HUMIDITY,

    TEMPERATURE,

    FEEDING,

    REPOTTING,

    SOIL,

    SEASONS,

    SYMPTOMS,

    PROPAGATION,

    SIZE,
}

data class CareRow(
    val list: CareRowList,
    val kind: CareRowKind,
    val sourced: Boolean,
    val summary: String?,
    val text: String?,
    val pairs: List<PlantSymptom>?,
)

data class CareRows(
    val deeper: List<CareRow>,
    val whenNeeded: List<CareRow>,
)

private val sentenceEnd = Regex("[.!?](?=\\s+\\p{Lu})")

internal fun firstSentence(text: String): String {
    val trimmed = text.trim()
    val end = sentenceEnd.find(trimmed)
    return if (end == null) trimmed else trimmed.substring(0, end.range.first + 1)
}

private fun textRow(
    list: CareRowList,
    kind: CareRowKind,
    text: String?,
): CareRow =
    CareRow(
        list = list,
        kind = kind,
        sourced = text != null,
        summary = text?.let(::firstSentence),
        text = text,
        pairs = null,
    )

private fun symptomsRow(pairs: List<PlantSymptom>?): CareRow =
    CareRow(
        list = CareRowList.WHEN_NEEDED,
        kind = CareRowKind.SYMPTOMS,
        sourced = pairs != null,
        summary = pairs?.joinToString(", ") { it.symptom },
        text = null,
        pairs = pairs,
    )

fun careRows(card: CareCard): CareRows =
    CareRows(
        deeper =
            listOf(
                textRow(CareRowList.DEEPER, CareRowKind.HUMIDITY, card.detail.humidity),
                textRow(CareRowList.DEEPER, CareRowKind.TEMPERATURE, card.detail.temperature),
                textRow(CareRowList.DEEPER, CareRowKind.FEEDING, card.detail.feeding),
                textRow(CareRowList.DEEPER, CareRowKind.REPOTTING, card.detail.repotting),
                textRow(CareRowList.DEEPER, CareRowKind.SOIL, card.detail.soil),
            ),
        whenNeeded =
            listOf(
                textRow(CareRowList.WHEN_NEEDED, CareRowKind.SEASONS, card.deep.seasons),
                symptomsRow(card.deep.symptoms),
                textRow(CareRowList.WHEN_NEEDED, CareRowKind.PROPAGATION, card.deep.propagation),
                textRow(CareRowList.WHEN_NEEDED, CareRowKind.SIZE, card.deep.size),
            ),
    )
