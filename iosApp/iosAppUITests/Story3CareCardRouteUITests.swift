import XCTest

final class Story3CareCardRouteUITests: XCTestCase {

    private static let toxic = "Toxic to cats and dogs"
    private static let unknown = "Unknown, treat as toxic"
    private static let requests = "uiTestScenario.careCardRequests"
    private static let monstera = "monstera-deliciosa"
    private static let pothos = "epipremnum-aureum"

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testStory3_yesRequestsTheConfirmedPlantOnceAndShowsItsCard() {
        let app = openMonstera()

        assertCard(app, saying: Self.toxic)
        assertRequests(app, [Self.monstera])
    }

    @MainActor
    func testStory3_choosingMiniMonsteraRequestsItAndShowsItsCard() {
        let app = launch("scanLowConfidence", ready: "scan.option.rhaphidophora-tetrasperma")

        CareCardUI.element(app, "scan.option.rhaphidophora-tetrasperma").tap()

        assertCard(app, saying: Self.unknown)
        assertRequests(app, ["rhaphidophora-tetrasperma"])
    }

    @MainActor
    func testStory3_savingAGardenPlantShowsGeneralGuidance() {
        let app = launch("scanGardenPlant", ready: "Save with basic care")

        app.buttons["Save with basic care"].tap()

        assertCard(app, saying: Self.unknown)
        assertRequests(app, ["hydrangea-macrophylla"])
        XCTAssertTrue(CareCardUI.element(app, "careCard.chip").exists)
        XCTAssertTrue(CareCardUI.element(app, "careCard.notice").label.contains("General guidance"))
    }

