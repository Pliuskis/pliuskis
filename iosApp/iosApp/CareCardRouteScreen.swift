import Shared
import SwiftUI

extension EnvironmentValues {
    @Entry var careCardFactory: (CareCardTarget) -> CareCardViewModel = {
        SharedEntryPointKt.createCareCardViewModel(target: $0)
    }
}

struct CareCardRouteScreen: View {
    let target: CareCardTarget
    var scan: ScanViewModel?
    var corrected = false
    let onPlantSaved: (String) -> Void

    @Environment(\.careCardFactory) private var factory
    @StateObject private var owner = IosViewModelStoreOwner()
    @State private var state: CareCardState?
    @State private var savesPlant = false
    @State private var savedName: String?

    var body: some View {
        CareCardScreen(
            target: target,
            state: state ?? viewModel.state.value,
            onRetry: { viewModel.retry() },
            onSave: { savesPlant = true },
            correctedScan: corrected ? scan : nil
        )
        .sheet(isPresented: $savesPlant, onDismiss: showSavedPlant) {
            SavePlantSheet(target: target, photo: scan?.state.value.firstPhoto) { name in
                savedName = name
                savesPlant = false
            }
        }
        .task {
            for await latest in viewModel.state {
                state = latest
            }
        }
    }

    private func showSavedPlant() {
        if let name = savedName {
            savedName = nil
            onPlantSaved(name)
        }
    }

    private var viewModel: CareCardViewModel {
        owner.viewModel(key: "careCard") { factory(target) }
    }
}
