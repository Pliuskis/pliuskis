import AuthenticationServices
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

    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let busy = state is SignInStateSigningIn || state is SignInStateSignedIn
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
                    if state is SignInStateError {
                        signInFailedBanner
                    } else {
                        Text("Free to start. Sign in to scan your first plant.")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                }
                VStack(spacing: Flora.Spacing.sm) {
                    AppleSignInButton(isEnabled: !busy, dark: colorScheme == .dark, action: onApple)
                        .frame(height: 52)
                    GoogleSignInButton(isEnabled: !busy, dark: colorScheme == .dark, action: onGoogle)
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
                Image(systemName: "leaf.fill")
                    .font(.system(size: 80))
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

struct GoogleSignInButton: View {
    let isEnabled: Bool
    let dark: Bool
    let action: () -> Void

    private static let lightFill = Color(red: 1, green: 1, blue: 1)
    private static let lightStroke = Color(red: 0x74 / 255, green: 0x77 / 255, blue: 0x75 / 255)
    private static let lightText = Color(red: 0x1F / 255, green: 0x1F / 255, blue: 0x1F / 255)
    private static let darkFill = Color(red: 0x13 / 255, green: 0x13 / 255, blue: 0x14 / 255)
    private static let darkStroke = Color(red: 0x8E / 255, green: 0x91 / 255, blue: 0x8F / 255)
    private static let darkText = Color(red: 0xE3 / 255, green: 0xE3 / 255, blue: 0xE3 / 255)

    var body: some View {
        Button(action: action) {
            HStack(spacing: 14) {
                Image("GoogleG")
                    .resizable()
                    .frame(width: 24, height: 24)
                    .accessibilityHidden(true)
                Text("Sign in with Google")
                    .font(.custom("GoogleSans-Medium", fixedSize: 18))
                    .foregroundStyle(dark ? Self.darkText : Self.lightText)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            .padding(.horizontal, 19)
            .frame(maxWidth: .infinity, minHeight: 52)
            .background(dark ? Self.darkFill : Self.lightFill, in: Capsule())
            .overlay(Capsule().strokeBorder(dark ? Self.darkStroke : Self.lightStroke, lineWidth: 1))
            .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .opacity(isEnabled ? 1 : 0.4)
        .disabled(!isEnabled)
        .accessibilityIdentifier("landing.google")
    }
}

struct AppleSignInButton: View {
    let isEnabled: Bool
    let dark: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            AppleIDButtonArtwork(dark: dark)
                .id(dark)
                .opacity(isEnabled ? 1 : 0.4)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(!isEnabled)
        .accessibilityLabel("Sign in with Apple")
        .accessibilityIdentifier("landing.apple")
    }
}

private struct AppleIDButtonArtwork: UIViewRepresentable {
    let dark: Bool

    func makeUIView(context: Context) -> ASAuthorizationAppleIDButton {
        let button = ASAuthorizationAppleIDButton(type: .signIn, style: dark ? .white : .black)
        button.cornerRadius = 26
        button.isUserInteractionEnabled = false
        button.isAccessibilityElement = false
        button.accessibilityElementsHidden = true
        return button
    }

    func updateUIView(_ button: ASAuthorizationAppleIDButton, context: Context) {}
}
