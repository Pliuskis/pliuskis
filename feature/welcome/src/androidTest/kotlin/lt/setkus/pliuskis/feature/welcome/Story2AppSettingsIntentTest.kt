package lt.setkus.pliuskis.feature.welcome

import android.net.Uri
import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * STORY-2 (first_launch_scan, PLIUS-93), AC13: "Open settings" opens the app's own details page in the system
 * settings, Android's standard place to turn a permission on.
 */
@RunWith(AndroidJUnit4::class)
class Story2AppSettingsIntentTest {

    // AC13
    // GIVEN the package name lt.setkus.pliuskis
    // WHEN the settings intent is built
    // THEN its action is ACTION_APPLICATION_DETAILS_SETTINGS and its data is package:lt.setkus.pliuskis
    @Test
    fun testStory2_settingsIntentOpensAppDetails() {
        val intent = appSettingsIntent("lt.setkus.pliuskis")

        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals(Uri.parse("package:lt.setkus.pliuskis"), intent.data)
    }
}
