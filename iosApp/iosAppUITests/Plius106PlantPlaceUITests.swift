import XCTest

final class Plius106PlantPlaceUITests: XCTestCase {

    private static let failure = "Couldn't save your answers. Check that your phone has free space and try again."

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testPlius106_theFourQuestionsAreAskedAfterSavingAndLeadToMyPlants() {
        let app = launch()
        savePlant(app)

        assertQuestion(app, 1, "Where's the nearest window?")
        XCTAssertTrue(
            app.staticTexts["Pick the way it faces. It tells us how much sun your Monstera gets."].exists
        )
        choose(app, "West")
        choose(app, "1–2 m")
        XCTAssertFalse(option(app, "North").isSelected)
        attachCareCardScreenshot(app, name: "where it lives 1")
        next(app)

        assertQuestion(app, 2, "How warm is the room?")
        choose(app, "Comfortable")
        app.switches["plantPlace.heater"].switches.firstMatch.tap()
        XCTAssertEqual(app.switches["plantPlace.heater"].value as? String, "1")
        attachCareCardScreenshot(app, name: "where it lives 2")
        next(app)

        assertQuestion(app, 3, "Does the pot have a hole in the bottom?")
        choose(app, "Yes, it has a hole")
        attachCareCardScreenshot(app, name: "where it lives 3")
        next(app)

        assertQuestion(app, 4, "Who lives with your plants?")
        choose(app, "Cats")
        choose(app, "Children")
        XCTAssertTrue(option(app, "Cats").isSelected)
        attachCareCardScreenshot(app, name: "where it lives 4")
        XCTAssertEqual(element(app, "plantPlace.next").label, "Make my plan")
        next(app)

        XCTAssertTrue(app.staticTexts["Monstera saved to My plants"].waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertEqual(element(app, "myPlants.count").label, "1 plant")
    }

    @MainActor
    func testPlius106_backKeepsTheAnswerAndCloseLeavesTheQuestions() {
        let app = launch()
        savePlant(app)
        assertQuestion(app, 1, "Where's the nearest window?")
        choose(app, "Not sure")
        next(app)
        assertQuestion(app, 2, "How warm is the room?")

        element(app, "plantPlace.back").tap()

        assertQuestion(app, 1, "Where's the nearest window?")
        XCTAssertTrue(option(app, "Not sure").isSelected)
        XCTAssertEqual(element(app, "plantPlace.back").label, "Close")
        element(app, "plantPlace.back").tap()
        XCTAssertTrue(app.staticTexts["Monstera saved to My plants"].waitForExistence(timeout: CareCardUI.timeout))
    }

    @MainActor
    func testPlius106_answersThatCannotBeStoredAreSaidAndCanBeSkipped() {
        let app = launch(extra: ["-plantPlaceScript", "failing"])
        savePlant(app)
        assertQuestion(app, 1, "Where's the nearest window?")
        choose(app, "East")
        next(app)
        for number in 2...4 {
            XCTAssertTrue(progress(app, number).waitForExistence(timeout: CareCardUI.timeout))
            element(app, "plantPlace.skip").tap()
        }

        XCTAssertTrue(app.staticTexts[Self.failure].waitForExistence(timeout: CareCardUI.timeout))
        element(app, "plantPlace.skip").tap()

        XCTAssertTrue(app.staticTexts["Monstera saved to My plants"].waitForExistence(timeout: CareCardUI.timeout))
    }

    @MainActor
    func testPlius106_largeTextCanStillReachEveryAnswer() {
        let app = launch(extra: [
            "-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXXL",
        ])
        savePlant(app)
        XCTAssertTrue(progress(app, 1).waitForExistence(timeout: CareCardUI.timeout))

        let furthest = option(app, "Further")
        for _ in 0..<20 where !furthest.isHittable || furthest.frame.midY > element(app, "plantPlace.next").frame.minY {
            app.swipeUp()
        }
        furthest.tap()

        XCTAssertTrue(furthest.isSelected)
        attachCareCardScreenshot(app, name: "where it lives large text")
        next(app)
        XCTAssertTrue(progress(app, 2).waitForExistence(timeout: CareCardUI.timeout))
    }

    @MainActor
    private func launch(extra: [String] = []) -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", "readyScanNotification"] + extra
        app.launch()
        let tap = element(app, "uiTestScenario.deliverNotificationTap")
        XCTAssertTrue(tap.waitForExistence(timeout: CareCardUI.timeout))
        tap.tap()
        return app
    }

    @MainActor
    private func savePlant(_ app: XCUIApplication) {
        let confirm = app.buttons["Yes, that's it"]
        XCTAssertTrue(confirm.waitForExistence(timeout: CareCardUI.timeout))
        CareCardUI.scrollIntoView(app, confirm)
        confirm.tap()
        XCTAssertTrue(element(app, "careCard.save").waitForExistence(timeout: CareCardUI.timeout))
        element(app, "careCard.save").tap()
        let save = element(app, "savePlant.save")
        XCTAssertTrue(element(app, "savePlant.title").waitForExistence(timeout: CareCardUI.timeout))
        for _ in 0..<12 where !save.isHittable || save.frame.maxY > app.frame.maxY {
            app.swipeUp()
        }
        save.tap()
    }

    @MainActor
    private func assertQuestion(_ app: XCUIApplication, _ number: Int, _ title: String) {
        XCTAssertTrue(progress(app, number).waitForExistence(timeout: CareCardUI.timeout), "No question \(number)")
        XCTAssertEqual(element(app, "plantPlace.title").label, title)
    }

    @MainActor
    private func progress(_ app: XCUIApplication, _ number: Int) -> XCUIElement {
        app.staticTexts["Where it lives · \(number) of 4"]
    }

    @MainActor
    private func option(_ app: XCUIApplication, _ name: String) -> XCUIElement {
        app.buttons["plantPlace.option.\(name)"]
    }

    @MainActor
    private func choose(_ app: XCUIApplication, _ name: String) {
        option(app, name).tap()
        XCTAssertTrue(option(app, name).isSelected, "\(name) isn't selected")
    }

    @MainActor
    private func next(_ app: XCUIApplication) {
        element(app, "plantPlace.next").tap()
    }

    @MainActor
    private func element(_ app: XCUIApplication, _ identifier: String) -> XCUIElement {
        CareCardUI.element(app, identifier)
    }
}
