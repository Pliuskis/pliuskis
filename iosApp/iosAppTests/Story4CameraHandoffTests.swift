import CoreGraphics
import Foundation
import ImageIO
import Shared
import UniformTypeIdentifiers
import XCTest
@testable import iosApp

final class Story4CameraHandoffTests: XCTestCase {

    private static let exifMarker = Data("Exif".utf8) + Data([0x00, 0x00])
    private static let jpegStart = Data([0xFF, 0xD8, 0xFF])

    func testStory4_infoPlistHasNoPhotoLibraryUsageDescription() {
        let value = Bundle.main.object(forInfoDictionaryKey: "NSPhotoLibraryUsageDescription")

        XCTAssertNil(value)
    }

    @MainActor
    func testStory4_identifyHandsOverTwoProcessedPhotosOnceInThumbnailOrder() async throws {
        let landscape = try Self.jpegWithLocation(width: 1200, height: 800, red: 0.9, green: 0.1, blue: 0.1)
        let portrait = try Self.jpegWithLocation(width: 800, height: 1200, red: 0.1, green: 0.1, blue: 0.9)
        XCTAssertNotNil(landscape.range(of: Self.exifMarker), "The fixture carries no EXIF")
        XCTAssertNotNil(portrait.range(of: Self.exifMarker), "The fixture carries no EXIF")
        let camera = Story4FakeCamera(images: [landscape, portrait])
        let viewModel = CameraViewModel(scanAttempts: ScanAttempts(), startingPhoto: nil)
        let model = CameraModel(viewModel: viewModel, camera: camera)

        await model.takePhoto()
        await model.takePhoto()

        var handoffs: [[Data]] = []
        let called = expectation(description: "onIdentify")
        called.assertForOverFulfill = true
        model.identify { photos in
            handoffs.append(photos)
            called.fulfill()
        }
        await fulfillment(of: [called], timeout: 5)
        try await Task.sleep(nanoseconds: 300_000_000)

        XCTAssertEqual(camera.captureCount, 2)
        XCTAssertEqual(handoffs.count, 1)
        let photos = handoffs.first ?? []
        XCTAssertEqual(photos.count, 2)
        for photo in photos {
            XCTAssertEqual(photo.prefix(3), Self.jpegStart)
            XCTAssertNil(photo.range(of: Self.exifMarker), "A handed-over photo still has an EXIF segment")
        }
        XCTAssertEqual(photos.map(Self.pixelSize), [Story4PixelSize(width: 1200, height: 800),
                                                    Story4PixelSize(width: 800, height: 1200)])
    }

    private static func jpegWithLocation(
        width: Int,
        height: Int,
        red: CGFloat,
        green: CGFloat,
        blue: CGFloat
    ) throws -> Data {
        let context = try XCTUnwrap(CGContext(
            data: nil,
            width: width,
            height: height,
            bitsPerComponent: 8,
            bytesPerRow: 0,
            space: CGColorSpaceCreateDeviceRGB(),
            bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
        ))
        context.setFillColor(red: red, green: green, blue: blue, alpha: 1)
        context.fill(CGRect(x: 0, y: 0, width: width, height: height))
        context.setFillColor(red: 1, green: 1, blue: 1, alpha: 1)
        context.fill(CGRect(x: 0, y: 0, width: width / 4, height: height / 4))
        let image = try XCTUnwrap(context.makeImage())
        let output = NSMutableData()
        let destination = try XCTUnwrap(
            CGImageDestinationCreateWithData(output, UTType.jpeg.identifier as CFString, 1, nil)
        )
        let properties: [CFString: Any] = [
            kCGImagePropertyGPSDictionary: [
                kCGImagePropertyGPSLatitude: 54.6872,
                kCGImagePropertyGPSLatitudeRef: "N",
                kCGImagePropertyGPSLongitude: 25.2797,
                kCGImagePropertyGPSLongitudeRef: "E",
            ],
            kCGImagePropertyTIFFDictionary: [
                kCGImagePropertyTIFFMake: "Story4Make",
                kCGImagePropertyTIFFModel: "Story4Model",
            ],
            kCGImagePropertyExifDictionary: [
                kCGImagePropertyExifDateTimeOriginal: "2026:12:05 10:00:00",
            ],
        ]
        CGImageDestinationAddImage(destination, image, properties as CFDictionary)
        XCTAssertTrue(CGImageDestinationFinalize(destination))
        return output as Data
    }

    private static func pixelSize(_ jpeg: Data) -> Story4PixelSize {
        let source = CGImageSourceCreateWithData(jpeg as CFData, nil)
        let properties = source.flatMap { CGImageSourceCopyPropertiesAtIndex($0, 0, nil) } as? [CFString: Any]
        return Story4PixelSize(
            width: properties?[kCGImagePropertyPixelWidth] as? Int ?? 0,
            height: properties?[kCGImagePropertyPixelHeight] as? Int ?? 0
        )
    }
}

private struct Story4PixelSize: Equatable {
    let width: Int
    let height: Int
}

private final class Story4FakeCamera: CameraSource {
    private let images: [Data]
    private(set) var captureCount = 0

    init(images: [Data]) {
        self.images = images
    }

    var isAvailable: Bool {
        true
    }

    var hasFlash: Bool {
        true
    }

    func capture(flash: FlashMode) async -> Data? {
        let image = images[min(captureCount, images.count - 1)]
        captureCount += 1
        return image
    }
}
