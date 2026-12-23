import XCTest

final class Story4SearchByNameUITests: XCTestCase {

    private static let timeout: TimeInterval = 10

    private static let monstera = "Monstera, Monstera deliciosa"
    private static let snakePlant = "Snake plant, Dracaena trifasciata"
    private static let swissCheeseVine = "Swiss cheese vine, Monstera adansonii"
    private static let miniMonstera = "Mini monstera, Rhaphidophora tetrasperma"

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testStory4_noPlantSearchByNameOpensTheSearchScreenWithFocus() {
        let app = launch(scenario: "scanNoPlant", readyText: "We couldn't find a plant in this photo")

        app.buttons["Search by name"].tap()

        assertSearchScreenOpen(app)
        assertNotShown(app, ["Coming soon"])
    }

    @MainActor
    func testStory4_confidentNotMyPlantThenSheetSearchByNameOpensTheSearchScreen() {
        let app = launch(scenario: "scanConfident", readyText: "Yes, that's it")

        app.buttons["Not my plant"].tap()
        XCTAssertTrue(text(app, "Not your plant?").waitForExistence(timeout: Self.timeout))
        element(app, "scan.sheet.searchByName").tap()

        assertSearchScreenOpen(app)
        assertNotShown(app, ["Coming soon", "Not your plant?"])
    }

    @MainActor
    func testStory4_lowConfidenceNoneOfTheseThenSearchByNameOpensTheSearchScreen() {
        let app = launch(scenario: "scanLowConfidence", readyText: "Is it one of these?")

        app.buttons["None of these"].tap()
        XCTAssertTrue(text(app, "Not your plant?").waitForExistence(timeout: Self.timeout))
        element(app, "scan.sheet.searchByName").tap()

        assertSearchScreenOpen(app)
        assertNotShown(app, ["Coming soon", "Not your plant?"])
    }

    @MainActor
    func testStory4_oneLetterShowsNoSuggestionsAndNoMatch() {
        let app = openSearchFromNoPlant()
        attachScreenshot(app, name: "search.empty")

        searchField(app).typeText("m")

        assertNoSuggestions(app)
        assertNotShown(app, ["No match"])
    }

    @MainActor
    func testStory4_twoLettersShowSuggestionsInRankOrder() {
        let app = openSearchFromNoPlant()

        searchField(app).typeText("mo")

        assertRowsInOrder(app, [Self.monstera, Self.snakePlant, Self.swissCheeseVine, Self.miniMonstera])
        assertNotShown(app, ["No match"])
        assertNoPercent(app)
    }

    @MainActor
    func testStory4_monstQueryShowsTheThreeMonsterasInRankOrder() {
        let app = openSearchFromNoPlant()

        searchField(app).typeText("monst")

        assertRowsInOrder(app, [Self.monstera, Self.swissCheeseVine, Self.miniMonstera])
        attachScreenshot(app, name: "search.monst")
    }

    @MainActor
    func testStory4_typoQueryStillFindsMonstera() {
        let app = openSearchFromNoPlant()

        searchField(app).typeText("monstrea")

        XCTAssertTrue(row(app, Self.monstera).waitForExistence(timeout: Self.timeout))
        assertShown(app, ["Monstera", "Monstera deliciosa"])
    }

    @MainActor
    func testStory4_suggestionRowIsOneAccessibilityElementWithHeadingAndLatinName() {
        let app = openSearchFromNoPlant()

        searchField(app).typeText("monstrea")

        let monstera = row(app, Self.monstera)
        XCTAssertTrue(monstera.waitForExistence(timeout: Self.timeout))
        XCTAssertEqual(monstera.label, Self.monstera)
        XCTAssertEqual(monstera.descendants(matching: .staticText).count, 0)
    }

