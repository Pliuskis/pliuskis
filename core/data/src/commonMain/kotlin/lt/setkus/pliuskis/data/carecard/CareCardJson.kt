package lt.setkus.pliuskis.data.carecard

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import lt.setkus.pliuskis.core.carecard.CareAdvice
import lt.setkus.pliuskis.core.carecard.CareCard
import lt.setkus.pliuskis.core.carecard.CareDeep
import lt.setkus.pliuskis.core.carecard.CareDetail
import lt.setkus.pliuskis.core.carecard.CareGlance
import lt.setkus.pliuskis.core.carecard.CareSafety
import lt.setkus.pliuskis.core.carecard.CareSource
import lt.setkus.pliuskis.core.carecard.DayRange
import lt.setkus.pliuskis.core.carecard.EaseAdvice
import lt.setkus.pliuskis.core.carecard.EaseLevel
import lt.setkus.pliuskis.core.carecard.PlantSymptom
import lt.setkus.pliuskis.core.carecard.SafetyLevel
import lt.setkus.pliuskis.core.carecard.SafetyScope
import lt.setkus.pliuskis.core.carecard.SafetySource
import lt.setkus.pliuskis.core.carecard.WaterAdvice
import lt.setkus.pliuskis.core.carecard.WaterDays

private const val STATUS_SOURCED = "sourced"
private const val DRAFTED_BY_AI = "ai"

internal val careCardJson =
    Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

internal fun decodeCareCard(body: String): CareCard =
    careCardJson.decodeFromString(CareCardJson.serializer(), body).toCareCard()

@Serializable
@Suppress("LongParameterList")
private class CareCardJson(
    val speciesId: String,
    val version: String,
    val advice: String,
    val cardId: String? = null,
    val latinName: String? = null,
    val draftedBy: String? = null,
    val toxicity: ToxicityJson,
    val names: FieldJson = FieldJson(),
    val glance: GlanceJson = GlanceJson(),
    val detail: DetailJson = DetailJson(),
    val deep: DeepJson = DeepJson(),
    val sources: List<SourceJson> = emptyList(),
) {
    fun toCareCard(): CareCard {
        require(speciesId.isNotBlank() && version.isNotBlank()) { "A care card needs a plant and a version" }
        return CareCard(
            speciesId = speciesId,
            version = version,
            advice = adviceOf(advice),
            cardId = cardId,
            latinName = latinName,
            draftedByAi = draftedBy == DRAFTED_BY_AI,
            commonNames = names.ifSourced { commonNames }.orEmpty(),
            safety = toxicity.toCareSafety(),
            glance =
                CareGlance(
                    whatItIs = glance.whatItIs.advice(),
                    water = glance.water.waterAdvice(),
                    placement = glance.placement.advice(),
                    ease = glance.ease.easeAdvice(),
                ),
            detail =
                CareDetail(
                    humidity = detail.humidity.advice(),
                    temperature = detail.temperature.advice(),
                    feeding = detail.feeding.advice(),
                    repotting = detail.repotting.advice(),
                    soil = detail.soil.advice(),
                ),
            deep =
                CareDeep(
                    seasons = deep.seasons.advice(),
                    symptoms = deep.symptoms.symptoms(),
                    propagation = deep.propagation.advice(),
                    size = deep.size.advice(),
                ),
            sources = sources.map { CareSource(it.title, it.publisher, it.url) },
        )
    }
}

@Serializable
private class ToxicityJson(
    val cats: String = "",
    val dogs: String = "",
    val children: String = "",
    val appliesTo: String = "",
    val source: ToxicitySourceJson? = null,
) {
    fun toCareSafety(): CareSafety =
        CareSafety(
            cats = safetyOf(cats),
            dogs = safetyOf(dogs),
            children = safetyOf(children),
            appliesTo = scopeOf(appliesTo),
            source = source?.let { SafetySource(it.title, it.publisher, it.url, it.importedOn) },
        )
}

@Serializable
private class ToxicitySourceJson(
    val title: String = "",
    val publisher: String = "",
    val url: String = "",
    val importedOn: String = "",
)

@Serializable
private class GlanceJson(
    val whatItIs: FieldJson = FieldJson(),
    val water: FieldJson = FieldJson(),
    val placement: FieldJson = FieldJson(),
    val ease: FieldJson = FieldJson(),
)

@Serializable
private class DetailJson(
    val humidity: FieldJson = FieldJson(),
    val temperature: FieldJson = FieldJson(),
    val feeding: FieldJson = FieldJson(),
    val repotting: FieldJson = FieldJson(),
    val soil: FieldJson = FieldJson(),
)

@Serializable
private class DeepJson(
    val seasons: FieldJson = FieldJson(),
    val symptoms: FieldJson = FieldJson(),
    val propagation: FieldJson = FieldJson(),
    val size: FieldJson = FieldJson(),
)

@Serializable
@Suppress("LongParameterList")
private class FieldJson(
    val status: String = "",
    val commonNames: List<String> = emptyList(),
    val level: String = "",
    val text: String = "",
    val checkDepthCm: Int? = null,
    val days: DaysJson? = null,
    val items: List<SymptomJson> = emptyList(),
) {
    fun <T> ifSourced(read: FieldJson.() -> T?): T? = if (status == STATUS_SOURCED) read() else null

    fun advice(): String? = ifSourced { text.ifBlank { null } }

    fun waterAdvice(): WaterAdvice? = advice()?.let { WaterAdvice(it, checkDepthCm, days?.toWaterDays()) }

    fun easeAdvice(): EaseAdvice? = advice()?.let { text -> easeLevelOf(level)?.let { EaseAdvice(it, text) } }

    fun symptoms(): List<PlantSymptom>? =
        ifSourced {
            items.map { PlantSymptom(it.symptom, it.fix) }.ifEmpty { null }
        }
}

@Serializable
private class DaysJson(
    val summer: RangeJson,
    val winter: RangeJson,
) {
    fun toWaterDays(): WaterDays = WaterDays(DayRange(summer.min, summer.max), DayRange(winter.min, winter.max))
}

@Serializable
private class RangeJson(
    val min: Int,
    val max: Int,
)

@Serializable
private class SymptomJson(
    val symptom: String,
    val fix: String,
)

@Serializable
private class SourceJson(
    val title: String = "",
    val publisher: String = "",
    val url: String = "",
)

private fun adviceOf(value: String): CareAdvice =
    when (value) {
        "species" -> CareAdvice.SPECIES
        "genus" -> CareAdvice.GENUS
        "general" -> CareAdvice.GENERAL
        else -> error("The care card API named an unknown kind of advice")
    }

private fun safetyOf(value: String): SafetyLevel =
    when (value) {
        "safe" -> SafetyLevel.SAFE
        "toxic" -> SafetyLevel.TOXIC
        else -> SafetyLevel.UNKNOWN
    }

private fun scopeOf(value: String): SafetyScope =
    when (value) {
        "species" -> SafetyScope.SPECIES
        "genus" -> SafetyScope.GENUS
        else -> SafetyScope.NONE
    }

private fun easeLevelOf(value: String): EaseLevel? =
    when (value) {
        "easy" -> EaseLevel.EASY
        "moderate" -> EaseLevel.MODERATE
        "demanding" -> EaseLevel.DEMANDING
        else -> null
    }
