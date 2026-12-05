import XCTest

final class Story4CameraScreenUITests: XCTestCase {

    private static let timeout: TimeInterval = 10

    private static let tipsTexts = [
        "Tips for a clearer photo",
        "We couldn't find a plant in your last 2 photos. These help most:",
        "More light",
        "Near a window in daylight, without the flash.",
        "Step closer",
        "Fill the frame with your plant so its leaves are sharp.",
        "One plant per photo",
        "Move other plants out of the shot.",
    ]

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testStory4_emptyCameraShowsWholePlantWordsAndDisabledIdentify() {
        let app = launch(scenario: "cameraEmpty")

        XCTAssertEqual(element(app, "camera.close").label, "Close camera")
        XCTAssertEqual(element(app, "camera.flash").label, "Flash off")
        XCTAssertEqual(element(app, "camera.hint").label, "Fit the whole plant in the frame")
        XCTAssertEqual(element(app, "camera.guide.wholePlant").label, "Whole plant")
        XCTAssertEqual(element(app, "camera.guide.leaf").label, "Leaf")
        XCTAssertTrue(element(app, "camera.guide.wholePlant").isSelected)
        XCTAssertFalse(element(app, "camera.guide.leaf").isSelected)
        XCTAssertEqual(element(app, "camera.counter").label, "0 of 3 photos")
        XCTAssertEqual(element(app, "camera.gallery").label, "Choose from gallery")
        XCTAssertTrue(element(app, "camera.gallery").isEnabled)
        XCTAssertEqual(element(app, "camera.shutter").label, "Take photo")
        XCTAssertTrue(element(app, "camera.shutter").isEnabled)
        XCTAssertEqual(element(app, "camera.identify").label, "Identify")
        XCTAssertFalse(element(app, "camera.identify").isEnabled)
        XCTAssertFalse(element(app, "camera.remove.1").exists)
        XCTAssertFalse(element(app, "cameraTips.sheet").exists)
    }

    @MainActor
    func testStory4_leafScenarioShowsLeafHintAndSelection() {
        let app = launch(scenario: "cameraLeaf")

        XCTAssertEqual(element(app, "camera.hint").label, "Fill the frame with one leaf")
        XCTAssertTrue(element(app, "camera.guide.leaf").isSelected)
        XCTAssertFalse(element(app, "camera.guide.wholePlant").isSelected)
        XCTAssertEqual(element(app, "camera.counter").label, "0 of 3 photos")
    }

    @MainActor
    func testStory4_twoPhotosScenarioShowsTwoThumbnailsAndIdentifyTwo() {
        let app = launch(scenario: "cameraTwoPhotos")

        XCTAssertTrue(waitForLabel(element(app, "camera.counter"), "2 of 3 photos"))
        XCTAssertEqual(element(app, "camera.remove.1").label, "Remove photo 1")
        XCTAssertEqual(element(app, "camera.remove.2").label, "Remove photo 2")
        XCTAssertFalse(element(app, "camera.remove.3").exists)
        XCTAssertEqual(element(app, "camera.identify").label, "Identify (2 photos)")
        XCTAssertTrue(element(app, "camera.identify").isEnabled)
        XCTAssertTrue(element(app, "camera.shutter").isEnabled)
        XCTAssertTrue(element(app, "camera.gallery").isEnabled)
    }

    @MainActor
    func testStory4_threePhotosScenarioDisablesAddingAndShowsIdentifyThree() {
        let app = launch(scenario: "cameraThreePhotos")

        XCTAssertTrue(waitForLabel(element(app, "camera.counter"), "3 of 3 photos"))
        XCTAssertEqual(element(app, "camera.remove.1").label, "Remove photo 1")
        XCTAssertEqual(element(app, "camera.remove.2").label, "Remove photo 2")
        XCTAssertEqual(element(app, "camera.remove.3").label, "Remove photo 3")
        XCTAssertEqual(element(app, "camera.identify").label, "Identify (3 photos)")
        XCTAssertTrue(element(app, "camera.identify").isEnabled)
        XCTAssertFalse(element(app, "camera.shutter").isEnabled)
        XCTAssertFalse(element(app, "camera.gallery").isEnabled)
    }

