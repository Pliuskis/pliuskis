package lt.setkus.pliuskis.data.photo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.random.Random

private const val GPS_STORED_WIDTH = 3000
private const val GPS_STORED_HEIGHT = 2000
private const val GPS_BLOCK_SIZE = 300
private const val GPS_LATITUDE = 54.6872
private const val GPS_LONGITUDE = 25.2797
private const val GPS_MAKE = "TestMake"
private const val GPS_MODEL = "TestModel"
private const val GPS_DATE_TIME_ORIGINAL = "2026:12:05 10:00:00"
private const val FIXTURE_JPEG_QUALITY = 95
private const val MIN_OUTPUT_PIXELS = 950_000L
private const val MAX_OUTPUT_PIXELS = 1_000_000L
private const val MAX_OUTPUT_BYTES = 1_048_576
private val EXPECTED_GPS_WIDTHS = 816..817
private val EXPECTED_GPS_HEIGHTS = 1224..1225
private const val SMALL_WIDTH = 800
private const val SMALL_HEIGHT = 600
private const val NOISE_WIDTH = 4000
private const val NOISE_HEIGHT = 3000
private const val NOISE_SEED = 42
private const val OPAQUE = 0xFF000000.toInt()
private const val RGB_RANGE = 0x1000000
private const val SAMPLE_EDGE_FRACTION = 0.05
private const val SAMPLE_TOP_FRACTION = 0.03
private const val BRIGHT = 200
private const val DARK = 60

@RunWith(AndroidJUnit4::class)
class Story2AndroidPhotoProcessorTest {
    private val processor: PhotoProcessor = AndroidPhotoProcessor()

    private val cacheDir: File
        get() = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir

    @Test
    fun testStory2_gpsFixtureComesOutAsJpeg() {
        val output = process(gpsFixture())

        assertTrue("output must start with FF D8 FF", output.startsWithJpegSignature())
    }

    @Test
    fun testStory2_gpsFixtureComesOutPortraitNearOneMegapixel() {
        val output = process(gpsFixture())

        val size = decodedSize(output)
        assertTrue("expected portrait, got ${size.first} x ${size.second}", size.first < size.second)
        val pixels = size.first.toLong() * size.second
        assertTrue("expected 950,000 to 1,000,000 pixels, got $pixels", pixels in MIN_OUTPUT_PIXELS..MAX_OUTPUT_PIXELS)
    }

    @Test
    fun testStory2_gpsFixtureStoredTopLeftBlockEndsUpTopRight() {
        val output = process(gpsFixture())

        val bitmap = checkNotNull(BitmapFactory.decodeByteArray(output, 0, output.size)) { "output must decode" }
        val y = (bitmap.height * SAMPLE_TOP_FRACTION).toInt()
        val rightX = bitmap.width - 1 - (bitmap.width * SAMPLE_EDGE_FRACTION).toInt()
        val leftX = (bitmap.width * SAMPLE_EDGE_FRACTION).toInt()
        val topRight = bitmap.getPixel(rightX, y)
        val topLeft = bitmap.getPixel(leftX, y)
        bitmap.recycle()

        assertTrue("expected red near the top-right corner, got ${describe(topRight)}", isRed(topRight))
        assertTrue("expected white near the top-left corner, got ${describe(topLeft)}", isWhite(topLeft))
    }

    @Test
    fun testStory2_gpsFixtureHasNoApp1App13OrCommentSegment() {
        val fixture = gpsFixture()
        assertTrue("fixture must carry EXIF", fixture.containsExifHeader())
        assertTrue("fixture must carry XMP", fixture.containsXmpNamespace())
        assertTrue("fixture must carry APP13", MARKER_APP13 in fixture.headerMarkers())
        assertTrue("fixture must carry a comment", MARKER_COMMENT in fixture.headerMarkers())

        val output = process(fixture)

        val markers = output.headerMarkers()
        assertTrue("output segments must be readable up to the scan, got $markers", MARKER_START_OF_SCAN in markers)
        assertFalse("output must not contain Exif\\0\\0", output.containsExifHeader())
        assertFalse("output must not contain the XMP namespace", output.containsXmpNamespace())
        assertFalse("output must have no APP1 segment, got $markers", MARKER_APP1 in markers)
        assertFalse("output must have no APP13 segment, got $markers", MARKER_APP13 in markers)
        assertFalse("output must have no comment segment, got $markers", MARKER_COMMENT in markers)
    }

