package lt.setkus.pliuskis

import android.Manifest
import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

private const val READ_MEDIA_IMAGES = "android.permission.READ_MEDIA_IMAGES"

@RunWith(AndroidJUnit4::class)
class Story3CameraAppPermissionsTest {

    @Test
    fun testStory3_installedAppRequestsNoStorageOrMediaPermission() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val packageInfo = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val requested = packageInfo.requestedPermissions.orEmpty().toList()

        assertFalse(
            "READ_EXTERNAL_STORAGE must not be requested: $requested",
            Manifest.permission.READ_EXTERNAL_STORAGE in requested,
        )
        assertFalse("READ_MEDIA_IMAGES must not be requested: $requested", READ_MEDIA_IMAGES in requested)
    }
}
