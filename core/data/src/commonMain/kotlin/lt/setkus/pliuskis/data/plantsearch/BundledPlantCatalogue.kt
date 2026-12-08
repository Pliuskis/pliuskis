package lt.setkus.pliuskis.data.plantsearch

import lt.setkus.pliuskis.core.plantsearch.Plant
import lt.setkus.pliuskis.core.plantsearch.PlantCatalogue

class BundledPlantCatalogue : PlantCatalogue {
    private val bundled: List<Plant> by lazy {
        BundledPlantRecords.chunks.flatMap { chunk -> chunk.lines().mapNotNull(BundledPlantParser::parse) }
    }

    override suspend fun plants(): List<Plant> = bundled
}
