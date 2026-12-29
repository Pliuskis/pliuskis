package lt.setkus.pliuskis.feature.scan.save

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.ide.common.rendering.api.SessionParams.RenderingMode
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.plants.SavePlantState
import org.junit.Rule
import org.junit.Test

private val ROOMS = listOf("Living room", "Bedroom", "Kitchen", "Bathroom", "Office")

private val Phone = DeviceConfig.PIXEL_5

private fun photo(): ImageBitmap {
    val bitmap = android.graphics.Bitmap.createBitmap(120, 90, android.graphics.Bitmap.Config.ARGB_8888)
    bitmap.eraseColor(android.graphics.Color.rgb(91, 140, 90))
    return bitmap.asImageBitmap()
}

private fun Paparazzi.snapshotSheet(
    state: SavePlantState,
    photo: ImageBitmap?,
    darkTheme: Boolean = false,
) {
    snapshot {
        PliuskisTheme(darkTheme = darkTheme) {
            PliuskisBackground {
                SavePlantSheetContent(plantName = "Monstera", state = state, photo = photo)
            }
        }
    }
}

class Story3SavePlantSheetSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = Phone, renderingMode = RenderingMode.SHRINK)

    @Test
    fun testStory3_emptySheetWithPhoto() {
        paparazzi.snapshotSheet(SavePlantState(rooms = ROOMS), photo())
    }

    @Test
    fun testStory3_sheetWithoutPhoto() {
        paparazzi.snapshotSheet(SavePlantState(rooms = ROOMS), null)
    }

    @Test
    fun testStory3_filledSheetWithARoomNameField() {
        val state = SavePlantState(rooms = ROOMS + "Hallway", nickname = "Monty", room = "Hallway", newRoom = "Att")

        paparazzi.snapshotSheet(state, photo())
    }

    @Test
    fun testStory3_saving() {
        paparazzi.snapshotSheet(SavePlantState(rooms = ROOMS, saving = true), photo())
    }

    @Test
    fun testStory3_saveFailed() {
        paparazzi.snapshotSheet(SavePlantState(rooms = ROOMS, room = "Kitchen", failed = true), photo())
    }

    @Test
    fun testStory3_emptySheetDark() {
        paparazzi.snapshotSheet(SavePlantState(rooms = ROOMS), photo(), darkTheme = true)
    }
}

class Story3SavePlantSheetLargeFontSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = Phone.copy(fontScale = 2f), renderingMode = RenderingMode.SHRINK)

    @Test
    fun testStory3_sheetFontScale200() {
        paparazzi.snapshotSheet(SavePlantState(rooms = ROOMS, room = "Kitchen"), photo())
    }
}
