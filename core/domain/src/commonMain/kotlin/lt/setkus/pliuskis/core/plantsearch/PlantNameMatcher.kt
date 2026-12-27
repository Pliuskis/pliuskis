package lt.setkus.pliuskis.core.plantsearch

internal object PlantNameMatcher {
    const val MAX_SUGGESTIONS = 20
    private const val MIN_QUERY_LENGTH = 2
    private const val NO_TYPO_MAX_LENGTH = 3
    private const val ONE_TYPO_MAX_LENGTH = 7

    private enum class Place { WHOLE_NAME, NAME_START, LATER_WORD }

    private data class Match(
        val edits: Int,
        val place: Place,
    )

    private data class Hit(
        val plant: Plant,
        val match: Match,
        val heading: String,
    )

    fun suggestions(
        plants: List<Plant>,
        rawQuery: String,
    ): List<PlantSuggestion> {
        val query = PlantNameNormaliser.normalise(rawQuery)
        val allowedEdits = allowedEdits(query.length)
        return if (query.count { it != ' ' } < MIN_QUERY_LENGTH) {
            emptyList()
        } else {
            plants
                .mapNotNull { hit(it, query, allowedEdits) }
                .sortedWith(
                    compareBy<Hit> { it.match.edits }
                        .thenBy { it.match.place }
                        .thenBy { !it.plant.reviewed }
                        .thenBy { it.heading }
                        .thenBy { it.plant.latinName },
                ).take(MAX_SUGGESTIONS)
                .map { it.plant.toSuggestion() }
        }
    }

    private fun allowedEdits(queryLength: Int): Int =
        when {
            queryLength <= NO_TYPO_MAX_LENGTH -> 0
            queryLength <= ONE_TYPO_MAX_LENGTH -> 1
            else -> 2
        }

    private fun hit(
        plant: Plant,
        query: String,
        allowedEdits: Int,
    ): Hit? =
        searchedNames(plant)
            .mapNotNull { bestMatch(PlantNameNormaliser.normalise(it), query, allowedEdits) }
            .minWithOrNull(compareBy<Match> { it.edits }.thenBy { it.place })
            ?.let { Hit(plant, it, heading(plant).lowercase()) }

    private fun searchedNames(plant: Plant): List<String> =
        listOfNotNull(plant.commonName) + plant.otherNames + plant.latinName + plant.oldLatinNames

    private fun heading(plant: Plant): String = plant.commonName ?: plant.latinName

    private fun bestMatch(
        name: String,
        query: String,
        allowedEdits: Int,
    ): Match? =
        wordStarts(name)
            .map { start -> matchAt(name, start, query) }
            .filter { it.edits <= allowedEdits }
            .minWithOrNull(compareBy<Match> { it.edits }.thenBy { it.place })

    private fun wordStarts(name: String): List<Int> = listOf(0) + name.indices.filter { name[it] == ' ' }.map { it + 1 }

    private fun matchAt(
        name: String,
        start: Int,
        query: String,
    ): Match {
        val text = name.substring(start)
        val edits = PlantEditDistance.bestPrefixDistance(query, text)
        val place =
            when {
                start > 0 -> Place.LATER_WORD
                PlantEditDistance.distance(query, text) == edits -> Place.WHOLE_NAME
                else -> Place.NAME_START
            }
        return Match(edits, place)
    }

    private fun Plant.toSuggestion() =
        PlantSuggestion(
            speciesId = speciesId,
            commonName = commonName,
            latinName = latinName,
            reviewed = reviewed,
            photoUrl = photoUrl,
        )
}
