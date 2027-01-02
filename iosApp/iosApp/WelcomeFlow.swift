import AVFoundation
import PhotosUI
import Shared
import SwiftUI
import UIKit

enum CameraAuthorization {
    case authorized
    case notDetermined
    case denied
}

protocol CameraAccess {
    func authorization() -> CameraAuthorization
    func requestAccess() async -> Bool
}

struct SystemCameraAccess: CameraAccess {
    func authorization() -> CameraAuthorization {
        CameraAccessRule.authorization(AVCaptureDevice.authorizationStatus(for: .video))
    }

    func requestAccess() async -> Bool {
        await AVCaptureDevice.requestAccess(for: .video)
    }
}

enum WelcomeRoute: Hashable {
    case cameraExplainer
    case cameraDenied
    case camera
    case scan
    case scanStep(ScanRoute)
    case settings
    case myPlants(savedName: String?)
}

struct SavedPlant: Equatable {
    let id = UUID()
    let name: String
}

enum CameraAccessRule {
    static func authorization(_ status: AVAuthorizationStatus) -> CameraAuthorization {
        switch status {
        case .authorized: .authorized
        case .notDetermined: .notDetermined
        default: .denied
        }
    }

    static func routeForScan(_ authorization: CameraAuthorization) -> WelcomeRoute {
        authorization == .authorized ? .camera : .cameraExplainer
    }

    static func routeAfterPrompt(granted: Bool) -> WelcomeRoute {
        granted ? .camera : .cameraDenied
    }
}

enum AppSettings {
    @MainActor static var url: URL? {
        URL(string: UIApplication.openSettingsURLString)
    }
}

struct WelcomeFlow: View {
    let cameraAccess: CameraAccess
    let account: AccountActions?
    let openSettings: (() -> Void)?
    let makeCamera: () -> CameraSource
    let gallery: CameraGallery
    let makeScan: () -> ScanViewModel
    let readyRoot: ScanViewModel?
    let onLeave: () -> Void
    let onScanKept: () -> Void
    let onPlantSaved: ((String) -> Void)?
    let savedPlant: SavedPlant?

    @Environment(\.openURL) private var openURL
    @Environment(\.myPlantsFactory) private var makeMyPlants
    @StateObject private var owner = IosViewModelStoreOwner()
    @State private var path: [WelcomeRoute]
    @State private var myPlants: MyPlantsState?
    @State private var pickingPhoto = false
    @State private var photo: PhotosPickerItem?
    @State private var startingPhoto: PhotosPickerItem?

    init(
        cameraAccess: CameraAccess,
        account: AccountActions? = nil,
        startsScanning: Bool = false,
        openSettings: (() -> Void)? = nil,
        makeCamera: @escaping () -> CameraSource = { SystemCamera() },
        gallery: CameraGallery = .system,
        makeScan: @escaping () -> ScanViewModel = { SharedEntryPointKt.createScanViewModel() },
        readyRoot: ScanViewModel? = nil,
        onLeave: @escaping () -> Void = {},
        onScanKept: @escaping () -> Void = {},
        onPlantSaved: ((String) -> Void)? = nil,
        savedPlant: SavedPlant? = nil
    ) {
        self.cameraAccess = cameraAccess
        self.account = account
        self.openSettings = openSettings
        self.makeCamera = makeCamera
        self.gallery = gallery
        self.makeScan = makeScan
        self.readyRoot = readyRoot
        self.onLeave = onLeave
        self.onScanKept = onScanKept
        self.onPlantSaved = onPlantSaved
        self.savedPlant = savedPlant
        let scanRoute = CameraAccessRule.routeForScan(cameraAccess.authorization())
        _path = State(initialValue: startsScanning ? [scanRoute] : [])
    }

    var body: some View {
        NavigationStack(path: $path) {
            root
                .navigationDestination(for: WelcomeRoute.self, destination: destination)
        }
        .tint(Flora.leaf)
        .photosPicker(isPresented: $pickingPhoto, selection: $photo, matching: .images)
        .onChange(of: photo) { _, chosen in
            if let chosen {
                photo = nil
                startingPhoto = chosen
                path = [.camera]
            }
        }
        .onChange(of: savedPlant) { _, saved in
            if let saved {
                path = [.myPlants(savedName: saved.name)]
            }
        }
        .task {
            if readyRoot == nil {
                for await latest in plants.state {
                    myPlants = latest
                }
            }
        }
        .onChange(of: path) { previous, routes in
            if !routes.contains(.camera) {
                startingPhoto = nil
            }
            if previous.contains(.scan) && !routes.contains(.scan) {
                leftScan(remaining: routes)
            }
            if routes.isEmpty, readyRoot?.state.value is ScanStateCapturing {
                onLeave()
            }
        }
    }

