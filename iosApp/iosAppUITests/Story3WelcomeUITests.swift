import XCTest

/// STORY-3 (first_launch_scan, PLIUS-93), AC16 to AC20: the iOS welcome screen and camera permission screens, with the
/// same words as Android (`feature/welcome` strings).
///
/// AC16 and AC17 launch the live app with no stored session (a fresh install on the Simulator). AC18 to AC20 run the
/// real `WelcomeFlow` in a UI test scenario (`-uiTestScenario <name>`, Debug only) with a fake camera permission:
/// - `welcomeCameraNotDetermined`: not asked yet; the prompt would be granted.
/// - `welcomeCameraRefused`: not asked yet; the prompt is refused.
/// - `welcomeCameraGranted`: camera access already allowed.
/// "Open settings" counts its taps in `uiTestScenario.settingsCount`.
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

    // AC16
    // GIVEN no stored session (a fresh install)
    // WHEN the app starts
    // THEN the welcome screen is the first screen, with "Scan a plant", and no sign-in buttons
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

    // AC17
    // GIVEN the welcome screen of a signed-out app
    // WHEN the user taps "Sign in"
    // THEN the sign-in screen is shown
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

    // AC18
    // GIVEN camera access not asked yet
    // WHEN the user taps "Scan a plant"
    // THEN the explainer shows its title, message, three rows, "Allow camera" and "Choose from gallery";
    //   Back returns to the welcome screen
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

    // AC19
    // GIVEN camera access that the prompt refuses
    // WHEN the user taps "Scan a plant", then "Allow camera"
    // THEN the denied screen shows its title, message, "Choose from gallery" and "Open settings"; "Open settings" opens
    //   the settings once; Back returns to the welcome screen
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

    // AC20
    // GIVEN camera access already allowed
    // WHEN the user taps "Scan a plant"
    // THEN the camera entry point is shown, with no explainer
    @MainActor
    func testStory3_grantedCameraOpensScanEntry() throws {
        let app = try launch(scenario: "welcomeCameraGranted")

        element(app, "welcome.scan").tap()

        XCTAssertTrue(element(app, "scanEntry.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(element(app, "cameraExplainer.screen").exists)
    }

    // MARK: - Helpers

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
