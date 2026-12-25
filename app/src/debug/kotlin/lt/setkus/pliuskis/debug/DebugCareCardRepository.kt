package lt.setkus.pliuskis.debug

import lt.setkus.pliuskis.core.carecard.CareAdvice
import lt.setkus.pliuskis.core.carecard.CareCard
import lt.setkus.pliuskis.core.carecard.CareCardRepository
import lt.setkus.pliuskis.core.carecard.CareDeep
import lt.setkus.pliuskis.core.carecard.CareDetail
import lt.setkus.pliuskis.core.carecard.CareGlance
import lt.setkus.pliuskis.core.carecard.CareSafety
import lt.setkus.pliuskis.core.carecard.CareSource
import lt.setkus.pliuskis.core.carecard.CheckedCareCard
import lt.setkus.pliuskis.core.carecard.DayRange
import lt.setkus.pliuskis.core.carecard.EaseAdvice
import lt.setkus.pliuskis.core.carecard.EaseLevel
import lt.setkus.pliuskis.core.carecard.SafetyLevel
import lt.setkus.pliuskis.core.carecard.SafetyScope
import lt.setkus.pliuskis.core.carecard.SafetySource
import lt.setkus.pliuskis.core.carecard.WaterAdvice
import lt.setkus.pliuskis.core.carecard.WaterDays

internal class DebugCareCardRepository(
    private val now: () -> Long = System::currentTimeMillis,
) : CareCardRepository {
    override suspend fun kept(speciesId: String): CheckedCareCard? = null

    override suspend fun check(speciesId: String): CheckedCareCard =
        CheckedCareCard(DebugCareCards.of(speciesId), now())
}

private object DebugCareCards {
    private const val MONSTERA = "monstera-deliciosa"
    private const val MINI = "rhaphidophora-tetrasperma"
    private const val SPLIT_LEAF = "thaumatophyllum-bipinnatifidum"
    private const val HYDRANGEA = "hydrangea-macrophylla"
    private const val CHECK_DEPTH_CM = 3
    private const val SUMMER_MIN = 7
    private const val SUMMER_MAX = 10
    private const val WINTER_MIN = 14
    private const val WINTER_MAX = 21

    private val sources =
        listOf(
            CareSource("Monstera deliciosa", "Example Garden", "https://example.invalid/monstera-deliciosa"),
            CareSource("Split leaves", "Example Extension", "https://example.invalid/split-leaves"),
        )

    private val safetySource =
        SafetySource(
            title = "Monstera",
            publisher = "NC State Extension",
            url = "https://example.invalid/safety/monstera",
            importedOn = "2026-12-01",
        )

    private val glance =
        CareGlance(
            whatItIs = "A climbing plant with split leaves.",
            water =
                WaterAdvice(
                    text = "Water when the top 3 cm of soil is dry.",
                    checkDepthCm = CHECK_DEPTH_CM,
                    days =
                        WaterDays(
                            summer = DayRange(SUMMER_MIN, SUMMER_MAX),
                            winter = DayRange(WINTER_MIN, WINTER_MAX),
                        ),
                ),
            placement = "Bright light, no midday sun.",
            ease = EaseAdvice(EaseLevel.EASY, "Forgives a missed watering."),
        )

    private fun card(
        speciesId: String,
        latinName: String,
        safety: CareSafety,
    ) = CareCard(
        speciesId = speciesId,
        version = "1",
        advice = CareAdvice.SPECIES,
        cardId = speciesId,
        latinName = latinName,
        draftedByAi = true,
        commonNames = emptyList(),
        safety = safety,
        glance = glance,
        detail = CareDetail(null, null, null, null, null),
        deep = CareDeep(null, null, null, null),
        sources = sources,
    )

    private fun general(speciesId: String) =
        CareCard(
            speciesId = speciesId,
            version = "1",
            advice = CareAdvice.GENERAL,
            cardId = speciesId,
            latinName = null,
            draftedByAi = false,
            commonNames = emptyList(),
            safety =
                CareSafety(
                    SafetyLevel.UNKNOWN,
                    SafetyLevel.UNKNOWN,
                    SafetyLevel.UNKNOWN,
                    SafetyScope.NONE,
                    null,
                ),
            glance = CareGlance(null, null, null, null),
            detail = CareDetail(null, null, null, null, null),
            deep = CareDeep(null, null, null, null),
            sources = emptyList(),
        )

    fun of(speciesId: String): CareCard =
        when (speciesId) {
            MONSTERA ->
                card(
                    MONSTERA,
                    "Monstera deliciosa",
                    CareSafety(
                        SafetyLevel.TOXIC,
                        SafetyLevel.TOXIC,
                        SafetyLevel.UNKNOWN,
                        SafetyScope.SPECIES,
                        safetySource,
                    ),
                )
            MINI ->
                card(
                    MINI,
                    "Rhaphidophora tetrasperma",
                    CareSafety(SafetyLevel.UNKNOWN, SafetyLevel.UNKNOWN, SafetyLevel.UNKNOWN, SafetyScope.NONE, null),
                )
            SPLIT_LEAF ->
                card(
                    SPLIT_LEAF,
                    "Thaumatophyllum bipinnatifidum",
                    CareSafety(
                        SafetyLevel.TOXIC,
                        SafetyLevel.TOXIC,
                        SafetyLevel.TOXIC,
                        SafetyScope.SPECIES,
                        safetySource,
                    ),
                )
            HYDRANGEA -> general(HYDRANGEA)
            else -> general(speciesId)
        }
}
