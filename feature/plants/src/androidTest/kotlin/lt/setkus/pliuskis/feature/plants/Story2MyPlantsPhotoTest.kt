package lt.setkus.pliuskis.feature.plants

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.max

private val UNDECODABLE = "not an image".encodeToByteArray()

@RunWith(AndroidJUnit4::class)
class Story2MyPlantsPhotoTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private fun frames(tag: String) = composeTestRule.onAllNodes(hasTestTag(tag), useUnmergedTree = true)

    private fun count(tag: String) = frames(tag).fetchSemanticsNodes().size

    @Test
    fun testStory2_aPhotoFillsItsFrameCroppedAndAPlantWithoutOneHasTheSameFrame() {
        composeTestRule.showMyPlants(
            state = { content(MONTY, SNAKE) },
            loadPhoto = { id -> if (id == "monty") imageBytes(1200, 200, Color.RED) else null },
        )
        composeTestRule.waitUntil(TIMEOUT_MILLIS) { count(PHOTO_TAG) == 1 }

        frames(PLACEHOLDER_TAG).assertCountEquals(1)
        val photo = frames(PHOTO_TAG)[0].fetchSemanticsNode().size
        val placeholder = frames(PLACEHOLDER_TAG)[0].fetchSemanticsNode().size
        assertEquals(placeholder, photo)
        val bitmap = frames(PHOTO_TAG)[0].captureToImage().asAndroidBitmap()
        val inset = bitmap.height / 8
        listOf(
            bitmap.width / 2 to inset,
            bitmap.width / 2 to bitmap.height - 1 - inset,
            inset to bitmap.height / 2,
            bitmap.width - 1 - inset to bitmap.height / 2,
        ).forEach { (x, y) ->
            assertEquals("pixel $x,$y is not the photo", Color.RED, bitmap.getPixel(x, y))
        }
    }

    @Test
    fun testStory2_aPhotoThatCannotBeDecodedShowsThePlantIconInTheSameFrame() {
        val asked = mutableListOf<String>()
        composeTestRule.showMyPlants(
            state = { content(MONTY) },
            loadPhoto = { id ->
                asked += id
                UNDECODABLE
            },
        )

        composeTestRule.waitUntil(TIMEOUT_MILLIS) { asked.isNotEmpty() }
        composeTestRule.waitForIdle()

        frames(PLACEHOLDER_TAG).assertCountEquals(1)
        frames(PHOTO_TAG).assertCountEquals(0)
    }

    private fun assertDecodedToTheFrame(
        sourceWidth: Int,
        sourceHeight: Int,
        frameWidth: Int,
        frameHeight: Int,
    ) {
        val bytes = imageBytes(sourceWidth, sourceHeight, Color.GREEN)

        val decoded = runBlocking { decodePlantPhoto(bytes, frameWidth, frameHeight) }

        assertNotNull(decoded)
        val bitmap = checkNotNull(decoded)
        val scale = max(frameWidth.toFloat() / sourceWidth, frameHeight.toFloat() / sourceHeight)
        val coverWidth = sourceWidth * scale
        assertTrue(
            "${bitmap.width}x${bitmap.height} is not about the size shown, $frameWidth x $frameHeight",
            bitmap.width >= coverWidth - 1 && bitmap.width <= coverWidth * 2 + 1,
        )
    }

    @Test
    fun testStory2_aLargePhotoIsDecodedToAboutTheSizeShown() {
        assertDecodedToTheFrame(4000, 3000, 180, 120)
        assertDecodedToTheFrame(3000, 4000, 320, 200)
    }

    @Test
    fun testStory2_bytesThatAreNotAnImageDecodeToNothing() {
        assertNull(runBlocking { decodePlantPhoto(UNDECODABLE, 180, 120) })
        assertNull(runBlocking { decodePlantPhoto(ByteArray(0), 180, 120) })
    }
}
