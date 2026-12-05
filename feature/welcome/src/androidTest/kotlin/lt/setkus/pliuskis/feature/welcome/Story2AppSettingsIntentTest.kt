package lt.setkus.pliuskis.feature.welcome

import android.net.Uri
import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Story2AppSettingsIntentTest {

    @Test
    fun testStory2_settingsIntentOpensAppDetails() {
        val intent = appSettingsIntent("lt.setkus.pliuskis")

        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals(Uri.parse("package:lt.setkus.pliuskis"), intent.data)
    }
}