    @MainActor
    func testStory4_flashOnScenarioShowsFlashOn() {
        let app = launch(scenario: "cameraFlashOn")

        XCTAssertEqual(element(app, "camera.flash").label, "Flash on")
    }

    @MainActor
    func testStory4_tipsScenarioShowsEveryTipWord() {
        let app = launch(scenario: "cameraTips")

        XCTAssertTrue(element(app, "cameraTips.sheet").waitForExistence(timeout: Self.timeout))
        for text in Self.tipsTexts {
            XCTAssertTrue(hasText(app, text), "Missing text: \(text)")
        }
        XCTAssertEqual(element(app, "cameraTips.tryAgain").label, "Try again")
    }

    @MainActor
    func testStory4_unavailableScenarioShowsCameraOffWithOnePhoto() {
        let app = launch(scenario: "cameraUnavailableOnePhoto")

        XCTAssertTrue(hasText(app, "The camera is off"))
        XCTAssertTrue(hasText(app, "You can still choose photos from your gallery."))
        XCTAssertFalse(element(app, "camera.shutter").exists)
        XCTAssertFalse(element(app, "camera.flash").exists)
        XCTAssertTrue(waitForLabel(element(app, "camera.counter"), "1 of 3 photos"))
        XCTAssertEqual(element(app, "camera.remove.1").label, "Remove photo 1")
        XCTAssertEqual(element(app, "camera.identify").label, "Identify (1 photo)")
        XCTAssertTrue(element(app, "camera.identify").isEnabled)
        XCTAssertEqual(element(app, "camera.gallery").label, "Choose from gallery")
        XCTAssertTrue(element(app, "camera.gallery").isEnabled)
        XCTAssertTrue(element(app, "camera.guide.wholePlant").exists)
        XCTAssertTrue(element(app, "camera.guide.leaf").exists)
        XCTAssertEqual(element(app, "camera.close").label, "Close camera")
    }

    @MainActor
    func testStory4_guideSwitchChangesTheHintBothWays() {
        let app = launch(scenario: "cameraEmpty")
        XCTAssertEqual(element(app, "camera.hint").label, "Fit the whole plant in the frame")
        XCTAssertTrue(element(app, "camera.guide.wholePlant").isSelected)

        element(app, "camera.guide.leaf").tap()

        XCTAssertTrue(waitForLabel(element(app, "camera.hint"), "Fill the frame with one leaf"))
        XCTAssertTrue(element(app, "camera.guide.leaf").isSelected)
        XCTAssertFalse(element(app, "camera.guide.wholePlant").isSelected)

        element(app, "camera.guide.wholePlant").tap()

        XCTAssertTrue(waitForLabel(element(app, "camera.hint"), "Fit the whole plant in the frame"))
        XCTAssertTrue(element(app, "camera.guide.wholePlant").isSelected)
        XCTAssertFalse(element(app, "camera.guide.leaf").isSelected)
    }

    @MainActor
    func testStory4_threeShotsFillTheCameraAndRemovingTheSecondFreesASlot() {
        let app = launch(scenario: "cameraEmpty")
        let shutter = element(app, "camera.shutter")
        let counter = element(app, "camera.counter")

        shutter.tap()
        XCTAssertTrue(waitForLabel(counter, "1 of 3 photos"))
        shutter.tap()
        XCTAssertTrue(waitForLabel(counter, "2 of 3 photos"))
        shutter.tap()
        XCTAssertTrue(waitForLabel(counter, "3 of 3 photos"))

        XCTAssertEqual(element(app, "camera.remove.1").label, "Remove photo 1")
        XCTAssertEqual(element(app, "camera.remove.2").label, "Remove photo 2")
        XCTAssertEqual(element(app, "camera.remove.3").label, "Remove photo 3")
        XCTAssertEqual(element(app, "camera.identify").label, "Identify (3 photos)")
        XCTAssertFalse(shutter.isEnabled)
        XCTAssertFalse(element(app, "camera.gallery").isEnabled)

        element(app, "camera.remove.2").tap()

        XCTAssertTrue(waitForLabel(counter, "2 of 3 photos"))
        XCTAssertEqual(element(app, "camera.identify").label, "Identify (2 photos)")
        XCTAssertFalse(element(app, "camera.remove.3").exists)
        XCTAssertTrue(shutter.isEnabled)
        XCTAssertTrue(element(app, "camera.gallery").isEnabled)
    }

