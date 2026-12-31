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
    @State private var feedback: [DomainCareSection: CareFeedbackStep]?

    var body: some View {
        CareCardScreen(
            target: target,
            state: state ?? viewModel.state.value,
            feedback: feedback ?? viewModel.feedback.value,
            feedbackActions: CareFeedbackActions(
                yes: { viewModel.answerYes(section: $0) },
                no: { viewModel.answerNo(section: $0) },
                send: { viewModel.sendReason(section: $0, reasonCode: $1, text: $2) },
                skip: { viewModel.skipReason(section: $0) }
            ),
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
        .task {
            for await latest in viewModel.feedback {
                feedback = latest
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
