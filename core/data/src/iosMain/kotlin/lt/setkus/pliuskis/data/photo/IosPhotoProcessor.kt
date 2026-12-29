@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package lt.setkus.pliuskis.data.photo

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFMutableDataRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFRetain
import platform.CoreFoundation.CFStringRef
import platform.CoreGraphics.CGBitmapContextCreate
import platform.CoreGraphics.CGBitmapContextCreateImage
import platform.CoreGraphics.CGColorSpaceCreateWithName
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGContextDrawImage
import platform.CoreGraphics.CGContextFillRect
import platform.CoreGraphics.CGContextRelease
import platform.CoreGraphics.CGContextSetInterpolationQuality
import platform.CoreGraphics.CGContextSetRGBFillColor
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGImageRef
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.kCGColorSpaceSRGB
import platform.CoreGraphics.kCGInterpolationHigh
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSMutableData
import platform.Foundation.NSNumber
import platform.Foundation.create
import platform.ImageIO.CGImageDestinationAddImage
import platform.ImageIO.CGImageDestinationCreateWithData
import platform.ImageIO.CGImageDestinationFinalize
import platform.ImageIO.CGImageSourceCopyPropertiesAtIndex
import platform.ImageIO.CGImageSourceCreateThumbnailAtIndex
import platform.ImageIO.CGImageSourceCreateWithData
import platform.ImageIO.CGImageSourceRef
import platform.ImageIO.kCGImageDestinationLossyCompressionQuality
import platform.ImageIO.kCGImagePropertyOrientation
import platform.ImageIO.kCGImagePropertyPixelHeight
import platform.ImageIO.kCGImagePropertyPixelWidth
import platform.ImageIO.kCGImageSourceCreateThumbnailFromImageAlways
import platform.ImageIO.kCGImageSourceCreateThumbnailWithTransform
import platform.ImageIO.kCGImageSourceThumbnailMaxPixelSize
import platform.posix.memcpy

private const val JPEG_TYPE = "public.jpeg"
private const val BITS_PER_COMPONENT = 8
private const val PERCENT = 100.0
private const val UPRIGHT = 1

class IosPhotoProcessor : PhotoProcessor {
    override fun process(source: ByteArray): ByteArray? {
        val data = CFBridgingRetain(source.toNSData()) as CFDataRef?
        val imageSource = CGImageSourceCreateWithData(data, null)
        val jpeg = imageSource?.let { processSource(it) }
        imageSource?.let { CFRelease(it) }
        CFRelease(data)
        return jpeg
    }

    private fun processSource(imageSource: CGImageSourceRef): ByteArray? {
        val target = uprightSize(imageSource)?.fittedToPixelLimit()
        val image = target?.let { uprightImage(imageSource, it) }
        val jpeg =
            image?.let { upright ->
                val encoded = encodeWithinByteCap { quality -> encodeJpeg(upright, quality) }
                CGImageRelease(upright)
                encoded
            }
        return jpeg
    }

    private fun uprightSize(imageSource: CGImageSourceRef): PixelSize? {
        val properties = CFBridgingRelease(CGImageSourceCopyPropertiesAtIndex(imageSource, 0u, null)) as? Map<*, *>
        val width = intOf(properties?.get(key(kCGImagePropertyPixelWidth)))
        val height = intOf(properties?.get(key(kCGImagePropertyPixelHeight)))
        val orientation = intOf(properties?.get(key(kCGImagePropertyOrientation))) ?: UPRIGHT
        val stored = if (width != null && height != null) PixelSize(width, height) else null
        return stored?.takeIf { it.width > 0 && it.height > 0 }?.orientedBy(orientation)
    }

    private fun uprightImage(
        imageSource: CGImageSourceRef,
        target: PixelSize,
    ): CGImageRef? {
        val options =
            CFBridgingRetain(
                mapOf(
                    key(kCGImageSourceCreateThumbnailFromImageAlways) to NSNumber(bool = true),
                    key(kCGImageSourceCreateThumbnailWithTransform) to NSNumber(bool = true),
                    key(kCGImageSourceThumbnailMaxPixelSize) to NSNumber(int = maxOf(target.width, target.height)),
                ),
            ) as CFDictionaryRef?
        val thumbnail = CGImageSourceCreateThumbnailAtIndex(imageSource, 0u, options)
        CFRelease(options)
        val image = thumbnail?.let { drawnOntoWhite(it, target) }
        thumbnail?.let { CGImageRelease(it) }
        return image
    }

    private fun drawnOntoWhite(
        image: CGImageRef,
        target: PixelSize,
    ): CGImageRef? {
        val colorSpace = CGColorSpaceCreateWithName(kCGColorSpaceSRGB)
        val context =
            CGBitmapContextCreate(
                null,
                target.width.toULong(),
                target.height.toULong(),
                BITS_PER_COMPONENT.toULong(),
                0u,
                colorSpace,
                CGImageAlphaInfo.kCGImageAlphaNoneSkipLast.value,
            )
        val bounds = CGRectMake(0.0, 0.0, target.width.toDouble(), target.height.toDouble())
        CGContextSetRGBFillColor(context, 1.0, 1.0, 1.0, 1.0)
        CGContextFillRect(context, bounds)
        CGContextSetInterpolationQuality(context, kCGInterpolationHigh)
        CGContextDrawImage(context, bounds, image)
        val drawn = CGBitmapContextCreateImage(context)
        CGContextRelease(context)
        CGColorSpaceRelease(colorSpace)
        return drawn
    }

    private fun encodeJpeg(
        image: CGImageRef,
        quality: Int,
    ): ByteArray? {
        val data = NSMutableData()
        val cfData = CFBridgingRetain(data) as CFMutableDataRef?
        val cfType = CFBridgingRetain(JPEG_TYPE) as CFStringRef?
        val properties =
            CFBridgingRetain(
                mapOf(key(kCGImageDestinationLossyCompressionQuality) to NSNumber(double = quality / PERCENT)),
            ) as CFDictionaryRef?
        val destination = CGImageDestinationCreateWithData(cfData, cfType, 1u, null)
        val finalized =
            destination?.let {
                CGImageDestinationAddImage(it, image, properties)
                val done = CGImageDestinationFinalize(it)
                CFRelease(it)
                done
            } ?: false
        CFRelease(properties)
        CFRelease(cfType)
        CFRelease(cfData)
        return if (finalized) data.toByteArray() else null
    }

    private fun key(constant: CFStringRef?): String = CFBridgingRelease(CFRetain(constant)) as String

    private fun intOf(value: Any?): Int? =
        when (value) {
            is NSNumber -> value.intValue
            is Number -> value.toInt()
            else -> null
        }

    private fun ByteArray.toNSData(): NSData {
        val data =
            if (isEmpty()) {
                NSData()
            } else {
                usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }
            }
        return data
    }

    private fun NSData.toByteArray(): ByteArray {
        val bytes = ByteArray(length.toInt())
        if (bytes.isNotEmpty()) {
            bytes.usePinned { memcpy(it.addressOf(0), this.bytes, length) }
        }
        return bytes
    }
}
