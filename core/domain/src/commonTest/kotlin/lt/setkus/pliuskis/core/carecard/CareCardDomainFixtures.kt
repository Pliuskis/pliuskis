package lt.setkus.pliuskis.core.carecard

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import lt.setkus.pliuskis.core.scan.ScanConnectivity

internal fun cardOf(version: String): CareCard =
    CareCard(
        speciesId = "monstera-deliciosa",
        version = version,
        advice = CareAdvice.SPECIES,
        cardId = "monstera-deliciosa",
        latinName = "Monstera deliciosa",
        draftedByAi = true,
        commonNames = listOf("Monstera"),
        safety = CareSafety(SafetyLevel.TOXIC, SafetyLevel.TOXIC, SafetyLevel.TOXIC, SafetyScope.SPECIES, null),
        glance = CareGlance("A climber.", null, null, null),
        detail = CareDetail(null, null, null, null, null),
        deep = CareDeep(null, null, null, null),
        sources = emptyList(),
    )

internal class FixedConnectivity(
    online: Boolean,
) : ScanConnectivity {
    override val isOnline: Flow<Boolean> = flowOf(online)
}

internal class FakeCareCardRepository(
    private val copy: CheckedCareCard? = null,
    private val onCheck: suspend () -> CheckedCareCard,
) : CareCardRepository {
    var checks = 0
        private set

    override suspend fun kept(speciesId: String): CheckedCareCard? = copy

    override suspend fun check(speciesId: String): CheckedCareCard {
        checks += 1
        return onCheck()
    }
}
