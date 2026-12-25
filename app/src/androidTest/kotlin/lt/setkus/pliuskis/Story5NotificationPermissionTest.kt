package lt.setkus.pliuskis

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import lt.setkus.pliuskis.notification.AndroidApiLevel
import lt.setkus.pliuskis.notification.NotificationPermissionMemory
import lt.setkus.pliuskis.notification.NotificationPermissionRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module

private const val API_WITH_RUNTIME_PERMISSION = 33
private const val API_WITHOUT_RUNTIME_PERMISSION = 29
private const val OFFLINE_TITLE = "You're offline"
private const val PHOTOS_SAVED = "1 photo saved on your phone"

private class RecordingRegistry(
    private val granted: Boolean,
) : ActivityResultRegistry() {
    val requests = mutableListOf<String>()

    override fun <I, O> onLaunch(
        requestCode: Int,
        contract: ActivityResultContract<I, O>,
        input: I,
        options: ActivityOptionsCompat?,
    ) {
        requests += input.toString()
        dispatchResult(requestCode, granted)
    }
}

private class InMemoryPermissionMemory : NotificationPermissionMemory {
    var asked = false
        private set

    override fun hasAsked(): Boolean = asked

    override fun markAsked() {
        asked = true
    }
}

@RunWith(AndroidJUnit4::class)
class Story5NotificationPermissionTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private fun showKeptScreensWith(
        registry: RecordingRegistry,
        level: Int,
        memory: NotificationPermissionMemory,
    ): (Boolean) -> Unit {
        var shown by mutableStateOf(false)
        val owner =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry: ActivityResultRegistry = registry
            }
        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                if (shown) NotificationPermissionRequest(apiLevel = AndroidApiLevel { level }, memory = memory)
            }
        }
        return { visible ->
            shown = visible
            composeTestRule.waitForIdle()
        }
    }

    @Test
    fun testStory5_onApi33TheFirstKeptScanAsksOnceAndASecondKeptScanAsksNothing() {
        val registry = RecordingRegistry(granted = false)
        val showKeptScreen = showKeptScreensWith(registry, API_WITH_RUNTIME_PERMISSION, InMemoryPermissionMemory())

        showKeptScreen(true)
        assertEquals(listOf(Manifest.permission.POST_NOTIFICATIONS), registry.requests)

        showKeptScreen(false)
        showKeptScreen(true)

        assertEquals(listOf(Manifest.permission.POST_NOTIFICATIONS), registry.requests)
    }

    @Test
    fun testStory5_onApi33AGrantedAnswerAlsoAsksOnlyOnce() {
        val registry = RecordingRegistry(granted = true)
        val showKeptScreen = showKeptScreensWith(registry, API_WITH_RUNTIME_PERMISSION, InMemoryPermissionMemory())

        showKeptScreen(true)
        showKeptScreen(false)
        showKeptScreen(true)

        assertEquals(listOf(Manifest.permission.POST_NOTIFICATIONS), registry.requests)
    }

    @Test
    fun testStory5_onApi29NoRequestIsLaunched() {
        val registry = RecordingRegistry(granted = false)
        val showKeptScreen = showKeptScreensWith(registry, API_WITHOUT_RUNTIME_PERMISSION, InMemoryPermissionMemory())

        showKeptScreen(true)
        showKeptScreen(false)
        showKeptScreen(true)

        assertTrue(registry.requests.isEmpty())
    }

    @Test
    fun testStory5_theMergedManifestDeclaresThePostNotificationsPermission() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        val requested =
            context.packageManager
                .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
                .requestedPermissions
                .orEmpty()

        assertTrue(requested.contains("android.permission.POST_NOTIFICATIONS"))
    }
}

@RunWith(AndroidJUnit4::class)
class Story5NotificationRefusalTest {
    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private val harness = AppScanHarness(composeTestRule)

    @After
    fun tearDown() {
        harness.close()
    }

    @Test
    fun testStory5_refusingTheNotificationPermissionStillShowsTheKeptScanScreen() {
        val memory = InMemoryPermissionMemory()
        loadKoinModules(
            module {
                single<AndroidApiLevel> { AndroidApiLevel { API_WITH_RUNTIME_PERMISSION } }
                single<NotificationPermissionMemory> { memory }
            },
        )
        harness.launch(online = false)
        harness.openCamera()
        harness.takePhotos(1)

        harness.identifyWithPhotos(1)
        harness.waitForText(OFFLINE_TITLE)

        harness.assertShown(OFFLINE_TITLE, PHOTOS_SAVED, "Back to home")
        assertTrue(memory.asked)
        assertEquals(0, harness.repository.requestCount)
    }
}
