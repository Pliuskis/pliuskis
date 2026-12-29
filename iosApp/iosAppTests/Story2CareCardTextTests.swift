import Shared
import XCTest
@testable import iosApp

final class Story2CareCardTextTests: XCTestCase {

    private let locales = ["en_US", "en_US@hours=h12", "en_US@calendar=buddhist"]

    func testStory2_offlineNoteOfTheSameDayShowsOnlyTheTime() {
        for locale in locales {
            XCTAssertEqual(
                note(.offline, now: "2026-12-19T18:30:00Z", locale: locale),
                "You're offline. Last checked: 12:00",
                locale
            )
        }
    }

    func testStory2_offlineNoteOfAnotherDayThisYearShowsDayAndTime() {
        for locale in locales {
            XCTAssertEqual(
                note(.offline, now: "2026-12-20T08:00:00Z", locale: locale),
                "You're offline. Last checked: Dec 19, 12:00",
                locale
            )
        }
    }

    func testStory2_offlineNoteOfAnotherYearShowsTheDate() {
        for locale in locales {
            XCTAssertEqual(
                note(.offline, now: "2027-01-05T08:00:00Z", locale: locale),
                "You're offline. Last checked: Dec 19, 2026",
                locale
            )
        }
    }

    func testStory2_timeIsInTheGivenTimeZoneAndOnTheTwentyFourHourClock() throws {
        let zone = try XCTUnwrap(TimeZone(secondsFromGMT: 5 * 3600))

        XCTAssertEqual(
            note(.offline, now: "2026-12-19T12:30:00Z", zone: zone, locale: "en_US@hours=h12"),
            "You're offline. Last checked: 17:00"
        )
    }

    func testStory2_sameDayIsDecidedInTheGivenTimeZone() throws {
        let zone = try XCTUnwrap(TimeZone(secondsFromGMT: 11 * 3600))

        XCTAssertEqual(
            note(.offline, now: "2026-12-19T14:00:00Z", zone: zone),
            "You're offline. Last checked: Dec 19, 23:00"
        )
    }

    func testStory2_notCheckedNoteSaysChangesCouldNotBeChecked() {
        XCTAssertEqual(
            note(.notChecked, now: "2026-12-19T12:00:00Z"),
            "We couldn't check for changes. Last checked: 12:00"
        )
    }

    func testStory2_checkingAndCurrentHaveNoNote() {
        XCTAssertNil(note(.checking, now: "2026-12-20T12:00:00Z"))
        XCTAssertNil(note(.current, now: "2026-12-20T12:00:00Z"))
    }

    func testStory2_aiDraftedCareSourcesAreListedBeforeTheSafetySource() throws {
        let model = try XCTUnwrap(CareCardText.sources(card(sources: [
            source("Monstera deliciosa", "Example Garden", "https://example.invalid/monstera"),
            source("Split leaves", "Example Extension", "https://example.invalid/leaves"),
        ])))

        XCTAssertEqual(model.line, "An AI drafted the care advice from these sources:")
        XCTAssertEqual(model.rows.map(\.texts), [
            ["Monstera deliciosa", "Example Garden"],
            ["Split leaves", "Example Extension"],
        ])
        XCTAssertEqual(model.rows.map { $0.url?.absoluteString }, [
            "https://example.invalid/monstera", "https://example.invalid/leaves",
        ])
        XCTAssertEqual(model.safetyRow?.texts, ["Monstera", "NC State Extension"])
        XCTAssertEqual(model.safetyRow?.url?.absoluteString, "https://example.invalid/safety")
    }

    func testStory2_careSourcesNotDraftedByAiUseThePlainLine() {
        let model = CareCardText.sources(card(draftedByAi: false))

        XCTAssertEqual(model?.line, "The care advice comes from these sources:")
    }

    func testStory2_withoutCareSourcesAiAdviceSaysSourcesAreNotAvailable() {
        for advice in [DomainCareAdvice.species, .genus, .general] {
            let model = CareCardText.sources(card(advice: advice, sources: []))

            XCTAssertEqual(model?.line, "An AI drafted the care advice. Its sources aren't available.")
            XCTAssertEqual(model?.rows.count, 0)
        }
    }

    func testStory2_withoutCareSourcesSourcedAdviceSaysSourcesAreNotAvailable() {
        for advice in [DomainCareAdvice.species, .genus] {
            let model = CareCardText.sources(card(advice: advice, draftedByAi: false, sources: []))

            XCTAssertEqual(model?.line, "The sources of the care advice aren't available.")
        }
    }

