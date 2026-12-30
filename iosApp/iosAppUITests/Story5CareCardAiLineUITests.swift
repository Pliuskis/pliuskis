import XCTest

final class Story5CareCardAiLineUITests: XCTestCase {

    private static let aiLine = "Pliuškis uses AI to name plants from your photos and to help draft care advice."
    private static let identifier = "careCard.aiLine"

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testStory5_aiDraftedCareCardEndsWithTheAiLineAfterSources() throws {
        let app = try CareCardUI.launchCard("monstera")

        assertAiLine(app, below: ["careCard.sources.heading", "careCard.sources.line", "careCard.source.safety"])
    }

    @MainActor
    func testStory5_careCardNotDraftedByAiEndsWithTheAiLineAfterSources() throws {
        let app = try CareCardUI.launchCard("plainSources")

        assertAiLine(app, below: ["careCard.sources.heading", "careCard.sources.line", "careCard.source.safety"])
    }

    @MainActor
    func testStory5_careCardWithoutSourcesSectionEndsWithTheAiLineAfterTheLastAnswer() throws {
        let app = try CareCardUI.launchCard("hydrangea")

        assertAiLine(app, below: ["careCard.ease"])
    }

    @MainActor
    func testStory5_loadingAndErrorCareCardsShowNoAiLine() throws {
        for state in ["loading", "errorOffline", "errorFailed"] {
            for fixture in ["monstera", "hydrangea"] {
                let app = try CareCardUI.launchCard(fixture, state: state)

                XCTAssertFalse(CareCardUI.element(app, Self.identifier).exists, "\(fixture) \(state)")
                XCTAssertEqual(CareCardUI.count(app, labelContaining: "Pliuškis uses AI"), 0, "\(fixture) \(state)")
            }
        }
    }

    @MainActor
    private func assertAiLine(_ app: XCUIApplication, below identifiers: [String]) {
        let line = CareCardUI.element(app, Self.identifier)
        XCTAssertTrue(line.exists, "Missing the AI line")
        XCTAssertEqual(line.label, Self.aiLine)
        XCTAssertEqual(CareCardUI.count(app, Self.identifier), 1)
        for identifier in identifiers {
            let above = CareCardUI.element(app, identifier)
            XCTAssertTrue(above.exists, "Missing element \(identifier)")
            XCTAssertLessThanOrEqual(above.frame.maxY, line.frame.minY + 0.5, "\(identifier) is not above the AI line")
        }
    }
}
