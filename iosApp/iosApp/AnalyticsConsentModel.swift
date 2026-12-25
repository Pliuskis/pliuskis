import Observation
import Shared
import SwiftUI

@Observable
final class AnalyticsConsentModel {
    private(set) var answer: DomainConsentAnswer
    private let consent: AnalyticsConsentSetting

    init(consent: AnalyticsConsentSetting) {
        self.consent = consent
        answer = consent.answer.value
    }

    var label: String {
        switch answer {
        case .unknown: "UNKNOWN"
        case .granted: "GRANTED"
        case .denied: "DENIED"
        }
    }

    var isShared: Bool {
        answer == .granted
    }

    func set(_ newAnswer: DomainConsentAnswer) {
        consent.set(answer: newAnswer)
        answer = newAnswer
    }

    func observe() async {
        for await latest in consent.answer {
            answer = latest
        }
    }
}

extension View {
    func analyticsConsentAlert(_ model: AnalyticsConsentModel?) -> some View {
        modifier(AnalyticsConsentAlert(model: model))
    }
}

private struct AnalyticsConsentAlert: ViewModifier {
    let model: AnalyticsConsentModel?

    func body(content: Content) -> some View {
        let asking = Binding(get: { model?.answer == .unknown }, set: { _ in })
        content
            .alert("Help improve Pliuškis?", isPresented: asking) {
                Button("Allow") { model?.set(.granted) }
                Button("Don't allow") { model?.set(.denied) }
            } message: {
                Text(
                    "Share anonymous usage data, like how many scans find a plant. "
                        + "Never your photos, name, email or location. You can change this any time in the account menu."
                )
            }
            .task {
                await model?.observe()
            }
    }
}
