import Shared
import XCTest

final class Story4CareCardSwiftTests: XCTestCase {
    func testStory4_swiftReadsEveryPartOfACard() {
        let state: CareCardState = CareCardStateContent(
            card: card(),
            freshness: .offline,
            checkedAtMillis: 1_000
        )

        XCTAssertEqual(describe(state), "offline species safeForPets")
        guard case .content(let content) = onEnum(of: state) else { return XCTFail("Expected a card") }
        let water = content.card.glance.water
        XCTAssertEqual(water?.text, "Water when the top 3 cm are dry.")
        XCTAssertEqual(water?.checkDepthCm?.int32Value, 3)
        XCTAssertNil(water?.days)
        XCTAssertNil(content.card.glance.placement, "General guidance")
        XCTAssertEqual(content.card.deep.symptoms?.first?.fix, "Water less.")
        XCTAssertEqual(content.card.sources.first?.publisher, "Example Garden")
        XCTAssertEqual(content.checkedAtMillis, 1_000)
    }

    func testStory4_swiftTellsTheOtherStatesApart() {
        XCTAssertEqual(describe(CareCardStateLoading.shared), "loading")
        XCTAssertEqual(describe(CareCardStateError(reason: .offline)), "error offline")
        XCTAssertEqual(describe(CareCardStateError(reason: .failed)), "error failed")
    }

    private func describe(_ state: CareCardState) -> String {
        switch onEnum(of: state) {
        case .loading:
            return "loading"
        case .error(let error):
            switch error.reason {
            case .offline: return "error offline"
            case .failed: return "error failed"
            }
        case .content(let content):
            return [
                freshness(content.freshness),
                advice(content.card.advice),
                summary(content.card.safety.summary),
            ].joined(separator: " ")
        }
    }

    private func freshness(_ value: CardFreshness) -> String {
        switch value {
        case .checking: return "checking"
        case .current: return "current"
        case .offline: return "offline"
        case .notChecked: return "notChecked"
        }
    }

    private func advice(_ value: DomainCareAdvice) -> String {
        switch value {
        case .species: return "species"
        case .genus: return "genus"
        case .general: return "general"
        }
    }

    private func summary(_ value: DomainSafetySummary) -> String {
        switch value {
        case .toxic: return "toxic"
        case .unknown: return "unknown"
        case .safeForPets: return "safeForPets"
        case .safe: return "safe"
        }
    }

    private func card() -> DomainCareCard {
        DomainCareCard(
            speciesId: "monstera-deliciosa",
            version: "1-a",
            advice: .species,
            cardId: "monstera-deliciosa",
            latinName: "Monstera deliciosa",
            draftedByAi: true,
            commonNames: ["Monstera"],
            safety: DomainCareSafety(cats: .safe, dogs: .safe, children: .unknown, appliesTo: .species, source: nil),
            glance: DomainCareGlance(
                whatItIs: "A climber.",
                water: DomainWaterAdvice(text: "Water when the top 3 cm are dry.", checkDepthCm: 3, days: nil),
                placement: nil,
                ease: nil
            ),
            detail: DomainCareDetail(humidity: nil, temperature: nil, feeding: nil, repotting: nil, soil: nil),
            deep: DomainCareDeep(
                seasons: nil,
                symptoms: [DomainPlantSymptom(symptom: "Yellow leaves", fix: "Water less.")],
                propagation: nil,
                size: nil
            ),
            sources: [DomainCareSource(title: "Monstera", publisher: "Example Garden", url: "https://example.invalid/a")]
        )
    }
}