    @MainActor
    func testStory4_galleryPickAddsAThumbnail() {
        let app = launch(scenario: "cameraEmpty")

        element(app, "camera.gallery").tap()

        XCTAssertTrue(waitForLabel(element(app, "camera.counter"), "1 of 3 photos"))
        XCTAssertEqual(element(app, "camera.remove.1").label, "Remove photo 1")
        XCTAssertEqual(element(app, "camera.identify").label, "Identify (1 photo)")
    }

    @MainActor
    func testStory4_cancelledGalleryPickAddsNothing() {
        let app = launch(scenario: "cameraGalleryCancelled")

        element(app, "camera.gallery").tap()

        XCTAssertTrue(waitForLabel(element(app, "uiTestScenario.galleryCount"), "1"))
        XCTAssertEqual(element(app, "camera.counter").label, "0 of 3 photos")
        XCTAssertFalse(element(app, "camera.remove.1").exists)
        XCTAssertEqual(element(app, "camera.identify").label, "Identify")
        XCTAssertFalse(element(app, "camera.identify").isEnabled)
    }

    @MainActor
    func testStory4_flashButtonTogglesAndEachShotUsesTheFlashOfThatMoment() {
        let app = launch(scenario: "cameraEmpty")
        let flash = element(app, "camera.flash")
        let counter = element(app, "camera.counter")
        XCTAssertEqual(flash.label, "Flash off")

        flash.tap()
        XCTAssertTrue(waitForLabel(flash, "Flash on"))
        element(app, "camera.shutter").tap()
        XCTAssertTrue(waitForLabel(counter, "1 of 3 photos"))

        flash.tap()
        XCTAssertTrue(waitForLabel(flash, "Flash off"))
        element(app, "camera.shutter").tap()
        XCTAssertTrue(waitForLabel(counter, "2 of 3 photos"))

        XCTAssertTrue(waitForLabel(element(app, "uiTestScenario.flashLog"), "ON,OFF"))
    }

    @MainActor
    func testStory4_twoFailedOutcomesShowTipsAndTryAgainHidesThem() {
        let app = launch(scenario: "cameraEmpty")
        let sheet = element(app, "cameraTips.sheet")

        element(app, "uiTestScenario.recordNoPlantFound").tap()

        XCTAssertFalse(sheet.waitForExistence(timeout: 2))
        XCTAssertFalse(hasText(app, "Tips for a clearer photo"))

        element(app, "uiTestScenario.recordFailed").tap()

        XCTAssertTrue(sheet.waitForExistence(timeout: Self.timeout))
        for text in Self.tipsTexts {
            XCTAssertTrue(hasText(app, text), "Missing text: \(text)")
        }
        let tryAgain = element(app, "cameraTips.tryAgain")
        XCTAssertEqual(tryAgain.label, "Try again")

        tryAgain.tap()

        XCTAssertTrue(waitForNonExistence(sheet))
        XCTAssertTrue(element(app, "camera.screen").exists)
    }

    @MainActor
    private func launch(scenario: String) -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", scenario]
        app.launch()
        XCTAssertTrue(element(app, "camera.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(element(app, "camera.counter").waitForExistence(timeout: Self.timeout))
        return app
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
