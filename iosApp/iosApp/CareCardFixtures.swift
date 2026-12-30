#if DEBUG
import Shared
import SwiftUI

enum CareCardFixtures {
    static func named(_ name: String) -> (target: CareCardTarget, card: DomainCareCard) {
        switch name {
        case "mini":
            (
                target("Mini monstera", "Rhaphidophora tetrasperma"),
                card("Rhaphidophora tetrasperma", safety: unknownSafety)
            )
        case "calathea":
            (
                target("Round-leaf calathea", "Calathea orbifolia"),
                card(
                    "Goeppertia",
                    advice: .genus,
                    safety: safety(.safe, .safe, .unknown, scope: .genus),
                    water: DomainWaterAdvice(text: waterText, checkDepthCm: nil, days: nil),
                    ease: nil
                )
            )
        case "spider":
            (
                target("Spider plant", "Chlorophytum comosum"),
                card("Chlorophytum comosum", safety: safety(.safe, .safe, .safe))
            )
        case "hydrangea":
            (
                target("Hydrangea", "Hydrangea macrophylla", basicCareOnly: true),
                card(
                    "Hydrangea macrophylla",
                    advice: .general,
                    safety: unknownSafety,
                    whatItIs: nil,
                    water: nil,
                    placement: nil,
                    ease: nil,
                    draftedByAi: false,
                    sources: []
                )
            )
        case "long":
            (
                target("Split-leaf philodendron", "Thaumatophyllum bipinnatifidum"),
                card("Thaumatophyllum bipinnatifidum", safety: safety(.toxic, .toxic, .toxic))
            )
        case "monsteraHalfShade":
            (
                target("Monstera", "Monstera deliciosa"),
                card("Monstera deliciosa", safety: monsteraSafety, placement: "Half shade.")
            )
        case "pothos":
            (
                target("Pothos", "Epipremnum aureum"),
                card("Epipremnum aureum", safety: monsteraSafety)
            )
        case "monsteraNoPlacement":
            (
                target("Monstera", "Monstera deliciosa"),
                card("Monstera deliciosa", safety: monsteraSafety, placement: nil)
            )
        case "noCommonName":
            (target(nil, "Monstera deliciosa"), card("Monstera deliciosa", safety: monsteraSafety))
        case "plainSources":
            monstera(draftedByAi: false)
        case "noSourcesAI":
            monstera(sources: [])
        case "noSourcesPlain":
            monstera(draftedByAi: false, sources: [])
        case "noSourcesGenus":
            monstera(advice: .genus, draftedByAi: false, sources: [])
        case "noSourcesGeneral":
            monstera(advice: .general, draftedByAi: false, sources: [])
        case "blankSources":
            monstera(sources: [source("", "", "https://example.invalid/empty")])
        case "oddSources":
            monstera(sources: [
                source("", "Only Publisher", "https://example.invalid/publisher"),
                source("Blank link", "Example Trust", ""),
                source("File link", "Example Society", "ftp://example.invalid/file"),
                source("", "", "https://example.invalid/empty"),
            ])
        case "longSources":
            monstera(sources: [
                source(
                    "A long guide to the care of climbing plants with split leaves",
                    "Example Botanical Garden and Extension Service",
                    "https://example.invalid/long"
                ),
            ])
        case "allSourced":
            monstera(detail: sourcedDetail, deep: sourcedDeep)
        case "allGeneral":
            monstera()
        default:
            monstera()
        }
    }

    private static func monstera(
        advice: DomainCareAdvice = .species,
        draftedByAi: Bool = true,
        sources: [DomainCareSource] = sources,
        detail: DomainCareDetail = noDetail,
        deep: DomainCareDeep = noDeep
    ) -> (target: CareCardTarget, card: DomainCareCard) {
        (
            target("Monstera", "Monstera deliciosa"),
            card(
                "Monstera deliciosa",
                advice: advice,
                safety: monsteraSafety,
                draftedByAi: draftedByAi,
                sources: sources,
                detail: detail,
                deep: deep
            )
        )
    }

    private static let noDetail = DomainCareDetail(humidity: nil, temperature: nil, feeding: nil, repotting: nil, soil: nil)

    private static let noDeep = DomainCareDeep(seasons: nil, symptoms: nil, propagation: nil, size: nil)

    private static let sourcedDetail = DomainCareDetail(
        humidity: "Likes humid air. Mist the leaves weekly.",
        temperature: "Keep it between 18 and 27 degrees. Avoid cold draughts.",
        feeding: "Feed once a month in spring and summer. Use half strength.",
        repotting: "Repot every two years. Choose a pot one size bigger.",
        soil: "Use a loose, airy mix. Add bark for drainage."
    )

