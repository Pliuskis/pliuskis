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
    case signedInConsentUnknown
    case signedInConsentGranted
    case signedInConsentDenied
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
    case scanKeptUnavailable
    case scanError
    case scanUnavailableOnDevice
    case scanFlowOnline
    case scanFlowOffline
    case readyScanNotification
    case readyScanColdStart
    case careCard
    case myPlants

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
             .landingSignInFails, .signedInStartCameraGranted, .signedInConsentUnknown, .signedInConsentGranted,
             .signedInConsentDenied, .signedInLive, .welcomeCameraNotDetermined,
             .welcomeCameraRefused, .welcomeCameraGranted, .cameraEmpty, .cameraLeaf, .cameraTwoPhotos,
             .cameraThreePhotos, .cameraFlashOn, .cameraTips, .cameraUnavailableOnePhoto, .cameraGalleryCancelled,
             .scanConfident, .scanLowConfidence, .scanNoPlant, .scanGardenPlant, .scanQueuedOffline,
             .scanKeptUnavailable, .scanError, .scanUnavailableOnDevice, .scanFlowOnline, .scanFlowOffline,
             .readyScanNotification, .readyScanColdStart, .careCard, .myPlants:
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
        case .signedInStartCameraGranted, .signedInConsentUnknown, .signedInConsentGranted, .signedInConsentDenied:
            .succeeds
        default: nil
        }
    }

    var startsSignedIn: Bool {
        switch self {
        case .signedInStartCameraGranted, .signedInConsentUnknown, .signedInConsentGranted, .signedInConsentDenied:
            true
        default:
            false
        }
    }

    var initialConsent: DomainConsentAnswer? {
        switch self {
        case .signedInConsentUnknown: .unknown
        case .signedInConsentGranted: .granted
        case .signedInConsentDenied: .denied
        default: nil
        }
    }

    var landingCameraAccess: CameraAccess {
        switch self {
        case .landingSignInSucceedsCameraGranted, .signedInStartCameraGranted, .signedInConsentUnknown,
             .signedInConsentGranted, .signedInConsentDenied:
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
        case .scanQueuedOffline: ScanStateKept(variant: .offline, photoCount: 1, firstPhoto: ScanFixtures.photo)
        case .scanKeptUnavailable:
            ScanStateKept(variant: .unavailable, photoCount: 1, firstPhoto: ScanFixtures.photo)
        case .scanError: ScanStateError(photos: [ScanFixtures.photo], reason: .failed)
        case .scanUnavailableOnDevice:
            ScanStateError(photos: [ScanFixtures.photo], reason: .unavailableOnDevice)
        default: nil
        }
    }

    var isScanResult: Bool {
        switch self {
        case .scanConfident, .scanLowConfidence, .scanNoPlant, .scanGardenPlant: true
        default: false
        }
    }

    var scanFlowOnline: Bool? {
        switch self {
        case .scanFlowOnline: true
        case .scanFlowOffline: false
        default: nil
        }
    }

    var readyScanColdStart: Bool? {
        switch self {
        case .readyScanNotification: false
        case .readyScanColdStart: true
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
    var homeCount = 0
    var requestPhotos: [Int] = []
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

    @StateObject private var careCards = UITestCareCards()
    @State private var plants = UITestSavedPlants.create()

    var body: some View {
        content
            .environmentObject(careCards)
            .environment(\.careCardFactory, { careCards.createViewModel($0) })
            .environment(\.savePlantFactory, { [plants] in plants.createSavePlantViewModel(target: $0, photo: $1) })
            .environment(\.plantPlaceFactory, { [plants] in plants.createPlantPlaceViewModel(plantId: $0) })
            .environment(\.myPlantsFactory, { [plants] in plants.createMyPlantsViewModel() })
            .safeAreaInset(edge: .bottom) {
                if UITestSavedPlants.showsControls {
                    UITestPlantControls(plants: plants)
                }
            }
    }

    @ViewBuilder
    private var content: some View {
        if let outcome = scenario.signInOutcome {
            UITestSessionScenarioView(scenario: scenario, outcome: outcome)
        } else if scenario.isCamera {
            UITestCameraScenarioView(scenario: scenario)
        } else if let cameraAccess = scenario.cameraAccess {
            UITestWelcomeScenarioView(cameraAccess: cameraAccess)
        } else if let online = scenario.scanFlowOnline {
            UITestScanFlowScenarioView(online: online)
        } else if scenario == .myPlants {
            WelcomeFlow(cameraAccess: FakeCameraAccess(status: .authorized, grants: true))
        } else if let coldStart = scenario.readyScanColdStart {
            UITestReadyScanScenarioView(coldStart: coldStart)
        } else if scenario.isScanResult {
            UITestScanResultScenarioView(scenario: scenario)
        } else if let scanState = scenario.scanState {
            UITestScanScenarioView(fixture: scanState)
        } else if scenario == .careCard {
            UITestCareCardScenarioView()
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
    @State private var consent: AnalyticsConsentModel?
    @State private var deletion: AccountDeletionState = AccountDeletionStateIdle.shared
    @State private var privacy: SettingsPrivacyModel?
    @State private var showingDevices = false

    init(scenario: UITestScenario, outcome: UITestSignInOutcome) {
        self.scenario = scenario
        self.outcome = outcome
        _signedIn = State(initialValue: scenario.startsSignedIn)
        _consent = State(initialValue: scenario.initialConsent.map {
            AnalyticsConsentModel(consent: AnalyticsEntryPointKt.createInMemoryAnalyticsConsent(initial: $0))
        })
        _privacy = State(initialValue: scenario == .signedInConsentDenied ? SettingsPrivacyModel(
            photoTraining: PhotoTrainingEntryPointKt.createInMemoryPhotoTrainingChoice(initial: false),
            links: LandingLinks { _ in }
        ) : nil)
    }

    var body: some View {
        content
            .safeAreaInset(edge: .bottom) {
                HStack {
                    Text("\(attempts)")
                        .accessibilityIdentifier("uiTestScenario.signInAttempts")
                    if let consent {
                        Text(consent.label)
                            .accessibilityIdentifier("uiTestScenario.consent")
                    }
                    if let privacy {
                        Text(privacy.isPhotoTrainingOn ? "true" : "false")
                            .accessibilityIdentifier("uiTestScenario.photoTraining")
                    }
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
        if signedIn && showingDevices {
            UITestAccountDevicesView(account: accountActions(showsDevices: false), onClose: { showingDevices = false })
        } else if signedIn {
            WelcomeFlow(
                cameraAccess: scenario.landingCameraAccess,
                account: accountActions(showsDevices: true),
                startsScanning: startsScanning
            )
            .analyticsConsentAlert(consent)
            .accountDeletionAlerts(
                state: deletion,
                onConfirm: {},
                onCancel: { deletion = AccountDeletionStateIdle.shared }
            )
        } else {
            LandingScreen(state: signInState, onGoogle: signIn, onApple: signIn, links: LandingLinks { _ in })
        }
    }

    private func accountActions(showsDevices: Bool) -> AccountActions {
        AccountActions(
            onSignOut: signOut,
            onDeleteAccount: { deletion = AccountDeletionStateConfirming.shared },
            onMyDevices: showsDevices && privacy != nil ? { showingDevices = true } : nil,
            consent: consent,
            privacy: privacy
        )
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
        showingDevices = false
        privacy?.setPhotoTraining(false)
        startsScanning = false
        signInState = SignInStateSignedOut.shared
    }
}

private struct UITestAccountDevicesView: View {
    let account: AccountActions
    let onClose: () -> Void

    @State private var showingSettings = false

    var body: some View {
        DevicesNavigation { selection in
            DeviceListScreen(
                state: UITestScenario.devicesSuccess.state,
                isOffline: false,
                selection: selection,
                onRetry: {}
            )
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("Done", action: onClose)
                        .accessibilityIdentifier("devices.close")
                }
                ToolbarItem(placement: .topBarTrailing) {
                    AccountMenu(actions: account, onSettings: { showingSettings = true })
                }
            }
            .modifier(SettingsDestination(isPresented: $showingSettings, privacy: account.privacy))
        } control: { route in
            Text(route.deviceName)
        }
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
            onHome: { recorder.homeCount += 1 },
            confirm: { ScanFixtures.confirm(state) },
            choose: { ScanFixtures.choose(state, speciesId: $0) }
        )
        .environment(\.plantSearchFactory, { SearchablePlantKt.createPlantSearchViewModel(plants: UITestPlants.tenPlants) })
        .safeAreaInset(edge: .bottom) {
            HStack {
                Text("\(recorder.retakeCount)")
                    .accessibilityIdentifier("uiTestScenario.retakeCount")
                Text("\(recorder.retryCount)")
                    .accessibilityIdentifier("uiTestScenario.retryCount")
                Text("\(recorder.homeCount)")
                    .accessibilityIdentifier("uiTestScenario.homeCount")
                Spacer()
            }
            .font(.caption)
            .padding(.horizontal)
            .background(.bar)
        }
    }
}

private struct UITestScanResultScenarioView: View {
    @State private var recorder = UITestScenarioRecorder()
    @State private var scripted: ScriptedResultScan
    @State private var state: ScanState?
    @State private var report: WrongPlantReportState?
    @EnvironmentObject private var careCards: UITestCareCards

    init(scenario: UITestScenario) {
        let failing = UserDefaults.standard.string(forKey: "wrongPlantReport") == "fail"
        _scripted = State(initialValue: ScriptedResultScan(scenario: scenario.rawValue, failingReport: failing))
    }

    var body: some View {
        let scan = scripted.viewModel
        let _ = report
        ScanFlow(
            state: state ?? scan.state.value,
            onRetake: {
                recorder.retakeCount += 1
                scan.retake()
            },
            onRetry: { recorder.retryCount += 1 },
            onHome: { recorder.homeCount += 1 },
            confirm: { scan.confirm() },
            choose: { scan.choose(speciesId: $0) },
            scan: scan
        )
        .environment(\.plantSearchFactory, { SearchablePlantKt.createPlantSearchViewModel(plants: UITestPlants.tenPlants) })
        .safeAreaInset(edge: .bottom) {
            VStack {
                counters
                UITestCareCardControls(cards: careCards)
            }
            .font(.caption)
            .padding(.horizontal)
            .background(.bar)
        }
        .task {
            scripted.start(photos: [ScanFixtures.photo, ScanFixtures.photo])
            for await latest in scan.state {
                state = latest
            }
        }
        .task {
            for await latest in scan.wrongPlantReport {
                report = latest
            }
        }
    }

    private var counters: some View {
        HStack {
            Text("\(recorder.retakeCount)")
                .accessibilityIdentifier("uiTestScenario.retakeCount")
            Text("\(recorder.retryCount)")
                .accessibilityIdentifier("uiTestScenario.retryCount")
            Text("\(recorder.homeCount)")
                .accessibilityIdentifier("uiTestScenario.homeCount")
            Text("\(scripted.reportCount)")
                .accessibilityIdentifier("uiTestScenario.reportCount")
            Text(scripted.lastReportKeepPhotos ? "true" : "false")
                .accessibilityIdentifier("uiTestScenario.lastReportKeepPhotos")
            Text("\(scripted.lastReportPhotoCount)")
                .accessibilityIdentifier("uiTestScenario.lastReportPhotoCount")
            Text(scripted.lastReportCorrection)
                .frame(minWidth: 1, minHeight: 1)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(scripted.lastReportCorrection)
                .accessibilityIdentifier("uiTestScenario.lastReportCorrection")
            Color.clear
                .frame(width: 1, height: 1)
                .accessibilityElement()
                .accessibilityLabel(careCards.requested.joined(separator: ","))
                .accessibilityIdentifier("uiTestScenario.careCardRequests")
            Spacer()
        }
    }
}

private struct UITestScanFlowScenarioView: View {
    @State private var recorder: UITestScenarioRecorder
    @State private var camera = UITestFakeCamera(isAvailable: true)
    @State private var gallery = UITestFakeGallery(cancels: false)
    @State private var scan: ScriptedScan

    init(online: Bool) {
        let recorder = UITestScenarioRecorder()
        _recorder = State(initialValue: recorder)
        _scan = State(initialValue: ScriptedScan(online: online) { photoCount in
            recorder.requestPhotos.append(Int(truncating: photoCount))
        })
    }

    var body: some View {
        let fakeCamera = camera
        let scriptedScan = scan
        WelcomeFlow(
            cameraAccess: FakeCameraAccess(status: .authorized, grants: true),
            makeCamera: { fakeCamera },
            gallery: gallery.gallery,
            makeScan: { scriptedScan.createViewModel() }
        )
        .safeAreaInset(edge: .bottom) {
            HStack {
                Text("\(recorder.requestPhotos.count)")
                    .accessibilityIdentifier("uiTestScenario.requestCount")
                Text(recorder.requestPhotos.map(String.init).joined(separator: ","))
                    .accessibilityIdentifier("uiTestScenario.requestPhotos")
                Spacer()
                Button("Sent") { scan.photosSent() }
                    .accessibilityIdentifier("uiTestScenario.photosSent")
                Button("Plant") { scan.answerIdentified(candidates: [ScanFixtures.sureMonstera]) }
                    .accessibilityIdentifier("uiTestScenario.answerIdentified")
                Button("No plant") { scan.answerNoPlant() }
                    .accessibilityIdentifier("uiTestScenario.answerNoPlant")
                Button("503") { scan.answerUnavailable() }
                    .accessibilityIdentifier("uiTestScenario.answerUnavailable")
            }
            .font(.caption)
            .padding(.horizontal)
            .background(.bar)
        }
    }
}

private struct UITestReadyScanScenarioView: View {
    let coldStart: Bool

    @StateObject private var coordinator: ReadyScanCoordinator
    @StateObject private var taps = ReadyScanTaps()
    @State private var scripted: ScriptedReadyScans
    @State private var camera = UITestFakeCamera(isAvailable: true)
    @State private var gallery = UITestFakeGallery(cancels: false)
    @State private var seededScanId: String?
    @State private var started = false
    @State private var savedPlant: SavedPlant?

    init(coldStart: Bool) {
        self.coldStart = coldStart
        let scripted = coldStart
            ? ScriptedReadyScans.companion.inFolder(name: "ui-test-ready-scans")
            : ScriptedReadyScans.companion.inMemory()
        _scripted = State(initialValue: scripted)
        _coordinator = StateObject(wrappedValue: ReadyScanCoordinator(scans: scripted.readyScans))
    }

    var body: some View {
        ZStack {
            if started {
                welcome(readyRoot: nil, onLeave: {})
                    .safeAreaInset(edge: .bottom) {
                        HStack {
                            Spacer()
                            if let seededScanId {
                                Button("Tap notification") {
                                    KeptScanNotificationDelegate(taps: taps)
                                        .handleTap(userInfo: [KeptScanNotifications.scanIdKey: seededScanId])
                                }
                                .accessibilityIdentifier("uiTestScenario.deliverNotificationTap")
                            }
                        }
                        .font(.caption)
                        .padding(.horizontal)
                        .background(.bar)
                    }
            }
        }
        .readyScanCover(coordinator, taps: taps) { scan, leave in
            welcome(readyRoot: scan, onLeave: leave)
        }
        .task {
            await start()
        }
    }

    private func welcome(readyRoot: ScanViewModel?, onLeave: @escaping () -> Void) -> some View {
        let fakeCamera = camera
        return WelcomeFlow(
            cameraAccess: FakeCameraAccess(status: .authorized, grants: true),
            makeCamera: { fakeCamera },
            gallery: gallery.gallery,
            readyRoot: readyRoot,
            onLeave: onLeave,
            onPlantSaved: readyRoot == nil ? nil : { name in
                onLeave()
                savedPlant = SavedPlant(name: name)
            },
            savedPlant: readyRoot == nil ? savedPlant : nil
        )
    }

    private func start() async {
        if coldStart {
            await startColdStart()
        } else {
            seededScanId = try? await scripted.seedIdentified(
                photo: ScanFixtures.photo,
                candidates: [ScanFixtures.sureMonstera]
            )
        }
        started = true
    }

    private func startColdStart() async {
        let defaults = UserDefaults.standard
        if defaults.bool(forKey: "uiTestResetKeptScans") {
            try? await scripted.reset()
        }
        await coordinator.openOldest().value
        if defaults.string(forKey: "uiTestSeedReadyScan") == "noPlant" {
            _ = try? await scripted.seedNoPlant(photo: ScanFixtures.photo)
        }
    }
}

enum UITestSavedPlants {
    private static let saves = UserDefaults.standard.string(forKey: "savePlantScript")
    private static let lists = UserDefaults.standard.string(forKey: "myPlantsScript")
    private static let places = UserDefaults.standard.string(forKey: "plantPlaceScript")

    static let showsControls = saves != nil || lists != nil

    static func create() -> ScriptedPlants {
        let plants = ScriptedPlants()
        plants.answerSaves(answer: answer(saves))
        plants.answerLists(answer: answer(lists))
        plants.answerPlaces(answer: answer(places))
        if lists == "some" {
            let photo = CameraEntryPointKt.toByteArray(data: UITestPhoto.jpeg)
            plants.add(target: target("pothos", "Pothos", "Epipremnum aureum"), nickname: nil, room: nil, photo: nil)
            plants.add(target: target("rare", nil, "Hoya kerrii"), nickname: nil, room: "Studio", photo: photo)
            plants.add(
                target: target("monstera", "Monstera", "Monstera deliciosa"),
                nickname: "Monty",
                room: "Kitchen",
                photo: photo
            )
        }
        return plants
    }

    private static func answer(_ script: String?) -> ScriptedAnswer {
        switch script {
        case "slow": .waits
        case "failing": .fails
        default: .works
        }
    }

    private static func target(_ speciesId: String, _ commonName: String?, _ latinName: String) -> CareCardTarget {
        CareCardTarget(speciesId: speciesId, commonName: commonName, latinName: latinName, basicCareOnly: false)
    }
}

private struct UITestPlantControls: View {
    let plants: ScriptedPlants

    var body: some View {
        HStack {
            Spacer()
            Button("Lists work") { plants.answerLists(answer: .works) }
                .accessibilityIdentifier("uiTestScenario.answerLists")
        }
        .font(.caption)
        .padding(.horizontal)
        .background(.bar)
    }
}

enum UITestPlants {
    static let tenPlants: [SearchablePlant] = [
        plant("Monstera deliciosa", "Monstera", otherNames: ["Swiss cheese plant", "Thai Constellation"]),
        plant("Monstera adansonii", "Swiss cheese vine"),
        plant("Rhaphidophora tetrasperma", "Mini monstera"),
        plant(
            "Thaumatophyllum bipinnatifidum",
            "Split-leaf philodendron",
            oldLatinNames: ["Philodendron bipinnatifidum"]
        ),
        plant(
            "Dracaena trifasciata",
            "Snake plant",
            otherNames: ["Mother-in-law's tongue"],
            oldLatinNames: ["Sansevieria trifasciata"]
        ),
        plant("Zamioculcas zamiifolia", "ZZ plant"),
        plant("Ficus lyrata", "Fiddle-leaf fig"),
        plant("Ficus elastica", "Rubber plant"),
        plant(
            "Epipremnum aureum",
            "Pothos",
            otherNames: ["Devil's ivy"],
            oldLatinNames: ["Scindapsus aureus"]
        ),
        plant("Spathiphyllum wallisii", "Peace lily"),
    ]

    private static func plant(
        _ latinName: String,
        _ commonName: String?,
        otherNames: [String] = [],
        oldLatinNames: [String] = []
    ) -> SearchablePlant {
        SearchablePlant(
            speciesId: latinName.lowercased().replacingOccurrences(of: " ", with: "-"),
            latinName: latinName,
            commonName: commonName,
            otherNames: otherNames,
            oldLatinNames: oldLatinNames,
            reviewed: false,
            photoUrl: nil
        )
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

    static let sureMonstera = DomainScanCandidate(
        speciesId: "monstera-deliciosa",
        latinName: "Monstera deliciosa",
        commonName: "Monstera",
        otherCommonNames: ["Swiss cheese plant"],
        score: 0.90,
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
        gardenPlant: false,
        scanId: "scan-confident",
        provider: .plantId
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
        ],
        scanId: "scan-low",
        provider: .plantId
    )

    static let gardenPlant: ScanState = ScanStateIdentified(
        photos: [photo],
        userPhoto: photo,
        candidate: hydrangea,
        band: .veryLikely,
        gardenPlant: true,
        scanId: "scan-garden",
        provider: .plantId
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
