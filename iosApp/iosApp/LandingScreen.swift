import Shared
import SwiftUI

struct LandingLinks {
    static let termsAddress = "https://setkus.lt/pliuskis-terms/"
    static let privacyPolicyAddress = "https://setkus.lt/pliuskis-privacy-policy/"

    private let open: (URL) -> Void

    init(open: @escaping (URL) -> Void) {
        self.open = open
    }

    func openTerms() {
        openAddress(Self.termsAddress)
    }

    func openPrivacyPolicy() {
        openAddress(Self.privacyPolicyAddress)
    }

    func handle(_ url: URL) {
        switch url.absoluteString {
        case Self.termsAddress: openTerms()
        case Self.privacyPolicyAddress: openPrivacyPolicy()
        default: break
        }
    }

    private func openAddress(_ address: String) {
        if let url = URL(string: address) {
            open(url)
        }
    }
}

struct LiveLanding: View {
    static let signInViewModelKey = "signIn"

    @Environment(\.openURL) private var openURL
    @StateObject private var owner = IosViewModelStoreOwner()
    @State private var state: SignInState?

    var body: some View {
        let signIn: SignInViewModel = owner.viewModel(key: Self.signInViewModelKey) {
            SharedEntryPointKt.createSignInViewModel()
        }
        LandingScreen(
            state: state ?? signIn.state.value,
            onGoogle: { signIn.signIn(provider: .google) },
            onApple: { signIn.signIn(provider: .apple) },
            links: LandingLinks { openURL($0) }
        )
        .task {
            for await latest in signIn.state {
                state = latest
            }
        }
    }
}

struct LandingScreen: View {
    let state: SignInState
    let onGoogle: () -> Void
    let onApple: () -> Void
    let links: LandingLinks


    var body: some View {
        let busy = state is SignInStateSigningIn || state is SignInStateSignedIn
        ScrollView {
            VStack(alignment: .leading, spacing: Flora.Spacing.lg) {
                HStack(spacing: Flora.Spacing.xs) {
                    Image("PlantIcon")
                        .resizable()
                        .frame(width: 22, height: 22)
                        .accessibilityHidden(true)
                    Text("Pliuškis")
                        .font(.headline)
                }
                .foregroundStyle(Flora.leaf)
                illustration
                VStack(alignment: .leading, spacing: Flora.Spacing.xs) {
                    Text("Find out what your plant needs")
                        .font(.largeTitle.bold())
                        .accessibilityAddTraits(.isHeader)
                    Text("Take a photo of any houseplant. We'll name it and show you simple care steps.")
                        .font(.body)
                        .foregroundStyle(.secondary)
                    if state is SignInStateError {
                        signInFailedBanner
                    } else {
                        Text("Free to start. Sign in to scan your first plant.")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                }
                VStack(spacing: Flora.Spacing.sm) {
                    AppleSignInButton(isEnabled: !busy, action: onApple)
                    GoogleSignInButton(isEnabled: !busy, action: onGoogle)
                    if busy {
                        ProgressView("Signing you in…")
                            .accessibilityIdentifier("landing.progress")
                    }
                    Text(legalText)
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                        .multilineTextAlignment(.center)
                        .environment(\.openURL, OpenURLAction { url in
                            links.handle(url)
                            return .handled
                        })
                        .accessibilityIdentifier("landing.legal")
                }
            }
            .padding(.horizontal, Flora.Spacing.md)
            .padding(.vertical, Flora.Spacing.lg)
            .frame(maxWidth: 480)
            .frame(maxWidth: .infinity)
        }
        .background(Flora.canvas)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("landing.screen")
    }

    private var illustration: some View {
        RoundedRectangle(cornerRadius: Flora.Radius.healthCard, style: .continuous)
            .fill(Flora.track)
            .frame(maxWidth: .infinity, minHeight: 200, maxHeight: 320)
            .overlay {
                Image("PlantIcon")
                    .resizable()
                    .frame(width: 96, height: 96)
                    .foregroundStyle(Flora.leaf)
            }
            .accessibilityElement()
            .accessibilityLabel("A phone held over a houseplant")
    }

    private var signInFailedBanner: some View {
        Text("Couldn't sign in. Check your connection and try again.")
            .font(.subheadline)
            .foregroundStyle(.red)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, Flora.Spacing.md)
            .padding(.vertical, Flora.Spacing.sm)
            .background(Color.red.opacity(0.1), in: RoundedRectangle(cornerRadius: Flora.Radius.tile, style: .continuous))
            .accessibilityIdentifier("landing.error")
    }

    private var legalText: AttributedString {
        var text = AttributedString(String(localized: "By continuing you agree to the Terms and the Privacy Policy."))
        Self.addLink(to: &text, word: String(localized: "Terms"), address: LandingLinks.termsAddress)
        Self.addLink(to: &text, word: String(localized: "Privacy Policy"), address: LandingLinks.privacyPolicyAddress)
        return text
    }

    private static func addLink(to text: inout AttributedString, word: String, address: String) {
        if let range = text.range(of: word) {
            text[range].link = URL(string: address)
            text[range].underlineStyle = .single
        }
    }
}

enum SignInButtonStyle {
    static let height: CGFloat = 52
    static let logoSlotWidth: CGFloat = height * 31 / 44

    static let fill = Color(red: 0x13 / 255, green: 0x13 / 255, blue: 0x14 / 255)
    static let stroke = Color(red: 0x8E / 255, green: 0x91 / 255, blue: 0x8F / 255)
    static let content = Color(red: 0xE3 / 255, green: 0xE3 / 255, blue: 0xE3 / 255)
}

struct SignInButton<Logo: View>: View {
    let title: LocalizedStringKey
    let isEnabled: Bool
    let action: () -> Void
    @ViewBuilder let logo: (Color) -> Logo

    var body: some View {
        let content = SignInButtonStyle.content
        Button(action: action) {
            HStack(spacing: 0) {
                logo(content)
                    .frame(width: SignInButtonStyle.logoSlotWidth, height: SignInButtonStyle.height)
                    .accessibilityHidden(true)
                Text(title)
                    .font(.custom("GoogleSans-Medium", fixedSize: 22))
                    .foregroundStyle(content)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                    .frame(maxWidth: .infinity)
                Color.clear
                    .frame(width: SignInButtonStyle.logoSlotWidth, height: 1)
            }
            .padding(.horizontal, 16)
            .frame(maxWidth: .infinity, minHeight: SignInButtonStyle.height)
            .background(SignInButtonStyle.fill, in: Capsule())
            .overlay(Capsule().strokeBorder(SignInButtonStyle.stroke, lineWidth: 1))
            .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .opacity(isEnabled ? 1 : 0.4)
        .disabled(!isEnabled)
    }
}

struct GoogleSignInButton: View {
    let isEnabled: Bool
    let action: () -> Void

    var body: some View {
        SignInButton(title: "Sign in with Google", isEnabled: isEnabled, action: action) { _ in
            Image("GoogleG")
                .resizable()
                .frame(width: 26, height: 26)
        }
        .accessibilityIdentifier("landing.google")
    }
}

struct AppleSignInButton: View {
    let isEnabled: Bool
    let action: () -> Void

    var body: some View {
        SignInButton(title: "Sign in with Apple", isEnabled: isEnabled, action: action) { content in
            Image("AppleLogo")
                .resizable()
                .foregroundStyle(content)
                .offset(y: SignInButtonStyle.height * (22 - 20) / 44)
        }
        .accessibilityIdentifier("landing.apple")
    }
}
