@file:OptIn(ExperimentalForeignApi::class)

package lt.setkus.pliuskis.data.photo

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeInRange
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.longs.shouldBeInRange
import io.kotest.matchers.longs.shouldBeLessThanOrEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.get
import kotlinx.cinterop.plus
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import lt.setkus.pliuskis.data.mqttclient.toByteArray
import lt.setkus.pliuskis.data.mqttclient.toNSData
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFMutableDataRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFRetain
import platform.CoreFoundation.CFStringRef
import platform.CoreGraphics.CGBitmapContextCreate
import platform.CoreGraphics.CGBitmapContextCreateImage
import platform.CoreGraphics.CGBitmapContextGetBytesPerRow
import platform.CoreGraphics.CGBitmapContextGetData
import platform.CoreGraphics.CGColorSpaceCreateDeviceRGB
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGContextDrawImage
import platform.CoreGraphics.CGContextFillRect
import platform.CoreGraphics.CGContextRef
import platform.CoreGraphics.CGContextRelease
import platform.CoreGraphics.CGContextSetRGBFillColor
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGImageGetHeight
import platform.CoreGraphics.CGImageGetWidth
import platform.CoreGraphics.CGImageRef
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.CGRectMake
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSMutableData
import platform.Foundation.NSNumber
import platform.ImageIO.CGImageDestinationAddImage
import platform.ImageIO.CGImageDestinationCreateWithData
import platform.ImageIO.CGImageDestinationFinalize
import platform.ImageIO.CGImageSourceCopyPropertiesAtIndex
import platform.ImageIO.CGImageSourceCreateImageAtIndex
import platform.ImageIO.CGImageSourceCreateWithData
import platform.ImageIO.CGImageSourceRef
import platform.ImageIO.kCGImageDestinationLossyCompressionQuality
import platform.ImageIO.kCGImagePropertyExifDateTimeOriginal
import platform.ImageIO.kCGImagePropertyExifDictionary
import platform.ImageIO.kCGImagePropertyGPSDictionary
import platform.ImageIO.kCGImagePropertyGPSLatitude
import platform.ImageIO.kCGImagePropertyGPSLatitudeRef
import platform.ImageIO.kCGImagePropertyGPSLongitude
import platform.ImageIO.kCGImagePropertyGPSLongitudeRef
import platform.ImageIO.kCGImagePropertyOrientation
import platform.ImageIO.kCGImagePropertyTIFFDictionary
import platform.ImageIO.kCGImagePropertyTIFFMake
import platform.ImageIO.kCGImagePropertyTIFFModel
import platform.posix.memcpy
import kotlin.random.Random

private const val GPS_STORED_WIDTH = 3000
private const val GPS_STORED_HEIGHT = 2000
private const val GPS_BLOCK_SIZE = 300
private const val GPS_LATITUDE = 54.6872
private const val GPS_LONGITUDE = 25.2797
private const val GPS_MAKE = "TestMake"
private const val GPS_MODEL = "TestModel"
private const val GPS_DATE_TIME_ORIGINAL = "2026:12:05 10:00:00"
private const val ROTATE_90_CLOCKWISE = 6
private const val UPRIGHT = 1
private const val FIXTURE_QUALITY = 0.95
private const val MIN_OUTPUT_PIXELS = 950_000L
private const val MAX_OUTPUT_PIXELS = 1_000_000L
private const val MAX_OUTPUT_BYTES = 1_048_576
private const val HEIC_WIDTH = 4032
private const val HEIC_HEIGHT = 3024
private const val SMALL_WIDTH = 800
private const val SMALL_HEIGHT = 600
private const val NOISE_WIDTH = 4000
private const val NOISE_HEIGHT = 3000
private const val NOISE_SEED = 42
private const val BYTES_PER_PIXEL = 4
private const val BITS_PER_COMPONENT = 8
private const val SAMPLE_EDGE_FRACTION = 0.05
private const val SAMPLE_TOP_FRACTION = 0.03
private const val BRIGHT = 200
private const val DARK = 60
private const val TYPE_JPEG = "public.jpeg"
private const val TYPE_PNG = "public.png"
private const val TYPE_HEIC = "public.heic"
private val EXPECTED_GPS_WIDTHS = 816..817
private val EXPECTED_GPS_HEIGHTS = 1224..1225

private data class SampledRgb(
    val red: Int,
    val green: Int,
    val blue: Int,
) {
    val isRed: Boolean get() = red > BRIGHT && green < DARK && blue < DARK
    val isWhite: Boolean get() = red > BRIGHT && green > BRIGHT && blue > BRIGHT
}

private data class OutputSize(
    val width: Int,
    val height: Int,
) {
    val pixels: Long get() = width.toLong() * height
}

