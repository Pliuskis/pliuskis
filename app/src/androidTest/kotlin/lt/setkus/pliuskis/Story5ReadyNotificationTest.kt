package lt.setkus.pliuskis

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import lt.setkus.pliuskis.core.scan.ScanReadyAnnouncer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

private const val WAIT_MILLIS = 10_000L
private const val POLL_MILLIS = 50L
private const val API_WITH_RUNTIME_PERMISSION = 33

@RunWith(AndroidJUnit4::class)
class Story5ReadyNotificationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val notificationManager = context.getSystemService(NotificationManager::class.java)

    @Before
    fun setUp() {
        if (Build.VERSION.SDK_INT >= API_WITH_RUNTIME_PERMISSION) {
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        }
        notificationManager.cancelAll()
    }

    @After
    fun tearDown() {
        notificationManager.cancelAll()
    }

    private fun announce(vararg scanIds: String) {
        val announcer = GlobalContext.get().get<ScanReadyAnnouncer>()
        scanIds.forEach { announcer.announce(it) }
    }

    private fun waitForNotifications(count: Int): List<Notification> {
        val deadline = System.currentTimeMillis() + WAIT_MILLIS
        while (notificationManager.activeNotifications.size < count && System.currentTimeMillis() < deadline) {
            Thread.sleep(POLL_MILLIS)
        }
        return notificationManager.activeNotifications.map { it.notification }
    }

    private fun assertScanResultNotification(notification: Notification) {
        val channel = notificationManager.getNotificationChannel(notification.channelId)
        assertNotNull("The notification must be on a channel", channel)
        assertEquals("Scan results", channel.name.toString())
        assertEquals(
            "Your plant scan is ready",
            notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString(),
        )
        assertEquals("Tap to see the result.", notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        assertTrue("Tapping it must open the app", notification.contentIntent is PendingIntent)
    }

    @Test
    fun testStory5_aReadyScanPostsOneScanResultsNotification() {
        announce("ready-scan-1")

        val notifications = waitForNotifications(count = 1)

        assertEquals(1, notifications.size)
        assertScanResultNotification(notifications.single())
    }

    @Test
    fun testStory5_twoReadyScansPostTwoNotifications() {
        announce("ready-scan-1", "ready-scan-2")

        val notifications = waitForNotifications(count = 2)

        assertEquals(2, notifications.size)
        notifications.forEach(::assertScanResultNotification)
    }
}
