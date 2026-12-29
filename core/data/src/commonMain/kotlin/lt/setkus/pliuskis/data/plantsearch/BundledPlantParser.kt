package lt.setkus.pliuskis.data.plantsearch

import lt.setkus.pliuskis.core.plantsearch.Plant

internal object BundledPlantParser {
    private const val FIELD_SEPARATOR = "|"
    private const val NAME_SEPARATOR = ";"
    private const val PHOTO_HOST = "https://upload.wikimedia.org/"
    private const val FIELD_COUNT = 5
    private const val LATIN = 0
    private const val COMMON = 1
    private const val OTHERS = 2
    private const val OLD_LATIN = 3
    private const val PHOTO = 4
    private val droppedMarks = charArrayOf('×', '\'', '"', '‘', '’', '“', '”')

    fun parse(line: String): Plant? {
        val fields = line.split(FIELD_SEPARATOR)
        return if (fields.size == FIELD_COUNT) {
            Plant(
                speciesId = speciesId(fields[LATIN]),
                latinName = fields[LATIN],
                commonName = fields[COMMON].ifBlank { null },
                otherNames = names(fields[OTHERS]),
                oldLatinNames = names(fields[OLD_LATIN]),
                reviewed = false,
                photoUrl = fields[PHOTO].ifBlank { null }?.let { PHOTO_HOST + it },
            )
        } else {
            null
        }
    }

    private fun names(field: String): List<String> = field.split(NAME_SEPARATOR).filter { it.isNotBlank() }

    private fun speciesId(latinName: String): String =
        latinName
            .lowercase()
            .filterNot { it in droppedMarks }
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString("-")
}