class Story2IosPhotoProcessorTest :
    FunSpec({

        val processor: PhotoProcessor = IosPhotoProcessor()

        fun process(source: ByteArray): ByteArray = processor.process(source).shouldNotBeNull()

        test("testStory2_gpsFixtureComesOutAsJpeg") {
            process(gpsFixture()).startsWithJpegSignature() shouldBe true
        }

        test("testStory2_gpsFixtureComesOutPortraitNearOneMegapixel") {
            val size = imageSize(process(gpsFixture()))

            size.width shouldBeLessThan size.height
            size.pixels shouldBeInRange MIN_OUTPUT_PIXELS..MAX_OUTPUT_PIXELS
        }

        test("testStory2_gpsFixtureStoredTopLeftBlockEndsUpTopRight") {
            val output = process(gpsFixture())
            val size = imageSize(output)
            val y = (size.height * SAMPLE_TOP_FRACTION).toInt()
            val rightX = size.width - 1 - (size.width * SAMPLE_EDGE_FRACTION).toInt()
            val leftX = (size.width * SAMPLE_EDGE_FRACTION).toInt()

            val (topRight, topLeft) = samplePixels(output, listOf(rightX to y, leftX to y))

            topRight.isRed shouldBe true
            topLeft.isWhite shouldBe true
        }

        test("testStory2_gpsFixtureHasNoApp1App13OrCommentSegment") {
            val fixture = gpsFixture()
            fixture.containsExifHeader() shouldBe true
            fixture.containsXmpNamespace() shouldBe true
            fixture.headerMarkers() shouldContain MARKER_APP13
            fixture.headerMarkers() shouldContain MARKER_COMMENT

            val output = process(fixture)

            val markers = output.headerMarkers()
            markers shouldContain MARKER_START_OF_SCAN
            output.containsExifHeader() shouldBe false
            output.containsXmpNamespace() shouldBe false
            markers shouldNotContain MARKER_APP1
            markers shouldNotContain MARKER_APP13
            markers shouldNotContain MARKER_COMMENT
        }

        test("testStory2_gpsFixtureOutputHasNoLocationDeviceDateOrRotation") {
            val fixture = gpsFixture()
            val fixtureProperties = imageProperties(fixture)
            fixtureProperties[key(kCGImagePropertyGPSDictionary)].shouldNotBeNull()
            intOf(fixtureProperties[key(kCGImagePropertyOrientation)]) shouldBe ROTATE_90_CLOCKWISE
            dictionaryOf(fixtureProperties, kCGImagePropertyTIFFDictionary)[key(kCGImagePropertyTIFFModel)] shouldBe
                GPS_MODEL

            val properties = imageProperties(process(fixture))

            properties[key(kCGImagePropertyGPSDictionary)].shouldBeNull()
            dictionaryOf(properties, kCGImagePropertyTIFFDictionary)[key(kCGImagePropertyTIFFMake)].shouldBeNull()
            dictionaryOf(properties, kCGImagePropertyTIFFDictionary)[key(kCGImagePropertyTIFFModel)].shouldBeNull()
            dictionaryOf(properties, kCGImagePropertyExifDictionary)[key(kCGImagePropertyExifDateTimeOriginal)]
                .shouldBeNull()
            (intOf(properties[key(kCGImagePropertyOrientation)]) ?: UPRIGHT) shouldBe UPRIGHT
        }

        test("testStory2_heicWithLocationComesOutAsJpegWithinPixelLimitAndNoLocation") {
            val fixture = heicFixture()
            imageProperties(fixture)[key(kCGImagePropertyGPSDictionary)].shouldNotBeNull()

            val output = process(fixture)

            output.startsWithJpegSignature() shouldBe true
            imageSize(output).pixels shouldBeLessThanOrEqual MAX_OUTPUT_PIXELS
            imageProperties(output)[key(kCGImagePropertyGPSDictionary)].shouldBeNull()
        }

        test("testStory2_smallPngKeepsItsSizeAsJpeg") {
            val output = process(smallPng())

            output.startsWithJpegSignature() shouldBe true
            imageSize(output) shouldBe OutputSize(SMALL_WIDTH, SMALL_HEIGHT)
        }

        test("testStory2_randomNoiseJpegStaysWithinByteCap") {
            val fixture = noiseJpeg()
            fixture.size shouldBeGreaterThan MAX_OUTPUT_BYTES

            val output = process(fixture)

            output.startsWithJpegSignature() shouldBe true
            output.size shouldBeLessThanOrEqual MAX_OUTPUT_BYTES
        }

        test("testStory2_gpsFixtureGivesTheSizeBothAppsShare") {
            val size = imageSize(process(gpsFixture()))

            size.width shouldBeInRange EXPECTED_GPS_WIDTHS
            size.height shouldBeInRange EXPECTED_GPS_HEIGHTS
        }
    })

