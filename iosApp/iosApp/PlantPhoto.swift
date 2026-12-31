import ImageIO
import Shared
import SwiftUI
import UIKit

enum PlantPhoto {
    static func image(_ photo: KotlinByteArray?, maxPixels: Int) async -> UIImage? {
        await Task.detached(priority: .userInitiated) {
            photo.flatMap { decode(CameraEntryPointKt.toData(bytes: $0), maxPixels: maxPixels) }
        }.value
    }

    static func decode(_ data: Data, maxPixels: Int) -> UIImage? {
        let options: [CFString: Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceCreateThumbnailWithTransform: true,
            kCGImageSourceShouldCacheImmediately: true,
            kCGImageSourceThumbnailMaxPixelSize: maxPixels,
        ]
        return CGImageSourceCreateWithData(data as CFData, nil)
            .flatMap { CGImageSourceCreateThumbnailAtIndex($0, 0, options as CFDictionary) }
            .map { UIImage(cgImage: $0) }
    }
}

struct PlantPhotoFrame: View {
    let image: UIImage?
    let iconSize: CGFloat

    var body: some View {
        Flora.track
            .overlay {
                if let image {
                    Image(uiImage: image)
                        .resizable()
                        .scaledToFill()
                } else {
                    Image("PlantIcon")
                        .resizable()
                        .frame(width: iconSize, height: iconSize)
                        .foregroundStyle(Flora.leaf)
                }
            }
            .clipped()
            .accessibilityHidden(true)
    }
}
