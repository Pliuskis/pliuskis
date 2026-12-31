import SwiftUI

struct WelcomeScreen: View {
    let account: AccountActions?
    var onSettings: (() -> Void)?
    let onScanPlant: () -> Void
    var onMyPlants: (() -> Void)?

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Flora.Spacing.lg) {
                HStack {
                    HStack(spacing: Flora.Spacing.xs) {
                        Image("PlantIcon")
                            .resizable()
                            .frame(width: 22, height: 22)
                            .accessibilityHidden(true)
                        Text("Pliuškis")
                            .font(.headline)
                    }
                    .foregroundStyle(Flora.leaf)
                    Spacer()
                    if let account {
                        AccountMenu(actions: account, onSettings: onSettings)
                            .labelStyle(.iconOnly)
                            .font(.title2)
                            .tint(Flora.leaf)
                    }
                }
                illustration
                VStack(alignment: .leading, spacing: Flora.Spacing.xs) {
                    Text("Find out what your plant needs")
                        .font(.largeTitle.bold())
                        .accessibilityAddTraits(.isHeader)
                    Text("Take a photo of any houseplant. We'll name it and show you simple care steps.")
                        .font(.body)
                        .foregroundStyle(.secondary)
                }
                PrimaryActionButton(title: "Scan a plant", systemImage: "camera", action: onScanPlant)
                    .accessibilityIdentifier("welcome.scan")
                PrivacyLine(font: .footnote)
                    .accessibilityIdentifier("welcome.privacy")
                if let onMyPlants {
                    BorderedActionButton(title: "My plants", action: onMyPlants)
                        .accessibilityIdentifier("welcome.myPlants")
                }
            }
            .padding(.horizontal, Flora.Spacing.md)
            .padding(.vertical, Flora.Spacing.lg)
            .frame(maxWidth: 480)
            .frame(maxWidth: .infinity)
        }
        .background(Flora.canvas)
        .toolbar(.hidden, for: .navigationBar)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("welcome.screen")
    }

    private var illustration: some View {
        RoundedRectangle(cornerRadius: Flora.Radius.healthCard, style: .continuous)
            .fill(Flora.track)
            .frame(maxWidth: .infinity, minHeight: 220, maxHeight: onMyPlants == nil ? 340 : 230)
            .aspectRatio(1, contentMode: .fit)
            .overlay {
                Image("PlantIcon")
                    .resizable()
                    .frame(width: 96, height: 96)
                    .foregroundStyle(Flora.leaf)
            }
            .accessibilityElement()
            .accessibilityLabel("A phone held over a houseplant")
    }
}

struct PrivacyLine: View {
    let font: Font

    @Environment(\.openURL) private var openURL

    var body: some View {
        Text(line)
            .font(font)
            .foregroundStyle(.secondary)
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: .leading)
            .environment(\.openURL, OpenURLAction { url in
                LandingLinks { openURL($0) }.handle(url)
                return .handled
            })
    }

    private var line: AttributedString {
        let word = String(localized: "Privacy Policy")
        var text = AttributedString(
            String(localized: "We use your photo to name your plant and delete it after 30 days, unless you choose to share it. Plants you save keep their photo on your phone.")
                + " " + word
        )
        if let range = text.range(of: word, options: .backwards) {
            text[range].link = URL(string: LandingLinks.privacyPolicyAddress)
            text[range].underlineStyle = .single
        }
        return text
    }
}

struct CameraExplainerScreen: View {
    let onAllowCamera: () -> Void
    let onChooseFromGallery: () -> Void

    var body: some View {
        CameraStepLayout(identifier: "cameraExplainer.screen") {
            IconBadge(background: Flora.leafContainer, foreground: Flora.onLeafContainer) {
                Image(systemName: "camera")
            }
            StepText(
                title: "Allow the camera to scan your plant",
                message: "Next, your phone will ask for camera access. This is how we use it:"
            )
            VStack(alignment: .leading, spacing: 0) {
                UseRow(systemImage: "camera", text: "Only while you scan")
                Divider()
                HStack(spacing: Flora.Spacing.md) {
                    Image(systemName: "lock")
                        .foregroundStyle(Flora.leaf)
                        .frame(width: 24)
                        .accessibilityHidden(true)
                    PrivacyLine(font: .body)
                        .accessibilityIdentifier("cameraExplainer.privacy")
                    Spacer(minLength: 0)
                }
                .padding(.vertical, Flora.Spacing.sm)
            }
            .padding(.horizontal, Flora.Spacing.md)
            .background(Flora.card, in: RoundedRectangle(cornerRadius: Flora.Radius.tile, style: .continuous))
        } actions: {
            PrimaryActionButton(title: "Allow camera", action: onAllowCamera)
                .accessibilityIdentifier("cameraExplainer.allow")
            SecondaryActionButton(title: "Choose from gallery", action: onChooseFromGallery)
                .accessibilityIdentifier("cameraExplainer.gallery")
        }
    }
}

