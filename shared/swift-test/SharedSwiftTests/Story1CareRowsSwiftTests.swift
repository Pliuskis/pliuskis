import Shared
import XCTest

final class Story1CareRowsSwiftTests: XCTestCase {
    func testStory1_swiftReadsTheRowsOfACard() {
        let rows = CareRowsKt.careRows(card: card())

        XCTAssertEqual(rows.deeper.map(\.kind), [.humidity, .temperature, .feeding, .repotting, .soil])
        XCTAssertEqual(rows.whenNeeded.map(\.kind), [.seasons, .symptoms, .propagation, .size])
        XCTAssertEqual(rows.deeper.map(\.list), Array(repeating: CareRowList.deeper, count: 5))
        XCTAssertEqual(rows.whenNeeded.map(\.list), Array(repeating: CareRowList.whenNeeded, count: 4))

        let feeding = rows.deeper[2]
        XCTAssertTrue(feeding.sourced)
        XCTAssertEqual(feeding.summary, "Feed once a month in spring and summer.")
        XCTAssertEqual(feeding.text, "Feed once a month in spring and summer. Use half strength.")
        XCTAssertNil(feeding.pairs)

        let symptoms = rows.whenNeeded[1]
        XCTAssertTrue(symptoms.sourced)
        XCTAssertEqual(symptoms.summary, "Yellow leaves, Brown tips")
        XCTAssertEqual(symptoms.pairs?.map(\.fix), ["Water less.", "Mist it."])

        let humidity = rows.deeper[0]
        XCTAssertFalse(humidity.sourced)
        XCTAssertNil(humidity.summary)
        XCTAssertNil(humidity.text)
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
            glance: DomainCareGlance(whatItIs: nil, water: nil, placement: nil, ease: nil),
            detail: DomainCareDetail(
                humidity: nil,
                temperature: nil,
                feeding: "Feed once a month in spring and summer. Use half strength.",
                repotting: nil,
                soil: nil
            ),
            deep: DomainCareDeep(
                seasons: nil,
                symptoms: [
                    DomainPlantSymptom(symptom: "Yellow leaves", fix: "Water less."),
                    DomainPlantSymptom(symptom: "Brown tips", fix: "Mist it."),
                ],
                propagation: nil,
                size: nil
            ),
            sources: []
        )
    }
}
