package lt.setkus.pliuskis.notification

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import lt.setkus.pliuskis.R
import lt.setkus.pliuskis.core.scan.ScanReadyAnnouncer

private const val CHANNEL_ID = "scan_results"
private const val NOTIFICATION_ID = 1

class ScanReadyNotifications(
    private val context: Context,
) : ScanReadyAnnouncer {
    private val manager = NotificationManagerCompat.from(context)

    override fun announce(scanId: String) {
        manager.createNotificationChannel(
            NotificationChannelCompat
                .Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.scan_results_channel))
                .build(),
        )
        val granted =
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        if (granted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            manager.notify(scanId, NOTIFICATION_ID, notification(scanId))
        }
    }

    private fun notification(scanId: String) =
        NotificationCompat
            .Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_scan)
            .setContentTitle(context.getString(R.string.scan_ready_title))
            .setContentText(context.getString(R.string.scan_ready_text))
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    scanId.hashCode(),
                    readyScanIntent(context, scanId),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            ).setAutoCancel(true)
            .build()
}
