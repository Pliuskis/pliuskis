package lt.setkus.pliuskis.core.plantsearch

interface PlantCatalogue {
    suspend fun plants(): List<Plant>
}
