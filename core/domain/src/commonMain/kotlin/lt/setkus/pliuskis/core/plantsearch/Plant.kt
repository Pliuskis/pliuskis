package lt.setkus.pliuskis.core.plantsearch

data class Plant(
    val speciesId: String,
    val latinName: String,
    val commonName: String?,
    val otherNames: List<String>,
    val oldLatinNames: List<String>,
    val reviewed: Boolean,
    val photoUrl: String?,
)