    func testStory2_generalAdviceWithoutCareSourcesHasNoLineButKeepsTheSafetySource() throws {
        let model = try XCTUnwrap(CareCardText.sources(card(advice: .general, draftedByAi: false, sources: [])))

        XCTAssertNil(model.line)
        XCTAssertEqual(model.rows.count, 0)
        XCTAssertEqual(model.safetyRow?.texts, ["Monstera", "NC State Extension"])
    }

    func testStory2_nothingToSayLeavesTheSectionOut() {
        let card = card(advice: .general, draftedByAi: false, sources: [], safetySource: false)

        XCTAssertNil(CareCardText.sources(card))
    }

    func testStory2_onlyHttpAndHttpsAddressesAreLinks() throws {
        let addresses = [
            "https://example.invalid/a", "http://example.invalid/b", "HTTPS://example.invalid/c",
            "", "   ", "ftp://example.invalid/d", "mailto:someone@example.invalid", "javascript:alert(1)",
            "example.invalid/e",
        ]
        let model = try XCTUnwrap(CareCardText.sources(card(
            sources: addresses.map { source("Title", "Publisher", $0) }
        )))

        XCTAssertEqual(model.rows.map { $0.url?.absoluteString.lowercased() }, [
            "https://example.invalid/a", "http://example.invalid/b", "https://example.invalid/c",
            nil, nil, nil, nil, nil, nil,
        ])
    }

    func testStory2_blankTitlesShowThePublisherAndBlankSourcesAreLeftOut() throws {
        let model = try XCTUnwrap(CareCardText.sources(card(sources: [
            source("", "Only Publisher", "https://example.invalid/p"),
            source("Only title", "  ", ""),
            source(" ", "", "https://example.invalid/empty"),
        ])))

        XCTAssertEqual(model.rows.map(\.texts), [["Only Publisher"], ["Only title"]])
        XCTAssertEqual(model.line, "An AI drafted the care advice from these sources:")
    }

    func testStory2_whenEveryCareSourceIsBlankTheUnavailableLineIsUsed() {
        let blank = [source("", "", "https://example.invalid/empty")]

        XCTAssertEqual(
            CareCardText.sources(card(sources: blank))?.line,
            "An AI drafted the care advice. Its sources aren't available."
        )
        XCTAssertEqual(
            CareCardText.sources(card(draftedByAi: false, sources: blank))?.line,
            "The sources of the care advice aren't available."
        )
    }

    private func note(
        _ freshness: CardFreshness,
        now: String,
        zone: TimeZone? = TimeZone(secondsFromGMT: 0),
        locale: String = "en_US"
    ) -> String? {
        let formatter = ISO8601DateFormatter()
        guard let checked = formatter.date(from: "2026-12-19T12:00:00Z"), let now = formatter.date(from: now),
              let zone else {
            XCTFail("Bad test date or zone")
            return nil
        }
        return CareCardText.freshnessNote(
            freshness,
            checkedAtMillis: Int64(checked.timeIntervalSince1970 * 1000),
            now: now,
            timeZone: zone,
            locale: Locale(identifier: locale)
        )
    }

    private func source(_ title: String, _ publisher: String, _ url: String) -> DomainCareSource {
        DomainCareSource(title: title, publisher: publisher, url: url)
    }

    private func card(
        advice: DomainCareAdvice = .species,
        draftedByAi: Bool = true,
        sources: [DomainCareSource]? = nil,
        safetySource: Bool = true
    ) -> DomainCareCard {
        DomainCareCard(
            speciesId: "monstera-deliciosa",
            version: "1",
            advice: advice,
            cardId: nil,
            latinName: "Monstera deliciosa",
            draftedByAi: draftedByAi,
            commonNames: [],
            safety: DomainCareSafety(
                cats: .toxic,
                dogs: .toxic,
                children: .unknown,
                appliesTo: .species,
                source: safetySource ? DomainSafetySource(
                    title: "Monstera",
                    publisher: "NC State Extension",
                    url: "https://example.invalid/safety",
                    importedOn: "2026-01-01"
                ) : nil
            ),
            glance: DomainCareGlance(whatItIs: nil, water: nil, placement: nil, ease: nil),
            detail: DomainCareDetail(humidity: nil, temperature: nil, feeding: nil, repotting: nil, soil: nil),
            deep: DomainCareDeep(seasons: nil, symptoms: nil, propagation: nil, size: nil),
            sources: sources ?? [source("Monstera deliciosa", "Example Garden", "https://example.invalid/monstera")]
        )
    }
}
