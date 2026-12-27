package lt.setkus.pliuskis.notification

import android.os.Build
import lt.setkus.pliuskis.core.scan.ScanReadyAnnouncer
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val notificationModule =
    module {
        single<AndroidApiLevel> { AndroidApiLevel { Build.VERSION.SDK_INT } }
        single<NotificationPermissionMemory> { SharedPreferencesNotificationPermissionMemory(androidContext()) }
        single<ScanReadyAnnouncer> { ScanReadyNotifications(androidContext()) }
    }
