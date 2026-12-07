import AVFoundation
import PhotosUI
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
    case identifyPlaceholder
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

    @Environment(\.openURL) private var openURL
    @State private var path: [WelcomeRoute]
    @State private var pickingPhoto = false
    @State private var photo: PhotosPickerItem?
    @State private var startingPhoto: PhotosPickerItem?

    init(
        cameraAccess: CameraAccess,
        account: AccountActions? = nil,
        startsScanning: Bool = false,
        openSettings: (() -> Void)? = nil,
        makeCamera: @escaping () -> CameraSource = { SystemCamera() },
        gallery: CameraGallery = .system
    ) {
        self.cameraAccess = cameraAccess
        self.account = account
        self.openSettings = openSettings
        self.makeCamera = makeCamera
        self.gallery = gallery
        let scanRoute = CameraAccessRule.routeForScan(cameraAccess.authorization())
        _path = State(initialValue: startsScanning ? [scanRoute] : [])
    }

    var body: some View {
        NavigationStack(path: $path) {
            WelcomeScreen(
                account: account,
                onScanPlant: { path = [CameraAccessRule.routeForScan(cameraAccess.authorization())] }
            )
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
        .onChange(of: path) { _, routes in
            if !routes.contains(.camera) {
                startingPhoto = nil
            }
        }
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
                onClose: { path = [] },
                onIdentify: { _ in path.append(.identifyPlaceholder) }
            )
        case .identifyPlaceholder:
            IdentifyPlaceholderScreen(onBack: { path.removeLast() })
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
