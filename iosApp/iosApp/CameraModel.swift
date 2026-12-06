import AVFoundation
import Shared
import UIKit

protocol CameraSource {
    var isAvailable: Bool { get }
    var hasFlash: Bool { get }
    var session: AVCaptureSession? { get }
    func capture(flash: FlashMode) async -> Data?
    func start() async
    func stop()
}

extension CameraSource {
    var session: AVCaptureSession? {
        nil
    }

    func start() async {}

    func stop() {}
}

struct CameraGallery {
    let pick: (() async -> Data?)?

    static let system = CameraGallery(pick: nil)
}

@MainActor
final class CameraModel: ObservableObject {
    static let viewModelKey = "camera"

    @Published private(set) var state: CameraUiState
    @Published private(set) var thumbnails: [UIImage] = []

    let camera: CameraSource
    let cameraAvailable: Bool
    private let viewModel: CameraViewModel
    private let owner = IosViewModelStoreOwner()
    private var thumbnailSources: [KotlinByteArray] = []

    init(viewModel: CameraViewModel, camera: CameraSource) {
        self.viewModel = viewModel
        self.camera = camera
        cameraAvailable = camera.isAvailable
        state = viewModel.state.value
        _ = owner.viewModel(key: Self.viewModelKey) { viewModel }
        refreshThumbnails()
    }

    var showsFlash: Bool {
        cameraAvailable && camera.hasFlash
    }

    func observe() async {
        for await latest in viewModel.state {
            state = latest
            refreshThumbnails()
        }
    }

    func selectGuide(_ mode: GuideMode) {
        viewModel.selectGuide(mode: mode)
    }

    func toggleFlash() {
        viewModel.toggleFlash()
    }

    func removePhoto(position: Int) {
        viewModel.removePhoto(position: Int32(position))
    }

    func dismissTips() {
        viewModel.dismissTips()
    }

    func takePhoto() async {
        let captured = await camera.capture(flash: viewModel.state.value.flash)
        await add(captured)
    }

    func addGalleryPhoto(_ source: Data?) async {
        await add(source)
    }

    func identify(onIdentify: @escaping ([Data]) -> Void) {
        viewModel.identify { photos in
            onIdentify(photos.map { CameraEntryPointKt.toData(bytes: $0) })
        }
    }

    private func add(_ source: Data?) async {
        let processed = await Self.process(source)
        if let processed {
            viewModel.addPhoto(photo: CameraEntryPointKt.toByteArray(data: processed))
        }
    }

    nonisolated private static func process(_ source: Data?) async -> Data? {
        source.flatMap { CameraEntryPointKt.processPhoto(data: $0) }
    }

    private func refreshThumbnails() {
        let photos = state.photos
        let unchanged = photos.count == thumbnailSources.count
            && zip(photos, thumbnailSources).allSatisfy { $0 === $1 }
        if !unchanged {
            thumbnailSources = photos
            thumbnails = photos.map { UIImage(data: CameraEntryPointKt.toData(bytes: $0)) ?? UIImage() }
        }
    }
}
