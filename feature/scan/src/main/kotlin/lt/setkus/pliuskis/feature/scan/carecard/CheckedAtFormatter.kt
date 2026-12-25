package lt.setkus.pliuskis.feature.scan.carecard

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal class CheckedAtFormatter(
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
) {
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", locale)
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, HH:mm", locale)
    private val dateYearFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", locale)

    fun format(checkedAtMillis: Long): String {
        val checked = Instant.ofEpochMilli(checkedAtMillis).atZone(zone)
        val today = Instant.ofEpochMilli(nowMillis()).atZone(zone).toLocalDate()
        val formatter =
            when {
                checked.toLocalDate() == today -> timeFormatter
                checked.year == today.year -> dateTimeFormatter
                else -> dateYearFormatter
            }
        return checked.format(formatter)
    }
}
