#if DEBUG
import Observation
import Shared
import SwiftUI

enum UITestScenario: String {
    case devicesLoading
    case devicesSuccess
    case devicesEmpty
    case devicesError
    case devicesOffline
    case devicesUnsorted
    case controlStatus
    case controlWatering
    case controlWateringFailed
    case controlLoading
    case controlError
    case controlStateSequence
    case landingSignedOut
    case landingSignInSucceeds
    case landingSignInSucceedsCameraGranted
    case landingSignInCancelled
    case landingSignInFails
    case signedInStartCameraGranted
    case welcomeCameraNotDetermined
    case welcomeCameraRefused
    case welcomeCameraGranted
    case signedInLive
    case cameraEmpty
    case cameraLeaf
    case cameraTwoPhotos
    case cameraThreePhotos
    case cameraFlashOn
    case cameraTips
    case cameraUnavailableOnePhoto
    case cameraGalleryCancelled
    case scanConfident
    case scanLowConfidence
    case scanNoPlant
    case scanGardenPlant
    case scanQueuedOffline
    case scanError

    static func fromLaunchArguments(_ defaults: UserDefaults = .standard) -> UITestScenario? {
        defaults.string(forKey: "uiTestScenario").flatMap(UITestScenario.init(rawValue:))
    }

    var state: DevicesListScreenState {
        switch self {
        case .devicesLoading:
            DevicesListScreenStateLoading.shared
        case .devicesSuccess:
            Self.success([Self.device("basil", "b1", online: true), Self.device("fern", "f1", online: false)])
        case .devicesEmpty:
            Self.success([])
        case .devicesError:
            DevicesListScreenStateError(error: KotlinThrowable(message: "UI test scenario error"))
        case .devicesOffline, .controlStatus, .controlWatering, .controlWateringFailed, .controlLoading, .controlError,
             .controlStateSequence:
            Self.success([Self.device("basil", "b1", online: true)])
        case .devicesUnsorted:
            Self.success([
                Self.device("thyme", "t1", online: true),
                Self.device("basil", "b1", online: true),
                Self.device("sage", "s1", online: true),
            ])
        case .landingSignedOut, .landingSignInSucceeds, .landingSignInSucceedsCameraGranted, .landingSignInCancelled,
             .landingSignInFails, .signedInStartCameraGranted, .signedInLive, .welcomeCameraNotDetermined,
             .welcomeCameraRefused, .welcomeCameraGranted, .cameraEmpty, .cameraLeaf, .cameraTwoPhotos,
             .cameraThreePhotos, .cameraFlashOn, .cameraTips, .cameraUnavailableOnePhoto, .cameraGalleryCancelled,
             .scanConfident, .scanLowConfidence, .scanNoPlant, .scanGardenPlant, .scanQueuedOffline, .scanError:
            DevicesListScreenStateLoading.shared
        }
    }

    var isCamera: Bool {
        switch self {
        case .cameraEmpty, .cameraLeaf, .cameraTwoPhotos, .cameraThreePhotos, .cameraFlashOn, .cameraTips,
             .cameraUnavailableOnePhoto, .cameraGalleryCancelled:
            true
        default:
            false
        }
    }

    var cameraAvailable: Bool {
        self != .cameraUnavailableOnePhoto
    }

    var galleryCancels: Bool {
        self == .cameraGalleryCancelled
    }

    private var startingPhotoCount: Int {
        switch self {
        case .cameraTwoPhotos: 2
        case .cameraThreePhotos: 3
        case .cameraUnavailableOnePhoto: 1
        default: 0
        }
    }

    func cameraViewModel() -> CameraViewModel {
        if self == .cameraTips {
            CameraEntryPointKt.scanAttempts().record(outcome: .noPlantFound)
            CameraEntryPointKt.scanAttempts().record(outcome: .failed)
        }
        let viewModel = CameraEntryPointKt.createCameraViewModel()
        if self == .cameraLeaf {
            viewModel.selectGuide(mode: .leaf)
        }
        if self == .cameraFlashOn {
            viewModel.toggleFlash()
        }
        let photo = CameraEntryPointKt.processPhoto(data: UITestPhoto.jpeg)
        for _ in 0..<startingPhotoCount {
            if let photo {
                viewModel.addPhoto(photo: CameraEntryPointKt.toByteArray(data: photo))
            }
        }
        return viewModel
    }

