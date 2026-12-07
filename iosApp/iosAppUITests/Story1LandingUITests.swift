import XCTest

final class Story1LandingUITests: XCTestCase {

    private static let timeout: TimeInterval = 10

    private static let landingTexts = [
        "Pliuškis",
        "Find out what your plant needs",
        "Take a photo of any houseplant. We'll name it and show you simple care steps.",
        "Free to start. Sign in to scan your first plant.",
        "By continuing you agree to the Terms and the Privacy Policy.",
    ]
    private static let signInFailed = "Couldn't sign in. Check your connection and try again."
    private static let explainerTitle = "Allow the camera to scan your plant"

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testStory1_signedOutAppShowsTheLandingScreenAndNoScanScreens() {
        let app = launch(scenario: "landingSignedOut")

        XCTAssertTrue(element(app, "landing.screen").waitForExistence(timeout: Self.timeout))
        for text in Self.landingTexts {
            XCTAssertTrue(app.staticTexts[text].exists, "Missing text: \(text)")
        }
        XCTAssertTrue(app.buttons["Sign in with Apple"].exists)
        XCTAssertTrue(app.buttons["Sign in with Google"].exists)
        XCTAssertTrue(element(app, "landing.apple").isEnabled)
        XCTAssertTrue(element(app, "landing.google").isEnabled)
        XCTAssertFalse(element(app, "landing.error").exists)
        XCTAssertFalse(element(app, "welcome.scan").exists)
        XCTAssertFalse(element(app, "cameraExplainer.screen").exists)
        XCTAssertFalse(element(app, "cameraDenied.screen").exists)
        XCTAssertFalse(element(app, "camera.screen").exists)
        XCTAssertFalse(element(app, "scanEntry.screen").exists)
    }

    @MainActor
    func testStory1_landingScreenOffersTermsAndPrivacyPolicyLinks() {
        let app = launch(scenario: "landingSignedOut")

        XCTAssertTrue(element(app, "landing.screen").waitForExistence(timeout: Self.timeout))
        let legal = element(app, "landing.legal")
        XCTAssertTrue(legal.links["Terms"].exists)
        XCTAssertTrue(legal.links["Privacy Policy"].exists)
    }

    @MainActor
    func testStory1_successfulSignInWithoutCameraAccessShowsTheExplainer() {
        let app = launch(scenario: "landingSignInSucceeds")
        XCTAssertTrue(element(app, "landing.screen").waitForExistence(timeout: Self.timeout))

        element(app, "landing.google").tap()

        XCTAssertTrue(element(app, "cameraExplainer.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(app.staticTexts[Self.explainerTitle].exists)
        XCTAssertFalse(element(app, "landing.screen").exists)
        app.navigationBars.buttons.element(boundBy: 0).tap()
        XCTAssertTrue(element(app, "welcome.scan").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(element(app, "landing.screen").exists)
    }

    @MainActor
    func testStory1_successfulSignInWithCameraAccessShowsTheCamera() {
        let app = launch(scenario: "landingSignInSucceedsCameraGranted")
        XCTAssertTrue(element(app, "landing.screen").waitForExistence(timeout: Self.timeout))

        element(app, "landing.apple").tap()

        XCTAssertTrue(element(app, "camera.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(element(app, "cameraExplainer.screen").exists)
        XCTAssertFalse(element(app, "landing.screen").exists)
    }

    @MainActor
    func testStory1_cancelledSignInStaysOnTheLandingScreenWithoutBanner() {
        let app = launch(scenario: "landingSignInCancelled")
        XCTAssertTrue(element(app, "landing.screen").waitForExistence(timeout: Self.timeout))

        element(app, "landing.google").tap()

        XCTAssertTrue(element(app, "uiTestScenario.signInAttempts").waitForLabel("1", timeout: Self.timeout))
        XCTAssertTrue(element(app, "landing.screen").exists)
        XCTAssertFalse(element(app, "landing.error").exists)
        XCTAssertTrue(app.staticTexts["Free to start. Sign in to scan your first plant."].exists)
        XCTAssertTrue(element(app, "landing.google").isEnabled)
        XCTAssertTrue(element(app, "landing.apple").isEnabled)
    }

    @MainActor
    func testStory1_failedSignInShowsTheBannerAndBothButtonsStayEnabled() {
        let app = launch(scenario: "landingSignInFails")
        XCTAssertTrue(element(app, "landing.screen").waitForExistence(timeout: Self.timeout))

        element(app, "landing.apple").tap()

        let banner = element(app, "landing.error")
        XCTAssertTrue(banner.waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(app.staticTexts[Self.signInFailed].exists)
        XCTAssertFalse(app.staticTexts["Free to start. Sign in to scan your first plant."].exists)
        XCTAssertTrue(element(app, "landing.google").isEnabled)
        XCTAssertTrue(element(app, "landing.apple").isEnabled)
        XCTAssertFalse(element(app, "welcome.scan").exists)
    }

    @MainActor
    func testStory1_storedSessionLaunchShowsTheSignedInStartAndNotTheLandingScreen() {
        let app = launch(scenario: "signedInStartCameraGranted")

        XCTAssertTrue(element(app, "welcome.scan").waitForExistence(timeout: Self.timeout))
        XCTAssertEqual(element(app, "welcome.scan").label, "Scan a plant")
        XCTAssertFalse(element(app, "landing.screen").exists)
        XCTAssertFalse(app.staticTexts["No account needed."].exists)
        XCTAssertFalse(element(app, "welcome.signIn").exists)
    }

    @MainActor
    func testStory1_signedInStartOffersTheAccountMenuAndSignOutShowsTheLandingScreen() {
        let app = launch(scenario: "signedInStartCameraGranted")
        XCTAssertTrue(element(app, "welcome.scan").waitForExistence(timeout: Self.timeout))

        element(app, "account.menu").tap()

        XCTAssertTrue(element(app, "account.signOut").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(element(app, "account.delete").exists)

        element(app, "account.signOut").tap()

        XCTAssertTrue(element(app, "landing.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(element(app, "welcome.scan").exists)
    }

    @MainActor
    func testStory1_signOutWhileTheCameraIsOpenShowsTheLandingScreen() {
        let app = launch(scenario: "signedInStartCameraGranted")
        XCTAssertTrue(element(app, "welcome.scan").waitForExistence(timeout: Self.timeout))
        element(app, "welcome.scan").tap()
        XCTAssertTrue(element(app, "camera.screen").waitForExistence(timeout: Self.timeout))

        element(app, "uiTestScenario.signOut").tap()

        XCTAssertTrue(element(app, "landing.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(element(app, "camera.screen").exists)
        XCTAssertFalse(element(app, "welcome.scan").exists)
    }

    @MainActor
    private func launch(scenario: String) -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", scenario]
        app.launch()
        return app
    }

    @MainActor
    private func element(_ app: XCUIApplication, _ identifier: String) -> XCUIElement {
        app.descendants(matching: .any)[identifier].firstMatch
    }
}

private extension XCUIElement {
    func waitForLabel(_ label: String, timeout: TimeInterval) -> Bool {
        let predicate = NSPredicate(format: "label == %@", label)
        let expectation = XCTNSPredicateExpectation(predicate: predicate, object: self)
        return XCTWaiter.wait(for: [expectation], timeout: timeout) == .completed
    }
}
