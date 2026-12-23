import XCTest

final class Story2CareCardUITests: XCTestCase {

    private static let careRows = ["careCard.source.0", "careCard.source.1"]
    private static let safetyRow = "careCard.source.safety"
    private static let retries = "uiTestScenario.careCardRetries"
    private static let opened = "uiTestScenario.careCardOpened"
    private static let aiUnavailable = "An AI drafted the care advice. Its sources aren't available."
    private static let unavailable = "The sources of the care advice aren't available."

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testStory2_monsteraListsItsSourcesAfterTheLastAnswer() throws {
        let app = try CareCardUI.launchCard("monstera")

        assertTopToBottom(app, [
            "careCard.ease",
            "careCard.sources.heading",
            "careCard.sources.line",
            "careCard.source.0",
            "careCard.source.1",
            "careCard.sources.safetyLine",
            Self.safetyRow,
        ])
        XCTAssertEqual(label(app, "careCard.sources.heading"), "Sources")
        XCTAssertTrue(try CareCardUI.traits(CareCardUI.element(app, "careCard.sources.heading")).contains(.header))
        XCTAssertEqual(label(app, "careCard.sources.line"), "An AI drafted the care advice from these sources:")
        XCTAssertEqual(label(app, "careCard.sources.safetyLine"), "Pets and children safety comes from:")
        assertLabel(app, "careCard.source.0", holdsInOrder: ["Monstera deliciosa", "Example Garden"])
        assertLabel(app, "careCard.source.1", holdsInOrder: ["Split leaves", "Example Extension"])
        assertLabel(app, Self.safetyRow, holdsInOrder: ["Monstera", "NC State Extension"])
        CareCardUI.scrollIntoView(app, CareCardUI.element(app, Self.safetyRow))
        attachCareCardScreenshot(app, name: "careCard.sources")
    }

    @MainActor
    func testStory2_careSourcesNotDraftedByAiUseThePlainLine() throws {
        let app = try CareCardUI.launchCard("plainSources")

        XCTAssertEqual(label(app, "careCard.sources.line"), "The care advice comes from these sources:")
        XCTAssertTrue(CareCardUI.element(app, "careCard.source.0").exists)
    }

    @MainActor
    func testStory2_missingCareSourcesAreSaidSoForEachKindOfAdvice() throws {
        for (fixture, line) in [
            ("noSourcesAI", Self.aiUnavailable),
            ("noSourcesPlain", Self.unavailable),
            ("noSourcesGenus", Self.unavailable),
        ] {
            let app = try CareCardUI.launchCard(fixture)

            XCTAssertEqual(label(app, "careCard.sources.heading"), "Sources", fixture)
            XCTAssertEqual(label(app, "careCard.sources.line"), line, fixture)
            XCTAssertFalse(CareCardUI.element(app, "careCard.source.0").exists, fixture)
            XCTAssertTrue(CareCardUI.element(app, Self.safetyRow).exists, fixture)
        }
    }

    @MainActor
    func testStory2_generalAdviceWithoutCareSourcesShowsOnlyTheSafetySource() throws {
        let app = try CareCardUI.launchCard("noSourcesGeneral")

        assertTopToBottom(app, ["careCard.sources.heading", "careCard.sources.safetyLine", Self.safetyRow])
        XCTAssertFalse(CareCardUI.element(app, "careCard.sources.line").exists)
        XCTAssertFalse(CareCardUI.element(app, "careCard.source.0").exists)
    }

    @MainActor
    func testStory2_hydrangeaHasNoSourcesSection() throws {
        let app = try CareCardUI.launchCard("hydrangea")

        XCTAssertTrue(CareCardUI.element(app, "careCard.ease").exists)
        for identifier in [
            "careCard.sources.heading", "careCard.sources.line", "careCard.sources.safetyLine",
            "careCard.source.0", Self.safetyRow,
        ] {
            XCTAssertFalse(CareCardUI.element(app, identifier).exists, identifier)
        }
        XCTAssertEqual(app.descendants(matching: .any).matching(NSPredicate(format: "label == 'Sources'")).count, 0)
    }

    @MainActor
    func testStory2_eachSourceRowIsOneLinkElement() throws {
        let app = try CareCardUI.launchCard("monstera")

        for identifier in Self.careRows + [Self.safetyRow] {
            XCTAssertEqual(CareCardUI.count(app, identifier), 1, identifier)
            XCTAssertTrue(try CareCardUI.traits(CareCardUI.element(app, identifier)).contains(.link), identifier)
        }
        for text in ["Example Garden", "Split leaves", "Example Extension", "NC State Extension"] {
            XCTAssertEqual(CareCardUI.count(app, labelContaining: text), 1, text)
        }
    }