    var cameraAccess: CameraAccess? {
        switch self {
        case .welcomeCameraNotDetermined: FakeCameraAccess(status: .notDetermined, grants: true)
        case .welcomeCameraRefused: FakeCameraAccess(status: .notDetermined, grants: false)
        case .welcomeCameraGranted: FakeCameraAccess(status: .authorized, grants: true)
        default: nil
        }
    }

    var signInOutcome: UITestSignInOutcome? {
        switch self {
        case .landingSignedOut, .landingSignInSucceeds, .landingSignInSucceedsCameraGranted: .succeeds
        case .landingSignInCancelled: .cancelled
        case .landingSignInFails: .fails
        case .signedInStartCameraGranted: .succeeds
        default: nil
        }
    }

    var startsSignedIn: Bool {
        self == .signedInStartCameraGranted
    }

    var landingCameraAccess: CameraAccess {
        switch self {
        case .landingSignInSucceedsCameraGranted, .signedInStartCameraGranted:
            FakeCameraAccess(status: .authorized, grants: true)
        default:
            FakeCameraAccess(status: .notDetermined, grants: true)
        }
    }

    var scanState: ScanState? {
        switch self {
        case .scanConfident: ScanFixtures.confident
        case .scanLowConfidence: ScanFixtures.lowConfidence
        case .scanNoPlant: ScanFixtures.noPlant
        case .scanGardenPlant: ScanFixtures.gardenPlant
        case .scanQueuedOffline: ScanStateQueuedOffline(photos: [ScanFixtures.photo])
        case .scanError: ScanStateError(photos: [ScanFixtures.photo], reason: .failed)
        default: nil
        }
    }

    var startsOffline: Bool {
        self == .devicesOffline
    }

    var controlStates: [ControlUiState] {
        switch self {
        case .controlStatus, .controlWatering, .controlWateringFailed:
            [Self.thirstyAndLow]
        case .controlError:
            [Self.controlFailure]
        case .controlStateSequence:
            [ControlUiStateLoading.shared, Self.thirstyAndLow, Self.controlFailure]
        default:
            [ControlUiStateLoading.shared]
        }
    }

    var wateringState: WateringState {
        switch self {
        case .controlWatering: .sending
        case .controlWateringFailed: .failed
        default: .idle
        }
    }

    func controlState(step: Int) -> ControlUiState {
        controlStates[min(step, controlStates.count - 1)]
    }

    private static let thirstyAndLow: ControlUiState = ControlUiStateSuccess(
        data: DeviceStatus(
            humidity: .thirsty,
            waterLevel: .low,
            updatedAt: KotlinInstant.companion.fromEpochMilliseconds(epochMilliseconds: 1_795_083_300_000),
            soilMoisturePercent: 30,
            waterLevelPercent: 20
        )
    )

    private static let controlFailure: ControlUiState = ControlUiStateError(message: "UI test scenario error")

    private static func success(_ devices: [DeviceListItem]) -> DevicesListScreenState {
        DevicesListScreenStateSuccess(devices: devices)
    }

    private static func device(_ name: String, _ id: String, online: Bool) -> DeviceListItem {
        DeviceListItem(name: name, id: id, type: .plant, online: online)
    }
}

@Observable
final class UITestScenarioRecorder {
    var retryCount = 0
    var retakeCount = 0
    var waterCount = 0
    var controlClearedCount = 0
    var controlStep = 0
    var settingsCount = 0
}

enum UITestSignInOutcome {
    case succeeds
    case cancelled
    case fails
}

struct FakeCameraAccess: CameraAccess {
    let status: CameraAuthorization
    let grants: Bool

    func authorization() -> CameraAuthorization {
        status
    }

    func requestAccess() async -> Bool {
        grants
    }
}

enum UITestPhoto {
    static let jpeg: Data = {
        let size = CGSize(width: 800, height: 600)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let image = UIGraphicsImageRenderer(size: size, format: format).image { context in
            UIColor(red: 0.2, green: 0.5, blue: 0.25, alpha: 1).setFill()
            context.fill(CGRect(origin: .zero, size: size))
            UIColor(red: 0.6, green: 0.8, blue: 0.4, alpha: 1).setFill()
            context.cgContext.fillEllipse(in: CGRect(x: 250, y: 150, width: 300, height: 300))
        }
        return image.jpegData(compressionQuality: 0.8) ?? Data()
    }()
}

