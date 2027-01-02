import Shared
import SwiftUI

extension EnvironmentValues {
    @Entry var savePlantFactory: (CareCardTarget, KotlinByteArray?) -> SavePlantViewModel = {
        SharedEntryPointKt.createSavePlantViewModel(target: $0, photo: $1)
    }
}

struct SavePlantSheet: View {
    let target: CareCardTarget
    let photo: KotlinByteArray?
    let onSaved: (_ plantId: String, _ name: String) -> Void

    @Environment(\.savePlantFactory) private var factory
    @Environment(\.careCardAnnounce) private var announce
    @StateObject private var owner = IosViewModelStoreOwner()
    @State private var state: SavePlantState?
    @State private var image: UIImage?
    @State private var contentHeight: CGFloat = 520

    var body: some View {
        let shown = state ?? viewModel.state.value
        SavePlantForm(
            plantName: target.commonName ?? target.latinName,
            hasPhoto: viewModel.photo != nil,
            image: image,
            state: shown,
            viewModel: viewModel,
            onHeight: { contentHeight = $0 }
        )
        .interactiveDismissDisabled(shown.saving)
        .presentationDetents([.height(contentHeight)])
        .presentationDragIndicator(.visible)
        .tint(Flora.leaf)
        .task {
            image = await PlantPhoto.image(viewModel.photo, maxPixels: 512)
        }
        .task {
            for await latest in viewModel.state {
                let previous = state
                state = latest
                if latest.failed && previous?.failed != true {
                    announce(SavePlantForm.failure)
                }
                if let name = latest.savedName, let plantId = latest.savedPlantId, previous?.savedName == nil {
                    onSaved(plantId, name)
                }
            }
        }
    }

    private var viewModel: SavePlantViewModel {
        owner.viewModel(key: "savePlant") { factory(target, photo) }
    }
}

private struct SavePlantForm: View {
    static let failure = "Couldn't save your plant. Check that your phone has free space and try again."

    private enum Field {
        case nickname
        case room
    }

    let plantName: String
    let hasPhoto: Bool
    let image: UIImage?
    let state: SavePlantState
    let viewModel: SavePlantViewModel
    let onHeight: (CGFloat) -> Void

    @State private var nickname = ""
    @State private var roomName = ""
    @FocusState private var focus: Field?
    @AccessibilityFocusState private var addRoomFocused: Bool

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Flora.Spacing.md) {
                Text("Save to My plants")
                    .font(.title2.bold())
                    .accessibilityAddTraits(.isHeader)
                    .accessibilityIdentifier("savePlant.title")
                header
                nicknameField
                rooms
                if state.newRoom != nil {
                    roomField
                }
                if state.failed {
                    Text(Self.failure)
                        .font(.subheadline)
                        .foregroundStyle(.red)
                        .accessibilityIdentifier("savePlant.failed")
                }
                PrimaryActionButton(title: state.saving ? "Saving…" : "Save") {
                    focus = nil
                    viewModel.save()
                }
                .disabled(state.saving)
                .accessibilityIdentifier("savePlant.save")
            }
            .padding(.horizontal, Flora.Spacing.md)
            .padding(.top, Flora.Spacing.lg)
            .padding(.bottom, Flora.Spacing.lg)
            .frame(maxWidth: .infinity, alignment: .leading)
            .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { onHeight($0) }
        }
        .scrollDismissesKeyboard(.interactively)
        .scrollBounceBehavior(.basedOnSize)
        .background(Flora.card)
    }

    private var header: some View {
        HStack(spacing: Flora.Spacing.sm) {
            PlantPhotoFrame(image: image, iconSize: 32)
                .frame(width: 72, height: 72)
                .clipShape(ChipShape.shape)
            VStack(alignment: .leading, spacing: Flora.Spacing.xxs) {
                Text(plantName)
                    .font(.headline)
                Text(hasPhoto ? "Uses the photo from your scan" : "No photo for this plant")
                    .font(.subheadline)
                    .foregroundStyle(Flora.onSurfaceVariant)
            }
            Spacer(minLength: 0)
        }
    }

    private var nicknameField: some View {
        VStack(alignment: .leading, spacing: Flora.Spacing.xs) {
            Text("Nickname (optional)")
                .font(.subheadline.weight(.semibold))
                .accessibilityHidden(true)
            TextField("Nickname (optional)", text: $nickname, prompt: Text(plantName))
                .textInputAutocapitalization(.words)
                .submitLabel(.done)
                .focused($focus, equals: .nickname)
                .savePlantField()
                .accessibilityIdentifier("savePlant.nickname")
                .onChange(of: nickname) { _, typed in
                    viewModel.setNickname(text: typed)
                    keep(viewModel.state.value.nickname, in: $nickname)
                }
            Text("Leave it empty to call it \(plantName).")
                .font(.subheadline)
                .foregroundStyle(Flora.onSurfaceVariant)
        }
    }

    private var rooms: some View {
        VStack(alignment: .leading, spacing: Flora.Spacing.xs) {
            Text("Room")
                .font(.subheadline.weight(.semibold))
            FlowLayout(spacing: Flora.Spacing.xs) {
                ForEach(state.rooms, id: \.self) { room in
                    RoomChip(room: room, selected: room == state.room) {
                        viewModel.toggleRoom(room: room)
                    }
                }
                AddRoomChip {
                    roomName = viewModel.state.value.newRoom ?? ""
                    viewModel.openNewRoom()
                    focus = .room
                }
                .accessibilityFocused($addRoomFocused)
            }
        }
    }

    private var roomField: some View {
        VStack(alignment: .leading, spacing: Flora.Spacing.xs) {
            Text("Room name")
                .font(.subheadline.weight(.semibold))
                .accessibilityHidden(true)
            HStack(spacing: Flora.Spacing.xs) {
                TextField("Room name", text: $roomName, prompt: Text(verbatim: ""))
                    .textInputAutocapitalization(.sentences)
                    .submitLabel(.done)
                    .focused($focus, equals: .room)
                    .savePlantField()
                    .accessibilityIdentifier("savePlant.roomName")
                    .onSubmit(addRoom)
                    .onChange(of: roomName) { _, typed in
                        if viewModel.state.value.newRoom != nil {
                            viewModel.setNewRoom(text: typed)
                            keep(viewModel.state.value.newRoom ?? "", in: $roomName)
                        }
                    }
                    .onAppear { focus = .room }
                Button("Add", action: addRoom)
                    .buttonStyle(.bordered)
                    .buttonBorderShape(.capsule)
                    .controlSize(.large)
                    .accessibilityIdentifier("savePlant.addRoomName")
            }
        }
    }

    private func addRoom() {
        focus = nil
        viewModel.addRoom()
        roomName = ""
        addRoomFocused = true
    }

    private func keep(_ stored: String, in text: Binding<String>) {
        if text.wrappedValue != stored {
            text.wrappedValue = stored
        }
    }
}