private fun key(constant: CFStringRef?): String = CFBridgingRelease(CFRetain(constant)) as String

private fun intOf(value: Any?): Int? =
    when (value) {
        is NSNumber -> value.intValue
        is Number -> value.toInt()
        else -> null
    }

private fun dictionaryOf(
    properties: Map<*, *>,
    constant: CFStringRef?,
): Map<*, *> {
    val nested = properties[key(constant)]
    return if (nested == null) emptyMap<Any?, Any?>() else nested.shouldBeInstanceOf<Map<*, *>>()
}

private fun gpsFixture(): ByteArray {
    val image =
        drawImage(GPS_STORED_WIDTH, GPS_STORED_HEIGHT) { context ->
            CGContextSetRGBFillColor(context, 1.0, 1.0, 1.0, 1.0)
            CGContextFillRect(context, CGRectMake(0.0, 0.0, GPS_STORED_WIDTH.toDouble(), GPS_STORED_HEIGHT.toDouble()))
            CGContextSetRGBFillColor(context, 1.0, 0.0, 0.0, 1.0)
            CGContextFillRect(
                context,
                CGRectMake(
                    0.0,
                    (GPS_STORED_HEIGHT - GPS_BLOCK_SIZE).toDouble(),
                    GPS_BLOCK_SIZE.toDouble(),
                    GPS_BLOCK_SIZE.toDouble(),
                ),
            )
        }
    val properties =
        mapOf(
            key(kCGImageDestinationLossyCompressionQuality) to NSNumber(double = FIXTURE_QUALITY),
            key(kCGImagePropertyOrientation) to NSNumber(int = ROTATE_90_CLOCKWISE),
            key(kCGImagePropertyTIFFDictionary) to
                mapOf(
                    key(kCGImagePropertyTIFFMake) to GPS_MAKE,
                    key(kCGImagePropertyTIFFModel) to GPS_MODEL,
                ),
            key(kCGImagePropertyExifDictionary) to
                mapOf(
                    key(kCGImagePropertyExifDateTimeOriginal) to GPS_DATE_TIME_ORIGINAL,
                ),
            key(kCGImagePropertyGPSDictionary) to gpsDictionary(),
        )
    val jpeg = encode(image, TYPE_JPEG, properties)
    CGImageRelease(image)
    return jpeg.withSegmentsAfterAppSegments(xmpSegment(), iptcSegment(), commentSegment())
}

private fun gpsDictionary(): Map<String, Any> =
    mapOf(
        key(kCGImagePropertyGPSLatitude) to NSNumber(double = GPS_LATITUDE),
        key(kCGImagePropertyGPSLatitudeRef) to "N",
        key(kCGImagePropertyGPSLongitude) to NSNumber(double = GPS_LONGITUDE),
        key(kCGImagePropertyGPSLongitudeRef) to "E",
    )

private fun heicFixture(): ByteArray {
    val image =
        drawImage(HEIC_WIDTH, HEIC_HEIGHT) { context ->
            CGContextSetRGBFillColor(context, 0.2, 0.6, 0.2, 1.0)
            CGContextFillRect(context, CGRectMake(0.0, 0.0, HEIC_WIDTH.toDouble(), HEIC_HEIGHT.toDouble()))
            CGContextSetRGBFillColor(context, 0.9, 0.8, 0.1, 1.0)
            CGContextFillRect(context, CGRectMake(0.0, 0.0, HEIC_WIDTH / 2.0, HEIC_HEIGHT / 2.0))
        }
    val heic = encode(image, TYPE_HEIC, mapOf(key(kCGImagePropertyGPSDictionary) to gpsDictionary()))
    CGImageRelease(image)
    return heic
}

private fun smallPng(): ByteArray {
    val image =
        drawImage(SMALL_WIDTH, SMALL_HEIGHT) { context ->
            CGContextSetRGBFillColor(context, 0.0, 0.8, 0.0, 1.0)
            CGContextFillRect(context, CGRectMake(0.0, 0.0, SMALL_WIDTH.toDouble(), SMALL_HEIGHT.toDouble()))
            CGContextSetRGBFillColor(context, 0.0, 0.0, 0.9, 1.0)
            CGContextFillRect(context, CGRectMake(0.0, 0.0, SMALL_WIDTH / 2.0, SMALL_HEIGHT / 2.0))
        }
    val png = encode(image, TYPE_PNG, null)
    CGImageRelease(image)
    return png
}

