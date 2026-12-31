import XCTest

final class Story6SettingsPrivacyUITests: XCTestCase {

    private static let timeout: TimeInterval = 10
    private static let photos = "Scan photos are used to name your plant and are deleted after 30 days, "
        + "unless you choose to share them. Plants you save keep their photo on your phone. "
        + "Photos waiting on your phone are deleted when you delete your account."
    private static let ai = "Pliuškis uses AI to name plants from your photos and to help draft care advice. "
        + "Each care card lists its sources."
    private static let help = "Off unless you turn it on. When it's off, your photos are never used to train anything."
    private static let toggleLabel = "Use my photos to improve plant identification"

    override func setUpWithError() throws {
        continueAfterFailure = false
    }

    @MainActor
    func testStory6_accountMenuListsSettingsBetweenMyDevicesAndShareUsageData() throws {
        let app = try launch(scenario: "signedInConsentDenied")

        element(app, "account.menu").tap()

        let myDevices = element(app, "account.myDevices")
        let settings = element(app, "account.settings")
        let share = element(app, "account.shareUsageData")
        XCTAssertTrue(settings.waitForExistence(timeout: Self.timeout))
        XCTAssertEqual(settings.label, "Settings")
        XCTAssertTrue(myDevices.exists)
        XCTAssertTrue(share.exists)
        XCTAssertLessThan(myDevices.frame.minY, settings.frame.minY)
        XCTAssertLessThan(settings.frame.minY, share.frame.minY)
    }

