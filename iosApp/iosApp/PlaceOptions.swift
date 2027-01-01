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

    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        Grid(horizontalSpacing: Flora.Spacing.xs, verticalSpacing: Flora.Spacing.xs) {
            ForEach(Array(stride(from: 0, to: options.count, by: shownColumns)), id: \.self) { start in
                GridRow {
                    ForEach(start..<min(start + shownColumns, options.count), id: \.self) { index in
                        PictureCard(option: options[index])
                    }
                }
            }
        }
    }

    private var shownColumns: Int {
        typeSize >= .xxxLarge ? 1 : columns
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

struct NotSureRow: View {
    let selected: Bool
    let action: () -> Void

    var body: some View {
        OptionButton(option: PlaceOption(
            picture: "PlaceNotSure",
            name: "Not sure",
            selected: selected,
            action: action
        )) {
            HStack(spacing: Flora.Spacing.xs) {
                PlacePicture(name: "PlaceNotSure")
                    .frame(width: 24, height: 24)
                Text("Not sure")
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

    var body: some View {
        PlacePicture(name: option.picture)
            .foregroundStyle(option.selected ? Flora.onLeafContainer : Flora.onSurfaceVariant)
            .frame(maxHeight: 48)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(option.selected ? Flora.leafContainer : Flora.track.opacity(0.5))
            .clipShape(PlaceShape.picture)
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
