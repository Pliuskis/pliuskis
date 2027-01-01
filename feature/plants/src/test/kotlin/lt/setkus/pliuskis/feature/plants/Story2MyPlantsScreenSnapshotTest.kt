package lt.setkus.pliuskis.feature.plants

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import kotlinx.coroutines.runBlocking
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.plants.MyPlantsState
import lt.setkus.pliuskis.core.presentation.plants.PlantListItem
import org.junit.Rule
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

private val MONTY = PlantListItem(id = "monty", name = "Monty", secondLine = "Monstera")
private val SNAKE = PlantListItem(id = "snake", name = "Snake plant", secondLine = "Dracaena trifasciata")
private val ZAMIA = PlantListItem(id = "zamia", name = "Zamioculcas zamiifolia", secondLine = null)

private fun stripedPhoto(): ByteArray {
    val image = BufferedImage(600, 200, BufferedImage.TYPE_INT_RGB)
    val graphics = image.createGraphics()
    listOf(Color.RED, Color.GREEN, Color.BLUE).forEachIndexed { index, color ->
        graphics.color = color
        graphics.fillRect(index * 200, 0, 200, 200)
    }
    graphics.dispose()
    return ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
}

private fun decoded(bytes: ByteArray): Bitmap? = runBlocking { decodePlantPhoto(bytes, 450, 300) }

@Composable
private fun Themed(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    PliuskisTheme(darkTheme = darkTheme) { PliuskisBackground { content() } }
}

@Composable
private fun Card(photo: Bitmap?) {
    Box(modifier = Modifier.padding(16.dp).width(180.dp)) {
        PlantCard(plant = MONTY, photo = photo?.asImageBitmap())
    }
}

@Composable
private fun Screen(state: MyPlantsState) {
    MyPlantsScreen(state = state, loadPhoto = { null }, onBack = {}, onRetry = {}, onScanPlant = {})
}

class Story2MyPlantsScreenSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    @Test
    fun testStory2_cardWithPhotoCroppedToFillItsFrame() {
        val photo = checkNotNull(decoded(stripedPhoto()))

        paparazzi.snapshot { Themed { Card(photo) } }
    }

    @Test
    fun testStory2_cardWithoutPhoto() {
        paparazzi.snapshot { Themed { Card(photo = null) } }
    }

    @Test
    fun testStory2_cardWithAPhotoThatCannotBeDecoded() {
        val photo = decoded("not an image".encodeToByteArray())

        paparazzi.snapshot { Themed { Card(photo) } }
    }

    @Test
    fun testStory2_list() {
        paparazzi.snapshot { Themed { Screen(MyPlantsState.Content(listOf(MONTY, SNAKE, ZAMIA))) } }
    }

    @Test
    fun testStory2_listDark() {
        paparazzi.snapshot { Themed(darkTheme = true) { Screen(MyPlantsState.Content(listOf(MONTY, SNAKE, ZAMIA))) } }
    }

    @Test
    fun testStory2_failed() {
        paparazzi.snapshot { Themed { Screen(MyPlantsState.Error) } }
    }
}

class Story2MyPlantsLargeFontSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(fontScale = 2f))

    @Test
    fun testStory2_listFontScale200() {
        paparazzi.snapshot { Themed { Screen(MyPlantsState.Content(listOf(MONTY, SNAKE))) } }
    }
}
