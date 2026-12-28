package lt.setkus.pliuskis.feature.scan.save

import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource

private const val SETTING = "secure show_ime_with_hard_keyboard"

private fun shell(command: String): String {
    val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
    return ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes().decodeToString().trim() }
}

class Story3SavePlantKeyboardRule : ExternalResource() {
    private var previous = "null"

    override fun before() {
        previous = shell("settings get $SETTING")
        shell("settings put $SETTING 1")
    }

    override fun after() {
        shell(if (previous == "null") "settings delete $SETTING" else "settings put $SETTING $previous")
    }
}
