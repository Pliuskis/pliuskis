package lt.setkus.pliuskis.feature.welcome

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.ContextCompat

/** Whether the app may use the camera now. Checked on every "Scan a plant", so a change in settings counts at once. */
fun hasCameraPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

/** The app's own page in the system settings (Android's standard place to turn a permission on). */
fun appSettingsIntent(packageName: String): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))

/** Opens the app's own page in the system settings. */
fun openAppSettings(context: Context) {
    context.startActivity(appSettingsIntent(context.packageName))
}
