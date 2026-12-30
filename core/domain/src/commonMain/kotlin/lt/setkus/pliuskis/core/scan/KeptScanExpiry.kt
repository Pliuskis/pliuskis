package lt.setkus.pliuskis.core.scan

const val KEPT_SCAN_LIFETIME_MILLIS = 30L * 24 * 60 * 60 * 1_000

fun KeptScan.isExpired(nowMillis: Long): Boolean = nowMillis - keptAtMillis > KEPT_SCAN_LIFETIME_MILLIS

suspend fun KeptScanStore.deleteExpired(nowMillis: Long) {
    all().filter { it.isExpired(nowMillis) }.forEach { delete(it.id) }
}
