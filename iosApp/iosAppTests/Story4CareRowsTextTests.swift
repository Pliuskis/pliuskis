import Shared
import XCTest
@testable import iosApp

final class Story4CareRowsTextTests: XCTestCase {

    private let deeper: [CareRowKind] = [.humidity, .temperature, .feeding, .repotting, .soil]
    private let whenNeeded: [CareRowKind] = [.seasons, .symptoms, .propagation, .size]

    func testStory4_listHeadingsAreWordForWord() {
        XCTAssertEqual(CareCardText.deeperHeading, "One tap deeper")
        XCTAssertEqual(CareCardText.whenNeededHeading, "When needed")
    }

    func testStory4_nineRowTitlesAreWordForWordInOrder() {
        XCTAssertEqual(deeper.map(CareCardText.rowTitle), [
            "Humidity", "Temperature", "Feeding", "Repotting", "Soil and pot",
        ])
        XCTAssertEqual(whenNeeded.map(CareCardText.rowTitle), [
            "Seasons", "Symptoms and fixes", "Propagation", "Pruning and size",
        ])
    }

    func testStory4_generalGuidanceIsWordForWord() {
        XCTAssertEqual(CareCardText.generalGuidance, "General guidance")
    }

    func testStory4_generalTipsAreWordForWord() {
        let expected: [CareRowKind: String] = [
            .humidity: "Normal room air suits most houseplants. Keep it away from heaters. If leaf tips turn brown "
                + "and crisp, the air is too dry: group it with other plants or move it to a bright bathroom.",
            .temperature: "Keep it where you feel comfortable yourself, away from heaters, open windows and cold "
                + "draughts. If leaves droop or drop suddenly, look for a draught or a heater nearby.",
            .feeding: "Feed it in spring and summer with houseplant fertiliser at half the strength on the label. "
                + "Don't feed it in winter. If new leaves come out small and pale in summer, it may need feeding.",
            .repotting: "Repot in spring when roots grow out of the drainage holes or the soil dries out much "
                + "faster than before. Choose a pot only a little bigger, with a drainage hole.",
            .soil: "Use houseplant potting mix in a pot with a drainage hole. If water stays on top or the soil "
                + "stays wet for days, the mix is too dense.",
            .seasons: "Most houseplants grow in spring and summer and rest in winter. In winter, water less often "
                + "and don't feed it. Feel the soil before you water.",
            .propagation: "Many houseplants grow from a stem cutting with a few leaves, put in water or moist "
                + "potting mix in spring. When you see new roots or new leaves, it has taken.",
            .size: "Indoors, most houseplants grow slower and stay smaller than in nature. When it outgrows its "
                + "spot, trim it in spring just above a leaf, or repot it.",
        ]

        XCTAssertEqual(CareCardText.generalTips.count, expected.count)
        for (kind, tip) in expected {
            XCTAssertEqual(CareCardText.generalTips[kind], tip, "\(kind)")
        }
        XCTAssertNil(CareCardText.generalTips[.symptoms])
    }

    func testStory4_generalSymptomPairsAreWordForWordInOrder() {
        let pairs = CareCardText.generalSymptomPairs

        XCTAssertEqual(pairs.map(\.symptom), ["Yellow, soft leaves", "Brown, crisp leaf edges", "Long, pale stems"])
        XCTAssertEqual(pairs.map(\.fix), [
            "Often too much water. Let the top of the soil dry before you water again.",
            "Often dry air or too little water. Feel the soil more often and keep it away from heaters.",
            "Too little light. Move it closer to a window.",
        ])
    }
}
