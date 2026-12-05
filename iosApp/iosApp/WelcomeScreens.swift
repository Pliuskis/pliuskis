import SwiftUI

// The welcome and camera permission screens (PLIUS-93), with the same words as Android's `feature/welcome` strings;
// change both together. The Figma frames are "Welcome" and "Camera permission · explainer / denied".

/// The first screen of a signed-out app: what the app does, "Scan a plant", and "Sign in" for people who want their
/// devices. It asks for nothing.
struct WelcomeScreen: View {
    let onScanPlant: () -> Void
    let onSignIn: () -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Flora.Spacing.lg) {
                Label("Pliuškis", systemImage: "leaf")
                    .font(.headline)
                    .foregroundStyle(Flora.leaf)
                illustration
                VStack(alignment: .leading, spacing: Flora.Spacing.xs) {
                    Text("Find out what your plant needs")
                        .font(.largeTitle.bold())
                        .accessibilityAddTraits(.isHeader)
                    Text("Take a photo of any houseplant. We'll name it and show you simple care steps.")
                        .font(.body)
                        .foregroundStyle(.secondary)
                    Text("No account needed.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
                VStack(spacing: Flora.Spacing.xs) {
                    PrimaryActionButton(title: "Scan a plant", systemImage: "camera", action: onScanPlant)
                        .accessibilityIdentifier("welcome.scan")
                    SecondaryActionButton(title: "Sign in", action: onSignIn)
                        .accessibilityIdentifier("welcome.signIn")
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

    /// The illustration area: a plant on a soft card until the illustration artwork exists.
    private var illustration: some View {
        RoundedRectangle(cornerRadius: Flora.Radius.healthCard, style: .continuous)
            .fill(Flora.track)
            .frame(maxWidth: .infinity, minHeight: 220, maxHeight: 340)
            .aspectRatio(1, contentMode: .fit)
            .overlay {
                Image(systemName: "leaf.fill")
                    .font(.system(size: 80))
                    .foregroundStyle(Flora.leaf)
            }
            .accessibilityElement()
            .accessibilityLabel("A phone held over a houseplant")
    }
}

/// The screen before the system camera prompt: why the camera is needed and how it is used. "Allow camera" goes on to
/// the system prompt; "Choose from gallery" skips the camera.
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
                UseRow(systemImage: "leaf", text: "Photos are used only to name your plant")
                Divider()
                UseRow(systemImage: "lock", text: "We don't keep your photos unless you say so")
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

/// The screen after camera access was refused: the gallery still works, and "Open settings" leads to where the camera
/// can be turned on.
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
            Button(action: onOpenSettings) {
                Text("Open settings")
                    .font(.headline)
                    .frame(maxWidth: .infinity, minHeight: 44)
            }
            .buttonStyle(.bordered)
            .buttonBorderShape(.capsule)
            .controlSize(.large)
            .tint(Flora.leaf)
            .accessibilityIdentifier("cameraDenied.settings")
        }
    }
}

/// PLIUS-94 seam: the scan entry screen. The camera screen (PLIUS-94) and identification (PLIUS-98) replace it; until
/// then it says that scanning comes next. The words match Android's `ScanEntryScreen`.
struct ScanEntryScreen: View {
    var body: some View {
        VStack(alignment: .leading, spacing: Flora.Spacing.xs) {
            Text("Scan a plant")
                .font(.title2.bold())
                .accessibilityAddTraits(.isHeader)
            Text("Scanning comes next. Soon the camera opens here and Pliuškis names your plant.")
                .foregroundStyle(.secondary)
            Spacer()
        }
        .padding(Flora.Spacing.md)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Flora.canvas)
        .navigationBarTitleDisplayMode(.inline)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("scanEntry.screen")
    }
}

// MARK: - Parts

/// The layout of the camera screens: the content centred, scrolling when it doesn't fit, and the actions at the bottom
/// where the thumb rests. The navigation bar's Back button returns to welcome.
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

/// The camera symbol with a slash across it (SF Symbols has no crossed-out camera), like Android's `CameraOff` icon.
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

/// The main action of a screen: a full-width capsule in Leaf, with an optional leading symbol.
private struct PrimaryActionButton: View {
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

/// A quieter action under the main one: Leaf text, no background.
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