    private static let sourcedDeep = DomainCareDeep(
        seasons: "Growth slows in winter. Water less then.",
        symptoms: [
            DomainPlantSymptom(symptom: "Yellow leaves", fix: "Water less."),
            DomainPlantSymptom(symptom: "Brown tips", fix: "Raise the humidity."),
            DomainPlantSymptom(symptom: "Drooping", fix: "Check the roots."),
        ],
        propagation: "Take a stem cutting with one node. Root it in water.",
        size: "Prune in spring. Trim just above a leaf."
    )

    private static func source(_ title: String, _ publisher: String, _ url: String) -> DomainCareSource {
        DomainCareSource(title: title, publisher: publisher, url: url)
    }

    private static let waterText = "Water when the top 3 cm of soil is dry."

    private static let monsteraSafety = safety(.toxic, .toxic, .unknown)

    private static let unknownSafety = safety(.unknown, .unknown, .unknown, scope: .none)

    private static let water = DomainWaterAdvice(
        text: waterText,
        checkDepthCm: KotlinInt(int: 3),
        days: DomainWaterDays(
            summer: DomainDayRange(min: 7, max: 10),
            winter: DomainDayRange(min: 14, max: 21)
        )
    )

    private static let ease = DomainEaseAdvice(level: .easy, text: "Forgives a missed watering.")

    private static let sources = [
        DomainCareSource(
            title: "Monstera deliciosa",
            publisher: "Example Garden",
            url: "https://example.invalid/monstera"
        ),
        DomainCareSource(
            title: "Split leaves",
            publisher: "Example Extension",
            url: "https://example.invalid/leaves"
        ),
    ]

    private static func target(_ commonName: String?, _ latinName: String, basicCareOnly: Bool = false)
        -> CareCardTarget {
        CareCardTarget(
            speciesId: latinName.lowercased().replacingOccurrences(of: " ", with: "-"),
            commonName: commonName,
            latinName: latinName,
            basicCareOnly: basicCareOnly
        )
    }

    private static func safety(
        _ cats: DomainSafetyLevel,
        _ dogs: DomainSafetyLevel,
        _ children: DomainSafetyLevel,
        scope: DomainSafetyScope = .species
    ) -> DomainCareSafety {
        DomainCareSafety(
            cats: cats,
            dogs: dogs,
            children: children,
            appliesTo: scope,
            source: scope == .none ? nil : DomainSafetySource(
                title: "Monstera",
                publisher: "NC State Extension",
                url: "https://example.invalid/safety",
                importedOn: "2026-01-01"
            )
        )
    }

    private static func card(
        _ latinName: String,
        advice: DomainCareAdvice = .species,
        safety: DomainCareSafety,
        whatItIs: String? = "A climbing plant with split leaves.",
        water: DomainWaterAdvice? = water,
        placement: String? = "Bright light, no midday sun.",
        ease: DomainEaseAdvice? = ease,
        draftedByAi: Bool = true,
        sources: [DomainCareSource] = sources,
        detail: DomainCareDetail = noDetail,
        deep: DomainCareDeep = noDeep
    ) -> DomainCareCard {
        DomainCareCard(
            speciesId: latinName.lowercased().replacingOccurrences(of: " ", with: "-"),
            version: "1",
            advice: advice,
            cardId: nil,
            latinName: latinName,
            draftedByAi: draftedByAi,
            commonNames: [],
            safety: safety,
            glance: DomainCareGlance(whatItIs: whatItIs, water: water, placement: placement, ease: ease),
            detail: detail,
            deep: deep,
            sources: sources
        )
    }
}

@MainActor
final class UITestCareCards: ObservableObject {
    @Published private(set) var requested: [String] = []
    @Published private(set) var lastFeedback = ""
    @Published private(set) var feedbackCount = 0

    let script = UserDefaults.standard.string(forKey: "careCardScript")

    private var cards: ScriptedCareCards?

    func createViewModel(_ target: CareCardTarget) -> CareCardViewModel {
        scripted.createViewModel(target: target)
    }

    func answer(monstera: String) {
        scripted.answer(cards: [monstera, "mini", "hydrangea", "long", "pothos"].map { CareCardFixtures.named($0).card })
    }

    func goOnline() {
        scripted.goOnline()
    }

    private func observeFeedback(of created: ScriptedCareCards) {
        if UserDefaults.standard.string(forKey: "careCardFeedback") == "answered" {
            created.markAnswered(card: CareCardFixtures.named("monstera").card, section: .water)
        }
        Task { [weak self] in
            for await latest in created.lastFeedback {
                self?.lastFeedback = latest
            }
        }
        Task { [weak self] in
            for await latest in created.feedbackCount {
                self?.feedbackCount = latest.intValue
            }
        }
    }

    private var scripted: ScriptedCareCards {
        if let cards { return cards }
        let created = ScriptedCareCards(online: script != "offline") { [weak self] speciesId in
            Task { @MainActor in self?.requested.append(speciesId) }
        }
        cards = created
        observeFeedback(of: created)
        switch script {
        case "kept": created.keep(card: CareCardFixtures.named("monstera").card)
        case "failing": created.fail()
        default: answer(monstera: "monstera")
        }
        return created
    }
}

