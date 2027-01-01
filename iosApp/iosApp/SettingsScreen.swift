import SwiftUI

struct SettingsScreen: View {
    private static let photoTrainingLabel: LocalizedStringKey = "Use my photos to improve plant identification"

    let model: SettingsPrivacyModel

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Flora.Spacing.lg) {
                Text("Privacy")
                    .font(.title2.bold())
                    .accessibilityAddTraits(.isHeader)
                item(
                    title: "Your photos",
                    body: "Scan photos are used to name your plant and are deleted after 30 days, "
                        + "unless you choose to share them. Plants you save keep their photo on your phone. "
                        + "Photos waiting on your phone are deleted when you delete your account."
                )
                item(
                    title: "AI in Pliuškis",
                    body: "Pliuškis uses AI to name plants from your photos and to help draft care advice. "
                        + "Each care card lists its sources."
                )
                trainingChoice
                privacyPolicyRow
            }
            .padding(.horizontal, Flora.Spacing.md)
            .padding(.vertical, Flora.Spacing.lg)
            .frame(maxWidth: 480, alignment: .leading)
            .frame(maxWidth: .infinity)
        }
        .background(Flora.canvas)
        .navigationTitle("Settings")
        .navigationBarTitleDisplayMode(.inline)
        .accessibilityIdentifier("settings.screen")
        .task {
            await model.observe()
        }
    }

    private func item(title: String, body: String) -> some View {
        VStack(alignment: .leading, spacing: Flora.Spacing.xs) {
            Text(title)
                .font(.headline)
            Text(body)
                .font(.body)
                .foregroundStyle(.secondary)
                .fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var trainingChoice: some View {
        VStack(alignment: .leading, spacing: Flora.Spacing.xs) {
            HStack(alignment: .center, spacing: Flora.Spacing.md) {
                Text(Self.photoTrainingLabel)
                    .font(.headline)
                    .fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .contentShape(Rectangle())
                    .onTapGesture { model.setPhotoTraining(!model.isPhotoTrainingOn) }
                    .accessibilityHidden(true)
                Toggle(
                    Self.photoTrainingLabel,
                    isOn: Binding(
                        get: { model.isPhotoTrainingOn },
                        set: { model.setPhotoTraining($0) }
                    )
                )
                .labelsHidden()
                .tint(Flora.leaf)
                .accessibilityIdentifier("settings.photoTraining")
            }
            Text("Off unless you turn it on. When it's off, your photos are never used to train anything.")
                .font(.footnote)
                .foregroundStyle(.secondary)
                .fixedSize(horizontal: false, vertical: true)
        }
    }

    private var privacyPolicyRow: some View {
        Button(action: model.openPrivacyPolicy) {
            HStack {
                Text("Privacy Policy")
                    .font(.headline)
                Spacer()
                Image(systemName: "arrow.up.right.square")
                    .accessibilityHidden(true)
            }
            .frame(maxWidth: .infinity, minHeight: 44)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .foregroundStyle(Flora.leaf)
        .accessibilityLabel("Privacy Policy")
        .accessibilityAddTraits(.isLink)
        .accessibilityIdentifier("settings.privacyPolicy")
    }
}

struct SettingsDestination: ViewModifier {
    @Binding var isPresented: Bool
    let privacy: SettingsPrivacyModel?

    func body(content: Content) -> some View {
        content.navigationDestination(isPresented: $isPresented) {
            if let privacy {
                SettingsScreen(model: privacy)
            }
        }
    }
}
