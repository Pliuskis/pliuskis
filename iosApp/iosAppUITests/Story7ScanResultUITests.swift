import XCTest

final class Story7ScanResultUITests: XCTestCase {

    private static let timeout: TimeInterval = 10

    private static let confidentTexts = [
        "Your photo",
        "Typical monstera",
        "Very likely",
        "Monstera",
        "Monstera deliciosa",
        "Also called Swiss cheese plant",
        "Is this your plant?",
        "Yes, that's it",
        "Not my plant",
    ]

    private static let lowConfidenceTexts = [
        "Is it one of these?",
        "We're not sure. Pick the one that looks like your plant.",
        "Yours",
        "None of these",
    ]

    private static let sheetTexts = [
        "Not your plant?",
        "Try another way to find it.",
        "Retake photo",
        "Try another angle, or one leaf up close",
        "Search by name",
        "If you know what it's called",
    ]

    private static let noPlantTexts = [
        "We couldn't find a plant in this photo",
        "Try again with these tips:",
        "Good light, near a window",
        "Step back to fit the whole plant",
        "One plant per photo",
        "Retake photo",
        "Search by name",
    ]

    private static let gardenTexts = [
        "Typical hydrangea",
        "Very likely",
        "Hydrangea",
        "Hydrangea macrophylla",
        "This looks like a garden plant",
        "It usually grows outdoors. Our care steps are written for plants indoors, "
            + "so we can only show basic care for it.",
        "Save with basic care",
        "Not my plant",
    ]

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testStory7_confidentShowsResultWithoutPercent() {
        let app = launch(scenario: "scanConfident", readyText: "Yes, that's it")

        assertShown(app, Self.confidentTexts)
        assertNoPercent(app)
        attachScreenshot(app, name: "scanConfident")
    }