struct UITestCareCardControls: View {
    @ObservedObject var cards: UITestCareCards

    var body: some View {
        if cards.script != nil {
            HStack {
                Button("Answer") { cards.answer(monstera: "monstera") }
                    .accessibilityIdentifier("uiTestScenario.answerCareCard")
                Button("Half shade") { cards.answer(monstera: "monsteraHalfShade") }
                    .accessibilityIdentifier("uiTestScenario.answerHalfShade")
                Button("Online") { cards.goOnline() }
                    .accessibilityIdentifier("uiTestScenario.goOnline")
                Spacer()
            }
        }
    }
}

struct UITestCareCardScenarioView: View {
    private static let checkedAtMillis: Int64 = 1_797_681_600_000

    @State private var retries = 0
    @State private var opened: [String] = []
    @State private var path = [1]
    @EnvironmentObject private var careCards: UITestCareCards

    private var feedbackMode: String? {
        UserDefaults.standard.string(forKey: "careCardFeedback")
    }

    private var isLive: Bool {
        feedbackMode == "live" || feedbackMode == "answered"
    }

    @ViewBuilder
    private func cardScreen(_ fixture: (target: CareCardTarget, card: DomainCareCard)) -> some View {
        if isLive {
            CareCardRouteScreen(target: fixture.target, onPlantSaved: { _ in })
        } else {
            CareCardScreen(
                target: fixture.target,
                state: state(fixture.card),
                feedback: feedbackMode == "asking" ? askingAll : [:],
                onRetry: { retries += 1 }
            )
        }
    }

    private var askingAll: [DomainCareSection: CareFeedbackStep] {
        [.whatItIs: .asking, .water: .asking, .placement: .asking, .ease: .asking]
    }

    var body: some View {
        let fixture = CareCardFixtures.named(UserDefaults.standard.string(forKey: "careCardFixture") ?? "")
        let screen = cardScreen(fixture)
        .environment(\.careCardNow, { Date(timeIntervalSince1970: TimeInterval(Self.checkedAtMillis) / 1000) })
        .environment(\.timeZone, .gmt)
        .environment(\.openURL, OpenURLAction { url in
            opened.append(url.absoluteString)
            return .handled
        })
        Group {
            if let area {
                screen
                    .frame(width: area.width, height: area.height)
                    .clipped()
                    .accessibilityElement(children: .contain)
                    .accessibilityIdentifier("uiTestScenario.careCardArea")
                    .padding(.top, 1)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            } else if UserDefaults.standard.bool(forKey: "careCardBar") {
                NavigationStack(path: $path) {
                    Color.clear
                        .navigationDestination(for: Int.self) { _ in screen }
                }
            } else {
                screen
            }
        }
        .overlay(alignment: .bottomTrailing) {
            VStack(spacing: 0) {
                if retries > 0 {
                    probe("uiTestScenario.careCardRetries", "\(retries)")
                }
                if !opened.isEmpty {
                    probe("uiTestScenario.careCardOpened", opened.joined(separator: "\n"))
                }
                if isLive {
                    probe("uiTestScenario.lastFeedback", careCards.lastFeedback)
                    probe("uiTestScenario.feedbackCount", "\(careCards.feedbackCount)")
                }
            }
            .allowsHitTesting(false)
        }
        .onAppear {
            for case let scene as UIWindowScene in UIApplication.shared.connectedScenes {
                scene.windows.forEach { $0.overrideUserInterfaceStyle = appearance }
            }
        }
    }

    private func probe(_ identifier: String, _ label: String) -> some View {
        Color.clear
            .frame(width: 1, height: 1)
            .accessibilityElement()
            .accessibilityLabel(label)
            .accessibilityIdentifier(identifier)
    }

    private func state(_ card: DomainCareCard) -> CareCardState {
        switch UserDefaults.standard.string(forKey: "careCardState") {
        case "loading": CareCardStateLoading.shared
        case "errorOffline": CareCardStateError(reason: .offline)
        case "errorFailed": CareCardStateError(reason: .failed)
        default: CareCardStateContent(card: card, freshness: freshness, checkedAtMillis: Self.checkedAtMillis)
        }
    }

    private var freshness: CardFreshness {
        switch UserDefaults.standard.string(forKey: "careCardFreshness") {
        case "checking": .checking
        case "offline": .offline
        case "notChecked": .notChecked
        default: .current
        }
    }

    private var appearance: UIUserInterfaceStyle {
        switch UserDefaults.standard.string(forKey: "careCardAppearance") {
        case "light": .light
        case "dark": .dark
        default: .unspecified
        }
    }

    private var area: CGSize? {
        let parts = UserDefaults.standard.string(forKey: "careCardArea")?.split(separator: "x").compactMap { Int($0) }
        return parts.flatMap { $0.count == 2 ? CGSize(width: $0[0], height: $0[1]) : nil }
    }
}
#endif
