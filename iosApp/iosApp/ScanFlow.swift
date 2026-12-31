import Shared
import SwiftUI

enum ScanRoute: Hashable {
    case careCard(CareCardTarget)
    case correctedCareCard(CareCardTarget)
    case searchByName(reportsCorrection: Bool)
}

struct ScanFlow: View {
    let state: ScanState
    let onRetake: () -> Void
    var onRetry: () -> Void = {}
    var onTryAgain: () -> Void = {}
    var onHome: () -> Void = {}
    let confirm: () -> CareCardTarget?
    let choose: (String) -> CareCardTarget?
    var scan: ScanViewModel?

    @State private var path: [ScanRoute] = []

    var body: some View {
        NavigationStack(path: $path) {
            ScanPane(
                state: state,
                actions: ScanActions(onRetry: onRetry, onCancel: retake, onTryAgain: onTryAgain, onHome: onHome),
                onRetake: retake,
                confirm: confirm,
                choose: choose,
                scan: scan,
                open: { path.append($0) }
            )
            .navigationDestination(for: ScanRoute.self) { route in
                ScanRouteScreen(
                    route: route,
                    scan: scan,
                    open: { path.append($0) },
                    onRetake: retake,
                    onPlantSaved: { _ in path.removeAll() }
                )
            }
        }
        .tint(Flora.leaf)
    }

    private func retake() {
        path.removeAll()
        onRetake()
    }
}

struct ScanRouteScreen: View {
    let route: ScanRoute
    var scan: ScanViewModel?
    let open: (ScanRoute) -> Void
    let onRetake: () -> Void
    let onPlantSaved: (String) -> Void

    var body: some View {
        switch route {
        case .careCard(let target):
            CareCardRouteScreen(target: target, scan: scan, onPlantSaved: onPlantSaved)
        case .correctedCareCard(let target):
            CareCardRouteScreen(target: target, scan: scan, corrected: true, onPlantSaved: onPlantSaved)
        case .searchByName(let reportsCorrection):
            SearchByNameScreen(open: open, onRetake: onRetake, onChosen: chosen(reportsCorrection))
        }
    }

    private func chosen(_ reportsCorrection: Bool) -> (CareCardTarget) -> ScanRoute {
        { target in
            if reportsCorrection, let scan {
                scan.reportCorrection(target: target)
                return scan.wrongPlantReport.value.correction != .idle
                    ? .correctedCareCard(target)
                    : .careCard(target)
            }
            return .careCard(target)
        }
    }
}

struct ScanPane: View {
    let state: ScanState
    let actions: ScanActions
    let onRetake: () -> Void
    let confirm: () -> CareCardTarget?
    let choose: (String) -> CareCardTarget?
    var scan: ScanViewModel?
    let open: (ScanRoute) -> Void

    @State private var sheetShown = false
    @State private var searchAfterSheet = false
    @State private var reopenSheetOnReturn = false

    var body: some View {
        ScanScreen(state: state, actions: paneActions)
            .onAppear(perform: reopenSheetAfterSearch)
            .sheet(isPresented: $sheetShown, onDismiss: openSearchAfterSheet) {
                NotMyPlantSheet(
                    scan: scan,
                    onRetake: retake,
                    onSearchByName: {
                        searchAfterSheet = true
                        reopenSheetOnReturn = true
                        sheetShown = false
                    }
                )
                .presentationDetents([.large])
                .presentationDragIndicator(.visible)
            }
    }

    private var paneActions: ScanActions {
        var paneActions = actions
        paneActions.onRetake = retake
        paneActions.onConfirm = { confirm().map { open(.careCard($0)) } }
        paneActions.onChoose = { speciesId in choose(speciesId).map { open(.careCard($0)) } }
        paneActions.onNotMyPlant = { sheetShown = true }
        paneActions.onSearchByName = { open(.searchByName(reportsCorrection: false)) }
        return paneActions
    }

    private func retake() {
        sheetShown = false
        searchAfterSheet = false
        reopenSheetOnReturn = false
        onRetake()
    }

    private func reopenSheetAfterSearch() {
        if reopenSheetOnReturn && !searchAfterSheet {
            reopenSheetOnReturn = false
            if !(state is ScanStateCapturing) {
                sheetShown = true
            }
        }
    }

    private func openSearchAfterSheet() {
        if searchAfterSheet {
            searchAfterSheet = false
            open(.searchByName(reportsCorrection: true))
        }
    }
}

enum ScanPhotos {
    static let maxBytes = 1_048_576

    static func kotlinBytes(_ data: Data) -> KotlinByteArray {
        let bytes = KotlinByteArray(size: Int32(data.count))
        for (index, byte) in data.enumerated() {
            bytes.set(index: Int32(index), value: Int8(bitPattern: byte))
        }
        return bytes
    }

    static func data(_ bytes: KotlinByteArray) -> Data {
        var data = Data(count: Int(bytes.size))
        for index in 0..<Int(bytes.size) {
            data[index] = UInt8(bitPattern: bytes.get(index: Int32(index)))
        }
        return data
    }

    static func jpegWithinLimit(_ image: UIImage) -> Data? {
        var current = image
        var jpeg = current.jpegData(compressionQuality: 0.85)
        while let encoded = jpeg, encoded.count > maxBytes {
            let size = CGSize(width: current.size.width * 0.75, height: current.size.height * 0.75)
            let source = current
            current = UIGraphicsImageRenderer(size: size).image { _ in
                source.draw(in: CGRect(origin: .zero, size: size))
            }
            jpeg = current.jpegData(compressionQuality: 0.85)
        }
        return jpeg
    }
}

struct UserPhotoView: View {
    let photo: KotlinByteArray

    @State private var image: UIImage?

    var body: some View {
        PhotoFrame {
            if let image {
                Image(uiImage: image)
                    .resizable()
                    .scaledToFill()
            }
        }
        .task(id: ObjectIdentifier(photo)) {
            image = UIImage(data: ScanPhotos.data(photo))
        }
    }
}

struct ReferencePhotoView: View {
    let url: String?

    var body: some View {
        PhotoFrame {
            if let url, let address = URL(string: url) {
                AsyncImage(url: address) { phase in
                    if let image = phase.image {
                        image
                            .resizable()
                            .scaledToFill()
                    }
                }
            }
        }
    }
}

private struct PhotoFrame<Photo: View>: View {
    @ViewBuilder let photo: () -> Photo

    var body: some View {
        Flora.track
            .overlay {
                Image(systemName: "leaf.fill")
                    .font(.title)
                    .foregroundStyle(.secondary)
            }
            .overlay {
                photo()
            }
            .clipShape(RoundedRectangle(cornerRadius: Flora.Radius.tile, style: .continuous))
            .accessibilityHidden(true)
    }
}