private fun noiseJpeg(): ByteArray {
    val random = Random(NOISE_SEED)
    val image =
        drawImage(NOISE_WIDTH, NOISE_HEIGHT) { context ->
            val data =
                checkNotNull(CGBitmapContextGetData(context)) { "the bitmap context must have memory" }
                    .reinterpret<UByteVar>()
            val bytesPerRow = CGBitmapContextGetBytesPerRow(context).toInt()
            val row = ByteArray(bytesPerRow)
            repeat(NOISE_HEIGHT) { y ->
                random.nextBytes(row)
                row.usePinned { memcpy(data + y * bytesPerRow, it.addressOf(0), bytesPerRow.toULong()) }
            }
        }
    val jpeg =
        encode(
            image,
            TYPE_JPEG,
            mapOf(key(kCGImageDestinationLossyCompressionQuality) to NSNumber(double = FIXTURE_QUALITY)),
        )
    CGImageRelease(image)
    return jpeg
}

private fun drawImage(
    width: Int,
    height: Int,
    draw: (CGContextRef?) -> Unit,
): CGImageRef? {
    val colorSpace = CGColorSpaceCreateDeviceRGB()
    val context =
        CGBitmapContextCreate(
            null,
            width.toULong(),
            height.toULong(),
            BITS_PER_COMPONENT.toULong(),
            0u,
            colorSpace,
            CGImageAlphaInfo.kCGImageAlphaNoneSkipLast.value,
        )
    draw(context)
    val image = CGBitmapContextCreateImage(context)
    CGContextRelease(context)
    CGColorSpaceRelease(colorSpace)
    return checkNotNull(image) { "the fixture image must be drawn" }
}

private fun encode(
    image: CGImageRef?,
    type: String,
    properties: Map<String, Any>?,
): ByteArray {
    val data = NSMutableData()
    val cfData = CFBridgingRetain(data) as CFMutableDataRef?
    val cfType = CFBridgingRetain(type) as CFStringRef?
    val cfProperties = properties?.let { CFBridgingRetain(it) as CFDictionaryRef? }
    val destination =
        checkNotNull(CGImageDestinationCreateWithData(cfData, cfType, 1u, null)) {
            "ImageIO must encode $type"
        }
    CGImageDestinationAddImage(destination, image, cfProperties)
    val finalized = CGImageDestinationFinalize(destination)
    CFRelease(destination)
    cfProperties?.let { CFRelease(it) }
    CFRelease(cfType)
    CFRelease(cfData)
    check(finalized) { "ImageIO must finish the $type fixture" }
    return data.toByteArray()
}

private fun <T> withImageSource(
    bytes: ByteArray,
    read: (CGImageSourceRef?) -> T,
): T {
    val cfData = CFBridgingRetain(bytes.toNSData()) as CFDataRef?
    val source = checkNotNull(CGImageSourceCreateWithData(cfData, null)) { "ImageIO must read the image" }
    val result = read(source)
    CFRelease(source)
    CFRelease(cfData)
    return result
}

private fun imageProperties(bytes: ByteArray): Map<*, *> =
    withImageSource(bytes) { source ->
        val properties = CFBridgingRelease(CGImageSourceCopyPropertiesAtIndex(source, 0u, null))
        properties.shouldBeInstanceOf<Map<*, *>>()
    }

private fun imageSize(bytes: ByteArray): OutputSize =
    withImageSource(bytes) { source ->
        val image = checkNotNull(CGImageSourceCreateImageAtIndex(source, 0u, null)) { "the image must decode" }
        val size = OutputSize(CGImageGetWidth(image).toInt(), CGImageGetHeight(image).toInt())
        CGImageRelease(image)
        size
    }

private fun samplePixels(
    bytes: ByteArray,
    points: List<Pair<Int, Int>>,
): List<SampledRgb> =
    withImageSource(bytes) { source ->
        val image = checkNotNull(CGImageSourceCreateImageAtIndex(source, 0u, null)) { "the image must decode" }
        val width = CGImageGetWidth(image)
        val height = CGImageGetHeight(image)
        val colorSpace = CGColorSpaceCreateDeviceRGB()
        val context =
            CGBitmapContextCreate(
                null,
                width,
                height,
                BITS_PER_COMPONENT.toULong(),
                width * BYTES_PER_PIXEL.toULong(),
                colorSpace,
                CGImageAlphaInfo.kCGImageAlphaNoneSkipLast.value,
            )
        CGContextDrawImage(context, CGRectMake(0.0, 0.0, width.toDouble(), height.toDouble()), image)
        val data =
            checkNotNull(CGBitmapContextGetData(context)) { "the bitmap context must have memory" }
                .reinterpret<UByteVar>()
        val pixels =
            points.map { (x, y) ->
                val offset = (y * width.toInt() + x) * BYTES_PER_PIXEL
                SampledRgb(data[offset].toInt(), data[offset + 1].toInt(), data[offset + 2].toInt())
            }
        CGContextRelease(context)
        CGColorSpaceRelease(colorSpace)
        CGImageRelease(image)
        pixels
    }