@Observable
final class UITestFakeCamera: CameraSource {
    let isAvailable: Bool
    var flashLog: [String] = []

    init(isAvailable: Bool) {
        self.isAvailable = isAvailable
    }

    var hasFlash: Bool {
        true
    }

    func capture(flash: FlashMode) async -> Data? {
        await MainActor.run {
            flashLog.append(flash == .on ? "ON" : "OFF")
        }
        return UITestPhoto.jpeg
    }
}

@Observable
final class UITestFakeGallery {
    let cancels: Bool
    var count = 0

    init(cancels: Bool) {
        self.cancels = cancels
    }

    var gallery: CameraGallery {
        CameraGallery(pick: { [self] in await pick() })
    }

    private func pick() async -> Data? {
        await MainActor.run {
            count += 1
        }
        return cancels ? nil : UITestPhoto.jpeg
    }
}

struct UITestScenarioView: View {
    let scenario: UITestScenario

    var body: some View {
        if let outcome = scenario.signInOutcome {
            UITestSessionScenarioView(scenario: scenario, outcome: outcome)
        } else if scenario.isCamera {
            UITestCameraScenarioView(scenario: scenario)
        } else if let cameraAccess = scenario.cameraAccess {
            UITestWelcomeScenarioView(cameraAccess: cameraAccess)
        } else if let scanState = scenario.scanState {
            UITestScanScenarioView(fixture: scanState)
        } else if scenario == .signedInLive {
            LiveDevices(account: nil)
        } else {
            UITestDevicesScenarioView(scenario: scenario)
        }
    }
}

private struct UITestSessionScenarioView: View {
    let scenario: UITestScenario
    let outcome: UITestSignInOutcome

    @State private var signedIn: Bool
    @State private var startsScanning = false
    @State private var signInState: SignInState = SignInStateSignedOut.shared
    @State private var attempts = 0

    init(scenario: UITestScenario, outcome: UITestSignInOutcome) {
        self.scenario = scenario
        self.outcome = outcome
        _signedIn = State(initialValue: scenario.startsSignedIn)
    }

    var body: some View {
        content
            .safeAreaInset(edge: .bottom) {
                HStack {
                    Text("\(attempts)")
                        .accessibilityIdentifier("uiTestScenario.signInAttempts")
                    Spacer()
                    Button("Test sign-out", action: signOut)
                        .accessibilityIdentifier("uiTestScenario.signOut")
                }
                .font(.caption)
                .padding(.horizontal)
                .background(.bar)
            }
    }

    @ViewBuilder
    private var content: some View {
        if signedIn {
            WelcomeFlow(
                cameraAccess: scenario.landingCameraAccess,
                account: AccountActions(onSignOut: signOut, onDeleteAccount: {}),
                startsScanning: startsScanning
            )
        } else {
            LandingScreen(state: signInState, onGoogle: signIn, onApple: signIn, links: LandingLinks { _ in })
        }
    }

    private func signIn() {
        attempts += 1
        switch outcome {
        case .succeeds:
            startsScanning = true
            signedIn = true
        case .cancelled:
            signInState = SignInStateSignedOut.shared
        case .fails:
            signInState = SignInStateError(reason: .failed)
        }
    }

    private func signOut() {
        signedIn = false
        startsScanning = false
        signInState = SignInStateSignedOut.shared
    }
}

private struct UITestCameraScenarioView: View {
    let scenario: UITestScenario

    @State private var camera: UITestFakeCamera
    @State private var gallery: UITestFakeGallery

    init(scenario: UITestScenario) {
        self.scenario = scenario
        _camera = State(initialValue: UITestFakeCamera(isAvailable: scenario.cameraAvailable))
        _gallery = State(initialValue: UITestFakeGallery(cancels: scenario.galleryCancels))
    }

