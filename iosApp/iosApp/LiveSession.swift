import Shared
import SwiftUI

struct AccountActions {
    let onSignOut: () -> Void
    let onDeleteAccount: () -> Void
    var onMyDevices: (() -> Void)?
    var consent: AnalyticsConsentModel?
    var privacy: SettingsPrivacyModel?
}

struct LiveSession: View {
    static let sessionViewModelKey = "session"

    @StateObject private var owner = IosViewModelStoreOwner()
    @StateObject private var readyScans = ReadyScanCoordinator(scans: KeptScanEntryPointKt.readyScans())
    @State private var state: SessionState?
    @State private var consent = AnalyticsConsentModel(consent: AnalyticsEntryPointKt.createAnalyticsConsent())
    @State private var privacy = SettingsPrivacyModel(
        photoTraining: PhotoTrainingEntryPointKt.createPhotoTrainingChoice(),
        links: LandingLinks { UIApplication.shared.open($0) }
    )
    @State private var deletion: AccountDeletionState?
    @State private var startsScanning = false
    @State private var showingDevices = false
    @State private var savedPlant: SavedPlant?

    var body: some View {
        let session: SessionViewModel = owner.viewModel(key: Self.sessionViewModelKey) {
            SharedEntryPointKt.createSessionViewModel()
        }
        content(session: session, state: state ?? session.state.value)
            .accountDeletionAlerts(
                state: deletion ?? session.accountDeletion.value,
                onConfirm: { session.confirmAccountDeletion() },
                onCancel: { session.cancelAccountDeletion() }
            )
            .readyScanCover(readyScans, taps: KeptScanApp.taps) { scan, leave in
                WelcomeFlow(
                    cameraAccess: SystemCameraAccess(),
                    readyRoot: scan,
                    onLeave: leave,
                    onScanKept: KeptScanApp.scanKept,
                    onPlantSaved: { name in
                        leave()
                        showingDevices = false
                        savedPlant = SavedPlant(name: name)
                    }
                )
            }
            .task {
                readyScans.openOldest()
            }
            .task {
                for await latest in session.state {
                    startsScanning = SessionStart.startsScanning(previous: state, next: latest, current: startsScanning)
                    if latest is SessionStateSignedOut {
                        showingDevices = false
                        savedPlant = nil
                    }
                    state = latest
                }
            }
            .task {
                for await latest in session.accountDeletion {
                    deletion = latest
                }
            }
    }

    @ViewBuilder
    private func content(session: SessionViewModel, state: SessionState) -> some View {
        switch onEnum(of: state) {
        case .checking:
            ProgressView()
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(Flora.canvas)
                .accessibilityIdentifier("session.checking")
        case .signedOut:
            LiveLanding()
        case .signedIn:
            WelcomeFlow(
                cameraAccess: SystemCameraAccess(),
                account: AccountActions(
                    onSignOut: { session.signOut() },
                    onDeleteAccount: { session.requestAccountDeletion() },
                    onMyDevices: { showingDevices = true },
                    consent: consent,
                    privacy: privacy
                ),
                startsScanning: startsScanning,
                onScanKept: KeptScanApp.scanKept,
                savedPlant: savedPlant
            )
            .analyticsConsentAlert(consent)
            .fullScreenCover(isPresented: $showingDevices) {
                LiveDevices(
                    account: AccountActions(
                        onSignOut: { session.signOut() },
                        onDeleteAccount: { session.requestAccountDeletion() },
                        consent: consent,
                        privacy: privacy
                    ),
                    onClose: { showingDevices = false }
                )
            }
        }
    }
}

enum SessionStart {
    static func startsScanning(previous: SessionState?, next: SessionState, current: Bool) -> Bool {
        let firstSignIn = previous is SessionStateSignedOut && next is SessionStateSignedIn
        return next is SessionStateSignedIn && (current || firstSignIn)
    }
}

struct LiveDevices: View {
    let account: AccountActions?
    var onClose: (() -> Void)?

    var body: some View {
        DevicesNavigation { selection in
            LiveDeviceList(selection: selection, account: account, onClose: onClose)
        } control: { route in
            LiveControlScreen(deviceId: route.deviceId, deviceName: route.deviceName)
        }
    }
}

struct AccountMenu: View {
    let actions: AccountActions
    var onSettings: (() -> Void)?

    var body: some View {
        Menu {
            if let onMyDevices = actions.onMyDevices {
                Button("My devices", systemImage: "sensor", action: onMyDevices)
                    .accessibilityIdentifier("account.myDevices")
            }
            if actions.privacy != nil, let onSettings {
                Button("Settings", systemImage: "gearshape", action: onSettings)
                    .accessibilityIdentifier("account.settings")
            }
            if let consent = actions.consent {
                Toggle(
                    "Share usage data",
                    isOn: Binding(
                        get: { consent.isShared },
                        set: { consent.set($0 ? .granted : .denied) }
                    )
                )
                .accessibilityIdentifier("account.shareUsageData")
            }
            Button("Sign out", systemImage: "rectangle.portrait.and.arrow.right", action: actions.onSignOut)
                .accessibilityIdentifier("account.signOut")
            Button("Delete account", systemImage: "trash", role: .destructive, action: actions.onDeleteAccount)
                .accessibilityIdentifier("account.delete")
        } label: {
            Label("Account", systemImage: "person.crop.circle")
        }
        .accessibilityIdentifier("account.menu")
    }
}

extension View {
    func accountDeletionAlerts(
        state: AccountDeletionState,
        onConfirm: @escaping () -> Void,
        onCancel: @escaping () -> Void
    ) -> some View {
        let confirming = Binding(get: { state is AccountDeletionStateConfirming }, set: { _ in })
        let failed = Binding(get: { state is AccountDeletionStateDeleteFailed }, set: { _ in })
        return alert("Delete your account?", isPresented: confirming) {
            Button("Delete", role: .destructive, action: onConfirm)
            Button("Cancel", role: .cancel, action: onCancel)
        } message: {
            Text(
                "This deletes your Pliuškis account and the plants saved in it, and signs you out. "
                    + "You can't undo it. Your devices keep working."
            )
        }
        .alert("Couldn't delete your account", isPresented: failed) {
            Button("Try again", action: onConfirm)
            Button("Cancel", role: .cancel, action: onCancel)
        } message: {
            Text("Check your internet connection and try again. You're still signed in.")
        }
        .overlay {
            if state is AccountDeletionStateDeleting {
                ProgressView("Deleting your account…")
                    .padding(Flora.Spacing.lg)
                    .background(.regularMaterial, in: RoundedRectangle(cornerRadius: Flora.Radius.tile))
                    .accessibilityIdentifier("account.deleting")
            }
        }
    }
}
