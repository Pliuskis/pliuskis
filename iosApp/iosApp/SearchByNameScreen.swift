import Shared
import SwiftUI

private struct PlantSearchFactoryKey: EnvironmentKey {
    static let defaultValue: () -> PlantSearchViewModel = { SharedEntryPointKt.createPlantSearchViewModel() }
}

extension EnvironmentValues {
    var plantSearchFactory: () -> PlantSearchViewModel {
        get { self[PlantSearchFactoryKey.self] }
        set { self[PlantSearchFactoryKey.self] = newValue }
    }
}

struct SearchByNameScreen: View {
    let open: (ScanRoute) -> Void
    let onRetake: () -> Void
    var onChosen: (CareCardTarget) -> ScanRoute = { .careCard($0) }

    @Environment(\.plantSearchFactory) private var factory
    @StateObject private var owner = IosViewModelStoreOwner()
    @State private var query = ""
    @State private var state: PlantSearchState?
    @State private var focusRequested = false
    @FocusState private var focused: Bool

    var body: some View {
        let current = state ?? viewModel.state.value
        ScrollView {
            VStack(alignment: .leading, spacing: Flora.Spacing.xs) {
                Text("Search by name")
                    .font(.title2.bold())
                    .accessibilityAddTraits(.isHeader)
                SearchField(query: $query, focused: $focused)
                Text("Common or Latin name. Small typos are fine.")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                if let suggestions = current as? PlantSearchStateSuggestions {
                    SuggestionCard(rows: suggestions.rows, choose: choose)
                        .padding(.top, Flora.Spacing.xs)
                } else if current is PlantSearchStateNoMatch {
                    NoMatchMessage()
                }
            }
            .padding(Flora.Spacing.md)
            .frame(maxWidth: 480, alignment: .leading)
            .frame(maxWidth: .infinity)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(Flora.canvas)
        .safeAreaInset(edge: .bottom) {
            if current is PlantSearchStateNoMatch {
                ScanPrimaryButton(title: "Retake photo", systemImage: "camera", action: onRetake)
                    .padding(.horizontal, Flora.Spacing.md)
                    .padding(.bottom, Flora.Spacing.xs)
                    .frame(maxWidth: 480)
            }
        }
        .navigationBarTitleDisplayMode(.inline)
        .onChange(of: query) { _, text in
            viewModel.onQueryChange(text: text)
        }
        .task {
            if !focusRequested {
                focusRequested = true
                focused = true
            }
        }
        .task {
            for await latest in viewModel.state {
                state = latest
            }
        }
    }

    private var viewModel: PlantSearchViewModel {
        owner.viewModel(key: "plantSearch") { factory() }
    }

    private func choose(_ speciesId: String) {
        if let target = viewModel.choose(speciesId: speciesId) {
            open(onChosen(target))
        }
    }
}

private struct SearchField: View {
    @Binding var query: String
    var focused: FocusState<Bool>.Binding

    var body: some View {
        HStack(spacing: Flora.Spacing.xs) {
            Image(systemName: "magnifyingglass")
                .foregroundStyle(.secondary)
                .accessibilityHidden(true)
            TextField("Plant name", text: $query)
                .focused(focused)
                .autocorrectionDisabled()
                .textInputAutocapitalization(.never)
                .submitLabel(.search)
            if !query.isEmpty {
                Button {
                    query = ""
                    focused.wrappedValue = true
                } label: {
                    Image(systemName: "xmark.circle.fill")
                        .foregroundStyle(.secondary)
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Clear search")
            }
        }
        .padding(.horizontal, Flora.Spacing.sm)
        .frame(minHeight: 48)
        .background(Flora.card, in: RoundedRectangle(cornerRadius: Flora.Radius.tile, style: .continuous))
    }
}

private struct SuggestionCard: View {
    let rows: [PlantSuggestionRow]
    let choose: (String) -> Void

    var body: some View {
        VStack(spacing: 0) {
            ForEach(Array(rows.enumerated()), id: \.element.speciesId) { index, row in
                if index > 0 {
                    Divider()
                }
                SuggestionRowView(row: row) { choose(row.speciesId) }
            }
        }
        .background(Flora.card, in: RoundedRectangle(cornerRadius: Flora.Radius.tile, style: .continuous))
    }
}

private struct SuggestionRowView: View {
    let row: PlantSuggestionRow
    let action: () -> Void

    private var heading: String {
        row.commonName ?? row.latinName
    }

    private var label: String {
        row.commonName == nil ? row.latinName : "\(heading), \(row.latinName)"
    }

    var body: some View {
        HStack(spacing: Flora.Spacing.sm) {
            ReferencePhotoView(url: row.photoUrl)
                .frame(width: 48, height: 48)
            VStack(alignment: .leading, spacing: 2) {
                Text(heading)
                    .font(.headline)
                    .foregroundStyle(.primary)
                if row.commonName != nil {
                    Text(row.latinName)
                        .font(.subheadline.italic())
                        .foregroundStyle(.secondary)
                }
            }
            .multilineTextAlignment(.leading)
            Spacer(minLength: 0)
            Image(systemName: "chevron.right")
                .foregroundStyle(.secondary)
        }
        .padding(Flora.Spacing.sm)
        .contentShape(Rectangle())
        .onTapGesture(perform: action)
        .accessibilityRepresentation {
            Button(label, action: action)
        }
    }
}

private struct NoMatchMessage: View {
    var body: some View {
        VStack(spacing: Flora.Spacing.xs) {
            Image(systemName: "magnifyingglass")
                .font(.title)
                .foregroundStyle(Flora.leaf)
                .frame(width: 64, height: 64)
                .background(Flora.leafContainer, in: Circle())
                .accessibilityHidden(true)
            Text("No match")
                .font(.title2.bold())
                .accessibilityAddTraits(.isHeader)
            Text("Try the Latin name or retake the photo.")
                .foregroundStyle(.secondary)
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
        .padding(.top, Flora.Spacing.lg)
    }
}