    @MainActor
    func testStory2_tappingASourceRowOpensExactlyItsLinkOnce() throws {
        for (identifier, address) in [
            ("careCard.source.0", "https://example.invalid/monstera"),
            ("careCard.source.1", "https://example.invalid/leaves"),
            (Self.safetyRow, "https://example.invalid/safety"),
        ] {
            let app = try CareCardUI.launchCard("monstera")
            let row = CareCardUI.element(app, identifier)
            CareCardUI.scrollIntoView(app, row)
            XCTAssertFalse(CareCardUI.element(app, Self.opened).exists)

            row.tap()

            let opened = CareCardUI.element(app, Self.opened)
            XCTAssertTrue(opened.waitForExistence(timeout: CareCardUI.timeout), "\(identifier) opened nothing")
            XCTAssertEqual(opened.label, address, identifier)
        }
    }

    @MainActor
    func testStory2_rowsWithoutAWebAddressAreNotLinksAndOpenNothing() throws {
        let app = try CareCardUI.launchCard("oddSources")

        assertLabel(app, "careCard.source.0", holdsInOrder: ["Only Publisher"])
        XCTAssertTrue(try CareCardUI.traits(CareCardUI.element(app, "careCard.source.0")).contains(.link))
        assertLabel(app, "careCard.source.1", holdsInOrder: ["Blank link", "Example Trust"])
        assertLabel(app, "careCard.source.2", holdsInOrder: ["File link", "Example Society"])
        XCTAssertFalse(CareCardUI.element(app, "careCard.source.3").exists, "A source with both blank has a row")
        for identifier in ["careCard.source.1", "careCard.source.2"] {
            let row = CareCardUI.element(app, identifier)
            XCTAssertFalse(try CareCardUI.traits(row).contains(.link), identifier)
            CareCardUI.scrollIntoView(app, row)
            row.tap()
            XCTAssertFalse(CareCardUI.element(app, Self.opened).waitForExistence(timeout: 1), identifier)
        }
        let link = CareCardUI.element(app, "careCard.source.0")
        CareCardUI.scrollIntoView(app, link)
        link.tap()
        let opened = CareCardUI.element(app, Self.opened)
        XCTAssertTrue(opened.waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertEqual(opened.label, "https://example.invalid/publisher")
    }

    @MainActor
    func testStory2_onlyBlankSourcesGiveTheUnavailableLine() throws {
        let app = try CareCardUI.launchCard("blankSources")

        XCTAssertEqual(label(app, "careCard.sources.line"), Self.aiUnavailable)
        XCTAssertFalse(CareCardUI.element(app, "careCard.source.0").exists)
    }

    @MainActor
    func testStory2_offlineNoteIsBelowTheSafetyTileWithoutAButton() throws {
        let app = try CareCardUI.launchCard("monstera", freshness: "offline")

        assertTopToBottom(app, [CareCardUI.safety, "careCard.note", "careCard.whatItIs"])
        XCTAssertEqual(label(app, "careCard.note"), "You're offline. Last checked: 12:00")
        XCTAssertFalse(CareCardUI.element(app, "careCard.retry").exists)
        XCTAssertEqual(app.buttons.matching(NSPredicate(format: "label == 'Try again'")).count, 0)
        attachCareCardScreenshot(app, name: "careCard.offline")
    }

    @MainActor
    func testStory2_notCheckedNoteHasATryAgainButtonThatRetriesOnce() throws {
        let app = try CareCardUI.launchCard("monstera", freshness: "notChecked")

        assertTopToBottom(app, [CareCardUI.safety, "careCard.note", "careCard.retry", "careCard.whatItIs"])
        XCTAssertEqual(label(app, "careCard.note"), "We couldn't check for changes. Last checked: 12:00")
        attachCareCardScreenshot(app, name: "careCard.notChecked")
        assertOneTapRetriesOnce(app)
    }

    @MainActor
    func testStory2_checkingAndCurrentCardsHaveNoNote() throws {
        for freshness in ["checking", "current"] {
            let app = try CareCardUI.launchCard("monstera", freshness: freshness)

            XCTAssertTrue(CareCardUI.element(app, "careCard.ease").exists)
            XCTAssertFalse(CareCardUI.element(app, "careCard.note").exists, freshness)
            XCTAssertFalse(CareCardUI.element(app, "careCard.retry").exists, freshness)
            XCTAssertEqual(CareCardUI.count(app, labelContaining: "Last checked"), 0, freshness)
        }
    }

    @MainActor
    func testStory2_offlineHydrangeaShowsNoteThenChipThenNotice() throws {
        let app = try CareCardUI.launchCard("hydrangea", freshness: "offline")

        assertTopToBottom(app, [
            CareCardUI.safety, "careCard.note", "careCard.chip", "careCard.notice", "careCard.whatItIs",
        ])
    }

    @MainActor
    func testStory2_loadingShowsBothNamesAndAProgressIndicatorAndNoTile() throws {
        let app = try CareCardUI.launchCard("monstera", state: "loading")

        XCTAssertEqual(label(app, "careCard.name"), "Monstera")
        XCTAssertEqual(label(app, "careCard.latinName"), "Monstera deliciosa")
        XCTAssertEqual(label(app, "careCard.loading"), "Opening the care card…")
        XCTAssertEqual(CareCardUI.count(app, "careCard.loading"), 1)
        assertNoCard(app)
        XCTAssertFalse(CareCardUI.element(app, "careCard.retry").exists)
        attachCareCardScreenshot(app, name: "careCard.loading")
    }

    @MainActor
    func testStory2_offlineErrorSaysWhenTheCardOpensAndRetriesOnce() throws {
        try assertError(
            "errorOffline",
            title: "You're offline",
            message: "This care card opens when you're back online."
        )
    }

    @MainActor
    func testStory2_failedErrorAsksToTryAgainAndRetriesOnce() throws {
        try assertError("errorFailed", title: "We couldn't open this care card", message: "Please try again.")
    }

    @MainActor
    func testStory2_basicCareChipIsShownInLoadingAndBothErrors() throws {
        for state in ["loading", "errorOffline", "errorFailed"] {
            let app = try CareCardUI.launchCard("hydrangea", state: state)

            XCTAssertTrue(CareCardUI.element(app, "careCard.chip").exists, state)
            XCTAssertEqual(label(app, "careCard.chip"), "Basic care only", state)
            let content = state == "loading" ? "careCard.loading" : "careCard.error.title"
            assertTopToBottom(app, ["careCard.name", "careCard.chip", content])

            let monstera = try CareCardUI.launchCard("monstera", state: state)

            XCTAssertTrue(CareCardUI.element(monstera, content).exists, state)
            XCTAssertFalse(CareCardUI.element(monstera, "careCard.chip").exists, state)
        }
    }

    @MainActor
    private func assertError(_ state: String, title: String, message: String) throws {
        for fixture in ["monstera", "hydrangea"] {
            let app = try CareCardUI.launchCard(fixture, state: state)

            XCTAssertTrue(CareCardUI.element(app, "careCard.name").exists)
            XCTAssertEqual(label(app, "careCard.name"), fixture == "monstera" ? "Monstera" : "Hydrangea")
            XCTAssertEqual(
                label(app, "careCard.latinName"),
                fixture == "monstera" ? "Monstera deliciosa" : "Hydrangea macrophylla"
            )
            XCTAssertEqual(label(app, "careCard.error.title"), title)
            XCTAssertEqual(label(app, "careCard.error.message"), message)
            assertTopToBottom(app, ["careCard.error.title", "careCard.error.message", "careCard.retry"])
            assertNoCard(app)
            XCTAssertFalse(CareCardUI.element(app, "careCard.loading").exists)
            XCTAssertEqual(CareCardUI.count(app, labelContaining: "Pets and children"), 0)
            XCTAssertEqual(CareCardUI.count(app, labelContaining: "General guidance"), 0)
            attachCareCardScreenshot(app, name: "careCard.\(fixture).\(state)")
            assertOneTapRetriesOnce(app)
        }
    }

    @MainActor
    private func assertOneTapRetriesOnce(_ app: XCUIApplication) {
        let button = CareCardUI.element(app, "careCard.retry")
        XCTAssertEqual(button.label, "Try again")
        XCTAssertEqual(button.elementType, .button)
        XCTAssertFalse(CareCardUI.element(app, Self.retries).exists)

        button.tap()

        let count = CareCardUI.element(app, Self.retries)
        XCTAssertTrue(count.waitForExistence(timeout: CareCardUI.timeout), "onRetry was not called")
        XCTAssertEqual(count.label, "1")
    }

    @MainActor
    private func assertNoCard(_ app: XCUIApplication) {
        for identifier in [CareCardUI.safety, "careCard.notice", "careCard.note", "careCard.sources.heading"]
            + CareCardUI.answerTiles {
            XCTAssertFalse(CareCardUI.element(app, identifier).exists, identifier)
        }
    }

    @MainActor
    private func label(_ app: XCUIApplication, _ identifier: String) -> String {
        let element = CareCardUI.element(app, identifier)
        XCTAssertTrue(element.exists, "Missing element \(identifier)")
        return element.label
    }

    @MainActor
    private func assertLabel(_ app: XCUIApplication, _ identifier: String, holdsInOrder lines: [String]) {
        let shown = label(app, identifier)
        var rest = Substring(shown)
        for line in lines {
            guard let range = rest.range(of: line) else {
                return XCTFail("\(identifier) misses \"\(line)\" in order: \(shown)")
            }
            rest = rest[range.upperBound...]
        }
    }

    @MainActor
    private func assertTopToBottom(_ app: XCUIApplication, _ identifiers: [String]) {
        let frames = identifiers.map { identifier -> CGRect in
            let element = CareCardUI.element(app, identifier)
            XCTAssertTrue(element.exists, "Missing element \(identifier)")
            return element.frame
        }
        for index in 1..<frames.count {
            XCTAssertLessThanOrEqual(
                frames[index - 1].maxY,
                frames[index].minY + 0.5,
                "\(identifiers[index - 1]) is not above \(identifiers[index])"
            )
        }
    }
}
