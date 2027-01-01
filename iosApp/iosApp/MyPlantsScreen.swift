import Shared
import SwiftUI

extension EnvironmentValues {
    @Entry var myPlantsFactory: () -> MyPlantsViewModel = { SharedEntryPointKt.createMyPlantsViewModel() }
}

enum MyPlantsHome {
    static func showsButton(_ state: MyPlantsState) -> Bool {
        switch onEnum(of: state) {
        case .loading: false
        case .error: true
        case .content(let content): !content.plants.isEmpty
        }
    }
}

struct MyPlantsScreen: View {
    let state: MyPlantsState
    let loadPhoto: (String) async -> KotlinByteArray?
    let onRetry: () -> Void
    let onScanPlant: () -> Void
    var savedName: String?

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Flora.canvas)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar(.visible, for: .navigationBar)
            .overlay(alignment: .bottom) {
                VStack(alignment: .trailing, spacing: 0) {
                    if let savedName {
                        SavedPlantBanner(name: savedName)
                            .frame(maxWidth: .infinity)
                    }
                    ScanPlantButton(action: onScanPlant)
                }
                .frame(maxWidth: .infinity, alignment: .trailing)
            }
    }

    @ViewBuilder
    private var content: some View {
        switch onEnum(of: state) {
        case .loading:
            ProgressView()
                .accessibilityLabel("Opening your plants…")
                .accessibilityIdentifier("myPlants.loading")
        case .error:
            MyPlantsFailure(onRetry: onRetry)
        case .content(let content):
            PlantGrid(plants: content.plants, loadPhoto: loadPhoto)
        }
    }
}

private struct ScanPlantButton: View {
    static let space: CGFloat = 88

    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: Flora.Spacing.xs) {
                Image(systemName: "camera")
                    .accessibilityHidden(true)
                Text("Scan a plant")
            }
            .font(.headline)
            .frame(minHeight: 44)
        }
        .controlSize(.large)
        .floraProminentButton(tint: Flora.leaf)
        .padding(Flora.Spacing.md)
        .accessibilityIdentifier("myPlants.scan")
    }
}

private struct PlantGrid: View {
    let plants: [PlantListItem]
    let loadPhoto: (String) async -> KotlinByteArray?

    @ScaledMetric private var minimumWidth: CGFloat = 136

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Flora.Spacing.md) {
                VStack(alignment: .leading, spacing: Flora.Spacing.xxs) {
                    Text("My plants")
                        .font(.largeTitle.bold())
                        .accessibilityAddTraits(.isHeader)
                        .accessibilityIdentifier("myPlants.title")
                    Text(plants.count == 1 ? "1 plant" : "\(plants.count) plants")
                        .font(.subheadline)
                        .foregroundStyle(Flora.onSurfaceVariant)
                        .accessibilityIdentifier("myPlants.count")
                }
                LazyVGrid(columns: columns, alignment: .leading, spacing: Flora.Spacing.sm) {
                    ForEach(plants, id: \.id) { plant in
                        PlantCard(plant: plant, loadPhoto: loadPhoto)
                    }
                }
            }
            .padding(.horizontal, Flora.Spacing.md)
            .padding(.bottom, ScanPlantButton.space)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    private var columns: [GridItem] {
        [GridItem(.adaptive(minimum: min(minimumWidth, 280)), spacing: Flora.Spacing.sm, alignment: .top)]
    }
}

private struct PlantCard: View {
    let plant: PlantListItem
    let loadPhoto: (String) async -> KotlinByteArray?

    @State private var image: UIImage?

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            PlantPhotoFrame(image: image, iconSize: 40)
                .aspectRatio(3 / 2, contentMode: .fit)
            VStack(alignment: .leading, spacing: Flora.Spacing.xxs) {
                Text(plant.name)
                    .font(.headline)
                if let secondLine = plant.secondLine {
                    Text(secondLine)
                        .font(.subheadline)
                        .foregroundStyle(Flora.onSurfaceVariant)
                }
            }
            .padding(Flora.Spacing.sm)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Flora.card)
        .clipShape(RoundedRectangle(cornerRadius: Flora.Radius.tile, style: .continuous))
        .accessibilityElement(children: .combine)
        .accessibilityIdentifier("myPlants.item")
        .task(id: plant.id) {
            image = await PlantPhoto.image(await loadPhoto(plant.id), maxPixels: 1024)
        }
    }
}

private struct MyPlantsFailure: View {
    let onRetry: () -> Void

    var body: some View {
        ContentUnavailableView {
            Text("We couldn't open your plants")
                .accessibilityIdentifier("myPlants.error")
        } description: {
            Text("Please try again.")
        } actions: {
            Button("Try again", action: onRetry)
                .floraProminentButton(tint: Flora.leaf)
                .controlSize(.large)
                .accessibilityIdentifier("myPlants.retry")
        }
    }
}

private struct SavedPlantBanner: View {
    let name: String

    @Environment(\.careCardAnnounce) private var announce
    @State private var shown = true

    var body: some View {
        ZStack {
            if shown {
                Text(message)
                    .font(.subheadline.weight(.semibold))
                    .multilineTextAlignment(.center)
                    .foregroundStyle(Flora.onLeafContainer)
                    .padding(.horizontal, Flora.Spacing.md)
                    .padding(.vertical, Flora.Spacing.xs)
                    .background(Flora.leafContainer, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
                    .padding(Flora.Spacing.md)
                    .transition(.opacity)
                    .accessibilityIdentifier("myPlants.saved")
            }
        }
        .allowsHitTesting(false)
        .animation(.default, value: shown)
        .task {
            try? await Task.sleep(for: .seconds(1))
            announce(message)
            try? await Task.sleep(for: .seconds(4))
            shown = false
        }
    }

    private var message: String {
        "\(name) saved to My plants"
    }
}