    @MainActor
    func testStory6_deviceListAccountMenuListsSettings() throws {
        let app = try launch(scenario: "signedInConsentDenied")
        element(app, "account.menu").tap()
        XCTAssertTrue(element(app, "account.myDevices").waitForExistence(timeout: Self.timeout))
        element(app, "account.myDevices").tap()
        XCTAssertTrue(element(app, "account.menu").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(element(app, "welcome.scan").exists)

        element(app, "account.menu").tap()

        XCTAssertTrue(element(app, "account.settings").waitForExistence(timeout: Self.timeout))
        XCTAssertTrue(element(app, "account.shareUsageData").exists)
    }

    @MainActor
    func testStory6_settingsShowsTitleHeadingAndTheFourItemsInOrder() throws {
        let app = try openSettings()

        XCTAssertTrue(app.navigationBars["Settings"].exists)
        let heading = app.staticTexts["Privacy"].firstMatch
        let yourPhotos = app.staticTexts["Your photos"].firstMatch
        let photosBody = app.staticTexts.matching(NSPredicate(format: "label == %@", Self.photos)).firstMatch
        let aiTitle = app.staticTexts["AI in Pliuškis"].firstMatch
        let aiBody = app.staticTexts[Self.ai].firstMatch
        let toggle = element(app, "settings.photoTraining")
        let helpLine = app.staticTexts[Self.help].firstMatch
        let policy = element(app, "settings.privacyPolicy")
        let items = [heading, yourPhotos, photosBody, aiTitle, aiBody, toggle, helpLine, policy]

        for item in items {
            XCTAssertTrue(item.exists, "Missing \(item)")
        }
        XCTAssertEqual(toggle.label, Self.toggleLabel)
        XCTAssertEqual(policy.label, "Privacy Policy")
        let order = items.map { $0.frame.minY }
        XCTAssertEqual(order, order.sorted())
    }

    @MainActor
    func testStory6_trainingToggleStartsOffOverAnUnsetChoice() throws {
        let app = try openSettings()

        XCTAssertEqual(element(app, "settings.photoTraining").value as? String, "0")
        XCTAssertEqual(element(app, "uiTestScenario.photoTraining").label, "false")
    }

    @MainActor
    func testStory6_tappingTheToggleFlipsItsValueAndTheStoredChoice() throws {
        let app = try openSettings()
        let toggle = element(app, "settings.photoTraining")

        toggle.tap()
        XCTAssertEqual(toggle.value as? String, "1")
        XCTAssertEqual(element(app, "uiTestScenario.photoTraining").label, "true")

        toggle.tap()
        XCTAssertEqual(toggle.value as? String, "0")
        XCTAssertEqual(element(app, "uiTestScenario.photoTraining").label, "false")
    }

    @MainActor
    func testStory6_backFromSettingsOpenedOnTheHomeShowsTheHome() throws {
        let app = try openSettings()

        app.navigationBars.buttons.element(boundBy: 0).tap()

        XCTAssertTrue(element(app, "welcome.scan").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(element(app, "settings.photoTraining").exists)
    }

    @MainActor
    func testStory6_backFromSettingsOpenedOnTheDeviceListShowsTheDeviceList() throws {
        let app = try launch(scenario: "signedInConsentDenied")
        element(app, "account.menu").tap()
        element(app, "account.myDevices").tap()
        XCTAssertTrue(element(app, "account.menu").waitForExistence(timeout: Self.timeout))
        element(app, "account.menu").tap()
        XCTAssertTrue(element(app, "account.settings").waitForExistence(timeout: Self.timeout))
        element(app, "account.settings").tap()
        XCTAssertTrue(element(app, "settings.photoTraining").waitForExistence(timeout: Self.timeout))

        app.navigationBars.buttons.element(boundBy: 0).tap()

        XCTAssertTrue(element(app, "account.menu").waitForExistence(timeout: Self.timeout))
        XCTAssertFalse(element(app, "settings.photoTraining").exists)
        XCTAssertFalse(element(app, "welcome.scan").exists)
    }

    @MainActor
    func testStory6_signingOutAndInAgainShowsTheToggleOff() throws {
        let app = try openSettings()
        element(app, "settings.photoTraining").tap()
        XCTAssertEqual(element(app, "uiTestScenario.photoTraining").label, "true")

        element(app, "uiTestScenario.signOut").tap()
        XCTAssertTrue(element(app, "landing.google").waitForExistence(timeout: Self.timeout))
        element(app, "landing.google").tap()
        XCTAssertTrue(element(app, "camera.close").waitForExistence(timeout: Self.timeout))
        element(app, "camera.close").tap()
        XCTAssertTrue(element(app, "welcome.scan").waitForExistence(timeout: Self.timeout))
        element(app, "account.menu").tap()
        element(app, "account.settings").tap()

        XCTAssertTrue(element(app, "settings.photoTraining").waitForExistence(timeout: Self.timeout))
        XCTAssertEqual(element(app, "settings.photoTraining").value as? String, "0")
        XCTAssertEqual(element(app, "uiTestScenario.photoTraining").label, "false")
    }

    @MainActor
    func testStory6_everyItemIsReachableAtAccessibilityXXXLAndTheToggleIsOneElement() throws {
        let app = try launch(scenario: "signedInConsentDenied", largeText: true)
        element(app, "account.menu").tap()
        XCTAssertTrue(element(app, "account.settings").waitForExistence(timeout: Self.timeout))
        element(app, "account.settings").tap()
        XCTAssertTrue(app.navigationBars["Settings"].waitForExistence(timeout: Self.timeout))

        let toggle = element(app, "settings.photoTraining")
        let policy = element(app, "settings.privacyPolicy")
        var swipes = 0
        while !(toggle.exists && toggle.isHittable && policy.exists && policy.isHittable) && swipes < 12 {
            app.swipeUp()
            swipes += 1
        }

        XCTAssertTrue(toggle.exists)
        XCTAssertTrue(policy.isHittable)
        XCTAssertEqual(toggle.label, Self.toggleLabel)
        XCTAssertNotNil(toggle.value as? String)
        XCTAssertEqual(app.switches.matching(identifier: "settings.photoTraining").count, 1)
        XCTAssertEqual(app.staticTexts.matching(NSPredicate(format: "label == %@", Self.toggleLabel)).count, 0)
    }

    @MainActor
    private func openSettings() throws -> XCUIApplication {
        let app = try launch(scenario: "signedInConsentDenied")
        element(app, "account.menu").tap()
        XCTAssertTrue(element(app, "account.settings").waitForExistence(timeout: Self.timeout))
        element(app, "account.settings").tap()
        XCTAssertTrue(element(app, "settings.photoTraining").waitForExistence(timeout: Self.timeout))
        return app
    }

    @MainActor
    private func launch(scenario: String, largeText: Bool = false) throws -> XCUIApplication {
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #else
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", scenario]
        if largeText {
            app.launchArguments += ["-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXXL"]
        }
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