    var body: some View {
        let fakeCamera = camera
        CameraScreen(
            camera: fakeCamera,
            viewModel: scenario.cameraViewModel(),
            gallery: gallery.gallery,
            onClose: {},
            onIdentify: { _ in }
        )
        .safeAreaInset(edge: .bottom) {
            HStack {
                Text(camera.flashLog.joined(separator: ","))
                    .accessibilityIdentifier("uiTestScenario.flashLog")
                Text("\(gallery.count)")
                    .accessibilityIdentifier("uiTestScenario.galleryCount")
                Spacer()
                Button("No plant found") { CameraEntryPointKt.scanAttempts().record(outcome: .noPlantFound) }
                    .accessibilityIdentifier("uiTestScenario.recordNoPlantFound")
                Button("Failed") { CameraEntryPointKt.scanAttempts().record(outcome: .failed) }
                    .accessibilityIdentifier("uiTestScenario.recordFailed")
            }
            .font(.caption)
            .padding(.horizontal)
            .background(.bar)
        }
    }
}

private struct UITestWelcomeScenarioView: View {
    let cameraAccess: CameraAccess

    @State private var recorder = UITestScenarioRecorder()
    @State private var gallery = UITestFakeGallery(cancels: false)

    var body: some View {
        WelcomeFlow(
            cameraAccess: cameraAccess,
            openSettings: { recorder.settingsCount += 1 },
            gallery: gallery.gallery
        )
        .safeAreaInset(edge: .bottom) {
            HStack {
                Text("\(recorder.settingsCount)")
                    .accessibilityIdentifier("uiTestScenario.settingsCount")
                Spacer()
            }
            .font(.caption)
            .padding(.horizontal)
            .background(.bar)
        }
    }
}

private struct UITestScanScenarioView: View {
    @State private var recorder = UITestScenarioRecorder()
    @State private var state: ScanState

    init(fixture: ScanState) {
        _state = State(initialValue: fixture)
    }

    var body: some View {
        ScanFlow(
            state: state,
            onRetake: {
                recorder.retakeCount += 1
                state = ScanStateCapturing.shared
            },
            onRetry: { recorder.retryCount += 1 },
            confirm: { ScanFixtures.confirm(state) },
            choose: { ScanFixtures.choose(state, speciesId: $0) }
        )
        .safeAreaInset(edge: .bottom) {
            HStack {
                Text("\(recorder.retakeCount)")
                    .accessibilityIdentifier("uiTestScenario.retakeCount")
                Text("\(recorder.retryCount)")
                    .accessibilityIdentifier("uiTestScenario.retryCount")
                Spacer()
            }
            .font(.caption)
            .padding(.horizontal)
            .background(.bar)
        }
    }
}

enum ScanFixtures {
    static let photo: KotlinByteArray = {
        let image = UIGraphicsImageRenderer(size: CGSize(width: 64, height: 64)).image { context in
            UIColor(red: 0.36, green: 0.55, blue: 0.35, alpha: 1).setFill()
            context.fill(CGRect(x: 0, y: 0, width: 64, height: 64))
        }
        return ScanPhotos.kotlinBytes(image.pngData() ?? Data())
    }()

    static let monstera = DomainScanCandidate(
        speciesId: "monstera-deliciosa",
        latinName: "Monstera deliciosa",
        commonName: "Monstera",
        otherCommonNames: ["Swiss cheese plant"],
        score: 0.92,
        gardenPlant: false,
        referencePhotos: ["https://example.invalid/m1.jpg"]
    )

    static let miniMonstera = DomainScanCandidate(
        speciesId: "rhaphidophora-tetrasperma",
        latinName: "Rhaphidophora tetrasperma",
        commonName: "Mini monstera",
        otherCommonNames: [],
        score: 0.30,
        gardenPlant: false,
        referencePhotos: ["https://example.invalid/r1.jpg"]
    )

    static let splitLeaf = DomainScanCandidate(
        speciesId: "thaumatophyllum-bipinnatifidum",
        latinName: "Thaumatophyllum bipinnatifidum",
        commonName: "Split-leaf philodendron",
        otherCommonNames: [],
        score: 0.10,
        gardenPlant: false,
        referencePhotos: ["https://example.invalid/t1.jpg"]
    )

    static let hydrangea = DomainScanCandidate(
        speciesId: "hydrangea-macrophylla",
        latinName: "Hydrangea macrophylla",
        commonName: "Hydrangea",
        otherCommonNames: [],
        score: 0.88,
        gardenPlant: true,
        referencePhotos: ["https://example.invalid/h1.jpg"]
    )

    static let confident: ScanState = ScanStateIdentified(
        photos: [photo],
        userPhoto: photo,
        candidate: monstera,
        band: .veryLikely,
        gardenPlant: false
    )