    @MainActor
    func testStory3_searchFromNoPlantShowsTheCardAndBackKeepsTheSearch() {
        let app = launch("scanNoPlant", ready: "Search by name")
        app.buttons["Search by name"].tap()
        choosePothos(app)

        assertCard(app, saying: Self.toxic)
        XCTAssertEqual(CareCardUI.element(app, "careCard.name").label, "Pothos")
        assertRequests(app, [Self.pothos])

        goBack(app)

        XCTAssertTrue(app.textFields["Plant name"].waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertEqual(app.textFields["Plant name"].value as? String, "pothos")
        XCTAssertTrue(app.buttons["Pothos, Epipremnum aureum"].exists)
    }

    @MainActor
    func testStory3_aSentReportIsShownOverTheCardAndRedrawsWithoutASecondRequest() {
        assertCorrection(failing: false, message: "Thanks, report sent")
    }

    @MainActor
    func testStory3_aFailedReportIsShownOverTheCardAndTheCardStays() {
        assertCorrection(failing: true, message: "Couldn't send the report.")
    }

    @MainActor
    func testStory3_aReadyScanFromItsNotificationOpensTheCardAndBackReturnsToTheResult() {
        let app = launch("readyScanNotification", ready: "uiTestScenario.deliverNotificationTap")
        CareCardUI.element(app, "uiTestScenario.deliverNotificationTap").tap()
        XCTAssertTrue(app.buttons["Yes, that's it"].waitForExistence(timeout: CareCardUI.timeout))

        app.buttons["Yes, that's it"].tap()
        assertCard(app, saying: Self.toxic)
        goBack(app)

        XCTAssertTrue(app.buttons["Yes, that's it"].waitForExistence(timeout: CareCardUI.timeout))
    }

    @MainActor
    func testStory3_theBackSwipeReturnsToTheResult() {
        let app = openMonstera()
        assertCard(app, saying: Self.toxic)

        let edge = app.coordinate(withNormalizedOffset: CGVector(dx: 0, dy: 0.5))
        let right = app.coordinate(withNormalizedOffset: CGVector(dx: 0.9, dy: 0.5))
        edge.press(forDuration: 0.05, thenDragTo: right)

        XCTAssertTrue(app.buttons["Yes, that's it"].waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertTrue(waitForGone(CareCardUI.element(app, CareCardUI.safety)))
    }

    @MainActor
    func testStory3_aKeptCardIsShownAtOnceAndTheAnswerReplacesItInPlace() {
        let app = openMonstera(script: "kept")
        assertCard(app, saying: Self.toxic)
        assertRequests(app, [Self.monstera])
        XCTAssertFalse(CareCardUI.element(app, "careCard.loading").exists)
        let placement = CareCardUI.element(app, "careCard.placement")
        XCTAssertTrue(placement.label.contains("Bright light, no midday sun."))
        let top = CareCardUI.element(app, CareCardUI.safety).frame.minY
        CareCardUI.scroll(app, by: 160)
        let scrolled = CareCardUI.element(app, CareCardUI.safety).frame.minY
        XCTAssertLessThan(scrolled, top - 50, "The card did not scroll")

        CareCardUI.element(app, "uiTestScenario.answerHalfShade").tap()

        XCTAssertTrue(waitFor(placement, "label CONTAINS %@", "Half shade."))
        XCTAssertFalse(placement.label.contains("Bright light"))
        XCTAssertEqual(CareCardUI.element(app, CareCardUI.safety).frame.minY, scrolled, accuracy: 1)
        assertRequests(app, [Self.monstera])
    }

    @MainActor
    func testStory3_tryAgainAfterAFailureSendsOneMoreRequestAndShowsTheCard() {
        let app = openMonstera(script: "failing")
        assertError(app, "We couldn't open this care card")
        assertRequests(app, [Self.monstera])

        CareCardUI.element(app, "uiTestScenario.answerCareCard").tap()
        CareCardUI.element(app, "careCard.retry").tap()

        assertCard(app, saying: Self.toxic)
        assertRequests(app, [Self.monstera, Self.monstera])
    }

    @MainActor
    func testStory3_openingThePlantAgainAfterAFailureSendsOneMoreRequest() {
        let app = openMonstera(script: "failing")
        assertError(app, "We couldn't open this care card")
        goBack(app)
        XCTAssertTrue(app.buttons["Yes, that's it"].waitForExistence(timeout: CareCardUI.timeout))

        app.buttons["Yes, that's it"].tap()

        assertError(app, "We couldn't open this care card")
        assertRequests(app, [Self.monstera, Self.monstera])
    }

    @MainActor
    func testStory3_goingOnlineSendsOneRequestAndShowsTheCard() {
        let app = openMonstera(script: "offline")
        assertError(app, "You're offline")
        assertRequests(app, [])

        CareCardUI.element(app, "uiTestScenario.goOnline").tap()

        assertCard(app, saying: Self.toxic)
        assertRequests(app, [Self.monstera])
    }

    @MainActor
    func testStory3_goingOnlineAfterLeavingTheCardSendsNoRequest() {
        let app = openMonstera(script: "offline")
        assertError(app, "You're offline")
        goBack(app)
        XCTAssertTrue(app.buttons["Yes, that's it"].waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertTrue(waitForGone(CareCardUI.element(app, "careCard.error.title")))

        CareCardUI.element(app, "uiTestScenario.goOnline").tap()

        let anyRequest = XCTNSPredicateExpectation(
            predicate: NSPredicate(format: "label != ''"),
            object: CareCardUI.element(app, Self.requests)
        )
        XCTAssertEqual(XCTWaiter().wait(for: [anyRequest], timeout: 2), .timedOut)
    }

    @MainActor
    private func openMonstera(script: String? = nil) -> XCUIApplication {
        let app = launch("scanConfident", ready: "Yes, that's it", extra: script.map { ["-careCardScript", $0] } ?? [])
        app.buttons["Yes, that's it"].tap()
        return app
    }

    @MainActor
    private func launch(_ scenario: String, ready: String, extra: [String] = []) -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", scenario] + extra
        app.launch()
        XCTAssertTrue(CareCardUI.element(app, ready).waitForExistence(timeout: CareCardUI.timeout), "No \(ready)")
        return app
    }

    @MainActor
    private func choosePothos(_ app: XCUIApplication) {
        let field = app.textFields["Plant name"]
        XCTAssertTrue(field.waitForExistence(timeout: CareCardUI.timeout))
        field.typeText("pothos")
        let row = app.buttons["Pothos, Epipremnum aureum"]
        XCTAssertTrue(row.waitForExistence(timeout: CareCardUI.timeout))
        row.tap()
    }

    @MainActor
    private func assertCorrection(failing: Bool, message: String) {
        let app = launch(
            "scanConfident",
            ready: "Not my plant",
            extra: failing ? ["-wrongPlantReport", "fail"] : []
        )
        app.buttons["Not my plant"].tap()
        let search = CareCardUI.element(app, "scan.sheet.searchByName")
        XCTAssertTrue(search.waitForExistence(timeout: CareCardUI.timeout))
        search.tap()
        choosePothos(app)

        XCTAssertTrue(app.staticTexts[message].waitForExistence(timeout: CareCardUI.timeout))
        assertCard(app, saying: Self.toxic)
        XCTAssertTrue(waitForGone(app.staticTexts[message]))
        assertCard(app, saying: Self.toxic)
        assertRequests(app, [Self.pothos])
    }

    @MainActor
    private func assertCard(_ app: XCUIApplication, saying headline: String) {
        XCTAssertTrue(
            CareCardUI.safetyTile(app, saying: headline).waitForExistence(timeout: CareCardUI.timeout),
            "No care card saying \(headline)"
        )
    }

    @MainActor
    private func assertError(_ app: XCUIApplication, _ title: String) {
        let shown = CareCardUI.element(app, "careCard.error.title")
        XCTAssertTrue(shown.waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertEqual(shown.label, title)
    }

    @MainActor
    private func assertRequests(_ app: XCUIApplication, _ speciesIds: [String]) {
        let shown = CareCardUI.element(app, Self.requests)
        XCTAssertTrue(waitFor(shown, "label == %@", speciesIds.joined(separator: ",")), "Requests: \(shown.label)")
    }

    @MainActor
    private func waitFor(_ element: XCUIElement, _ format: String, _ value: String) -> Bool {
        let expectation = XCTNSPredicateExpectation(
            predicate: NSPredicate(format: format, value),
            object: element
        )
        return XCTWaiter().wait(for: [expectation], timeout: CareCardUI.timeout) == .completed
    }

    @MainActor
    private func waitForGone(_ element: XCUIElement) -> Bool {
        let expectation = XCTNSPredicateExpectation(
            predicate: NSPredicate(format: "exists == false"),
            object: element
        )
        return XCTWaiter().wait(for: [expectation], timeout: CareCardUI.timeout) == .completed
    }

    @MainActor
    private func goBack(_ app: XCUIApplication) {
        app.navigationBars.buttons.element(boundBy: 0).tap()
    }
}
