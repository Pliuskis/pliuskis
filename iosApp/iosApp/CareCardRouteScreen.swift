import Shared
import SwiftUI

extension EnvironmentValues {
    @Entry var careCardFactory: (CareCardTarget) -> CareCardViewModel = {
        SharedEntryPointKt.createCareCardViewModel(target: $0)
    }
}

struct CareCardRouteScreen: View {
    let target: CareCardTarget

    @Environment(\.careCardFactory) private var factory
    @StateObject private var owner = IosViewModelStoreOwner()
    @State private var state: CareCardState?

    var body: some View {
        CareCardScreen(
            target: target,
            state: state ?? viewModel.state.value,
            onRetry: { viewModel.retry() }
        )
        .task {
            for await latest in viewModel.state {
                state = latest
            }
        }
    }

    private var viewModel: CareCardViewModel {
        owner.viewModel(key: "careCard") { factory(target) }
    }
}
