package lt.setkus.pliuskis.core.plantsearch

data class PlantSuggestion(
    val speciesId: String,
    val commonName: String?,
    val latinName: String,
    val reviewed: Boolean,
    val photoUrl: String?,
)
