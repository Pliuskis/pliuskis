package lt.setkus.pliuskis.feature.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.camera.CameraUiState
import lt.setkus.pliuskis.core.presentation.camera.FlashMode
import lt.setkus.pliuskis.core.presentation.camera.GuideMode
import org.junit.Rule
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import java.awt.Color as AwtColor

private const val PHOTO_WIDTH = 240
private const val PHOTO_HEIGHT = 320
private const val LEAF_INSET = 40
private val PREVIEW_PLACEHOLDER = Color(0xFF4F6B52)
private val PHOTO_BACKGROUNDS =
    listOf(
        AwtColor(0x6B, 0x8F, 0x4E),
        AwtColor(0x8A, 0x6D, 0x3B),
        AwtColor(0x3E, 0x6E, 0x8C),
    )
private val PHOTO_LEAF = AwtColor(0x2F, 0x5D, 0x2A)

class Story3CameraScreenSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    private fun photo(index: Int): ByteArray {
        val image = BufferedImage(PHOTO_WIDTH, PHOTO_HEIGHT, BufferedImage.TYPE_INT_RGB)
        val graphics = image.createGraphics()
        graphics.color = PHOTO_BACKGROUNDS[index]
        graphics.fillRect(0, 0, PHOTO_WIDTH, PHOTO_HEIGHT)
        graphics.color = PHOTO_LEAF
        graphics.fillOval(LEAF_INSET, LEAF_INSET, PHOTO_WIDTH - 2 * LEAF_INSET, PHOTO_HEIGHT - 2 * LEAF_INSET)
        graphics.dispose()
        val output = ByteArrayOutputStream()
        ImageIO.write(image, "jpg", output)
        return output.toByteArray()
    }

    private fun photos(count: Int): List<ByteArray> = List(count) { photo(it) }

    @Composable
    private fun PreviewPlaceholder() {
        Box(modifier = Modifier.fillMaxSize().background(PREVIEW_PLACEHOLDER))
    }

    private fun snapshot(
        state: CameraUiState,
        cameraAvailable: Boolean = true,
    ) {
        paparazzi.snapshot {
            PliuskisTheme(darkTheme = false) {
                PliuskisBackground {
                    CameraScreen(
                        state = state,
                        cameraAvailable = cameraAvailable,
                        preview = { PreviewPlaceholder() },
                        onSelectGuide = {},
                        onToggleFlash = {},
                        onTakePhoto = {},
                        onChooseFromGallery = {},
                        onRemovePhoto = {},
                        onIdentify = {},
                        onTryAgain = {},
                        onClose = {},
                    )
                }
            }
        }
    }

    @Test
    fun testStory3_wholePlantWithNoPhotos() {
        snapshot(CameraUiState(guide = GuideMode.WHOLE_PLANT))
    }

    @Test
    fun testStory3_leafWithNoPhotos() {
        snapshot(CameraUiState(guide = GuideMode.LEAF))
    }

    @Test
    fun testStory3_twoPhotos() {
        snapshot(CameraUiState(photos = photos(2)))
    }

    @Test
    fun testStory3_threePhotosDisableShutterAndGallery() {
        snapshot(CameraUiState(photos = photos(3)))
    }

    @Test
    fun testStory3_flashOn() {
        snapshot(CameraUiState(flash = FlashMode.ON))
    }

    @Test
    fun testStory3_tipsSheet() {
        snapshot(CameraUiState(tipsVisible = true))
    }

    @Test
    fun testStory3_cameraUnavailableWithOnePhoto() {
        snapshot(CameraUiState(photos = photos(1)), cameraAvailable = false)
    }
}
