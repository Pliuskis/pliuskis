import XCTest

final class Story4WrongPlantReportUITests: XCTestCase {

    private static let timeout: TimeInterval = 10
    private static let keepPhotosLabel = "Also keep my photo to improve plant matching"
    private static let sendReportLabel = "Send report"
    private static let sent = "Thanks, report sent"
    private static let sheetFailure = "Couldn't send the report. Check your connection and try again."
    private static let cardFailure = "Couldn't send the report."

    private static let reportSectionTexts = [
        "Report wrong plant",
        "Let us know this match is wrong.",
        "Optional. If unticked, your photo isn't kept.",
    ]

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testStory4_confidentSheetShowsReportSectionWithToggleOff() {
        let app = launch(scenario: "scanConfident", readyText: "Yes, that's it")

        app.buttons["Not my plant"].tap()

        assertReportSection(app)
        attachScreenshot(app, name: "scanConfident.reportSection")
    }

    @MainActor
    func testStory4_lowConfidenceNoneOfTheseSheetShowsReportSectionWithToggleOff() {
        let app = launch(scenario: "scanLowConfidence", readyText: "Is it one of these?")

        app.buttons["None of these"].tap()

        assertReportSection(app)
        attachScreenshot(app, name: "scanLowConfidence.reportSection")
    }

    @MainActor
    func testStory4_gardenPlantSheetShowsReportSectionWithToggleOff() {
        let app = launch(scenario: "scanGardenPlant", readyText: "Save with basic care")

        app.buttons["Not my plant"].tap()

        assertReportSection(app)
        attachScreenshot(app, name: "scanGardenPlant.reportSection")
    }

