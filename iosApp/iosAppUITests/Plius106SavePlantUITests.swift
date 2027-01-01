import XCTest

final class Plius106SavePlantUITests: XCTestCase {

    private static let failure = "Couldn't save your plant. Check that your phone has free space and try again."

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testPlius106_savingAScannedPlantOpensMyPlantsAndBackReturnsToTheHomeWithItsButton() {
        let app = launch("scanFlowOnline", ready: "welcome.scan")
        XCTAssertFalse(element(app, "welcome.myPlants").exists)
        openCareCardFromCamera(app)

        element(app, "careCard.save").tap()
        XCTAssertTrue(element(app, "savePlant.title").waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertTrue(app.staticTexts["Uses the photo from your scan"].exists)
        XCTAssertTrue(app.staticTexts["Leave it empty to call it Monstera."].exists)
        for room in ["Living room", "Bedroom", "Kitchen", "Bathroom", "Office"] {
            XCTAssertTrue(app.buttons[room].exists, "No room \(room)")
            XCTAssertFalse(app.buttons[room].isSelected, "\(room) is preselected")
        }
        type("Monty", into: "savePlant.nickname", app)
        app.buttons["Kitchen"].tap()
        XCTAssertTrue(app.buttons["Kitchen"].isSelected)
        attachCareCardScreenshot(app, name: "save sheet")
        save(app)
        skipQuestions(app)

        assertMyPlants(app, count: "1 plant", saved: "Monty saved to My plants")
        XCTAssertTrue(element(app, "myPlants.item").label.contains("Monty"))
        XCTAssertTrue(element(app, "myPlants.item").label.contains("Monstera"))
        attachCareCardScreenshot(app, name: "my plants after saving")
        app.navigationBars.buttons.element(boundBy: 0).tap()

        XCTAssertTrue(element(app, "welcome.myPlants").waitForExistence(timeout: CareCardUI.timeout))
        attachCareCardScreenshot(app, name: "home with my plants")
        element(app, "welcome.myPlants").tap()
        XCTAssertTrue(element(app, "myPlants.title").waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertFalse(element(app, "myPlants.saved").exists)
    }

    @MainActor
    func testPlius106_savingAPlantFromAReadyScanLeavesTheCoverAndOpensMyPlants() {
        let app = launch("readyScanNotification", ready: "uiTestScenario.deliverNotificationTap")
        element(app, "uiTestScenario.deliverNotificationTap").tap()
        openSheet(app)

        save(app)
        skipQuestions(app)

        assertMyPlants(app, count: "1 plant", saved: "Monstera saved to My plants")
        app.navigationBars.buttons.element(boundBy: 0).tap()
        XCTAssertTrue(element(app, "welcome.scan").waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertTrue(element(app, "uiTestScenario.deliverNotificationTap").isHittable)
    }

    @MainActor
    func testPlius106_aNewRoomIsAddedSelectedAndClearedByASecondTap() {
        let app = launch("scanConfident", ready: "Yes, that's it")
        openSheet(app)

        element(app, "savePlant.addRoom").tap()
        type("Studio", into: "savePlant.roomName", app)
        element(app, "savePlant.addRoomName").tap()

        let studio = app.buttons["Studio"]
        XCTAssertTrue(studio.waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertTrue(studio.isSelected)
        XCTAssertFalse(element(app, "savePlant.roomName").exists)
        studio.tap()
        XCTAssertFalse(studio.isSelected)
        app.buttons["Office"].tap()
        XCTAssertTrue(app.buttons["Office"].isSelected)
    }

    @MainActor
    func testPlius106_theNicknameStopsAtFortyCharacters() {
        let app = launch("scanConfident", ready: "Yes, that's it")
        openSheet(app)

        type(String(repeating: "a", count: 45), into: "savePlant.nickname", app)

        let kept = element(app, "savePlant.nickname").value as? String
        XCTAssertEqual(kept?.count, 40)
    }

    @MainActor
    func testPlius106_closingTheSheetForgetsWhatWasTyped() {
        let app = launch("scanConfident", ready: "Yes, that's it")
        openSheet(app)
        type("Monty", into: "savePlant.nickname", app)

        closeSheet(app)
        XCTAssertTrue(element(app, "savePlant.title").waitForNonExistence(timeout: CareCardUI.timeout))
        element(app, "careCard.save").tap()

        XCTAssertTrue(element(app, "savePlant.nickname").waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertNotEqual(element(app, "savePlant.nickname").value as? String, "Monty")
    }

    @MainActor
    func testPlius106_aFailedSaveSaysWhyAndKeepsWhatWasTyped() {
        let app = launch("scanConfident", ready: "Yes, that's it", extra: ["-savePlantScript", "failing"])
        openSheet(app)
        type("Monty", into: "savePlant.nickname", app)

        save(app)

        XCTAssertTrue(app.staticTexts[Self.failure].waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertEqual(element(app, "savePlant.nickname").value as? String, "Monty")
        XCTAssertTrue(app.buttons["Save"].isEnabled)
    }

    @MainActor
    func testPlius106_theSheetStaysOpenWhileSaving() {
        let app = launch("scanConfident", ready: "Yes, that's it", extra: ["-savePlantScript", "slow"])
        openSheet(app)

        save(app)
        XCTAssertTrue(app.buttons["Saving…"].waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertFalse(app.buttons["Saving…"].isEnabled)
        closeSheet(app)

        XCTAssertFalse(element(app, "savePlant.title").waitForNonExistence(timeout: 2))
    }

    @MainActor
    func testPlius106_theButtonIsPinnedWhenTheCardFailedToOpen() {
        let app = launch("scanConfident", ready: "Yes, that's it", extra: ["-careCardScript", "failing"])
        app.buttons["Yes, that's it"].tap()
        XCTAssertTrue(element(app, "careCard.error.title").waitForExistence(timeout: CareCardUI.timeout))

        XCTAssertTrue(element(app, "careCard.save").isHittable)
        XCTAssertEqual(element(app, "careCard.save").label, "Save to My plants")
    }

    @MainActor
    func testPlius106_theReportMessageLiesAboveTheButton() {
        let app = launch("scanConfident", ready: "Not my plant")
        app.buttons["Not my plant"].tap()
        let search = element(app, "scan.sheet.searchByName")
        XCTAssertTrue(search.waitForExistence(timeout: CareCardUI.timeout))
        search.tap()
        let field = app.textFields["Plant name"]
        XCTAssertTrue(field.waitForExistence(timeout: CareCardUI.timeout))
        field.typeText("pothos")
        let row = app.buttons["Pothos, Epipremnum aureum"]
        XCTAssertTrue(row.waitForExistence(timeout: CareCardUI.timeout))
        row.tap()

        let message = app.staticTexts["Thanks, report sent"]
        XCTAssertTrue(message.waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertLessThanOrEqual(message.frame.maxY, element(app, "careCard.save").frame.minY)
        attachCareCardScreenshot(app, name: "care card with save")
        element(app, "careCard.save").tap()
        XCTAssertTrue(app.staticTexts["Pothos"].waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertTrue(app.staticTexts["Uses the photo from your scan"].waitForExistence(timeout: CareCardUI.timeout))
    }

    @MainActor
    func testPlius106_largeTextCanStillReachSave() {
        let app = launch(
            "scanConfident",
            ready: "Yes, that's it",
            extra: ["-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXXL"]
        )
        CareCardUI.scrollIntoView(app, app.buttons["Yes, that's it"])
        openSheet(app)
        attachCareCardScreenshot(app, name: "save sheet large text")

        let button = element(app, "savePlant.save")
        for _ in 0..<12 where !button.isHittable || button.frame.maxY > app.frame.maxY {
            app.swipeUp()
        }
        button.tap()

        XCTAssertTrue(element(app, "savePlant.title").waitForNonExistence(timeout: CareCardUI.timeout))
    }

    @MainActor
    func testPlius106_myPlantsListsTheNewestFirstInTwoColumns() throws {
        let app = launch("myPlants", ready: "welcome.myPlants", extra: ["-myPlantsScript", "some"])
        element(app, "welcome.myPlants").tap()
        XCTAssertTrue(app.staticTexts["3 plants"].waitForExistence(timeout: CareCardUI.timeout))

        let items = app.descendants(matching: .any).matching(identifier: "myPlants.item")
        XCTAssertEqual(items.count, 3)
        XCTAssertEqual(
            (0..<3).map { items.element(boundBy: $0).label },
            ["Monty, Monstera", "Hoya kerrii", "Pothos, Epipremnum aureum"]
        )
        XCTAssertEqual(items.element(boundBy: 0).frame.minY, items.element(boundBy: 1).frame.minY, accuracy: 1)
        XCTAssertFalse(try CareCardUI.traits(items.element(boundBy: 0)).contains(.button))
        attachCareCardScreenshot(app, name: "my plants")
    }

    @MainActor
    func testPlius106_myPlantsHasOneColumnWithLargeText() {
        let app = launch(
            "myPlants",
            ready: "welcome.screen",
            extra: [
                "-myPlantsScript", "some",
                "-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityL",
            ]
        )
        let button = element(app, "welcome.myPlants")
        for _ in 0..<8 where !button.isHittable {
            app.swipeUp()
        }
        button.tap()
        XCTAssertTrue(element(app, "myPlants.item").waitForExistence(timeout: CareCardUI.timeout))

        XCTAssertGreaterThan(element(app, "myPlants.item").frame.width, app.frame.width / 2)
        attachCareCardScreenshot(app, name: "my plants large text")
    }

    @MainActor
    func testPlius106_scanOnMyPlantsOpensTheCamera() {
        let app = launch("signedInStartCameraGranted", ready: "welcome.myPlants", extra: ["-myPlantsScript", "some"])
        element(app, "welcome.myPlants").tap()
        let scan = element(app, "myPlants.scan")
        XCTAssertTrue(scan.waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertEqual(scan.label, "Scan a plant")
        XCTAssertGreaterThanOrEqual(scan.frame.height, 44)

        scan.tap()

        XCTAssertTrue(element(app, "camera.screen").waitForExistence(timeout: CareCardUI.timeout))
    }

    @MainActor
    func testPlius106_plantsThatCannotBeReadCanBeTriedAgain() {
        let app = launch("myPlants", ready: "welcome.myPlants", extra: ["-myPlantsScript", "failing"])
        element(app, "welcome.myPlants").tap()
        XCTAssertTrue(app.staticTexts["We couldn't open your plants"].waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertTrue(app.staticTexts["Please try again."].exists)
        XCTAssertGreaterThanOrEqual(element(app, "myPlants.retry").frame.height, 44)
        attachCareCardScreenshot(app, name: "my plants failed")

        element(app, "uiTestScenario.answerLists").tap()
        element(app, "myPlants.retry").tap()

        XCTAssertTrue(app.staticTexts["0 plants"].waitForExistence(timeout: CareCardUI.timeout))
    }

    @MainActor
    func testPlius106_signingOutLeavesMyPlants() {
        let app = launch("signedInStartCameraGranted", ready: "welcome.myPlants", extra: ["-myPlantsScript", "some"])
        element(app, "welcome.myPlants").tap()
        XCTAssertTrue(element(app, "myPlants.title").waitForExistence(timeout: CareCardUI.timeout))

        element(app, "uiTestScenario.signOut").tap()

        XCTAssertTrue(element(app, "myPlants.title").waitForNonExistence(timeout: CareCardUI.timeout))
        XCTAssertFalse(element(app, "myPlants.item").exists)
    }

    @MainActor
    func testPlius106_deletingTheAccountSaysThatItsPlantsGoToo() {
        let app = launch("signedInStartCameraGranted", ready: "account.menu")
        element(app, "account.menu").tap()
        XCTAssertTrue(element(app, "account.delete").waitForExistence(timeout: CareCardUI.timeout))
        element(app, "account.delete").tap()

        XCTAssertTrue(app.alerts["Delete your account?"].waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertTrue(
            app.alerts.staticTexts[
                "This deletes your Pliuškis account and the plants saved in it, and signs you out. "
                    + "You can't undo it. Your devices keep working."
            ].exists
        )
    }

    @MainActor
    private func launch(_ scenario: String, ready: String, extra: [String] = []) -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", scenario] + extra
        app.launch()
        XCTAssertTrue(element(app, ready).waitForExistence(timeout: CareCardUI.timeout), "No \(ready)")
        return app
    }

    @MainActor
    private func openCareCardFromCamera(_ app: XCUIApplication) {
        element(app, "welcome.scan").tap()
        XCTAssertTrue(element(app, "camera.shutter").waitForExistence(timeout: CareCardUI.timeout))
        element(app, "camera.shutter").tap()
        let identify = element(app, "camera.identify")
        let enabled = XCTNSPredicateExpectation(predicate: NSPredicate(format: "isEnabled == true"), object: identify)
        XCTAssertEqual(XCTWaiter().wait(for: [enabled], timeout: CareCardUI.timeout), .completed)
        identify.tap()
        let answer = element(app, "uiTestScenario.answerIdentified")
        XCTAssertTrue(app.buttons["Cancel"].waitForExistence(timeout: CareCardUI.timeout))
        answer.tap()
        XCTAssertTrue(app.buttons["Yes, that's it"].waitForExistence(timeout: CareCardUI.timeout))
        app.buttons["Yes, that's it"].tap()
        XCTAssertTrue(element(app, "careCard.save").waitForExistence(timeout: CareCardUI.timeout))
    }

    @MainActor
    private func openSheet(_ app: XCUIApplication) {
        XCTAssertTrue(app.buttons["Yes, that's it"].waitForExistence(timeout: CareCardUI.timeout))
        app.buttons["Yes, that's it"].tap()
        XCTAssertTrue(element(app, "careCard.save").waitForExistence(timeout: CareCardUI.timeout))
        element(app, "careCard.save").tap()
        XCTAssertTrue(element(app, "savePlant.title").waitForExistence(timeout: CareCardUI.timeout))
    }

    @MainActor
    private func closeSheet(_ app: XCUIApplication) {
        let title = element(app, "savePlant.title")
        let start = title.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0))
        start.press(forDuration: 0.05, thenDragTo: start.withOffset(CGVector(dx: 0, dy: 600)))
    }

    @MainActor
    private func type(_ text: String, into identifier: String, _ app: XCUIApplication) {
        let field = element(app, identifier)
        XCTAssertTrue(field.waitForExistence(timeout: CareCardUI.timeout))
        field.tap()
        field.typeText(text)
    }

    @MainActor
    private func save(_ app: XCUIApplication) {
        let button = element(app, "savePlant.save")
        for _ in 0..<4 where !button.isHittable {
            app.swipeUp()
        }
        button.tap()
    }

    @MainActor
    private func skipQuestions(_ app: XCUIApplication) {
        for number in 1...4 {
            XCTAssertTrue(app.staticTexts["Where it lives · \(number) of 4"].waitForExistence(timeout: CareCardUI.timeout))
            element(app, "plantPlace.skip").tap()
        }
    }

    @MainActor
    private func assertMyPlants(_ app: XCUIApplication, count: String, saved: String) {
        XCTAssertTrue(app.staticTexts[saved].waitForExistence(timeout: CareCardUI.timeout), "No \(saved)")
        XCTAssertTrue(element(app, "myPlants.title").exists)
        XCTAssertEqual(element(app, "myPlants.count").label, count)
    }

    @MainActor
    private func element(_ app: XCUIApplication, _ identifier: String) -> XCUIElement {
        CareCardUI.element(app, identifier)
    }
}
