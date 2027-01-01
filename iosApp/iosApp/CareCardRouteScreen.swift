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
    @State private var savedPlant: PlantToPlace?
    @State private var placedPlant: PlantToPlace?
    @State private var finishedName: String?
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
        .sheet(isPresented: $savesPlant, onDismiss: askWhereItLives) {
            SavePlantSheet(target: target, photo: scan?.state.value.firstPhoto) { plantId, name in
                savedPlant = PlantToPlace(id: plantId, savedName: name, commonName: target.commonName)
                savesPlant = false
            }
        }
        .fullScreenCover(item: $placedPlant, onDismiss: showSavedPlant) { plant in
            PlantPlaceScreen(plant: plant) {
                finishedName = plant.savedName
                placedPlant = nil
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

    private func askWhereItLives() {
        placedPlant = savedPlant
        savedPlant = nil
    }

    private func showSavedPlant() {
        if let name = finishedName {
            finishedName = nil
            onPlantSaved(name)
        }
    }

    private var viewModel: CareCardViewModel {
        owner.viewModel(key: "careCard") { factory(target) }
    }
}