    static let lowConfidence: ScanState = ScanStateLowConfidence(
        photos: [photo],
        userPhoto: photo,
        options: [
            ScanOption(candidate: monstera.doCopy(
                speciesId: monstera.speciesId,
                latinName: monstera.latinName,
                commonName: monstera.commonName,
                otherCommonNames: monstera.otherCommonNames,
                score: 0.55,
                gardenPlant: false,
                referencePhotos: monstera.referencePhotos
            ), band: .probably),
            ScanOption(candidate: miniMonstera, band: .notSure),
            ScanOption(candidate: splitLeaf, band: .notSure),
        ]
    )

    static let gardenPlant: ScanState = ScanStateIdentified(
        photos: [photo],
        userPhoto: photo,
        candidate: hydrangea,
        band: .veryLikely,
        gardenPlant: true
    )

    static let noPlant: ScanState = ScanStateNoPlantFound(photos: [photo], userPhoto: photo)

    static func confirm(_ state: ScanState) -> CareCardTarget? {
        (state as? ScanStateIdentified).map { identified in
            careCard(identified.candidate, basicCareOnly: identified.gardenPlant)
        }
    }

    static func choose(_ state: ScanState, speciesId: String) -> CareCardTarget? {
        (state as? ScanStateLowConfidence)?.options
            .first { $0.candidate.speciesId == speciesId }
            .map { careCard($0.candidate, basicCareOnly: false) }
    }

    private static func careCard(_ candidate: DomainScanCandidate, basicCareOnly: Bool) -> CareCardTarget {
        CareCardTarget(
            speciesId: candidate.speciesId,
            commonName: candidate.commonName,
            latinName: candidate.latinName,
            basicCareOnly: basicCareOnly
        )
    }
}

private struct UITestDevicesScenarioView: View {
    let scenario: UITestScenario

    @State private var recorder = UITestScenarioRecorder()
    @State private var isOffline: Bool

    init(scenario: UITestScenario) {
        self.scenario = scenario
        _isOffline = State(initialValue: scenario.startsOffline)
    }

    var body: some View {
        DevicesNavigation { selection in
            DeviceListScreen(
                state: scenario.state,
                isOffline: isOffline,
                selection: selection,
                onRetry: { recorder.retryCount += 1 }
            )
        } control: { route in
            UITestScenarioControlScreen(route: route, scenario: scenario, recorder: recorder)
        }
        .safeAreaInset(edge: .bottom) {
            HStack {
                Text("\(recorder.retryCount)")
                    .accessibilityIdentifier("uiTestScenario.retryCount")
                Text("\(recorder.waterCount)")
                    .accessibilityIdentifier("uiTestScenario.waterCount")
                Text("\(recorder.controlClearedCount)")
                    .accessibilityIdentifier("uiTestScenario.controlClearedCount")
                Spacer()
                if scenario == .controlStateSequence {
                    Button("Next state") { recorder.controlStep += 1 }
                        .accessibilityIdentifier("uiTestScenario.nextControlState")
                }
                Button("Go online") { isOffline = false }
                    .accessibilityIdentifier("uiTestScenario.goOnline")
            }
            .font(.caption)
            .padding(.horizontal)
            .background(.bar)
        }
    }
}

private struct UITestScenarioControlScreen: View {
    let route: ControlRoute
    let scenario: UITestScenario
    let recorder: UITestScenarioRecorder

    @StateObject private var owner = IosViewModelStoreOwner()

    var body: some View {
        let _: ClearCountingViewModel = owner.viewModel(key: "uiTestScenario.control") {
            ClearCountingViewModel(recorder: recorder)
        }
        ControlScreen(
            deviceName: route.deviceName,
            state: scenario.controlState(step: recorder.controlStep),
            wateringState: scenario.wateringState,
            onWater: { recorder.waterCount += 1 },
            onRetry: { recorder.retryCount += 1 }
        )
        .environment(\.locale, Locale(identifier: "en_GB"))
        .environment(\.timeZone, TimeZone(identifier: "Europe/Vilnius") ?? .gmt)
    }
}

private final class ClearCountingViewModel: Lifecycle_viewmodelViewModel {
    private let recorder: UITestScenarioRecorder

    init(recorder: UITestScenarioRecorder) {
        self.recorder = recorder
        super.init()
    }

    override func onCleared() {
        recorder.controlClearedCount += 1
        super.onCleared()
    }
}
#endif
