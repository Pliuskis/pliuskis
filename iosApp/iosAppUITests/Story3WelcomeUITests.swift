import XCTest

final class Story3WelcomeUITests: XCTestCase {

    private static let timeout: TimeInterval = 10

    private static let welcomeTitle = "Find out what your plant needs"
    private static let explainerTexts = [
        "Allow the camera to scan your plant",
        "Next, your phone will ask for camera access. This is how we use it:",
        "Only while you scan",
        "Photos are used only to name your plant",
        "We don't keep your photos unless you say so",
    ]
    private static let deniedTexts = [
        "Camera access is off",
        "You can still pick a photo of your plant from your gallery. Or turn the camera on in Settings.",
    ]

    override func setUpWithError() throws {
        continueAfterFailure = false
    }

    @MainActor
    func testStory3_signedOutLaunchShowsWelcome() {
        let app = XCUIApplication()
        app.launch()

        XCTAssertTrue(element(app, "welcome.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(app.staticTexts[Self.welcomeTitle].exists)
        XCTAssertTrue(app.staticTexts["No account needed."].exists)
        XCTAssertEqual(element(app, "welcome.scan").label, "Scan a plant")
        XCTAssertFalse(element(app, "signIn.google").exists)
        XCTAssertFalse(element(app, "signIn.apple").exists)
    }

    @MainActor
    func testStory3_signInFromWelcomeShowsSignIn() {
        let app = XCUIApplication()
        app.launch()
        let signIn = element(app, "welcome.signIn")
        XCTAssertTrue(signIn.waitForExistence(timeout: Self.timeout))
        XCTAssertEqual(signIn.label, "Sign in")

        signIn.tap()

        XCTAssertTrue(element(app, "signIn.screen").waitForExistence(timeout: Self.timeout))
    }

    @MainActor
    func testStory3_scanShowsExplainerAndBackReturns() throws {
        let app = try launch(scenario: "welcomeCameraNotDetermined")

        element(app, "welcome.scan").tap()

        XCTAssertTrue(element(app, "cameraExplainer.screen").waitForExistence(timeout: Self.timeout))
        for text in Self.explainerTexts {
            XCTAssertTrue(app.staticTexts[text].exists, "Missing text: \(text)")
        }
        XCTAssertEqual(element(app, "cameraExplainer.allow").label, "Allow camera")
        XCTAssertEqual(element(app, "cameraExplainer.gallery").label, "Choose from gallery")

        app.navigationBars.buttons.element(boundBy: 0).tap()

        XCTAssertTrue(element(app, "welcome.screen").waitForExistence(timeout: Self.timeout))
    }

    @MainActor
    func testStory3_refusedCameraShowsDeniedScreen() throws {
        let app = try launch(scenario: "welcomeCameraRefused")
        element(app, "welcome.scan").tap()
        XCTAssertTrue(element(app, "cameraExplainer.allow").waitForExistence(timeout: Self.timeout))

        element(app, "cameraExplainer.allow").tap()

        XCTAssertTrue(element(app, "cameraDenied.screen").waitForExistence(timeout: Self.timeout))
        for text in Self.deniedTexts {
            XCTAssertTrue(app.staticTexts[text].exists, "Missing text: \(text)")
        }
        XCTAssertEqual(element(app, "cameraDenied.gallery").label, "Choose from gallery")
        let settings = element(app, "cameraDenied.settings")
        XCTAssertEqual(settings.label, "Open settings")

        settings.tap()
        XCTAssertEqual(element(app, "uiTestScenario.settingsCount").label, "1")

        app.navigationBars.buttons.element(boundBy: 0).tap()
        XCTAssertTrue(element(app, "welcome.screen").waitForExistence(timeout: Self.timeout))
    }

    @MainActor
    func testStory3_grantedCameraOpensCamera() throws {
        let app = try launch(scenario: "welcomeCameraGranted")

        element(app, "welcome.scan").tap()

        XCTAssertTrue(element(app, "camera.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(element(app, "scanEntry.screen").exists)
        XCTAssertFalse(element(app, "cameraExplainer.screen").exists)
    }

    @MainActor
    private func launch(scenario: String) throws -> XCUIApplication {
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #else
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", scenario]
        app.launch()
        XCTAssertTrue(element(app, "welcome.scan").waitForExistence(timeout: Self.timeout))
        return app
        #endif
    }

    @MainActor
    private func element(_ app: XCUIApplication, _ identifier: String) -> XCUIElement {
        app.descendants(matching: .any)[identifier].firstMatch
    }
}
