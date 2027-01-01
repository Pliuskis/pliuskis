import XCTest

final class Story5PrivacyLineUITests: XCTestCase {

    private static let timeout: TimeInterval = 10
    private static let line = "We use your photo to name your plant and delete it after 30 days, unless you choose to share it. "
        + "Plants you save keep their photo on your phone. Privacy Policy"
    private static let link = "Privacy Policy"
    private static let largest = "UICTContentSizeCategoryAccessibilityXXXL"

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testStory5_homeShowsThePrivacyLineUnderScanAPlantWithALink() throws {
        let app = launchHome()

        let privacy = element(app, "welcome.privacy")
        XCTAssertTrue(privacy.waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(showsLine(app, privacy))
        XCTAssertTrue(privacy.links[Self.link].exists)
        XCTAssertGreaterThanOrEqual(privacy.frame.minY, element(app, "welcome.scan").frame.maxY - 0.5)
    }

    @MainActor
    func testStory5_explainerReplacesTheKeepBulletWithThePrivacyLine() throws {
        let app = launchHome()
        element(app, "welcome.scan").tap()

        XCTAssertTrue(element(app, "cameraExplainer.screen").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(app.staticTexts["We don't keep your photos unless you say so"].exists)
        let privacy = element(app, "cameraExplainer.privacy")
        XCTAssertTrue(privacy.exists)
        XCTAssertTrue(showsLine(app, privacy))
        XCTAssertTrue(privacy.links[Self.link].exists)
    }

    @MainActor
    func testStory5_homePrivacyLineWrapsAndItsLinkStaysHittableAtTheLargestTextSize() throws {
        let app = launchHome(textSize: Self.largest)

        let privacy = element(app, "welcome.privacy")
        XCTAssertTrue(privacy.waitForExistence(timeout: Self.timeout))
        scrollUntilHittable(app, privacy.links[Self.link])
        XCTAssertTrue(privacy.links[Self.link].isHittable)
        XCTAssertGreaterThan(privacy.frame.height, 60)
        XCTAssertLessThanOrEqual(privacy.frame.width, app.frame.width + 0.5)
    }

    @MainActor
    func testStory5_explainerPrivacyLineWrapsAndItsLinkStaysHittableAtTheLargestTextSize() throws {
        let app = launchHome(textSize: Self.largest)
        scrollUntilHittable(app, element(app, "welcome.scan"))
        element(app, "welcome.scan").tap()
        XCTAssertTrue(element(app, "cameraExplainer.screen").waitForExistence(timeout: Self.timeout))

        let privacy = element(app, "cameraExplainer.privacy")
        XCTAssertTrue(privacy.exists)
        scrollUntilHittable(app, privacy.links[Self.link])
        XCTAssertTrue(privacy.links[Self.link].isHittable)
        XCTAssertGreaterThan(privacy.frame.height, 60)
        XCTAssertLessThanOrEqual(privacy.frame.width, app.frame.width + 0.5)
    }

    @MainActor
    private func launchHome(textSize: String = "UICTContentSizeCategoryL") -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", "welcomeCameraNotDetermined"]
        app.launchArguments += ["-UIPreferredContentSizeCategoryName", textSize]
        app.launchArguments += ["-AppleLanguages", "(en)", "-AppleLocale", "en_US"]
        app.launch()
        XCTAssertTrue(element(app, "welcome.scan").waitForExistence(timeout: Self.timeout))
        return app
    }

    @MainActor
    private func showsLine(_ app: XCUIApplication, _ privacy: XCUIElement) -> Bool {
        let texts = app.staticTexts.matching(NSPredicate(format: "label == %@", Self.line))
        return texts.firstMatch.exists || privacy.label == Self.line
    }

    @MainActor
    private func scrollUntilHittable(_ app: XCUIApplication, _ target: XCUIElement) {
        for _ in 0..<10 where !target.isHittable {
            app.swipeUp()
        }
    }

    @MainActor
    private func element(_ app: XCUIApplication, _ identifier: String) -> XCUIElement {
        app.descendants(matching: .any)[identifier].firstMatch
    }
}
