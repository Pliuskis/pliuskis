import SwiftUI

struct PlaceOption {
    let picture: String
    let name: String
    var detail: String?
    let selected: Bool
    let action: () -> Void
}

enum PlaceShape {
    static let card = RoundedRectangle(cornerRadius: Flora.Radius.tile, style: .continuous)
    static let picture = RoundedRectangle(cornerRadius: 12, style: .continuous)
}

struct PlacePicture: View {
    let name: String

    var body: some View {
        Image(name)
            .resizable()
            .scaledToFit()
            .accessibilityHidden(true)
    }
}

struct PictureCards: View {
    let columns: Int
    let options: [PlaceOption]

    var body: some View {
        CardGrid(columns: columns, options: options) { PictureCard(option: $0) }
    }
}

struct HomeCards: View {
    let options: [PlaceOption]

    var body: some View {
        CardGrid(columns: 2, options: options) { HomeCard(option: $0) }
    }
}

private struct CardGrid<Card: View>: View {
    let columns: Int
    let options: [PlaceOption]
    @ViewBuilder let card: (PlaceOption) -> Card

    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        Grid(horizontalSpacing: Flora.Spacing.xs, verticalSpacing: Flora.Spacing.xs) {
            ForEach(Array(stride(from: 0, to: options.count, by: shownColumns)), id: \.self) { start in
                GridRow {
                    ForEach(start..<min(start + shownColumns, options.count), id: \.self) { index in
                        card(options[index])
                    }
                }
            }
        }
    }

    private var shownColumns: Int {
        typeSize >= .xxxLarge ? 1 : columns
    }
}

private struct HomeCard: View {
    let option: PlaceOption

    var body: some View {
        OptionButton(option: option) {
            VStack(spacing: Flora.Spacing.xs) {
                PictureFrame(option: option, shape: AnyShape(Circle()))
                    .frame(width: 56, height: 56)
                HStack(spacing: Flora.Spacing.xxs) {
                    Text(option.name)
                        .font(.headline)
                    if option.selected {
                        Checkmark()
                    }
                }
            }
            .padding(Flora.Spacing.md)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
    }
}

struct PlaceNote: View {
    let text: String
    let picture: String

    init(_ text: String, picture: String = "PlaceInfo") {
        self.text = text
        self.picture = picture
    }

    var body: some View {
        HStack(alignment: .top, spacing: Flora.Spacing.xs) {
            PlacePicture(name: picture)
                .foregroundStyle(Flora.onSurfaceVariant)
                .frame(width: 24, height: 24)
            OptionDetail(text: text)
            Spacer(minLength: 0)
        }
    }
}

private struct PictureCard: View {
    let option: PlaceOption

    var body: some View {
        OptionButton(option: option) {
            VStack(alignment: .leading, spacing: Flora.Spacing.xxs) {
                PictureFrame(option: option)
                    .frame(maxWidth: .infinity)
                    .frame(height: 48)
                HStack(spacing: Flora.Spacing.xxs) {
                    Text(option.name)
                        .font(.headline)
                    if option.selected {
                        Checkmark()
                    }
                }
                if let detail = option.detail {
                    OptionDetail(text: detail)
                }
                Spacer(minLength: 0)
            }
            .padding(Flora.Spacing.sm)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        }
    }
}

struct PictureRow: View {
    let option: PlaceOption

    var body: some View {
        OptionButton(option: option) {
            HStack(spacing: Flora.Spacing.md) {
                PictureFrame(option: option)
                    .frame(width: 64, height: 64)
                VStack(alignment: .leading, spacing: Flora.Spacing.xxs) {
                    Text(option.name)
                        .font(.headline)
                    if let detail = option.detail {
                        OptionDetail(text: detail)
                    }
                }
                Spacer(minLength: 0)
                if option.selected {
                    Checkmark()
                }
            }
            .padding(Flora.Spacing.sm)
        }
    }
}

struct AnswerRow: View {
    var picture: String?
    let name: String
    let selected: Bool
    let action: () -> Void

    var body: some View {
        OptionButton(option: PlaceOption(
            picture: picture ?? "",
            name: name,
            selected: selected,
            action: action
        )) {
            HStack(spacing: Flora.Spacing.xs) {
                if let picture {
                    PlacePicture(name: picture)
                        .frame(width: 24, height: 24)
                }
                Text(name)
                    .font(.headline)
                Spacer(minLength: 0)
                if selected {
                    Checkmark()
                }
            }
            .padding(.horizontal, Flora.Spacing.md)
            .padding(.vertical, Flora.Spacing.sm)
            .frame(minHeight: 48)
        }
    }
}

private struct OptionButton<Content: View>: View {
    let option: PlaceOption
    @ViewBuilder let content: () -> Content

    var body: some View {
        Button(action: option.action) {
            content()
                .multilineTextAlignment(.leading)
                .foregroundStyle(.primary)
                .background(
                    option.selected ? AnyShapeStyle(Flora.leafContainer.opacity(0.3)) : AnyShapeStyle(.clear)
                )
                .background(Flora.card)
                .clipShape(PlaceShape.card)
                .overlay {
                    PlaceShape.card.strokeBorder(
                        option.selected ? Flora.leaf : Flora.track,
                        lineWidth: option.selected ? 2 : 1
                    )
                }
                .contentShape(PlaceShape.card)
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel([option.name, option.detail].compactMap { $0 }.joined(separator: ", "))
        .accessibilityAddTraits(option.selected ? [.isButton, .isSelected] : .isButton)
        .accessibilityIdentifier("plantPlace.option.\(option.name)")
    }
}

private struct PictureFrame: View {
    let option: PlaceOption
    var shape = AnyShape(PlaceShape.picture)

    var body: some View {
        PlacePicture(name: option.picture)
            .foregroundStyle(option.selected ? Flora.onLeafContainer : Flora.onSurfaceVariant)
            .frame(maxHeight: 48)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(option.selected ? Flora.leafContainer : Flora.track.opacity(0.5))
            .clipShape(shape)
    }
}

private struct OptionDetail: View {
    let text: String

    var body: some View {
        Text(text)
            .font(.subheadline)
            .foregroundStyle(Flora.onSurfaceVariant)
    }
}

private struct Checkmark: View {
    var body: some View {
        Image(systemName: "checkmark")
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(Flora.leaf)
            .accessibilityHidden(true)
    }
}
