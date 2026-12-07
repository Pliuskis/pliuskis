import XCTest

final class Story4CameraNavigationUITests: XCTestCase {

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
    func testStory4_scanAPlantOpensTheCameraOffOnTheSimulator() {
        let app = launchWelcome()

        openCamera(app)

        XCTAssertFalse(element(app, "scanEntry.screen").exists)
        XCTAssertFalse(element(app, "cameraExplainer.screen").exists)
        XCTAssertTrue(hasText(app, "The camera is off"))
        XCTAssertTrue(hasText(app, "You can still choose photos from your gallery."))
        XCTAssertEqual(element(app, "camera.gallery").label, "Choose from gallery")
        XCTAssertFalse(element(app, "camera.shutter").exists)
        XCTAssertFalse(element(app, "camera.flash").exists)
        XCTAssertEqual(element(app, "camera.counter").label, "0 of 3 photos")
    }

    @MainActor
    func testStory4_closeCameraReturnsToWelcome() {
        let app = launchWelcome()
        openCamera(app)
        let close = element(app, "camera.close")
        XCTAssertEqual(close.label, "Close camera")

        close.tap()

        XCTAssertTrue(element(app, "welcome.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(waitForNonExistence(element(app, "camera.screen")))
    }

    @MainActor
    func testStory4_backSwipeReturnsToWelcome() {
        let app = launchWelcome()
        openCamera(app)

        swipeBackFromLeftEdge(app)

        XCTAssertTrue(element(app, "welcome.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(waitForNonExistence(element(app, "camera.screen")))
    }

    @MainActor
    func testStory4_identifyOpensTheScanAndCancelKeepsThePhoto() {
        let app = launchWelcome(scenario: "scanFlowOnline")
        openCamera(app)
        element(app, "camera.gallery").tap()
        XCTAssertTrue(waitForLabel(element(app, "camera.counter"), "1 of 3 photos"))
        let identify = element(app, "camera.identify")
        XCTAssertEqual(identify.label, "Identify (1 photo)")

        identify.tap()

        XCTAssertTrue(hasTextEventually(app, "Identifying your plant…"))
        XCTAssertFalse(hasText(app, "Pliuškis will name your plant here."))
        XCTAssertFalse(element(app, "identifyPlaceholder.screen").exists)
        let cancel = app.buttons["Cancel"]
        XCTAssertTrue(cancel.exists)

        cancel.tap()

        XCTAssertTrue(element(app, "camera.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(waitForLabel(element(app, "camera.counter"), "1 of 3 photos"))
        XCTAssertEqual(element(app, "camera.identify").label, "Identify (1 photo)")
        XCTAssertFalse(hasText(app, "Identifying your plant…"))
    }

    @MainActor
    private func launchWelcome(scenario: String = "welcomeCameraGranted") -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", scenario]
        app.launch()
        XCTAssertTrue(element(app, "welcome.scan").waitForExistence(timeout: Self.timeout))
        return app
    }

    @MainActor
    private func openCamera(_ app: XCUIApplication) {
        element(app, "welcome.scan").tap()
        XCTAssertTrue(element(app, "camera.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(element(app, "camera.counter").waitForExistence(timeout: Self.timeout))
    }

    @MainActor
    private func swipeBackFromLeftEdge(_ app: XCUIApplication) {
        let start = app.coordinate(withNormalizedOffset: CGVector(dx: 0, dy: 0.5))
        let end = app.coordinate(withNormalizedOffset: CGVector(dx: 0.9, dy: 0.5))
        let welcome = element(app, "welcome.screen")
        var attempts = 0
        repeat {
            attempts += 1
            start.press(forDuration: 0.05, thenDragTo: end, withVelocity: .slow, thenHoldForDuration: 0.1)
        } while attempts < Self.backSwipeAttempts
            && !welcome.waitForExistence(timeout: Self.backSwipeSettle)
            && element(app, "camera.screen").exists
    }

    @MainActor
    private func element(_ app: XCUIApplication, _ identifier: String) -> XCUIElement {
        app.descendants(matching: .any)[identifier].firstMatch
    }

    @MainActor
    private func hasText(_ app: XCUIApplication, _ text: String) -> Bool {
        app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", text)).firstMatch.exists
    }

    @MainActor
    private func hasTextEventually(_ app: XCUIApplication, _ text: String) -> Bool {
        app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", text)).firstMatch
            .waitForExistence(timeout: Self.timeout)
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
