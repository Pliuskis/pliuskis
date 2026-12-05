#if DEBUG
import PhotosUI
import Shared
import SwiftUI

struct LiveScanEntry: View {
    static func isEnabled(_ defaults: UserDefaults = .standard) -> Bool {
        defaults.bool(forKey: "scanLive")
    }

    @StateObject private var owner = IosViewModelStoreOwner()
    @State private var state: ScanState?
    @State private var pickerShown = true
    @State private var photo: PhotosPickerItem?

    var body: some View {
        let scan: ScanViewModel = owner.viewModel(key: "scan") {
            SharedEntryPointKt.createScanViewModel()
        }
        ScanFlow(
            state: state ?? scan.state.value,
            onRetake: {
                scan.retake()
                pickerShown = true
            },
            onRetry: { scan.retry() },
            confirm: { scan.confirm() },
            choose: { scan.choose(speciesId: $0) }
        )
        .photosPicker(isPresented: $pickerShown, selection: $photo, matching: .images)
        .task {
            for await latest in scan.state {
                state = latest
            }
        }
        .task(id: photo) {
            if let photo, let data = try? await photo.loadTransferable(type: Data.self),
               let image = UIImage(data: data), let jpeg = ScanPhotos.jpegWithinLimit(image) {
                scan.scan(photos: [ScanPhotos.kotlinBytes(jpeg)])
            }
        }
    }
}
#endif
