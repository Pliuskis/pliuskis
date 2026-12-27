import Shared
import XCTest
@testable import iosApp

final class Story1CareCardTextTests: XCTestCase {

    func testStory1_toxicToCatsAndDogsNamesTheUnknownGroup() {
        assertSafety(.toxic, .toxic, .unknown, .species,
                     headline: "Toxic to cats and dogs",
                     action: "Keep it out of their reach.",
                     detail: "Unknown for children, treat as toxic.")
    }

    func testStory1_toxicToCatsListsSafeThenUnknownGroups() {
        assertSafety(.toxic, .safe, .unknown, .species,
                     headline: "Toxic to cats",
                     action: "Keep it out of their reach.",
                     detail: "Safe for dogs. Unknown for children, treat as toxic.")
    }

    func testStory1_toxicToAllHasNoDetail() {
        assertSafety(.toxic, .toxic, .toxic, .species,
                     headline: "Toxic to cats, dogs and children",
                     action: "Keep it out of their reach.",
                     detail: nil)
    }

    func testStory1_allUnknownSaysTreatAsToxic() {
        assertSafety(.unknown, .unknown, .unknown, .none,
                     headline: "Unknown, treat as toxic",
                     action: "Not known for cats, dogs and children. Keep it out of their reach.",
                     detail: nil)
    }

    func testStory1_unknownWithSafeCatsNamesBoth() {
        assertSafety(.safe, .unknown, .unknown, .species,
                     headline: "Unknown, treat as toxic",
                     action: "Not known for dogs and children. Keep it out of their reach.",
                     detail: "Safe for cats.")
    }

    func testStory1_safeForPetsWarnsAboutChildren() {
        assertSafety(.safe, .safe, .unknown, .species,
                     headline: "Safe for cats and dogs",
                     action: "Not known for children, keep it out of their reach.",
                     detail: nil)
    }

    func testStory1_safeForAllHasOnlyTheHeadline() {
        assertSafety(.safe, .safe, .safe, .species,
                     headline: "Safe for cats, dogs and children",
                     action: nil,
                     detail: nil)
    }

    func testStory1_genusScopeEndsTheDetailWithTheGenusSentence() {
        let genus = "Known for its genus, not for this exact plant."

        XCTAssertEqual(safety(.safe, .safe, .unknown, .genus).detail, genus)
        XCTAssertEqual(safety(.safe, .safe, .safe, .genus).detail, genus)
        XCTAssertEqual(
            safety(.toxic, .safe, .unknown, .genus).detail,
            "Safe for dogs. Unknown for children, treat as toxic. " + genus
        )
        XCTAssertEqual(safety(.safe, .unknown, .unknown, .genus).detail, "Safe for cats. " + genus)
    }

    func testStory1_genusSentenceIsAbsentWhenNothingIsKnownOrScopeIsNotGenus() {
        XCTAssertNil(safety(.unknown, .unknown, .unknown, .genus).detail)
        XCTAssertNil(safety(.safe, .safe, .safe, .species).detail)
        XCTAssertNil(safety(.safe, .safe, .safe, .none).detail)
        XCTAssertEqual(safety(.toxic, .toxic, .unknown, .none).detail, "Unknown for children, treat as toxic.")
    }

    func testStory1_toxicAndUnknownLookLikeAWarning() {
        for summary in [DomainSafetySummary.toxic, .unknown] {
            let look = CareSafetyLook(summary)
            XCTAssertEqual(look, .warning)
            XCTAssertEqual(look.containerColorName, "ClayContainer")
            XCTAssertEqual(look.symbolName, "exclamationmark.triangle.fill")
        }
    }

    func testStory1_safeLooksPositive() {
        let look = CareSafetyLook(.safe)

        XCTAssertEqual(look, .positive)
        XCTAssertEqual(look.containerColorName, "LeafContainer")
        XCTAssertEqual(look.symbolName, "checkmark")
    }

    func testStory1_safeForPetsLooksNeutralWithoutAnIcon() {
        let look = CareSafetyLook(.safeForPets)

        XCTAssertEqual(look, .neutral)
        XCTAssertEqual(look.containerColorName, "Card")
        XCTAssertNil(look.symbolName)
    }

    private static let advice = "Water when the top 3 cm of soil is dry."
    private static let check = "To check, feel the soil 3 cm down."

    func testStory1_waterShowsAdviceCheckAndSeasonalDays() {
        XCTAssertEqual(lines(depth: 3, summer: (7, 10), winter: (14, 21)), [
            Self.advice,
            Self.check,
            "About every 7 to 10 days in summer, every 14 to 21 days in winter.",
        ])
    }

    func testStory1_waterWithoutDepthHasNoCheckLine() {
        let days = "About every 7 to 10 days in summer, every 14 to 21 days in winter."

        XCTAssertEqual(lines(depth: nil, summer: (7, 10), winter: (14, 21)), [Self.advice, days])
        XCTAssertEqual(lines(depth: 0, summer: (7, 10), winter: (14, 21)), [Self.advice, days])
    }