private struct RoomChip: View {
    let room: String
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: Flora.Spacing.xxs) {
                if selected {
                    Image(systemName: "checkmark")
                        .font(.subheadline.weight(.semibold))
                        .accessibilityHidden(true)
                }
                Text(room)
                    .fontWeight(selected ? .semibold : nil)
                    .multilineTextAlignment(.leading)
            }
            .foregroundStyle(selected ? Flora.onLeafContainer : .primary)
            .padding(.horizontal, Flora.Spacing.md)
            .padding(.vertical, Flora.Spacing.xs)
            .frame(minHeight: 44)
            .background(selected ? Flora.leafContainer : Flora.card, in: ChipShape.shape)
            .overlay {
                ChipShape.shape.strokeBorder(selected ? Flora.leaf : ChipShape.outline)
            }
            .contentShape(ChipShape.shape)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
        .accessibilityIdentifier("savePlant.room.\(room)")
    }
}

private struct AddRoomChip: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: Flora.Spacing.xxs) {
                Image(systemName: "plus")
                    .accessibilityHidden(true)
                Text("Add room")
            }
            .fontWeight(.semibold)
            .foregroundStyle(Flora.leaf)
            .padding(.horizontal, Flora.Spacing.sm)
            .padding(.vertical, Flora.Spacing.xs)
            .frame(minHeight: 44)
            .overlay {
                ChipShape.shape.strokeBorder(ChipShape.outline, style: StrokeStyle(lineWidth: 1, dash: [4, 3]))
            }
            .contentShape(ChipShape.shape)
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("savePlant.addRoom")
    }
}

private enum ChipShape {
    static let shape = RoundedRectangle(cornerRadius: 12, style: .continuous)
    static let outline = Flora.onSurfaceVariant.opacity(0.7)
}

private struct FlowLayout: Layout {
    let spacing: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout Void) -> CGSize {
        let width = proposal.width ?? .infinity
        let placed = frames(width: width, subviews: subviews)
        let used = placed.map(\.maxX).max() ?? 0
        return CGSize(width: width.isFinite ? width : used, height: placed.map(\.maxY).max() ?? 0)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout Void) {
        for (subview, frame) in zip(subviews, frames(width: bounds.width, subviews: subviews)) {
            subview.place(
                at: CGPoint(x: bounds.minX + frame.minX, y: bounds.minY + frame.minY),
                proposal: ProposedViewSize(frame.size)
            )
        }
    }

    private func frames(width: CGFloat, subviews: Subviews) -> [CGRect] {
        var origin = CGPoint.zero
        var rowHeight: CGFloat = 0
        return subviews.map { subview in
            let ideal = subview.sizeThatFits(.unspecified)
            let size = ideal.width > width ? subview.sizeThatFits(ProposedViewSize(width: width, height: nil)) : ideal
            if origin.x > 0, origin.x + size.width > width {
                origin = CGPoint(x: 0, y: origin.y + rowHeight + spacing)
                rowHeight = 0
            }
            let frame = CGRect(origin: origin, size: size)
            origin.x += size.width + spacing
            rowHeight = max(rowHeight, size.height)
            return frame
        }
    }
}

private extension View {
    func savePlantField() -> some View {
        padding(.horizontal, Flora.Spacing.md)
            .frame(minHeight: 48)
            .background(Flora.card, in: ChipShape.shape)
            .overlay { ChipShape.shape.strokeBorder(ChipShape.outline) }
    }
}

extension ScanState {
    var firstPhoto: KotlinByteArray? {
        switch onEnum(of: self) {
        case .identified(let result): result.userPhoto
        case .lowConfidence(let result): result.userPhoto
        case .noPlantFound(let result): result.userPhoto
        default: nil
        }
    }
}
