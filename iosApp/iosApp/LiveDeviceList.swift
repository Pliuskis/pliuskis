import Shared
import SwiftUI

struct LiveDeviceList: View {
    static let devicesViewModelKey = "devices"
    static let networkStatusViewModelKey = "networkStatus"

    @Binding var selection: ControlRoute?
    var account: AccountActions?
    var onClose: (() -> Void)?

    @StateObject private var owner = IosViewModelStoreOwner()
    @State private var state: DevicesListScreenState?
    @State private var isOffline = false
    @State private var showingSettings = false

    var body: some View {
        let devices: DevicesViewModel = owner.viewModel(key: Self.devicesViewModelKey) {
            SharedEntryPointKt.createDevicesViewModel()
        }
        let networkStatus: NetworkStatusViewModel = owner.viewModel(key: Self.networkStatusViewModelKey) {
            SharedEntryPointKt.createNetworkStatusViewModel()
        }
        DeviceListScreen(
            state: state ?? devices.devices.value,
            isOffline: isOffline,
            selection: $selection,
            onRetry: { devices.retry() }
        )
        .toolbar {
            if let onClose {
                ToolbarItem(placement: .topBarLeading) {
                    Button("Done", action: onClose)
                        .accessibilityIdentifier("devices.close")
                }
            }
            if let account {
                ToolbarItem(placement: .topBarTrailing) {
                    AccountMenu(actions: account, onSettings: { showingSettings = true })
                }
            }
        }
        .modifier(SettingsDestination(isPresented: $showingSettings, privacy: account?.privacy))
        .refreshOnForeground { devices.refresh() }
        .task {
            for await latest in devices.devices {
                state = latest
            }
        }
        .task {
            for await offline in networkStatus.isOffline {
                isOffline = offline.boolValue
            }
        }
    }
}