    func testStory1_waterWithoutDaysHasNoDaysLine() {
        XCTAssertEqual(lines(depth: 3, summer: nil, winter: nil), [Self.advice, Self.check])
        XCTAssertEqual(lines(depth: nil, summer: nil, winter: nil), [Self.advice])
    }

    func testStory1_waterWithEqualSeasonsSaysAllYear() {
        XCTAssertEqual(lines(depth: nil, summer: (7, 10), winter: (7, 10)).last, "About every 7 to 10 days, all year.")
        XCTAssertEqual(lines(depth: nil, summer: (1, 1), winter: (1, 1)).last, "About every day, all year.")
    }

    func testStory1_waterWithSingleDayNumbersNamesThemOnce() {
        XCTAssertEqual(
            lines(depth: nil, summer: (7, 7), winter: (14, 14)).last,
            "About every 7 days in summer, every 14 days in winter."
        )
    }

    func testStory1_waterWithInvalidRangeHasNoDaysLine() {
        XCTAssertEqual(lines(depth: nil, summer: (0, 10), winter: (14, 21)), [Self.advice])
        XCTAssertEqual(lines(depth: nil, summer: (7, 10), winter: (0, 21)), [Self.advice])
        XCTAssertEqual(lines(depth: nil, summer: (10, 7), winter: (14, 21)), [Self.advice])
        XCTAssertEqual(lines(depth: nil, summer: (7, 10), winter: (21, 14)), [Self.advice])
    }

    func testStory1_missingWaterGivesTheGeneralText() {
        XCTAssertEqual(
            CareCardText.waterLines(nil),
            ["Feel the soil before you water. If the top still feels wet, wait a few days."]
        )
    }

    func testStory1_easeLevelsHaveTheirWords() {
        XCTAssertEqual(CareCardText.easeWord(.easy), "Easy")
        XCTAssertEqual(CareCardText.easeWord(.moderate), "Medium")
        XCTAssertEqual(CareCardText.easeWord(.demanding), "Demanding")
    }

    private static let genusText = "We don't have advice for this exact plant yet. This is advice for its genus, "
        + "so check your plant more often at first."

    func testStory1_genusNoticeNamesTheGenus() {
        let notice = CareCardText.notice(advice: .genus, latinName: "Goeppertia")

        XCTAssertEqual(notice?.title, "Advice for Goeppertia plants")
        XCTAssertEqual(notice?.text, Self.genusText)
    }

    func testStory1_genusNoticeWithoutLatinNameHasTheUnnamedTitle() {
        let notice = CareCardText.notice(advice: .genus, latinName: nil)

        XCTAssertEqual(notice?.title, "Advice for this plant's genus")
        XCTAssertEqual(notice?.text, Self.genusText)
    }

    func testStory1_generalNoticeSaysTheTipsAreGeneral() {
        let notice = CareCardText.notice(advice: .general, latinName: nil)

        XCTAssertEqual(notice?.title, "General guidance")
        XCTAssertEqual(
            notice?.text,
            "We don't have sourced advice for this plant yet. These tips are for houseplants in general, "
                + "so check your plant more often at first."
        )
    }

    func testStory1_speciesAdviceHasNoNotice() {
        XCTAssertNil(CareCardText.notice(advice: .species, latinName: "Monstera deliciosa"))
    }

    private func safety(
        _ cats: DomainSafetyLevel,
        _ dogs: DomainSafetyLevel,
        _ children: DomainSafetyLevel,
        _ scope: DomainSafetyScope
    ) -> CareSafetyTexts {
        CareCardText.safety(
            DomainCareSafety(cats: cats, dogs: dogs, children: children, appliesTo: scope, source: nil)
        )
    }

    private func assertSafety(
        _ cats: DomainSafetyLevel,
        _ dogs: DomainSafetyLevel,
        _ children: DomainSafetyLevel,
        _ scope: DomainSafetyScope,
        headline: String,
        action: String?,
        detail: String?,
        file: StaticString = #filePath,
        line: UInt = #line
    ) {
        let texts = safety(cats, dogs, children, scope)
        XCTAssertEqual(texts.headline, headline, file: file, line: line)
        XCTAssertEqual(texts.action, action, file: file, line: line)
        XCTAssertEqual(texts.detail, detail, file: file, line: line)
    }

    private func lines(depth: Int32?, summer: (Int32, Int32)?, winter: (Int32, Int32)?) -> [String] {
        var days: DomainWaterDays?
        if let summer, let winter {
            days = DomainWaterDays(
                summer: DomainDayRange(min: summer.0, max: summer.1),
                winter: DomainDayRange(min: winter.0, max: winter.1)
            )
        }
        return CareCardText.waterLines(
            DomainWaterAdvice(text: Self.advice, checkDepthCm: depth.map { KotlinInt(int: $0) }, days: days)
        )
    }
}
