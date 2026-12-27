import XCTest

final class Plius120AnalyticsConsentUITests: XCTestCase {

    private static let timeout: TimeInterval = 10
    private static let title = "Help improve Pliuškis?"
    private static let body = "Share anonymous usage data, like how many scans find a plant. "
        + "Never your photos, name, email or location. You can change this any time in the account menu."

    override func setUpWithError() throws {
        continueAfterFailure = false
    }

    @MainActor
    func testPlius120_dialogShowsWordsAndBothButtonsWhileConsentIsUnknown() throws {
        let app = try launch(scenario: "signedInConsentUnknown")

        XCTAssertTrue(app.staticTexts[Self.title].waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label == %@", Self.body)).firstMatch.exists)
        XCTAssertTrue(app.buttons["Allow"].exists)
        XCTAssertTrue(app.buttons["Don't allow"].exists)
        XCTAssertEqual(element(app, "uiTestScenario.consent").label, "UNKNOWN")
    }

    @MainActor
    func testPlius120_dontAllowStoresDeniedAndClosesTheDialog() throws {
        let app = try launch(scenario: "signedInConsentUnknown")
        XCTAssertTrue(app.buttons["Don't allow"].waitForExistence(timeout: Self.timeout))

        app.buttons["Don't allow"].tap()

        XCTAssertEqual(element(app, "uiTestScenario.consent").label, "DENIED")
        XCTAssertTrue(app.staticTexts[Self.title].waitForNonExistence(timeout: Self.timeout))
        element(app, "account.menu").tap()
        XCTAssertTrue(element(app, "account.signOut").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(app.staticTexts[Self.title].exists)
    }

    @MainActor
    func testPlius120_allowStoresGrantedAndClosesTheDialog() throws {
        let app = try launch(scenario: "signedInConsentUnknown")
        XCTAssertTrue(app.buttons["Allow"].waitForExistence(timeout: Self.timeout))

        app.buttons["Allow"].tap()

        XCTAssertEqual(element(app, "uiTestScenario.consent").label, "GRANTED")
        XCTAssertTrue(app.staticTexts[Self.title].waitForNonExistence(timeout: Self.timeout))
    }

    @MainActor
    func testPlius120_dialogDoesNotShowWhenConsentIsAlreadyAnswered() throws {
        for scenario in ["signedInConsentGranted", "signedInConsentDenied"] {
            let app = try launch(scenario: scenario)
            XCTAssertFalse(app.staticTexts[Self.title].exists, "Dialog shown in \(scenario)")
            app.terminate()
        }
    }

    @MainActor
    func testPlius120_menuToggleIsOnWhenGrantedAndOffWhenDenied() throws {
        let granted = try launch(scenario: "signedInConsentGranted")
        element(granted, "account.menu").tap()
        let grantedToggle = element(granted, "account.shareUsageData")
        XCTAssertTrue(grantedToggle.waitForExistence(timeout: Self.timeout))
        XCTAssertEqual(grantedToggle.label, "Share usage data")
        XCTAssertTrue(grantedToggle.isSelected)
        granted.terminate()

        let denied = try launch(scenario: "signedInConsentDenied")
        element(denied, "account.menu").tap()
        let deniedToggle = element(denied, "account.shareUsageData")
        XCTAssertTrue(deniedToggle.waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(deniedToggle.isSelected)
    }

    @MainActor
    func testPlius120_tappingTheToggleFlipsTheStoredConsent() throws {
        let app = try launch(scenario: "signedInConsentGranted")
        element(app, "account.menu").tap()
        XCTAssertTrue(element(app, "account.shareUsageData").waitForExistence(timeout: Self.timeout))

        element(app, "account.shareUsageData").tap()
        XCTAssertEqual(element(app, "uiTestScenario.consent").label, "DENIED")

        element(app, "account.menu").tap()
        XCTAssertTrue(element(app, "account.shareUsageData").waitForExistence(timeout: Self.timeout))
        element(app, "account.shareUsageData").tap()
        XCTAssertEqual(element(app, "uiTestScenario.consent").label, "GRANTED")
    }

    @MainActor
    private func launch(scenario: String) throws -> XCUIApplication {
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #else
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", scenario]
        app.launch()
        XCTAssertTrue(element(app, "welcome.scan").waitForExistence(timeout: Self.timeout))
        return app
        #endif
    }

    @MainActor
    private func element(_ app: XCUIApplication, _ identifier: String) -> XCUIElement {
        app.descendants(matching: .any)[identifier].firstMatch
    }
}