    @MainActor
    func testStory7_confidentYesShowsCareCardAndBackReturns() {
        let app = launch(scenario: "scanConfident", readyText: "Yes, that's it")

        app.buttons["Yes, that's it"].tap()

        XCTAssertTrue(
            CareCardUI.safetyTile(app, saying: "Toxic to cats and dogs").waitForExistence(timeout: Self.timeout)
        )
        assertShown(app, ["Monstera", "Monstera deliciosa"])
        assertNotShown(app, ["Basic care only", "Is this your plant?"])
        attachScreenshot(app, name: "scanConfident.careCard")

        goBack(app)

        XCTAssertTrue(text(app, "Is this your plant?").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(CareCardUI.element(app, CareCardUI.safety).exists)
        XCTAssertEqual(counter(app, "uiTestScenario.retakeCount"), "0")
    }

    @MainActor
    func testStory7_confidentNotMyPlantShowsSheetAndSearchByName() {
        let app = launch(scenario: "scanConfident", readyText: "Yes, that's it")

        app.buttons["Not my plant"].tap()

        assertSheetShown(app)
        attachScreenshot(app, name: "scanConfident.notMyPlantSheet")

        element(app, "scan.sheet.searchByName").tap()

        XCTAssertTrue(app.textFields["Plant name"].waitForExistence(timeout: Self.timeout))
        assertShown(app, ["Search by name", "Common or Latin name. Small typos are fine."])
        assertNotShown(app, ["Not your plant?", "Coming soon"])
        attachScreenshot(app, name: "scanConfident.searchByName")

        goBack(app)

        assertSheetShown(app)
        assertNotShown(app, ["Coming soon"])
        XCTAssertEqual(counter(app, "uiTestScenario.retakeCount"), "0")
    }

    @MainActor
    func testStory7_confidentRetakeInSheetRunsRetakeOnce() {
        let app = launch(scenario: "scanConfident", readyText: "Yes, that's it")
        app.buttons["Not my plant"].tap()
        assertSheetShown(app)

        element(app, "scan.sheet.retake").tap()

        XCTAssertTrue(waitForCounter(app, "uiTestScenario.retakeCount", equals: "1"))
    }

    @MainActor
    func testStory7_confidentBackToCameraRunsRetakeOnce() {
        assertBackToCameraRetakesOnce(scenario: "scanConfident", readyText: "Yes, that's it")
    }

    @MainActor
    func testStory7_lowConfidenceShowsOptionsWithBandWords() {
        let app = launch(scenario: "scanLowConfidence", readyText: "Is it one of these?")

        assertShown(app, Self.lowConfidenceTexts)
        assertOption(app, "monstera-deliciosa", ["Monstera", "Monstera deliciosa", "Probably"])
        assertOption(app, "rhaphidophora-tetrasperma", ["Mini monstera", "Rhaphidophora tetrasperma", "Not sure"])
        assertOption(
            app,
            "thaumatophyllum-bipinnatifidum",
            ["Split-leaf philodendron", "Thaumatophyllum bipinnatifidum", "Not sure"]
        )
        assertNotShown(app, ["Very likely"])
        assertNoPercent(app)
        attachScreenshot(app, name: "scanLowConfidence")
    }

    @MainActor
    func testStory7_lowConfidenceChoosingMiniMonsteraShowsItsCareCardAndBackReturns() {
        let app = launch(scenario: "scanLowConfidence", readyText: "Is it one of these?")

        element(app, "scan.option.rhaphidophora-tetrasperma").tap()

        XCTAssertTrue(
            CareCardUI.safetyTile(app, saying: "Unknown, treat as toxic").waitForExistence(timeout: Self.timeout)
        )
        assertShown(app, ["Mini monstera", "Rhaphidophora tetrasperma"])
        assertNotShown(app, ["Is it one of these?"])
        attachScreenshot(app, name: "scanLowConfidence.careCard")

        goBack(app)

        XCTAssertTrue(text(app, "Is it one of these?").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(CareCardUI.element(app, CareCardUI.safety).exists)
    }

    @MainActor
    func testStory7_lowConfidenceNoneOfTheseShowsSheetAndRetakeRunsOnce() {
        let app = launch(scenario: "scanLowConfidence", readyText: "Is it one of these?")

        app.buttons["None of these"].tap()

        assertSheetShown(app)
        attachScreenshot(app, name: "scanLowConfidence.notMyPlantSheet")

        element(app, "scan.sheet.retake").tap()

        XCTAssertTrue(waitForCounter(app, "uiTestScenario.retakeCount", equals: "1"))
    }

    @MainActor
    func testStory7_lowConfidenceBackToCameraRunsRetakeOnce() {
        assertBackToCameraRetakesOnce(scenario: "scanLowConfidence", readyText: "Is it one of these?")
    }

    @MainActor
    func testStory7_noPlantShowsTipsAndActions() {
        let app = launch(scenario: "scanNoPlant", readyText: "We couldn't find a plant in this photo")

        assertShown(app, Self.noPlantTexts)
        assertNoPercent(app)
        attachScreenshot(app, name: "scanNoPlant")
    }

    @MainActor
    func testStory7_noPlantSearchByNameShowsSearchScreenAndBackReturns() {
        let app = launch(scenario: "scanNoPlant", readyText: "We couldn't find a plant in this photo")

        app.buttons["Search by name"].tap()

        XCTAssertTrue(app.textFields["Plant name"].waitForExistence(timeout: Self.timeout))
        assertShown(app, ["Search by name", "Common or Latin name. Small typos are fine."])
        assertNotShown(app, ["Coming soon"])
        attachScreenshot(app, name: "scanNoPlant.searchByName")

        goBack(app)

        XCTAssertTrue(text(app, "We couldn't find a plant in this photo").waitForExistence(timeout: Self.timeout))
        assertNotShown(app, ["Coming soon"])
    }

    @MainActor
    func testStory7_noPlantRetakePhotoRunsRetakeOnce() {
        let app = launch(scenario: "scanNoPlant", readyText: "We couldn't find a plant in this photo")

        app.buttons["Retake photo"].tap()

        XCTAssertTrue(waitForCounter(app, "uiTestScenario.retakeCount", equals: "1"))
    }

    @MainActor
    func testStory7_noPlantBackToCameraRunsRetakeOnce() {
        assertBackToCameraRetakesOnce(scenario: "scanNoPlant", readyText: "We couldn't find a plant in this photo")
    }

    @MainActor
    func testStory7_gardenPlantShowsGardenNoteWithoutConfirm() {
        let app = launch(scenario: "scanGardenPlant", readyText: "Save with basic care")

        assertShown(app, Self.gardenTexts)
        assertNotShown(app, ["Yes, that's it", "Is this your plant?"])
        assertNoPercent(app)
        attachScreenshot(app, name: "scanGardenPlant")
    }

    @MainActor
    func testStory7_gardenPlantSaveWithBasicCareShowsBasicCareCard() {
        let app = launch(scenario: "scanGardenPlant", readyText: "Save with basic care")

        app.buttons["Save with basic care"].tap()

        XCTAssertTrue(
            CareCardUI.safetyTile(app, saying: "Unknown, treat as toxic").waitForExistence(timeout: Self.timeout)
        )
        assertShown(app, ["Hydrangea", "Hydrangea macrophylla", "Basic care only"])
        attachScreenshot(app, name: "scanGardenPlant.careCard")

        goBack(app)

        XCTAssertTrue(text(app, "This looks like a garden plant").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(CareCardUI.element(app, CareCardUI.safety).exists)
    }

    @MainActor
    func testStory7_gardenPlantNotMyPlantShowsSheet() {
        let app = launch(scenario: "scanGardenPlant", readyText: "Save with basic care")

        app.buttons["Not my plant"].tap()

        assertSheetShown(app)
        attachScreenshot(app, name: "scanGardenPlant.notMyPlantSheet")
    }

    @MainActor
    func testStory7_gardenPlantBackToCameraRunsRetakeOnce() {
        assertBackToCameraRetakesOnce(scenario: "scanGardenPlant", readyText: "Save with basic care")
    }

    @MainActor
    func testStory7_keptOfflineShowsTheKeptScanScreenAndBackToHomeRunsHomeOnce() {
        let app = launch(scenario: "scanQueuedOffline", readyText: "You're offline")

        assertShown(app, [
            "You're offline",
            "We'll identify it when you're back and let you know.",
            "Waiting to identify",
            "1 photo saved on your phone",
            "Back to home",
        ])
        assertNotShown(app, ["Check your connection and try again.", "Retake photo"])
        attachScreenshot(app, name: "scanQueuedOffline")
        XCTAssertEqual(counter(app, "uiTestScenario.homeCount"), "0")

        app.buttons["Back to home"].tap()

        XCTAssertTrue(waitForCounter(app, "uiTestScenario.homeCount", equals: "1"))
        XCTAssertEqual(counter(app, "uiTestScenario.retryCount"), "0")
        XCTAssertEqual(counter(app, "uiTestScenario.retakeCount"), "0")
    }

    @MainActor
    func testStory7_keptUnavailableShowsTheUnavailableWords() {
        let app = launch(scenario: "scanKeptUnavailable", readyText: "We can't identify plants right now")

        assertShown(app, [
            "We can't identify plants right now",
            "We'll identify it as soon as we can and let you know.",
            "Waiting to identify",
            "1 photo saved on your phone",
            "Back to home",
        ])
        assertNotShown(app, ["You're offline", "Check your connection and try again."])
        attachScreenshot(app, name: "scanKeptUnavailable")
    }

    @MainActor
    func testStory7_errorShowsFailedCopyAndTryAgainRetriesOnce() {
        let app = launch(scenario: "scanError", readyText: "Something went wrong")

        assertShown(app, ["Something went wrong", "Please try again.", "Try again", "Retake photo"])
        attachScreenshot(app, name: "scanError")

        app.buttons["Try again"].tap()

        XCTAssertTrue(waitForCounter(app, "uiTestScenario.retryCount", equals: "1"))
        XCTAssertEqual(counter(app, "uiTestScenario.retakeCount"), "0")
    }

    @MainActor
    func testStory7_errorRetakePhotoRunsRetakeOnce() {
        let app = launch(scenario: "scanError", readyText: "Something went wrong")

        app.buttons["Retake photo"].tap()

        XCTAssertTrue(waitForCounter(app, "uiTestScenario.retakeCount", equals: "1"))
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
    private func assertBackToCameraRetakesOnce(scenario: String, readyText: String) {
        let app = launch(scenario: scenario, readyText: readyText)
        XCTAssertEqual(counter(app, "uiTestScenario.retakeCount"), "0")

        app.buttons["Back to camera"].tap()

        XCTAssertTrue(waitForCounter(app, "uiTestScenario.retakeCount", equals: "1"))
    }

    @MainActor
    private func assertSheetShown(_ app: XCUIApplication) {
        XCTAssertTrue(text(app, "Not your plant?").waitForExistence(timeout: Self.timeout))
        assertShown(app, Self.sheetTexts)
        XCTAssertTrue(element(app, "scan.sheet.retake").exists)
        XCTAssertTrue(element(app, "scan.sheet.searchByName").exists)
    }

    @MainActor
    private func assertOption(_ app: XCUIApplication, _ speciesId: String, _ texts: [String]) {
        let option = element(app, "scan.option.\(speciesId)")
        XCTAssertTrue(option.exists, "No option row for \(speciesId)")
        let shown = option.label + " " + option.descendants(matching: .any).allElementsBoundByIndex
            .map(\.label)
            .joined(separator: " ")
        for text in texts {
            XCTAssertTrue(shown.contains(text), "Option \(speciesId) misses \"\(text)\": \(shown)")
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
