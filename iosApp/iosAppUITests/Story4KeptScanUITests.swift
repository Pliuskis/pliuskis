import XCTest

final class Story4KeptScanUITests: XCTestCase {

    private static let timeout: TimeInterval = 10
    private static let backSwipeAttempts = 3
    private static let backSwipeSettle: TimeInterval = 4

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testStory4_offlineIdentifyShowsTheKeptScanScreenAndBackToHomeShowsWelcome() {
        let app = launchScan(scenario: "scanFlowOffline", photos: 2)

        element(app, "camera.identify").tap()

        XCTAssertTrue(text(app, "You're offline").waitForExistence(timeout: Self.timeout))
        assertShown(app, [
            "You're offline",
            "We'll identify it when you're back and let you know.",
            "Waiting to identify",
            "2 photos saved on your phone",
        ])
        assertNotShown(app, ["Identifying your plant…", "Check your connection and try again."])
        XCTAssertEqual(element(app, "uiTestScenario.requestCount").label, "0")
        XCTAssertTrue(app.buttons["Back to home"].exists)

        app.buttons["Back to home"].tap()

        XCTAssertTrue(element(app, "welcome.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(text(app, "Scan a plant").exists)
        XCTAssertTrue(waitForNonExistence(element(app, "camera.screen")))
    }

    @MainActor
    func testStory4_backSwipeOnTheKeptScanScreenShowsWelcome() {
        let app = launchScan(scenario: "scanFlowOffline", photos: 2)
        element(app, "camera.identify").tap()
        XCTAssertTrue(text(app, "You're offline").waitForExistence(timeout: Self.timeout))

        swipeBackFromLeftEdge(app, until: "welcome.screen")

        XCTAssertTrue(element(app, "welcome.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(text(app, "Scan a plant").exists)
        XCTAssertTrue(waitForNonExistence(text(app, "You're offline")))
    }

    @MainActor
    func testStory4_unavailableAnswerShowsTheUnavailableKeptScanScreen() {
        let app = launchScan(scenario: "scanFlowOnline", photos: 1)
        element(app, "camera.identify").tap()
        XCTAssertTrue(text(app, "Identifying your plant…").waitForExistence(timeout: Self.timeout))

        element(app, "uiTestScenario.answerUnavailable").tap()

        XCTAssertTrue(text(app, "We can't identify plants right now").waitForExistence(timeout: Self.timeout))
        assertShown(app, [
            "We can't identify plants right now",
            "We'll identify it as soon as we can and let you know.",
            "Waiting to identify",
            "1 photo saved on your phone",
        ])
        assertNotShown(app, ["You're offline", "Check your connection and try again."])
        XCTAssertTrue(app.buttons["Back to home"].exists)
    }

    @MainActor
    func testStory4_noScreenShowsTheIdentifyPlaceholder() {
        let app = launchScan(scenario: "scanFlowOnline", photos: 1)

        element(app, "camera.identify").tap()

        XCTAssertTrue(text(app, "Identifying your plant…").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(text(app, "Pliuškis will name your plant here.").exists)
        XCTAssertFalse(element(app, "identifyPlaceholder.screen").exists)
        XCTAssertFalse(text(app, "Coming soon").exists)
    }

    @MainActor
    func testStory4_offlineIdentifyShowsNoPlaceholder() {
        let app = launchScan(scenario: "scanFlowOffline", photos: 1)

        element(app, "camera.identify").tap()

        XCTAssertTrue(text(app, "You're offline").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(text(app, "Pliuškis will name your plant here.").exists)
        XCTAssertFalse(element(app, "identifyPlaceholder.screen").exists)
        XCTAssertFalse(text(app, "Coming soon").exists)
    }

    @MainActor
    private func launchScan(scenario: String, photos: Int) -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", scenario]
        app.launch()
        XCTAssertTrue(element(app, "welcome.scan").waitForExistence(timeout: Self.timeout))
        element(app, "welcome.scan").tap()
        XCTAssertTrue(element(app, "camera.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(element(app, "camera.shutter").waitForExistence(timeout: Self.timeout))
        for taken in 1...photos {
            element(app, "camera.shutter").tap()
            XCTAssertTrue(waitForLabel(element(app, "camera.counter"), "\(taken) of 3 photos"))
        }
        return app
    }

    @MainActor
    private func swipeBackFromLeftEdge(_ app: XCUIApplication, until identifier: String) {
        let start = app.coordinate(withNormalizedOffset: CGVector(dx: 0, dy: 0.5))
        let end = app.coordinate(withNormalizedOffset: CGVector(dx: 0.9, dy: 0.5))
        var attempts = 0
        repeat {
            attempts += 1
            start.press(forDuration: 0.05, thenDragTo: end, withVelocity: .slow, thenHoldForDuration: 0.1)
        } while attempts < Self.backSwipeAttempts
            && !element(app, identifier).waitForExistence(timeout: Self.backSwipeSettle)
    }

    @MainActor
    private func assertShown(_ app: XCUIApplication, _ texts: [String]) {
        for value in texts {
            XCTAssertTrue(text(app, value).exists, "Missing text: \(value)")
        }
    }

    @MainActor
    private func assertNotShown(_ app: XCUIApplication, _ texts: [String]) {
        for value in texts {
            XCTAssertFalse(text(app, value).exists, "Unexpected text: \(value)")
        }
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
