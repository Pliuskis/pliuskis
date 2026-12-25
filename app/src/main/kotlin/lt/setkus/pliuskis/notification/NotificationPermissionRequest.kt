package lt.setkus.pliuskis.notification

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.edit
import org.koin.compose.koinInject

private const val PREFERENCES = "notification_permission"
private const val ASKED_KEY = "asked"

fun interface AndroidApiLevel {
    fun sdkInt(): Int
}

interface NotificationPermissionMemory {
    fun hasAsked(): Boolean

    fun markAsked()
}

class SharedPreferencesNotificationPermissionMemory(
    context: Context,
) : NotificationPermissionMemory {
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    override fun hasAsked(): Boolean = preferences.getBoolean(ASKED_KEY, false)

    override fun markAsked() {
        preferences.edit { putBoolean(ASKED_KEY, true) }
    }
}

@Composable
fun NotificationPermissionRequest(
    apiLevel: AndroidApiLevel = koinInject(),
    memory: NotificationPermissionMemory = koinInject(),
) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    DisposableEffect(Unit) {
        if (apiLevel.sdkInt() >= Build.VERSION_CODES.TIRAMISU && !memory.hasAsked()) {
            memory.markAsked()
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        onDispose {}
    }
}