    @MainActor
    func testStory4_sendReportWithoutTickingSendsNoPhotosAndNoCorrection() {
        let app = launch(scenario: "scanConfident", readyText: "Yes, that's it")
        app.buttons["Not my plant"].tap()
        XCTAssertTrue(sendButton(app).waitForExistence(timeout: Self.timeout))
        XCTAssertEqual(sendButton(app).label, Self.sendReportLabel)
        XCTAssertEqual(keepPhotosToggle(app).label, Self.keepPhotosLabel)

        sendButton(app).tap()

        XCTAssertTrue(text(app, Self.sent).waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(waitForCounter(app, "uiTestScenario.reportCount", equals: "1"))
        XCTAssertEqual(counter(app, "uiTestScenario.lastReportKeepPhotos"), "false")
        XCTAssertEqual(counter(app, "uiTestScenario.lastReportPhotoCount"), "0")
        XCTAssertEqual(counter(app, "uiTestScenario.lastReportCorrection"), "")
        XCTAssertFalse(sendButton(app).exists)
        XCTAssertFalse(keepPhotosToggle(app).exists)
        XCTAssertTrue(element(app, "scan.sheet.retake").exists)
        XCTAssertTrue(element(app, "scan.sheet.searchByName").exists)
        attachScreenshot(app, name: "scanConfident.reportSent")
    }

    @MainActor
    func testStory4_sendReportWithToggleOnSendsBothPhotos() {
        let app = launch(scenario: "scanConfident", readyText: "Yes, that's it")
        app.buttons["Not my plant"].tap()
        XCTAssertTrue(keepPhotosToggle(app).waitForExistence(timeout: Self.timeout))

        keepPhotosToggle(app).tap()
        XCTAssertTrue(isOn(keepPhotosToggle(app)))
        sendButton(app).tap()

        XCTAssertTrue(text(app, Self.sent).waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(waitForCounter(app, "uiTestScenario.reportCount", equals: "1"))
        XCTAssertEqual(counter(app, "uiTestScenario.lastReportKeepPhotos"), "true")
        XCTAssertEqual(counter(app, "uiTestScenario.lastReportPhotoCount"), "2")
        XCTAssertEqual(counter(app, "uiTestScenario.lastReportCorrection"), "")
    }

    @MainActor
    func testStory4_tickingThenUntickingSendsNoPhotos() {
        let app = launch(scenario: "scanConfident", readyText: "Yes, that's it")
        app.buttons["Not my plant"].tap()
        XCTAssertTrue(keepPhotosToggle(app).waitForExistence(timeout: Self.timeout))

        keepPhotosToggle(app).tap()
        keepPhotosToggle(app).tap()
        sendButton(app).tap()

        XCTAssertTrue(waitForCounter(app, "uiTestScenario.reportCount", equals: "1"))
        XCTAssertEqual(counter(app, "uiTestScenario.lastReportKeepPhotos"), "false")
        XCTAssertEqual(counter(app, "uiTestScenario.lastReportPhotoCount"), "0")
    }

    @MainActor
    func testStory4_failedSendShowsFailureAndKeepsToggleOn() {
        let app = launch(scenario: "scanConfident", readyText: "Yes, that's it", failingReport: true)
        app.buttons["Not my plant"].tap()
        XCTAssertTrue(keepPhotosToggle(app).waitForExistence(timeout: Self.timeout))

        keepPhotosToggle(app).tap()
        sendButton(app).tap()

        XCTAssertTrue(text(app, Self.sheetFailure).waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(sendButton(app).waitForExistence(timeout: Self.timeout))
        XCTAssertEqual(sendButton(app).label, Self.sendReportLabel)
        XCTAssertEqual(keepPhotosToggle(app).label, Self.keepPhotosLabel)
        XCTAssertTrue(isOn(keepPhotosToggle(app)))
        XCTAssertFalse(text(app, Self.sent).exists)
        attachScreenshot(app, name: "scanConfident.reportFailed")
    }

    @MainActor
    func testStory4_sentReportStillShowsThanksWhenSheetIsOpenedAgain() {
        let app = launch(scenario: "scanConfident", readyText: "Yes, that's it")
        app.buttons["Not my plant"].tap()
        XCTAssertTrue(sendButton(app).waitForExistence(timeout: Self.timeout))
        sendButton(app).tap()
        XCTAssertTrue(text(app, Self.sent).waitForExistence(timeout: Self.timeout))

        app.swipeDown(velocity: .fast)
        XCTAssertTrue(waitForGone(text(app, "Not your plant?")))
        app.buttons["Not my plant"].tap()

        XCTAssertTrue(text(app, Self.sent).waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(sendButton(app).exists)
        XCTAssertEqual(counter(app, "uiTestScenario.reportCount"), "1")
    }

    @MainActor
    func testStory4_searchChoiceOfAnotherPlantSendsCorrectionAndCareCardShowsThanks() {
        let app = launch(scenario: "scanConfident", readyText: "Yes, that's it")
        app.buttons["Not my plant"].tap()

        searchAndChoose(app, query: "pothos", row: "Pothos, Epipremnum aureum")

        XCTAssertTrue(text(app, "Epipremnum aureum").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(text(app, "Pothos").exists)
        XCTAssertTrue(text(app, Self.sent).waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(waitForCounter(app, "uiTestScenario.reportCount", equals: "1"))
        XCTAssertEqual(counter(app, "uiTestScenario.lastReportCorrection"), "epipremnum-aureum")
        XCTAssertEqual(counter(app, "uiTestScenario.lastReportKeepPhotos"), "false")
        attachScreenshot(app, name: "scanConfident.correctionCareCard")
    }

    @MainActor
    func testStory4_searchChoiceWithFailingSenderShowsCouldntSendOnCareCard() {
        let app = launch(scenario: "scanConfident", readyText: "Yes, that's it", failingReport: true)
        app.buttons["Not my plant"].tap()

        searchAndChoose(app, query: "pothos", row: "Pothos, Epipremnum aureum")

        XCTAssertTrue(text(app, "Epipremnum aureum").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(text(app, Self.cardFailure).waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(text(app, Self.sent).exists)
    }

    @MainActor
    func testStory4_searchChoiceOfTheSuggestedPlantSendsNothing() {
        let app = launch(scenario: "scanConfident", readyText: "Yes, that's it")
        app.buttons["Not my plant"].tap()

        searchAndChoose(app, query: "monstera", row: "Monstera, Monstera deliciosa")

        XCTAssertTrue(
            CareCardUI.safetyTile(app, saying: "Toxic to cats and dogs").waitForExistence(timeout: Self.timeout)
        )
        XCTAssertEqual(counter(app, "uiTestScenario.reportCount"), "0")
        XCTAssertFalse(text(app, Self.sent).exists)
        XCTAssertFalse(text(app, Self.cardFailure).exists)
    }

    @MainActor
    func testStory4_noPlantSearchChoiceSendsNothing() {
        let app = launch(scenario: "scanNoPlant", readyText: "We couldn't find a plant in this photo")
        assertNotShown(app, ["Report wrong plant"])

        app.buttons["Search by name"].tap()
        searchAndChooseInOpenSearch(app, query: "pothos", row: "Pothos, Epipremnum aureum")

        XCTAssertTrue(text(app, "Epipremnum aureum").waitForExistence(timeout: Self.timeout))
        XCTAssertEqual(counter(app, "uiTestScenario.reportCount"), "0")
        XCTAssertFalse(text(app, Self.sent).exists)
    }

    @MainActor
    private func launch(scenario: String, readyText: String, failingReport: Bool = false) -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", scenario]
        if failingReport {
            app.launchArguments += ["-wrongPlantReport", "fail"]
        }
        app.launch()
        XCTAssertTrue(
            text(app, readyText).waitForExistence(timeout: Self.timeout),
            "\(scenario) did not show \"\(readyText)\""
        )
        return app
    }

    @MainActor
    private func assertReportSection(_ app: XCUIApplication) {
        XCTAssertTrue(text(app, "Not your plant?").waitForExistence(timeout: Self.timeout))
        assertShown(app, Self.reportSectionTexts)
        XCTAssertTrue(keepPhotosToggle(app).exists, "No toggle \(Self.keepPhotosLabel)")
        XCTAssertEqual(keepPhotosToggle(app).label, Self.keepPhotosLabel)
        XCTAssertFalse(isOn(keepPhotosToggle(app)), "The toggle starts on")
        XCTAssertTrue(sendButton(app).exists, "No Send report button")
        XCTAssertEqual(sendButton(app).label, Self.sendReportLabel)
        assertNoPercent(app)
    }

    @MainActor
    private func searchAndChoose(_ app: XCUIApplication, query: String, row label: String) {
        XCTAssertTrue(element(app, "scan.sheet.searchByName").waitForExistence(timeout: Self.timeout))
        element(app, "scan.sheet.searchByName").tap()
        searchAndChooseInOpenSearch(app, query: query, row: label)
    }

    @MainActor
    private func searchAndChooseInOpenSearch(_ app: XCUIApplication, query: String, row label: String) {
        let field = app.textFields["Plant name"]
        XCTAssertTrue(field.waitForExistence(timeout: Self.timeout))
        field.typeText(query)
        let found = row(app, label)
        XCTAssertTrue(found.waitForExistence(timeout: Self.timeout), "No row \(label)")
        found.tap()
    }

    @MainActor
    private func keepPhotosToggle(_ app: XCUIApplication) -> XCUIElement {
        element(app, "scan.sheet.keepPhotos")
    }

    @MainActor
    private func sendButton(_ app: XCUIApplication) -> XCUIElement {
        element(app, "scan.sheet.sendReport")
    }

    @MainActor
    private func isOn(_ toggle: XCUIElement) -> Bool {
        let value = String(describing: toggle.value ?? "").lowercased()
        return value == "1" || value == "on" || value == "true"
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
    private func assertNoPercent(_ app: XCUIApplication) {
        let withPercent = app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", "%"))
        XCTAssertEqual(withPercent.count, 0, "A label shows a percentage")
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
    private func row(_ app: XCUIApplication, _ label: String) -> XCUIElement {
        app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", label)).firstMatch
    }

    @MainActor
    private func element(_ app: XCUIApplication, _ identifier: String) -> XCUIElement {
        app.descendants(matching: .any)[identifier].firstMatch
    }

    @MainActor
    private func counter(_ app: XCUIApplication, _ identifier: String) -> String {
        element(app, identifier).label
    }

    @MainActor
    private func waitForCounter(_ app: XCUIApplication, _ identifier: String, equals value: String) -> Bool {
        let predicate = NSPredicate(format: "label == %@", value)
        let expectation = XCTNSPredicateExpectation(predicate: predicate, object: element(app, identifier))
        return XCTWaiter().wait(for: [expectation], timeout: Self.timeout) == .completed
    }

    @MainActor
    private func waitForGone(_ element: XCUIElement) -> Bool {
        let expectation = XCTNSPredicateExpectation(
            predicate: NSPredicate(format: "exists == false"),
            object: element
        )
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
