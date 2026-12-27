package lt.setkus.pliuskis.feature.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.app.ActivityOptionsCompat
import androidx.exifinterface.media.ExifInterface
import androidx.test.platform.app.InstrumentationRegistry
import lt.setkus.pliuskis.core.presentation.camera.FlashMode
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

private const val FIXTURE_WIDTH = 640
private const val FIXTURE_HEIGHT = 480
private const val FIXTURE_JPEG_QUALITY = 90
private const val FIXTURE_LATITUDE = 54.6872
private const val FIXTURE_LONGITUDE = 25.2797
private const val FIXTURE_MAKE = "TestMake"
private const val FIXTURE_MODEL = "TestModel"
private const val BYTE_MASK = 0xFF
private const val CHANNEL_HIGH = 180
private const val CHANNEL_LOW = 90
private const val EXIF_HEADER = "Exif\u0000\u0000"

private val fixtureCounter = AtomicInteger()

class FakeCameraCapture(
    private val photos: List<ByteArray> = listOf(fixtureJpeg(android.graphics.Color.GREEN)),
    private val available: Boolean = true,
) : CameraCapture {
    val flashModes: MutableList<FlashMode> = CopyOnWriteArrayList()

    override fun isAvailable(context: Context): Boolean = available

    @Composable
    override fun Preview(modifier: Modifier) {
        Box(modifier = modifier.background(Color.DarkGray))
    }

    override suspend fun takePhoto(flash: FlashMode): ByteArray? {
        val photo = photos[flashModes.size % photos.size]
        flashModes += flash
        return photo
    }
}

class FakePhotoPickerRegistry : ActivityResultRegistry() {
    @Volatile
    var answer: Uri? = null

    val pickerRequests: MutableList<PickVisualMediaRequest> = CopyOnWriteArrayList()

    override fun <I, O> onLaunch(
        requestCode: Int,
        contract: ActivityResultContract<I, O>,
        input: I,
        options: ActivityOptionsCompat?,
    ) {
        check(contract is ActivityResultContracts.PickVisualMedia) { "Unexpected contract $contract" }
        pickerRequests += input as PickVisualMediaRequest
        dispatchResult(requestCode, answer)
    }
}

fun fixtureJpeg(
    color: Int,
    withGps: Boolean = false,
): ByteArray {
    val bitmap = Bitmap.createBitmap(FIXTURE_WIDTH, FIXTURE_HEIGHT, Bitmap.Config.ARGB_8888)
    Canvas(bitmap).drawColor(color)
    val file = File(cacheDir(), "story3-fixture-${fixtureCounter.incrementAndGet()}.jpg")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, FIXTURE_JPEG_QUALITY, it) }
    bitmap.recycle()
    if (withGps) {
        ExifInterface(file).apply {
            setLatLong(FIXTURE_LATITUDE, FIXTURE_LONGITUDE)
            setAttribute(ExifInterface.TAG_MAKE, FIXTURE_MAKE)
            setAttribute(ExifInterface.TAG_MODEL, FIXTURE_MODEL)
            saveAttributes()
        }
    }
    val bytes = file.readBytes()
    file.delete()
    return bytes
}

fun fixtureUri(color: Int): Uri {
    val file = File(cacheDir(), "story3-gallery-${fixtureCounter.incrementAndGet()}.jpg")
    file.writeBytes(fixtureJpeg(color))
    return Uri.fromFile(file)
}

fun ByteArray.startsWithJpegSignature(): Boolean =
    size >= 3 &&
        (this[0].toInt() and BYTE_MASK) == 0xFF &&
        (this[1].toInt() and BYTE_MASK) == 0xD8 &&
        (this[2].toInt() and BYTE_MASK) == 0xFF

fun ByteArray.containsExifHeader(): Boolean {
    val header = EXIF_HEADER.encodeToByteArray()
    val lastStart = size - header.size
    return (0..lastStart).any { start -> header.indices.all { this[start + it] == header[it] } }
}

fun ByteArray.hasLocation(): Boolean = ExifInterface(inputStream()).latLong != null

fun ByteArray.centerIsRed(): Boolean = centerPixel().let { red(it) > CHANNEL_HIGH && blue(it) < CHANNEL_LOW }

fun ByteArray.centerIsBlue(): Boolean = centerPixel().let { blue(it) > CHANNEL_HIGH && red(it) < CHANNEL_LOW }

private fun ByteArray.centerPixel(): Int {
    val bitmap = checkNotNull(BitmapFactory.decodeByteArray(this, 0, size)) { "the photo must decode" }
    val pixel = bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
    bitmap.recycle()
    return pixel
}

private fun red(pixel: Int): Int = android.graphics.Color.red(pixel)

private fun blue(pixel: Int): Int = android.graphics.Color.blue(pixel)

private fun cacheDir(): File = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