struct CameraDeniedScreen: View {
    let onChooseFromGallery: () -> Void
    let onOpenSettings: () -> Void

    var body: some View {
        CameraStepLayout(identifier: "cameraDenied.screen") {
            IconBadge(background: Flora.track, foreground: .secondary) {
                CameraOffIcon()
            }
            StepText(
                title: "Camera access is off",
                message: "You can still pick a photo of your plant from your gallery. Or turn the camera on in Settings."
            )
        } actions: {
            PrimaryActionButton(title: "Choose from gallery", systemImage: "photo", action: onChooseFromGallery)
                .accessibilityIdentifier("cameraDenied.gallery")
            BorderedActionButton(title: "Open settings", action: onOpenSettings)
                .accessibilityIdentifier("cameraDenied.settings")
        }
    }
}

private struct CameraStepLayout<Content: View, Actions: View>: View {
    let identifier: String
    @ViewBuilder let content: () -> Content
    @ViewBuilder let actions: () -> Actions

    var body: some View {
        ScrollView {
            VStack(spacing: Flora.Spacing.lg) {
                content()
            }
            .padding(.horizontal, Flora.Spacing.md)
            .padding(.vertical, Flora.Spacing.lg)
            .frame(maxWidth: 480)
            .frame(maxWidth: .infinity)
        }
        .defaultScrollAnchor(.center)
        .safeAreaInset(edge: .bottom) {
            VStack(spacing: Flora.Spacing.xs) {
                actions()
            }
            .padding(.horizontal, Flora.Spacing.md)
            .padding(.bottom, Flora.Spacing.xs)
            .frame(maxWidth: 480)
        }
        .background(Flora.canvas)
        .navigationBarTitleDisplayMode(.inline)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier(identifier)
    }
}

private struct IconBadge<Icon: View>: View {
    let background: Color
    let foreground: Color
    @ViewBuilder let icon: () -> Icon

    var body: some View {
        icon()
            .font(.system(size: 36, weight: .regular))
            .foregroundStyle(foreground)
            .frame(width: 92, height: 92)
            .background(background, in: Circle())
            .accessibilityHidden(true)
    }
}

private struct CameraOffIcon: View {
    var body: some View {
        Image(systemName: "camera")
            .overlay {
                GeometryReader { proxy in
                    Path { path in
                        path.move(to: CGPoint(x: proxy.size.width * 0.12, y: proxy.size.height * 0.05))
                        path.addLine(to: CGPoint(x: proxy.size.width * 0.88, y: proxy.size.height * 0.95))
                    }
                    .stroke(style: StrokeStyle(lineWidth: 3, lineCap: .round))
                }
            }
    }
}

private struct StepText: View {
    let title: LocalizedStringKey
    let message: LocalizedStringKey

    var body: some View {
        VStack(spacing: Flora.Spacing.xs) {
            Text(title)
                .font(.title2.bold())
                .accessibilityAddTraits(.isHeader)
            Text(message)
                .font(.body)
                .foregroundStyle(.secondary)
        }
        .multilineTextAlignment(.center)
    }
}

private struct UseRow: View {
    let systemImage: String
    let text: LocalizedStringKey

    var body: some View {
        HStack(spacing: Flora.Spacing.md) {
            Image(systemName: systemImage)
                .foregroundStyle(Flora.leaf)
                .frame(width: 24)
                .accessibilityHidden(true)
            Text(text)
            Spacer(minLength: 0)
        }
        .padding(.vertical, Flora.Spacing.sm)
    }
}

struct PrimaryActionButton: View {
    let title: LocalizedStringKey
    var systemImage: String?
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: Flora.Spacing.xs) {
                if let systemImage {
                    Image(systemName: systemImage)
                        .accessibilityHidden(true)
                }
                Text(title)
            }
            .font(.headline)
            .frame(maxWidth: .infinity, minHeight: 44)
        }
        .controlSize(.large)
        .floraProminentButton(tint: Flora.leaf)
    }
}

private struct BorderedActionButton: View {
    let title: LocalizedStringKey
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.headline)
                .frame(maxWidth: .infinity, minHeight: 44)
        }
        .buttonStyle(.bordered)
        .buttonBorderShape(.capsule)
        .controlSize(.large)
        .tint(Flora.leaf)
    }
}

private struct SecondaryActionButton: View {
    let title: LocalizedStringKey
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.subheadline.weight(.semibold))
                .frame(maxWidth: .infinity, minHeight: 44)
        }
        .buttonStyle(.borderless)
        .tint(Flora.leaf)
    }
}
