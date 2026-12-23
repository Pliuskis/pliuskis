import XCTest

final class Story2CareCardLayoutUITests: XCTestCase {

    private static let large = "UICTContentSizeCategoryL"
    private static let extraExtraExtraLarge = "UICTContentSizeCategoryXXXL"
    private static let accessibilityTwo = "UICTContentSizeCategoryAccessibilityL"
    private static let largest = "UICTContentSizeCategoryAccessibilityXXXL"
    private static let smallestPhone = CGSize(width: 375, height: 593)
    private static let zoomedPhone = CGSize(width: 320, height: 494)

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testStory2_safetyTileStillFitsWithTheOfflineNote() throws {
        try assertSafetyFits(freshness: "offline")
    }

    @MainActor
    func testStory2_safetyTileStillFitsWithTheNotCheckedNote() throws {
        try assertSafetyFits(freshness: "notChecked")
    }

    @MainActor
    func testStory2_offlineErrorIsWholeAtTheLargestSize() throws {
        try assertWhole(state: "errorOffline", texts: [
            "Monstera",
            "Monstera deliciosa",
            "You're offline",
            "This care card opens when you're back online.",
            "Try again",
        ], reachable: ["careCard.error.title", "careCard.retry"])
    }

    @MainActor
    func testStory2_failedErrorIsWholeAtTheLargestSize() throws {
        try assertWhole(state: "errorFailed", texts: [
            "We couldn't open this care card",
            "Please try again.",
            "Try again",
        ], reachable: ["careCard.retry"])
    }

    @MainActor
    func testStory2_offlineNoteAndSourcesAreWholeAtTheLargestSize() throws {
        try assertWhole(freshness: "offline", texts: [
            "You're offline. Last checked: 12:00",
            "Sources",
            "An AI drafted the care advice from these sources:",
            "Example Garden",
            "Split leaves",
            "Example Extension",
            "Pets and children safety comes from:",
            "NC State Extension",
        ], reachable: ["careCard.source.0", "careCard.source.1", "careCard.source.safety"])
    }

    @MainActor
    func testStory2_notCheckedNoteAndItsButtonAreWholeAtTheLargestSize() throws {
        try assertWhole(freshness: "notChecked", texts: [
            "We couldn't check for changes. Last checked: 12:00",
            "Try again",
        ], reachable: ["careCard.retry"])
    }

    @MainActor
    func testStory2_longSourceTextsAreWholeAtTheLargestSize() throws {
        try assertWhole(fixture: "longSources", texts: [
            "A long guide to the care of climbing plants with split leaves",
            "Example Botanical Garden and Extension Service",
        ], reachable: [])
    }

    @MainActor
    func testStory2_buttonsAndLinkRowsAreAtLeastFortyFourPointsHigh() throws {
        for state in ["errorOffline", "errorFailed"] {
            assertTouchTargets(try CareCardUI.launchCard("monstera", state: state), ["careCard.retry"])
        }
        assertTouchTargets(
            try CareCardUI.launchCard("monstera", freshness: "notChecked"),
            ["careCard.retry", "careCard.source.0", "careCard.source.1", "careCard.source.safety"]
        )
        assertTouchTargets(try CareCardUI.launchCard("oddSources"), ["careCard.source.0"])
    }

    @MainActor
    func testStory2_textContrastIsAtLeastFourAndAHalfInLightMode() throws {
        try assertContrast(.light)
    }

    @MainActor
    func testStory2_textContrastIsAtLeastFourAndAHalfInDarkMode() throws {
        try assertContrast(.dark)
    }

    @MainActor
    private func assertSafetyFits(freshness: String) throws {
        for (area, textSize) in [
            (Self.smallestPhone, Self.accessibilityTwo),
            (Self.zoomedPhone, Self.extraExtraExtraLarge),
        ] {
            for fixture in ["monstera", "mini", "calathea", "long"] {
                let app = try CareCardUI.launchCard(fixture, freshness: freshness, area: area, textSize: textSize)
                let visible = CareCardUI.element(app, CareCardUI.areaIdentifier).frame
                let tile = CareCardUI.element(app, CareCardUI.safety).frame
                let note = CareCardUI.element(app, "careCard.note")

                XCTAssertEqual(visible.width, area.width, accuracy: 1)
                XCTAssertEqual(visible.height, area.height, accuracy: 1)
                XCTAssertTrue(note.exists, "\(fixture) has no \(freshness) note")
                XCTAssertGreaterThanOrEqual(note.frame.minY, tile.maxY - 0.5, "The note is above the safety tile")
                XCTAssertGreaterThanOrEqual(tile.minY, visible.minY, fixture)
                XCTAssertLessThanOrEqual(tile.maxY, visible.maxY - 1, "\(fixture) at \(textSize): \(tile) \(visible)")
                attachCareCardScreenshot(app, name: "careCard.\(fixture).\(freshness).\(textSize)")
            }
        }
    }

