package lt.setkus.pliuskis.core.carecard

enum class SafetyLevel {
    SAFE,

    TOXIC,

    UNKNOWN,
}

enum class SafetyScope {
    SPECIES,

    GENUS,

    NONE,
}

enum class SafetySummary {
    TOXIC,

    UNKNOWN,

    SAFE_FOR_PETS,

    SAFE,
}

data class SafetySource(
    val title: String,
    val publisher: String,
    val url: String,
    val importedOn: String,
)

data class CareSafety(
    val cats: SafetyLevel,
    val dogs: SafetyLevel,
    val children: SafetyLevel,
    val appliesTo: SafetyScope,
    val source: SafetySource?,
) {
    val summary: SafetySummary =
        when {
            SafetyLevel.TOXIC in listOf(cats, dogs, children) -> SafetySummary.TOXIC
            SafetyLevel.UNKNOWN in listOf(cats, dogs) -> SafetySummary.UNKNOWN
            children == SafetyLevel.UNKNOWN -> SafetySummary.SAFE_FOR_PETS
            else -> SafetySummary.SAFE
        }
}
