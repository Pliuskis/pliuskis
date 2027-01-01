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
    @State private var plants = ScriptedPlants()

    var body: some View {
        ScanFlow(
            state: state ?? scan.state.value,
            onRetake: pickAgain,
            onRetry: { scan.retry() },
            onTryAgain: { scan.tryAgain() },
            onHome: pickAgain,
            confirm: { scan.confirm() },
            choose: { scan.choose(speciesId: $0) },
            scan: scan
        )
        .environment(\.savePlantFactory, { [plants] in plants.createSavePlantViewModel(target: $0, photo: $1) })
        .environment(\.plantPlaceFactory, { [plants] in plants.createPlantPlaceViewModel(plantId: $0) })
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

    private var scan: ScanViewModel {
        owner.viewModel(key: "scan") { SharedEntryPointKt.createScanViewModel() }
    }

    private func pickAgain() {
        scan.retake()
        pickerShown = true
    }
}
#endif
