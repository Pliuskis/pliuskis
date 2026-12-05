import AVFoundation
import PhotosUI
import SwiftUI
import UIKit

/// Whether the app may use the camera, as the welcome flow needs to know it.
enum CameraAuthorization {
    case authorized
    /// Not asked yet: the system shows its prompt.
    case notDetermined
    /// Refused or restricted: the system no longer asks, and the request answers "no" at once.
    case denied
}

/// The camera permission, behind a protocol so the UI test scenarios can fake the system's answers.
protocol CameraAccess {
    func authorization() -> CameraAuthorization
    /// Asks the system for camera access (its prompt, when not asked yet) and answers whether it was granted.
    func requestAccess() async -> Bool
}

/// The camera permission of the running app (`AVCaptureDevice`, video).
struct SystemCameraAccess: CameraAccess {
    func authorization() -> CameraAuthorization {
        CameraAccessRule.authorization(AVCaptureDevice.authorizationStatus(for: .video))
    }

    func requestAccess() async -> Bool {
        await AVCaptureDevice.requestAccess(for: .video)
    }
}

/// The screens the welcome flow pushes.
enum WelcomeRoute: Hashable {
    case cameraExplainer
    case cameraDenied
    /// PLIUS-94 seam: where the camera and a chosen photo lead.
    case scanEntry
    case signIn
}

/// Where "Scan a plant" and the camera prompt lead, the same rule as Android's `welcomeScreens`: with camera access,
/// straight to the camera; otherwise the explainer first, and a refused prompt leads to the camera denied screen.
enum CameraAccessRule {
    static func authorization(_ status: AVAuthorizationStatus) -> CameraAuthorization {
        switch status {
        case .authorized: .authorized
        case .notDetermined: .notDetermined
        default: .denied
        }
    }

    static func routeForScan(_ authorization: CameraAuthorization) -> WelcomeRoute {
        authorization == .authorized ? .scanEntry : .cameraExplainer
    }

    static func routeAfterPrompt(granted: Bool) -> WelcomeRoute {
        granted ? .scanEntry : .cameraDenied
    }
}

/// The app's own page in Settings, where the camera can be turned on.
enum AppSettings {
    @MainActor static var url: URL? {
        URL(string: UIApplication.openSettingsURLString)
    }
}

/// The first screens of a signed-out app (PLIUS-93): welcome, then the camera explainer before the system prompt, the
/// camera denied screen after a refusal, the gallery (the system photo picker, images only) and sign-in.
///
/// Back from the explainer or the denied screen returns to welcome: each replaces the other in the path. PLIUS-94 seam:
/// the camera and a chosen photo both lead to `ScanEntryScreen` until the camera (PLIUS-94) and identification
/// (PLIUS-98) replace it. `openSettings` replaces opening Settings in the UI test scenarios.
struct WelcomeFlow<SignIn: View>: View {
    let cameraAccess: CameraAccess
    var openSettings: (() -> Void)?
    @ViewBuilder let signIn: () -> SignIn

    @Environment(\.openURL) private var openURL
    @State private var path: [WelcomeRoute] = []
    @State private var pickingPhoto = false
    @State private var photo: PhotosPickerItem?

    var body: some View {
        NavigationStack(path: $path) {
            WelcomeScreen(
                onScanPlant: { path = [CameraAccessRule.routeForScan(cameraAccess.authorization())] },
                onSignIn: { path = [.signIn] }
            )
            .navigationDestination(for: WelcomeRoute.self, destination: destination)
        }
        .tint(Flora.leaf)
        .photosPicker(isPresented: $pickingPhoto, selection: $photo, matching: .images)
        .onChange(of: photo) { _, chosen in
            guard chosen != nil else { return }
            // PLIUS-94 seam: the chosen photo goes to the scan entry; identification (PLIUS-98) reads it from there.
            photo = nil
            path = [.scanEntry]
        }
    }

    @ViewBuilder
    private func destination(_ route: WelcomeRoute) -> some View {
        switch route {
        case .cameraExplainer:
            CameraExplainerScreen(onAllowCamera: allowCamera, onChooseFromGallery: { pickingPhoto = true })
        case .cameraDenied:
            CameraDeniedScreen(onChooseFromGallery: { pickingPhoto = true }, onOpenSettings: showSettings)
        case .scanEntry:
            ScanEntryScreen()
        case .signIn:
            signIn()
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
