package lt.setkus.pliuskis.notification

import android.content.Context
import android.content.Intent
import lt.setkus.pliuskis.main.MainActivity

private const val READY_SCAN_EXTRA = "lt.setkus.pliuskis.extra.READY_SCAN_ID"

sealed interface ReadyScanOpening {
    data class Scan(
        val scanId: String,
    ) : ReadyScanOpening

    data object Oldest : ReadyScanOpening
}

fun readyScanIntent(
    context: Context,
    scanId: String,
): Intent =
    Intent(context, MainActivity::class.java)
        .putExtra(READY_SCAN_EXTRA, scanId)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

fun Intent?.readyScanOpening(): ReadyScanOpening =
    this?.getStringExtra(READY_SCAN_EXTRA)?.let(ReadyScanOpening::Scan) ?: ReadyScanOpening.Oldest
