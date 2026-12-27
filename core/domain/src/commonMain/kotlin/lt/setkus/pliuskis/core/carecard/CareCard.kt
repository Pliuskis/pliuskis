package lt.setkus.pliuskis.core.carecard

enum class CareAdvice {
    SPECIES,

    GENUS,

    GENERAL,
}

data class CareCard(
    val speciesId: String,
    val version: String,
    val advice: CareAdvice,
    val cardId: String?,
    val latinName: String?,
    val draftedByAi: Boolean,
    val commonNames: List<String>,
    val safety: CareSafety,
    val glance: CareGlance,
    val detail: CareDetail,
    val deep: CareDeep,
    val sources: List<CareSource>,
)

data class CareGlance(
    val whatItIs: String?,
    val water: WaterAdvice?,
    val placement: String?,
    val ease: EaseAdvice?,
)

data class CareDetail(
    val humidity: String?,
    val temperature: String?,
    val feeding: String?,
    val repotting: String?,
    val soil: String?,
)

data class CareDeep(
    val seasons: String?,
    val symptoms: List<PlantSymptom>?,
    val propagation: String?,
    val size: String?,
)

data class WaterAdvice(
    val text: String,
    val checkDepthCm: Int?,
    val days: WaterDays?,
)

data class WaterDays(
    val summer: DayRange,
    val winter: DayRange,
)

data class DayRange(
    val min: Int,
    val max: Int,
)

enum class EaseLevel {
    EASY,

    MODERATE,

    DEMANDING,
}

data class EaseAdvice(
    val level: EaseLevel,
    val text: String,
)

data class PlantSymptom(
    val symptom: String,
    val fix: String,
)

data class CareSource(
    val title: String,
    val publisher: String,
    val url: String,
)