    @ViewBuilder
    private var root: some View {
        if let readyRoot {
            LiveScanScreen(
                scan: readyRoot,
                onCancel: cameraAfterReadyScan,
                onHome: goHome,
                onClose: onLeave,
                onKept: onScanKept,
                open: { path.append(.scanStep($0)) }
            )
        } else {
            WelcomeScreen(
                account: account,
                onSettings: { path.append(.settings) },
                onScanPlant: { path = [CameraAccessRule.routeForScan(cameraAccess.authorization())] },
                onMyPlants: MyPlantsHome.showsButton(myPlants ?? plants.state.value)
                    ? { path = [.myPlants(savedName: nil)] }
                    : nil
            )
        }
    }

    private var scan: ScanViewModel {
        owner.viewModel(key: "scan", factory: makeScan)
    }

    private var plants: MyPlantsViewModel {
        owner.viewModel(key: "myPlants", factory: makeMyPlants)
    }

    @ViewBuilder
    private func destination(_ route: WelcomeRoute) -> some View {
        switch route {
        case .cameraExplainer:
            CameraExplainerScreen(onAllowCamera: allowCamera, onChooseFromGallery: { pickingPhoto = true })
        case .cameraDenied:
            CameraDeniedScreen(onChooseFromGallery: { pickingPhoto = true }, onOpenSettings: showSettings)
        case .camera:
            CameraScreen(
                camera: makeCamera(),
                gallery: gallery,
                startingPhoto: startingPhoto,
                onClose: goHome,
                onIdentify: identify
            )
        case .scan:
            LiveScanScreen(
                scan: scan,
                onCancel: backToCamera,
                onHome: goHome,
                onKept: onScanKept,
                open: { path.append(.scanStep($0)) }
            )
        case .settings:
            if let privacy = account?.privacy {
                SettingsScreen(model: privacy)
            }
        case .scanStep(let step):
            ScanRouteScreen(
                route: step,
                scan: readyRoot ?? scan,
                open: { path.append(.scanStep($0)) },
                onRetake: readyRoot == nil ? backToCamera : cameraAfterReadyScan,
                onPlantSaved: showSavedPlant
            )
        case .myPlants(let savedName):
            MyPlantsScreen(
                state: myPlants ?? plants.state.value,
                loadPhoto: { try? await plants.photo(plantId: $0) },
                onRetry: { plants.retry() },
                onScanPlant: { path.append(CameraAccessRule.routeForScan(cameraAccess.authorization())) },
                savedName: savedName
            )
        }
    }

    private func identify(_ photos: [Data]) {
        scan.scan(photos: photos.map { CameraEntryPointKt.toByteArray(data: $0) })
        path.append(.scan)
    }

    private func backToCamera() {
        scan.cancel()
        path = Array(path.prefix { $0 != .scan })
    }

    private func cameraAfterReadyScan() {
        readyRoot?.cancel()
        path = [CameraAccessRule.routeForScan(cameraAccess.authorization())]
    }

    private func goHome() {
        if readyRoot == nil {
            path = []
        } else {
            onLeave()
        }
    }

    private func showSavedPlant(_ name: String) {
        if let onPlantSaved {
            onPlantSaved(name)
        } else {
            path = [.myPlants(savedName: name)]
        }
    }

    private func leftScan(remaining routes: [WelcomeRoute]) {
        let kept = scan.state.value is ScanStateKept
        scan.cancel()
        if kept && routes.contains(.camera) {
            path = []
        }
    }

    private func allowCamera() {
        Task {
            let granted = await cameraAccess.requestAccess()
            path = [CameraAccessRule.routeAfterPrompt(granted: granted)]
        }
    }

    private func showSettings() {
        if let openSettings {
            openSettings()
        } else if let url = AppSettings.url {
            openURL(url)
        }
    }
}

struct LiveScanScreen: View {
    let scan: ScanViewModel
    let onCancel: () -> Void
    let onHome: () -> Void
    var onClose: (() -> Void)?
    var onKept: () -> Void = {}
    let open: (ScanRoute) -> Void

    @State private var state: ScanState?

    var body: some View {
        ScanPane(
            state: state ?? scan.state.value,
            actions: ScanActions(
                onRetry: { scan.retry() },
                onCancel: onCancel,
                onTryAgain: { scan.tryAgain() },
                onHome: onHome,
                onClose: onClose
            ),
            onRetake: onCancel,
            confirm: { scan.confirm() },
            choose: { scan.choose(speciesId: $0) },
            scan: scan,
            open: open
        )
        .keepsBackSwipe()
        .task {
            for await latest in scan.state {
                if latest is ScanStateKept && !(state is ScanStateKept) {
                    onKept()
                }
                state = latest
            }
        }
    }
}