    @MainActor
    func testStory4_choosingAPlantOpensItsCareCardAndBackReturnsToTheSameSearch() {
        let app = openSearchFromNoPlant()
        searchField(app).typeText("monstrea")
        XCTAssertTrue(row(app, Self.monstera).waitForExistence(timeout: Self.timeout))

        row(app, Self.monstera).tap()

        XCTAssertTrue(
            CareCardUI.safetyTile(app, saying: "Toxic to cats and dogs").waitForExistence(timeout: Self.timeout)
        )
        assertShown(app, ["Monstera", "Monstera deliciosa"])
        assertNotShown(app, ["Basic care only"])

        goBack(app)

        XCTAssertTrue(searchField(app).waitForExistence(timeout: Self.timeout))
        XCTAssertEqual(searchField(app).value as? String, "monstrea")
        XCTAssertTrue(row(app, Self.monstera).waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(CareCardUI.element(app, CareCardUI.safety).exists)
    }

    @MainActor
    func testStory4_noMatchShowsMessageAndRetakePhotoRunsRetakeOnceAndLeavesTheSearch() {
        let app = openSearchFromNoPlant()

        searchField(app).typeText("spiky tree")

        XCTAssertTrue(text(app, "No match").waitForExistence(timeout: Self.timeout))
        assertShown(app, [
            "No match",
            "Try the Latin name or retake the photo.",
            "Common or Latin name. Small typos are fine.",
        ])
        XCTAssertTrue(app.buttons["Retake photo"].exists)
        assertNoSuggestions(app)
        attachScreenshot(app, name: "search.noMatch")
        XCTAssertEqual(counter(app, "uiTestScenario.retakeCount"), "0")

        app.buttons["Retake photo"].tap()

        XCTAssertTrue(waitForCounter(app, "uiTestScenario.retakeCount", equals: "1"))
        XCTAssertTrue(waitForGone(searchField(app)))
    }

    @MainActor
    func testStory4_clearSearchEmptiesTheFieldAndHidesTheSuggestions() {
        let app = openSearchFromNoPlant()
        searchField(app).typeText("mo")
        XCTAssertTrue(row(app, Self.monstera).waitForExistence(timeout: Self.timeout))

        app.buttons["Clear search"].tap()

        XCTAssertTrue(waitForGone(row(app, Self.monstera)))
        XCTAssertTrue(isEmpty(searchField(app)))
        assertNoSuggestions(app)
        assertNotShown(app, ["No match"])
        XCTAssertFalse(app.buttons["Clear search"].exists)
    }

    @MainActor
    func testStory4_backFromSearchOpenedInTheSheetShowsTheSheetAgain() {
        let app = launch(scenario: "scanConfident", readyText: "Yes, that's it")
        app.buttons["Not my plant"].tap()
        XCTAssertTrue(text(app, "Not your plant?").waitForExistence(timeout: Self.timeout))
        element(app, "scan.sheet.searchByName").tap()
        XCTAssertTrue(searchField(app).waitForExistence(timeout: Self.timeout))

        goBack(app)

        XCTAssertTrue(text(app, "Not your plant?").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(element(app, "scan.sheet.searchByName").exists)
        XCTAssertFalse(searchField(app).exists)
        XCTAssertEqual(counter(app, "uiTestScenario.retakeCount"), "0")
    }

    @MainActor
    func testStory4_backFromSearchOpenedOnNoPlantShowsNoPlantFoundAgain() {
        let app = openSearchFromNoPlant()

        goBack(app)

        XCTAssertTrue(text(app, "We couldn't find a plant in this photo").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(searchField(app).exists)
        XCTAssertEqual(counter(app, "uiTestScenario.retakeCount"), "0")
    }

    @MainActor
    private func openSearchFromNoPlant() -> XCUIApplication {
        let app = launch(scenario: "scanNoPlant", readyText: "We couldn't find a plant in this photo")
        app.buttons["Search by name"].tap()
        XCTAssertTrue(searchField(app).waitForExistence(timeout: Self.timeout))
        return app
    }

    @MainActor
    private func launch(scenario: String, readyText: String) -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", scenario]
        app.launch()
        XCTAssertTrue(
            text(app, readyText).waitForExistence(timeout: Self.timeout),
            "\(scenario) did not show \"\(readyText)\""
        )
        return app
    }

    @MainActor
    private func assertSearchScreenOpen(_ app: XCUIApplication) {
        XCTAssertTrue(searchField(app).waitForExistence(timeout: Self.timeout))
        assertShown(app, ["Search by name", "Common or Latin name. Small typos are fine."])
        XCTAssertTrue(isEmpty(searchField(app)))
        XCTAssertTrue(app.keyboards.firstMatch.waitForExistence(timeout: Self.timeout), "The keyboard is not up")
        XCTAssertEqual(searchField(app).value(forKey: "hasKeyboardFocus") as? Bool, true)
        attachScreenshot(app, name: "search.opened")
    }

    @MainActor
    private func assertRowsInOrder(_ app: XCUIApplication, _ labels: [String]) {
        XCTAssertTrue(row(app, labels[0]).waitForExistence(timeout: Self.timeout), "No row \(labels[0])")
        var previousY = -CGFloat.greatestFiniteMagnitude
        for label in labels {
            let found = row(app, label)
            XCTAssertTrue(found.exists, "No row \(label)")
            XCTAssertGreaterThan(found.frame.minY, previousY, "Row \(label) is out of order")
            previousY = found.frame.minY
        }
    }

    @MainActor
    private func assertNoSuggestions(_ app: XCUIApplication) {
        for label in [Self.monstera, Self.snakePlant, Self.swissCheeseVine, Self.miniMonstera] {
            XCTAssertFalse(row(app, label).exists, "Unexpected suggestion \(label)")
        }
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
    private func searchField(_ app: XCUIApplication) -> XCUIElement {
        app.textFields["Plant name"]
    }

    @MainActor
    private func isEmpty(_ field: XCUIElement) -> Bool {
        let value = field.value as? String ?? ""
        return value.isEmpty || value == "Plant name"
    }

    @MainActor
    private func row(_ app: XCUIApplication, _ label: String) -> XCUIElement {
        app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", label)).firstMatch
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
    private func goBack(_ app: XCUIApplication) {
        app.navigationBars.buttons.element(boundBy: 0).tap()
    }

    @MainActor
    private func attachScreenshot(_ app: XCUIApplication, name: String) {
        let attachment = XCTAttachment(screenshot: app.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }
}
