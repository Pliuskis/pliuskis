import XCTest

final class Story6ReadyScanUITests: XCTestCase {

    private static let timeout: TimeInterval = 10

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testStory6_notificationTapShowsTheResultAndGoingBackShowsTheStartScreen() {
        let app = launch(scenario: "readyScanNotification")
        XCTAssertTrue(element(app, "welcome.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(text(app, "Yes, that's it").exists)

        element(app, "uiTestScenario.deliverNotificationTap").tap()

        XCTAssertTrue(text(app, "Yes, that's it").waitForExistence(timeout: Self.timeout))

        app.navigationBars.buttons.element(boundBy: 0).tap()

        XCTAssertTrue(element(app, "welcome.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(waitForNonExistence(text(app, "Yes, that's it")))
    }

    @MainActor
    func testStory6_backToCameraAfterANotificationTapShowsAnEmptyCamera() {
        let app = launch(scenario: "readyScanNotification")
        XCTAssertTrue(element(app, "welcome.screen").waitForExistence(timeout: Self.timeout))
        element(app, "uiTestScenario.deliverNotificationTap").tap()
        XCTAssertTrue(text(app, "Yes, that's it").waitForExistence(timeout: Self.timeout))

        app.buttons["Back to camera"].tap()

        XCTAssertTrue(element(app, "camera.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(waitForLabel(element(app, "camera.counter"), "0 of 3 photos"))
    }

    @MainActor
    func testStory6_deliveringTheSameTapAgainShowsTheStartScreenAndNoResult() {
        let app = launch(scenario: "readyScanNotification")
        XCTAssertTrue(element(app, "welcome.screen").waitForExistence(timeout: Self.timeout))
        element(app, "uiTestScenario.deliverNotificationTap").tap()
        XCTAssertTrue(text(app, "Yes, that's it").waitForExistence(timeout: Self.timeout))
        app.navigationBars.buttons.element(boundBy: 0).tap()
        XCTAssertTrue(element(app, "welcome.screen").waitForExistence(timeout: Self.timeout))

        element(app, "uiTestScenario.deliverNotificationTap").tap()

        XCTAssertTrue(element(app, "welcome.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(waitForNonExistence(text(app, "Yes, that's it")))
        XCTAssertTrue(element(app, "welcome.screen").exists)
    }

    @MainActor
    func testStory6_coldStartWithAReadyScanShowsItsResultAndTheNextLaunchShowsTheStartScreen() {
        let first = launch(
            scenario: "readyScanColdStart",
            extra: ["-uiTestResetKeptScans", "YES", "-uiTestSeedReadyScan", "noPlant"]
        )
        XCTAssertTrue(element(first, "welcome.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(text(first, "We couldn't find a plant in this photo").exists)
        first.terminate()

        let second = launch(scenario: "readyScanColdStart")

        XCTAssertTrue(text(second, "We couldn't find a plant in this photo").waitForExistence(timeout: Self.timeout))
        second.terminate()

        let third = launch(scenario: "readyScanColdStart")

        XCTAssertTrue(element(third, "welcome.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(text(third, "We couldn't find a plant in this photo").exists)
    }

    @MainActor
    private func launch(scenario: String, extra: [String] = []) -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", scenario] + extra
        app.launch()
        return app
    }

    @MainActor
    private func text(_ app: XCUIApplication, _ value: String) -> XCUIElement {
        let predicate = NSPredicate(
            format: "label == %@ OR label BEGINSWITH %@ OR label CONTAINS %@ OR label ENDSWITH %@",
            value,
            value + ", ",
            ", " + value + ",",
            ", " + value
        )
        return app.descendants(matching: .any).matching(predicate).firstMatch
    }

    @MainActor
    private func element(_ app: XCUIApplication, _ identifier: String) -> XCUIElement {
        app.descendants(matching: .any)[identifier].firstMatch
    }

    @MainActor
    private func waitForLabel(_ element: XCUIElement, _ label: String) -> Bool {
        let expectation = XCTNSPredicateExpectation(
            predicate: NSPredicate(format: "exists == true AND label == %@", label),
            object: element
        )
        return XCTWaiter().wait(for: [expectation], timeout: Self.timeout) == .completed
    }

    @MainActor
    private func waitForNonExistence(_ element: XCUIElement) -> Bool {
        let expectation = XCTNSPredicateExpectation(predicate: NSPredicate(format: "exists == false"), object: element)
        return XCTWaiter().wait(for: [expectation], timeout: Self.timeout) == .completed
    }
}
