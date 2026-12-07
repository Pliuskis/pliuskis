package lt.setkus.pliuskis.scan

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import lt.setkus.pliuskis.notification.NotificationPermissionRequest
import lt.setkus.pliuskis.work.KeptScanWork

@Composable
fun KeptScanEffects() {
    val context = LocalContext.current.applicationContext
    DisposableEffect(context) {
        KeptScanWork.schedule(context)
        onDispose {}
    }
    NotificationPermissionRequest()
}