    @MainActor
    private func assertWhole(
        fixture: String = "monstera",
        state: String? = nil,
        freshness: String? = nil,
        texts: [String],
        reachable: [String]
    ) throws {
        let app = try CareCardUI.launchCard(
            fixture,
            state: state,
            freshness: freshness,
            area: Self.smallestPhone,
            textSize: Self.largest
        )
        let name = "careCard.\(fixture).\(state ?? freshness ?? "content").largest"
        let shown = try readWholePage(app, name: name)
        for text in texts {
            XCTAssertTrue(
                shown.contains(normalizedPageText(text)),
                "\(name): \"\(text)\" is cut, clipped or cannot be reached. Read: \(shown)"
            )
        }
        let area = CareCardUI.element(app, CareCardUI.areaIdentifier).frame
        for identifier in reachable {
            let element = CareCardUI.element(app, identifier)
            XCTAssertTrue(element.exists, "Missing element \(identifier)")
            CareCardUI.scrollIntoView(app, element)
            XCTAssertGreaterThanOrEqual(element.frame.minX, area.minX, identifier)
            XCTAssertLessThanOrEqual(element.frame.maxX, area.maxX + 0.5, identifier)
        }
    }

    @MainActor
    private func assertTouchTargets(_ app: XCUIApplication, _ identifiers: [String]) {
        for identifier in identifiers {
            let element = CareCardUI.element(app, identifier)
            XCTAssertTrue(element.exists, "Missing element \(identifier)")
            XCTAssertGreaterThanOrEqual(element.frame.height, 43.9, identifier)
            XCTAssertGreaterThanOrEqual(element.frame.width, 43.9, identifier)
        }
    }

    @MainActor
    private func assertContrast(_ appearance: CareCardAppearance) throws {
        let sources = [
            "careCard.sources.heading", "careCard.sources.line", "careCard.source.0",
            "careCard.sources.safetyLine", "careCard.source.safety",
        ]
        let pages: [(state: String?, freshness: String?, identifiers: [String])] = [
            (nil, "offline", ["careCard.note"] + sources),
            (nil, "notChecked", ["careCard.note", "careCard.retry"]),
            ("errorOffline", nil, ["careCard.error.title", "careCard.error.message", "careCard.retry"]),
            ("errorFailed", nil, ["careCard.error.title", "careCard.error.message", "careCard.retry"]),
        ]
        for page in pages {
            let app = try CareCardUI.launchCard(
                "monstera",
                state: page.state,
                freshness: page.freshness,
                appearance: appearance
            )
            let mode = "\(page.state ?? page.freshness ?? "") \(appearance.rawValue)"
            for identifier in page.identifiers {
                let element = CareCardUI.element(app, identifier)
                XCTAssertTrue(element.exists, "Missing element \(identifier)")
                CareCardUI.scrollIntoView(app, element)
                let frame: CGRect
                switch identifier {
                case "careCard.note": frame = element.frame.insetBy(dx: 8, dy: 8)
                case "careCard.retry": frame = element.frame.insetBy(dx: element.frame.height / 2, dy: 2)
                case "careCard.source.0", "careCard.source.safety": frame = element.frame.insetBy(dx: 2, dy: 2)
                default: frame = element.frame
                }
                let lines = try CareCardPixels(app).lineContrasts(in: frame)
                XCTAssertFalse(lines.isEmpty, "\(identifier) \(mode): no text")
                for contrast in lines {
                    XCTAssertGreaterThanOrEqual(contrast, 4.5, "\(identifier) \(mode): \(lines)")
                }
            }
            attachCareCardScreenshot(app, name: "careCard.\(mode)")
        }
    }
}
