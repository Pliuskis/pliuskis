import XCTest

final class Story4ScanProgressUITests: XCTestCase {

    private static let timeout: TimeInterval = 10
    private static let slowTimeout: TimeInterval = 15
    private static let backSwipeAttempts = 3
    private static let backSwipeSettle: TimeInterval = 4

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testStory4_identifyShowsTheStepsAndCancelReturnsToTheCameraWithItsPhotos() {
        let app = launchScan(photos: 2)

        element(app, "camera.identify").tap()

        XCTAssertTrue(text(app, "Identifying your plant…").waitForExistence(timeout: Self.timeout))
        assertShown(app, ["Identifying your plant…", "Uploading photos…", "Finding matches", "Checking care"])
        XCTAssertTrue(app.buttons["Cancel"].exists)
        XCTAssertEqual(element(app, "uiTestScenario.requestCount").label, "1")
        XCTAssertEqual(element(app, "uiTestScenario.requestPhotos").label, "2")

        element(app, "uiTestScenario.photosSent").tap()

        XCTAssertTrue(text(app, "Photos uploaded").waitForExistence(timeout: Self.timeout))
        assertShown(app, ["Photos uploaded", "Finding matches…", "Checking care"])
        assertNotShown(app, ["Uploading photos…"])

        app.buttons["Cancel"].tap()

        XCTAssertTrue(element(app, "camera.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(waitForLabel(element(app, "camera.counter"), "2 of 3 photos"))
        XCTAssertFalse(text(app, "Identifying your plant…").exists)
    }

    @MainActor
    func testStory4_backSwipeOnTheAnalysingScreenReturnsToTheCameraWithItsPhotos() {
        let app = launchScan(photos: 2)
        element(app, "camera.identify").tap()
        XCTAssertTrue(text(app, "Identifying your plant…").waitForExistence(timeout: Self.timeout))

        swipeBackFromLeftEdge(app, until: "camera.screen")

        XCTAssertTrue(element(app, "camera.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(waitForLabel(element(app, "camera.counter"), "2 of 3 photos"))
        XCTAssertFalse(text(app, "Identifying your plant…").exists)
    }

    @MainActor
    func testStory4_slowScanShowsTheNoteAndTryAgainSendsTheSamePhotosAgain() {
        let app = launchScan(photos: 2)
        element(app, "camera.identify").tap()
        XCTAssertTrue(text(app, "Identifying your plant…").waitForExistence(timeout: Self.timeout))
        assertNotShown(app, ["Taking longer than usual"])

        XCTAssertTrue(text(app, "Taking longer than usual").waitForExistence(timeout: Self.slowTimeout))
        assertShown(app, ["Taking longer than usual", "Your photos are saved. Try again, or keep waiting."])
        XCTAssertTrue(app.buttons["Try again"].exists)
        XCTAssertTrue(app.buttons["Cancel"].exists)
        XCTAssertEqual(element(app, "uiTestScenario.requestCount").label, "1")

        app.buttons["Try again"].tap()

        XCTAssertTrue(waitForLabel(element(app, "uiTestScenario.requestCount"), "2"))
        XCTAssertEqual(element(app, "uiTestScenario.requestPhotos").label, "2,2")
        XCTAssertTrue(waitForNonExistence(text(app, "Taking longer than usual")))
        assertNotShown(app, ["Your photos are saved. Try again, or keep waiting."])
        assertShown(app, ["Uploading photos…"])
    }

    @MainActor
    func testStory4_identifiedAnswerShowsCheckingCareThenTheResultAndBackToCameraClearsTheCamera() {
        let app = launchScan(photos: 1)
        element(app, "camera.identify").tap()
        XCTAssertTrue(text(app, "Identifying your plant…").waitForExistence(timeout: Self.timeout))

        element(app, "uiTestScenario.answerIdentified").tap()

        XCTAssertTrue(text(app, "Matches found").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(text(app, "Checking care…").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(text(app, "Yes, that's it").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(text(app, "Identifying your plant…").exists)

        app.buttons["Back to camera"].tap()

        XCTAssertTrue(element(app, "camera.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(waitForLabel(element(app, "camera.counter"), "0 of 3 photos"))
    }

    @MainActor
    func testStory4_twoNoPlantScansInARowShowTheCameraTips() {
        let app = launchScan(photos: 1)

        noPlantScanThenRetake(app)

        XCTAssertTrue(element(app, "camera.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(waitForLabel(element(app, "camera.counter"), "0 of 3 photos"))
        XCTAssertFalse(text(app, "Tips for a clearer photo").exists)

        element(app, "camera.gallery").tap()
        XCTAssertTrue(waitForLabel(element(app, "camera.counter"), "1 of 3 photos"))
        noPlantScanThenRetake(app)

        XCTAssertTrue(text(app, "Tips for a clearer photo").waitForExistence(timeout: Self.timeout))
        XCTAssertEqual(element(app, "uiTestScenario.requestCount").label, "2")
    }

    @MainActor
    private func noPlantScanThenRetake(_ app: XCUIApplication) {
        element(app, "camera.identify").tap()
        XCTAssertTrue(text(app, "Identifying your plant…").waitForExistence(timeout: Self.timeout))
        element(app, "uiTestScenario.answerNoPlant").tap()
        XCTAssertTrue(text(app, "We couldn't find a plant in this photo").waitForExistence(timeout: Self.timeout))
        app.buttons["Retake photo"].tap()
    }

    @MainActor
    private func launchScan(photos: Int) -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", "scanFlowOnline"]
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