    @Test
    fun testStory2_gpsFixtureOutputHasNoLocationDeviceDateOrRotation() {
        val fixture = gpsFixture()
        val fixtureExif = ExifInterface(ByteArrayInputStream(fixture))
        assertNotNull("fixture must carry a location", fixtureExif.latLong)
        assertEquals(GPS_MODEL, fixtureExif.getAttribute(ExifInterface.TAG_MODEL))

        val exif = ExifInterface(ByteArrayInputStream(process(fixture)))

        assertNull("output must have no location", exif.latLong)
        assertNull("output must have no GPS latitude", exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE))
        assertNull("output must have no GPS longitude", exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE))
        assertNull("output must have no Make", exif.getAttribute(ExifInterface.TAG_MAKE))
        assertNull("output must have no Model", exif.getAttribute(ExifInterface.TAG_MODEL))
        assertNull("output must have no DateTimeOriginal", exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))
        val orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED)
        assertTrue(
            "orientation must be undefined or normal, got $orientation",
            orientation == ExifInterface.ORIENTATION_UNDEFINED || orientation == ExifInterface.ORIENTATION_NORMAL,
        )
    }

    @Test
    fun testStory2_smallPngKeepsItsSizeAsJpegWithoutApp1() {
        val output = process(smallPng())

        assertTrue("output must start with FF D8 FF", output.startsWithJpegSignature())
        assertFalse("output must have no APP1 segment", MARKER_APP1 in output.headerMarkers())
        assertEquals(SMALL_WIDTH to SMALL_HEIGHT, decodedSize(output))
    }

    @Test
    fun testStory2_randomNoiseJpegStaysWithinByteAndPixelCaps() {
        val fixture = noiseJpeg()
        assertTrue("fixture must be larger than the byte cap, got ${fixture.size}", fixture.size > MAX_OUTPUT_BYTES)

        val output = process(fixture)

        assertTrue("output must start with FF D8 FF", output.startsWithJpegSignature())
        assertTrue("expected at most 1,048,576 bytes, got ${output.size}", output.size <= MAX_OUTPUT_BYTES)
        val size = decodedSize(output)
        val pixels = size.first.toLong() * size.second
        assertTrue("expected at most 1,000,000 pixels, got $pixels", pixels <= MAX_OUTPUT_PIXELS)
    }

    @Test
    fun testStory2_gpsFixtureGivesTheSizeBothAppsShare() {
        val size = decodedSize(process(gpsFixture()))

        assertTrue("expected width 816 or 817, got ${size.first}", size.first in EXPECTED_GPS_WIDTHS)
        assertTrue("expected height 1224 or 1225, got ${size.second}", size.second in EXPECTED_GPS_HEIGHTS)
    }

    private fun process(source: ByteArray): ByteArray =
        checkNotNull(processor.process(source)) {
            "the processor must accept the fixture"
        }

    private fun decodedSize(jpeg: ByteArray): Pair<Int, Int> {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, options)
        return options.outWidth to options.outHeight
    }

    private fun gpsFixture(): ByteArray {
        val bitmap = Bitmap.createBitmap(GPS_STORED_WIDTH, GPS_STORED_HEIGHT, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(Color.WHITE)
            drawRect(0f, 0f, GPS_BLOCK_SIZE.toFloat(), GPS_BLOCK_SIZE.toFloat(), Paint().apply { color = Color.RED })
        }
        val file = File.createTempFile("story2-gps", ".jpg", cacheDir)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, FIXTURE_JPEG_QUALITY, it) }
        bitmap.recycle()
        ExifInterface(file).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            setLatLong(GPS_LATITUDE, GPS_LONGITUDE)
            setAttribute(ExifInterface.TAG_MAKE, GPS_MAKE)
            setAttribute(ExifInterface.TAG_MODEL, GPS_MODEL)
            setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, GPS_DATE_TIME_ORIGINAL)
            saveAttributes()
        }
        val bytes = file.readBytes()
        file.delete()
        return bytes.withSegmentsAfterAppSegments(xmpSegment(), iptcSegment(), commentSegment())
    }

    private fun smallPng(): ByteArray {
        val bitmap = Bitmap.createBitmap(SMALL_WIDTH, SMALL_HEIGHT, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(Color.GREEN)
            drawRect(0f, 0f, SMALL_WIDTH / 2f, SMALL_HEIGHT / 2f, Paint().apply { color = Color.BLUE })
        }
        val bytes = compress(bitmap, Bitmap.CompressFormat.PNG)
        bitmap.recycle()
        return bytes
    }

    private fun noiseJpeg(): ByteArray {
        val bitmap = Bitmap.createBitmap(NOISE_WIDTH, NOISE_HEIGHT, Bitmap.Config.ARGB_8888)
        val random = Random(NOISE_SEED)
        val row = IntArray(NOISE_WIDTH)
        repeat(NOISE_HEIGHT) { y ->
            row.indices.forEach { x -> row[x] = OPAQUE or random.nextInt(RGB_RANGE) }
            bitmap.setPixels(row, 0, NOISE_WIDTH, 0, y, NOISE_WIDTH, 1)
        }
        val bytes = compress(bitmap, Bitmap.CompressFormat.JPEG)
        bitmap.recycle()
        return bytes
    }

    private fun compress(
        bitmap: Bitmap,
        format: Bitmap.CompressFormat,
    ): ByteArray {
        val stream = ByteArrayOutputStream()
        bitmap.compress(format, FIXTURE_JPEG_QUALITY, stream)
        return stream.toByteArray()
    }

    private fun isRed(color: Int): Boolean =
        Color.red(color) > BRIGHT && Color.green(color) < DARK && Color.blue(color) < DARK

    private fun isWhite(color: Int): Boolean =
        Color.red(color) > BRIGHT && Color.green(color) > BRIGHT && Color.blue(color) > BRIGHT

    private fun describe(color: Int): String = "rgb(${Color.red(color)}, ${Color.green(color)}, ${Color.blue(color)})"
}
