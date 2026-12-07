import Combine
import Shared
import SwiftUI

struct ReadyScanShown: Identifiable {
    let id = UUID()
    let scan: ScanViewModel
}

@MainActor
final class ReadyScanCoordinator: ObservableObject {
    @Published var shown: ReadyScanShown?

    private let scans: ReadyScans
    private let viewModels = ScreenViewModels()
    private var opening: Task<Void, Never>?

    init(scans: ReadyScans) {
        self.scans = scans
    }

    @discardableResult
    func openOldest() -> Task<Void, Never> {
        open(nil)
    }

    @discardableResult
    func open(scanId: String) -> Task<Void, Never> {
        open(.some(scanId))
    }

    private func open(_ scanId: String?) -> Task<Void, Never> {
        let previous = opening
        let next = Task { [scans] in
            await previous?.value
            if let scan = try? await scans.open(scanId: scanId) {
                viewModels.put(key: "readyScan", viewModel: scan)
                shown = ReadyScanShown(scan: scan)
            }
        }
        opening = next
        return next
    }

    deinit {
        viewModels.clear()
    }
}

private struct ReadyScanCoverModifier<Cover: View>: ViewModifier {
    @ObservedObject var coordinator: ReadyScanCoordinator
    @ObservedObject var taps: ReadyScanTaps
    let cover: (ScanViewModel, @escaping () -> Void) -> Cover

    func body(content: Content) -> some View {
        content
            .fullScreenCover(item: $coordinator.shown) { shown in
                cover(shown.scan) { coordinator.shown = nil }
            }
            .onReceive(taps.$scanId.compactMap { $0 }) { scanId in
                taps.scanId = nil
                coordinator.open(scanId: scanId)
            }
    }
}

extension View {
    func readyScanCover<Cover: View>(
        _ coordinator: ReadyScanCoordinator,
        taps: ReadyScanTaps,
        @ViewBuilder cover: @escaping (_ scan: ScanViewModel, _ leave: @escaping () -> Void) -> Cover
    ) -> some View {
        modifier(ReadyScanCoverModifier(coordinator: coordinator, taps: taps, cover: cover))
    }
}
