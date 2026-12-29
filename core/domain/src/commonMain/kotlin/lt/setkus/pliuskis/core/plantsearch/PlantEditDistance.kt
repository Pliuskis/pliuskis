package lt.setkus.pliuskis.core.plantsearch

import kotlin.math.min

internal object PlantEditDistance {
    fun distance(
        first: String,
        second: String,
    ): Int = table(first, second).last().last()

    fun bestPrefixDistance(
        query: String,
        text: String,
    ): Int = table(query, text).last().min()

    private fun table(
        first: String,
        second: String,
    ): List<IntArray> {
        val rows = List(first.length + 1) { IntArray(second.length + 1) }
        for (i in 0..first.length) rows[i][0] = i
        for (j in 0..second.length) rows[0][j] = j
        for (i in 1..first.length) {
            for (j in 1..second.length) {
                rows[i][j] = cell(rows, first, second, i, j)
            }
        }
        return rows
    }

    private fun cell(
        rows: List<IntArray>,
        first: String,
        second: String,
        i: Int,
        j: Int,
    ): Int {
        val substitution = if (first[i - 1] == second[j - 1]) 0 else 1
        val plain =
            min(
                min(rows[i - 1][j] + 1, rows[i][j - 1] + 1),
                rows[i - 1][j - 1] + substitution,
            )
        val swapped = i > 1 && j > 1 && first[i - 1] == second[j - 2] && first[i - 2] == second[j - 1]
        return if (swapped) min(plain, rows[i - 2][j - 2] + 1) else plain
    }
}
