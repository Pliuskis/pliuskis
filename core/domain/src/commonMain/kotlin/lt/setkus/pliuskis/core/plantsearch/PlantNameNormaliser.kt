package lt.setkus.pliuskis.core.plantsearch

internal object PlantNameNormaliser {
    private const val DROPPED_MARKS = "×'\"‘’“”`´"
    private const val ACCENTED = "àáâãäåāăąçćčďđèéêëēėęěğìíîïīįıłñńňòóôõöøōőŕřśšşșťţțùúûüūůűųýÿźżž"
    private const val PLAIN = "aaaaaaaaacccddeeeeeeeegiiiiiiilnnnoooooooorrsssstttuuuuuuuuyyzzz"

    private val accentMap: Map<Char, Char> = ACCENTED.zip(PLAIN).toMap()

    fun normalise(text: String): String =
        text
            .lowercase()
            .filterNot { it in DROPPED_MARKS }
            .map { accentMap[it] ?: it }
            .joinToString("") { if (it.isLetterOrDigit()) it.toString() else " " }
            .split(" ")
            .filter { it.isNotEmpty() }
            .joinToString(" ")
}
