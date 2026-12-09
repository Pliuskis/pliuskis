import XCTest

final class Story2UnavailableOnDeviceUITests: XCTestCase {

    private static let timeout: TimeInterval = 10

    private static let title = "Scanning isn't available on this device."

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testStory2_unavailableOnDeviceShowsTryAgainWithoutRetakePhoto() {
        let app = launch()

        XCTAssertTrue(app.buttons["Try again"].exists)
        XCTAssertFalse(app.buttons["Retake photo"].exists)
        XCTAssertFalse(text(app, "Please try again.").exists)
        attachScreenshot(app, name: "scanUnavailableOnDevice")
    }

    @MainActor
    func testStory2_unavailableOnDeviceTryAgainRetriesOnce() {
        let app = launch()

        app.buttons["Try again"].tap()

        XCTAssertTrue(waitForCounter(app, "uiTestScenario.retryCount", equals: "1"))
        XCTAssertEqual(element(app, "uiTestScenario.retakeCount").label, "0")
    }

    @MainActor
    private func launch() -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", "scanUnavailableOnDevice"]
        app.launch()
        XCTAssertTrue(
            text(app, Self.title).waitForExistence(timeout: Self.timeout),
            "scanUnavailableOnDevice did not show \"\(Self.title)\""
        )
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
    private func waitForCounter(_ app: XCUIApplication, _ identifier: String, equals value: String) -> Bool {
        let predicate = NSPredicate(format: "label == %@", value)
        let expectation = XCTNSPredicateExpectation(predicate: predicate, object: element(app, identifier))
        return XCTWaiter().wait(for: [expectation], timeout: Self.timeout) == .completed
    }

    @MainActor
    private func attachScreenshot(_ app: XCUIApplication, name: String) {
        let attachment = XCTAttachment(screenshot: app.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }
}
