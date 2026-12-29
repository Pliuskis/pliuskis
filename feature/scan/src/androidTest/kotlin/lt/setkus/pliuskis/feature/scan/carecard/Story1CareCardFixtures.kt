package lt.setkus.pliuskis.feature.scan.carecard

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
import lt.setkus.pliuskis.core.carecard.SafetyLevel
import lt.setkus.pliuskis.core.carecard.SafetyScope
import lt.setkus.pliuskis.core.carecard.SafetySource
import lt.setkus.pliuskis.core.carecard.WaterAdvice
import lt.setkus.pliuskis.core.carecard.WaterDays
import lt.setkus.pliuskis.core.presentation.carecard.CardFreshness
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget

internal const val STORY1_CHECKED_AT_MILLIS = 1_766_145_600_000L

internal data class Story1TestCard(
    val target: CareCardTarget,
    val card: CareCard,
) {
    val state: CareCardState.Content
        get() = CareCardState.Content(card, CardFreshness.CURRENT, STORY1_CHECKED_AT_MILLIS)

    fun withCard(change: (CareCard) -> CareCard): Story1TestCard = copy(card = change(card))

    fun withSafety(
        cats: SafetyLevel,
        dogs: SafetyLevel,
        children: SafetyLevel,
        scope: SafetyScope = SafetyScope.SPECIES,
    ): Story1TestCard =
        withCard {
            it.copy(safety = CareSafety(cats, dogs, children, scope, it.safety.source))
        }

    fun withWater(water: WaterAdvice?): Story1TestCard = withCard { it.copy(glance = it.glance.copy(water = water)) }

    fun withEase(level: EaseLevel): Story1TestCard =
        withCard { it.copy(glance = it.glance.copy(ease = EaseAdvice(level, "Forgives a missed watering."))) }

    fun withoutPlacement(): Story1TestCard = withCard { it.copy(glance = it.glance.copy(placement = null)) }

    fun withoutCommonName(): Story1TestCard =
        copy(target = target.copy(commonName = null)).withCard {
            it.copy(sources = emptyList())
        }

    fun withLatinName(latinName: String?): Story1TestCard = withCard { it.copy(latinName = latinName) }
}

internal object Story1CareCardFixtures {
    private val monsteraSources =
        listOf(
            CareSource("Monstera deliciosa", "Example Garden", "https://example.invalid/monstera-deliciosa"),
            CareSource("Split leaves", "Example Extension", "https://example.invalid/split-leaves"),
        )

    private val monsteraSafetySource =
        SafetySource(
            title = "Monstera",
            publisher = "NC State Extension",
            url = "https://example.invalid/safety/monstera",
            importedOn = "2026-12-01",
        )

    private fun safety(
        cats: SafetyLevel,
        dogs: SafetyLevel,
        children: SafetyLevel,
        scope: SafetyScope,
        source: SafetySource?,
    ) = CareSafety(cats, dogs, children, scope, source)

    private val monsteraGlance =
        CareGlance(
            whatItIs = "A climbing plant with split leaves.",
            water =
                WaterAdvice(
                    text = "Water when the top 3 cm of soil is dry.",
                    checkDepthCm = 3,
                    days = WaterDays(summer = DayRange(7, 10), winter = DayRange(14, 21)),
                ),
            placement = "Bright light, no midday sun.",
            ease = EaseAdvice(EaseLevel.EASY, "Forgives a missed watering."),
        )

    private fun card(
        speciesId: String,
        latinName: String?,
        commonName: String?,
    ) = CareCard(
        speciesId = speciesId,
        version = "1",
        advice = CareAdvice.SPECIES,
        cardId = speciesId,
        latinName = latinName,
        draftedByAi = true,
        commonNames = listOfNotNull(commonName),
        safety =
            safety(
                SafetyLevel.TOXIC,
                SafetyLevel.TOXIC,
                SafetyLevel.UNKNOWN,
                SafetyScope.SPECIES,
                monsteraSafetySource,
            ),
        glance = monsteraGlance,
        detail = CareDetail(null, null, null, null, null),
        deep = CareDeep(null, null, null, null),
        sources = monsteraSources,
    )

    val monstera =
        Story1TestCard(
            target = CareCardTarget("monstera-deliciosa", "Monstera", "Monstera deliciosa", false),
            card = card("monstera-deliciosa", "Monstera deliciosa", "Monstera"),
        )

    val mini =
        Story1TestCard(
            target = CareCardTarget("rhaphidophora-tetrasperma", "Mini monstera", "Rhaphidophora tetrasperma", false),
            card =
                card("rhaphidophora-tetrasperma", "Rhaphidophora tetrasperma", "Mini monstera").copy(
                    safety =
                        safety(
                            SafetyLevel.UNKNOWN,
                            SafetyLevel.UNKNOWN,
                            SafetyLevel.UNKNOWN,
                            SafetyScope.NONE,
                            null,
                        ),
                ),
        )

    val calathea =
        Story1TestCard(
            target = CareCardTarget("calathea-orbifolia", "Round-leaf calathea", "Calathea orbifolia", false),
            card =
                card("calathea-orbifolia", "Goeppertia", "Round-leaf calathea").copy(
                    advice = CareAdvice.GENUS,
                    safety =
                        safety(
                            SafetyLevel.SAFE,
                            SafetyLevel.SAFE,
                            SafetyLevel.UNKNOWN,
                            SafetyScope.GENUS,
                            monsteraSafetySource,
                        ),
                    glance =
                        monsteraGlance.copy(
                            water = WaterAdvice("Water when the top 3 cm of soil is dry.", null, null),
                            ease = null,
                        ),
                ),
        )

    val spider =
        Story1TestCard(
            target = CareCardTarget("chlorophytum-comosum", "Spider plant", "Chlorophytum comosum", false),
            card =
                card("chlorophytum-comosum", "Chlorophytum comosum", "Spider plant").copy(
                    safety =
                        safety(
                            SafetyLevel.SAFE,
                            SafetyLevel.SAFE,
                            SafetyLevel.SAFE,
                            SafetyScope.SPECIES,
                            monsteraSafetySource,
                        ),
                ),
        )

    val hydrangea =
        Story1TestCard(
            target = CareCardTarget("hydrangea-macrophylla", "Hydrangea", "Hydrangea macrophylla", true),
            card =
                card("hydrangea-macrophylla", null, "Hydrangea").copy(
                    advice = CareAdvice.GENERAL,
                    draftedByAi = false,
                    safety =
                        safety(
                            SafetyLevel.UNKNOWN,
                            SafetyLevel.UNKNOWN,
                            SafetyLevel.UNKNOWN,
                            SafetyScope.NONE,
                            null,
                        ),
                    glance = CareGlance(null, null, null, null),
                    sources = emptyList(),
                ),
        )

    val long =
        Story1TestCard(
            target =
                CareCardTarget(
                    "thaumatophyllum-bipinnatifidum",
                    "Split-leaf philodendron",
                    "Thaumatophyllum bipinnatifidum",
                    false,
                ),
            card =
                card(
                    "thaumatophyllum-bipinnatifidum",
                    "Thaumatophyllum bipinnatifidum",
                    "Split-leaf philodendron",
                ).copy(
                    safety =
                        safety(
                            SafetyLevel.TOXIC,
                            SafetyLevel.TOXIC,
                            SafetyLevel.TOXIC,
                            SafetyScope.SPECIES,
                            monsteraSafetySource,
                        ),
                ),
        )
}
