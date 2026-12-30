import XCTest

final class Story4CareCardFeedbackUITests: XCTestCase {

    private static let sections = ["whatItIs", "water", "placement", "ease"]
    private static let question = "Did this help?"
    private static let thanks = "Thanks for telling us."
    private static let lastFeedback = "uiTestScenario.lastFeedback"
    private static let feedbackCount = "uiTestScenario.feedbackCount"
    private static let reasons: [(code: String, title: String)] = [
        ("hard_to_understand", "Hard to understand"),
        ("doesnt_fit_my_home", "Doesn't fit my home"),
        ("seems_wrong", "Seems wrong"),
        ("too_long", "Too long"),
        ("something_missing", "Something's missing"),
    ]
    private static let largeText = "UICTContentSizeCategoryAccessibilityL"

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testStory4_eachAdviceTileEndsWithTheQuestionYesAndNoOnOneRow() throws {
        let app = try launch("asking")

        for section in Self.sections {
            let question = control(app, section, "question")
            CareCardUI.scrollIntoView(app, question)
            let yes = control(app, section, "yes")
            let no = control(app, section, "no")
            XCTAssertEqual(question.label, Self.question, section)
            XCTAssertEqual(yes.label, "Yes", section)
            XCTAssertEqual(no.label, "No", section)
            XCTAssertEqual(yes.elementType, .button, section)
            XCTAssertEqual(no.elementType, .button, section)
            XCTAssertLessThanOrEqual(question.frame.maxX, yes.frame.minX + 0.5, "\(section) question left of Yes")
            XCTAssertLessThanOrEqual(yes.frame.maxX, no.frame.minX + 0.5, "\(section) Yes left of No")
            XCTAssertEqual(question.frame.midY, yes.frame.midY, accuracy: yes.frame.height, section)
            XCTAssertEqual(yes.frame.midY, no.frame.midY, accuracy: 1, section)
            XCTAssertFalse(control(app, section, "thanks").exists, section)
        }
        attachCareCardScreenshot(app, name: "careCard.feedback.asking")
    }

    @MainActor
    func testStory4_theRowSitsInsideItsTileUnderTheAdviceTextAndBeforeTheNextTile() throws {
        let app = try launch("asking")

        let order = ["careCard.whatItIs", "careCard.feedback.whatItIs.question", "careCard.water",
                     "careCard.feedback.water.question", "careCard.placement",
                     "careCard.feedback.placement.question", "careCard.ease", "careCard.feedback.ease.question"]
        var previous: String?
        for identifier in order {
            let current = CareCardUI.element(app, identifier)
            XCTAssertTrue(current.exists, identifier)
            if let previous {
                let above = CareCardUI.element(app, previous).frame
                XCTAssertLessThanOrEqual(above.maxY, current.frame.minY + 0.5, "\(previous) is not above \(identifier)")
            }
            previous = identifier
        }
    }

    @MainActor
    func testStory4_safetyTileAndSourcesHaveNoQuestion() throws {
        let app = try launch("asking")

        XCTAssertTrue(CareCardUI.element(app, CareCardUI.safety).exists)
        XCTAssertEqual(CareCardUI.count(app, labelContaining: Self.question), Self.sections.count)
        XCTAssertFalse(CareCardUI.element(app, "careCard.feedback.safety.question").exists)
        XCTAssertFalse(CareCardUI.element(app, "careCard.feedback.sources.question").exists)
    }

    @MainActor
    func testStory4_generalGuidanceTileStillAsksTheQuestion() throws {
        let app = try CareCardUI.launchCard("hydrangea", extraFeedback: "asking")

        for section in Self.sections {
            XCTAssertTrue(control(app, section, "question").exists, section)
        }
    }

    @MainActor
    func testStory4_loadingAndErrorsShowNoQuestion() throws {
        for state in ["loading", "errorOffline", "errorFailed"] {
            let app = try CareCardUI.launchCard("monstera", state: state, extraFeedback: "asking")

            XCTAssertEqual(CareCardUI.count(app, labelContaining: Self.question), 0, state)
            XCTAssertFalse(CareCardUI.element(app, "careCard.feedback.water.yes").exists, state)
        }
    }

    @MainActor
    func testStory4_offlineCardKeptCopyStillAsksTheQuestion() throws {
        let app = try CareCardUI.launchCard("monstera", freshness: "offline", extraFeedback: "asking")

        XCTAssertTrue(control(app, "water", "question").exists)
    }

    @MainActor
    func testStory4_noUnderWaterOpensTheSheetWithAllItsParts() throws {
        let app = try launch("live")

        tap(app, "water", "no")

        let title = CareCardUI.sheet(app, "title")
        XCTAssertTrue(title.waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertEqual(title.label, "What didn't help?")
        XCTAssertEqual(CareCardUI.sheet(app, "subtitle").label, "Optional. It helps us improve the Water section.")
        for reason in Self.reasons {
            let chip = CareCardUI.sheet(app, "reason.\(reason.code)")
            CareCardUI.reveal(app, chip)
            XCTAssertEqual(chip.label, reason.title, reason.code)
            XCTAssertEqual(chip.elementType, .button, reason.code)
            XCTAssertFalse(chip.isSelected, reason.code)
        }
        let details = CareCardUI.sheet(app, "details")
        CareCardUI.reveal(app, details)
        XCTAssertTrue(
            details.placeholderValue == "For example: my flat is cold in winter"
                || details.label == "For example: my flat is cold in winter",
            "Details field shows \(details.label) / \(details.placeholderValue ?? "nil")"
        )
        XCTAssertTrue(CareCardUI.count(app, labelContaining: "Anything else? (optional)") >= 1)
        CareCardUI.reveal(app, CareCardUI.sheet(app, "send"))
        XCTAssertEqual(CareCardUI.sheet(app, "send").label, "Send")
        XCTAssertEqual(CareCardUI.sheet(app, "send").elementType, .button)
        CareCardUI.reveal(app, CareCardUI.sheet(app, "skip"))
        XCTAssertEqual(CareCardUI.sheet(app, "skip").label, "Skip")
        XCTAssertEqual(CareCardUI.sheet(app, "skip").elementType, .button)
        XCTAssertEqual(element(app, Self.feedbackCount).label, "0")
    }

    @MainActor
    func testStory4_theNoPillShowsSelectedWhileTheSheetIsOpen() throws {
        let app = try launch("live")

        let no = control(app, "water", "no")
        CareCardUI.scrollIntoView(app, no)
        XCTAssertFalse(no.isSelected)
        no.tap()

        XCTAssertTrue(CareCardUI.sheet(app, "title").waitForExistence(timeout: CareCardUI.timeout))
        let selected = control(app, "water", "no")
        XCTAssertTrue(selected.exists, "The No pill stays in the card behind the sheet")
        XCTAssertTrue(selected.isSelected, "The No pill is not selected while the sheet is open")
        XCTAssertFalse(control(app, "placement", "no").isSelected)
    }

    @MainActor
    func testStory4_aChipAndTextSentRecordTheCodeAndTheTextAndShowTheThankYou() throws {
        let app = try launch("live")

        tap(app, "water", "no")
        XCTAssertTrue(CareCardUI.sheet(app, "title").waitForExistence(timeout: CareCardUI.timeout))
        tapSheet(app, "reason.doesnt_fit_my_home")
        let details = CareCardUI.sheet(app, "details")
        CareCardUI.reveal(app, details)
        details.tap()
        details.typeText("My flat is cold in winter")
        tapSheet(app, "send")

        let thanks = control(app, "water", "thanks")
        XCTAssertTrue(thanks.waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertEqual(thanks.label, Self.thanks)
        XCTAssertFalse(CareCardUI.sheet(app, "title").exists)
        XCTAssertFalse(control(app, "water", "question").exists)
        XCTAssertEqual(element(app, Self.lastFeedback).label, "water,false,doesnt_fit_my_home,My flat is cold in winter")
        XCTAssertEqual(element(app, Self.feedbackCount).label, "1")
        XCTAssertTrue(control(app, "placement", "question").exists)
    }

    @MainActor
    func testStory4_textAloneIsRecordedWithoutACodeAndASpaceOnlyTextWithoutAReason() throws {
        let app = try launch("live")

        tap(app, "water", "no")
        XCTAssertTrue(CareCardUI.sheet(app, "title").waitForExistence(timeout: CareCardUI.timeout))
        let details = CareCardUI.sheet(app, "details")
        CareCardUI.reveal(app, details)
        details.tap()
        details.typeText("  Leaves went yellow  ")
        tapSheet(app, "send")
        XCTAssertTrue(control(app, "water", "thanks").waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertEqual(element(app, Self.lastFeedback).label, "water,false,,Leaves went yellow")

        tap(app, "ease", "no")
        XCTAssertTrue(CareCardUI.sheet(app, "title").waitForExistence(timeout: CareCardUI.timeout))
        let blank = CareCardUI.sheet(app, "details")
        CareCardUI.reveal(app, blank)
        blank.tap()
        blank.typeText("   ")
        tapSheet(app, "send")
        XCTAssertTrue(control(app, "ease", "thanks").waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertEqual(element(app, Self.lastFeedback).label, "ease,false,,")
    }

    @MainActor
    func testStory4_aChipMovesWhenAnotherIsTappedAndClearsWhenTappedAgain() throws {
        let app = try launch("live")

        tap(app, "placement", "no")
        XCTAssertTrue(CareCardUI.sheet(app, "title").waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertEqual(
            CareCardUI.sheet(app, "subtitle").label,
            "Optional. It helps us improve the Where to put it section."
        )
        let wrong = CareCardUI.sheet(app, "reason.seems_wrong")
        let long = CareCardUI.sheet(app, "reason.too_long")

        tapSheet(app, "reason.seems_wrong")
        XCTAssertTrue(wrong.isSelected)
        XCTAssertFalse(long.isSelected)
        attachCareCardScreenshot(app, name: "careCard.feedback.sheet.chipSelected")

        tapSheet(app, "reason.too_long")
        XCTAssertFalse(wrong.isSelected)
        XCTAssertTrue(long.isSelected)

        tapSheet(app, "reason.too_long")
        XCTAssertFalse(wrong.isSelected)
        XCTAssertFalse(long.isSelected)

        tapSheet(app, "send")
        XCTAssertTrue(control(app, "placement", "thanks").waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertEqual(element(app, Self.lastFeedback).label, "placement,false,,")
        XCTAssertEqual(element(app, Self.feedbackCount).label, "1")
    }

    @MainActor
    func testStory4_skipRecordsNoReasonEvenWithAChipSelected() throws {
        let app = try launch("live")

        tap(app, "ease", "no")
        XCTAssertTrue(CareCardUI.sheet(app, "title").waitForExistence(timeout: CareCardUI.timeout))
        tapSheet(app, "reason.seems_wrong")
        tapSheet(app, "skip")

        XCTAssertTrue(control(app, "ease", "thanks").waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertFalse(CareCardUI.sheet(app, "title").exists)
        XCTAssertEqual(element(app, Self.lastFeedback).label, "ease,false,,")
        XCTAssertEqual(element(app, Self.feedbackCount).label, "1")
    }

    @MainActor
    func testStory4_swipingTheSheetDownRecordsTheNoWithoutAReason() throws {
        let app = try launch("live")

        tap(app, "water", "no")
        let title = CareCardUI.sheet(app, "title")
        XCTAssertTrue(title.waitForExistence(timeout: CareCardUI.timeout))
        tapSheet(app, "reason.too_long")
        let start = title.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: -1))
        let end = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.98))
        for _ in 0..<3 where title.exists {
            start.press(forDuration: 0.1, thenDragTo: end, withVelocity: .fast, thenHoldForDuration: 0)
            _ = control(app, "water", "thanks").waitForExistence(timeout: 3)
        }

        XCTAssertTrue(control(app, "water", "thanks").waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertFalse(CareCardUI.sheet(app, "title").exists)
        XCTAssertEqual(element(app, Self.lastFeedback).label, "water,false,,")
        XCTAssertEqual(element(app, Self.feedbackCount).label, "1")
    }

    @MainActor
    func testStory4_yesUnderWhatItIsShowsTheThankYouInsteadOfTheButtons() throws {
        let app = try launch("live")

        tap(app, "whatItIs", "yes")

        let thanks = control(app, "whatItIs", "thanks")
        XCTAssertTrue(thanks.waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertEqual(thanks.label, Self.thanks)
        XCTAssertFalse(control(app, "whatItIs", "yes").exists)
        XCTAssertFalse(control(app, "whatItIs", "no").exists)
        XCTAssertFalse(control(app, "whatItIs", "question").exists)
        XCTAssertEqual(element(app, Self.lastFeedback).label, "whatItIs,true,,")
        XCTAssertTrue(control(app, "water", "yes").exists)
    }

    @MainActor
    func testStory4_aDoubleTapOnYesRecordsOneAnswer() throws {
        let app = try launch("live")

        let yes = control(app, "whatItIs", "yes")
        CareCardUI.scrollIntoView(app, yes)
        yes.doubleTap()

        XCTAssertTrue(control(app, "whatItIs", "thanks").waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertEqual(element(app, Self.feedbackCount).label, "1")
    }

    @MainActor
    func testStory4_aThankedSectionCannotBeAnsweredAgain() throws {
        let app = try launch("live")

        tap(app, "water", "yes")

        XCTAssertTrue(control(app, "water", "thanks").waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertEqual(CareCardUI.count(app, "careCard.feedback.water.thanks"), 1)
        XCTAssertFalse(control(app, "water", "yes").exists)
        XCTAssertEqual(element(app, Self.feedbackCount).label, "1")
    }

    @MainActor
    func testStory4_aSectionAnsweredForThisVersionShowsTheThankYouWithoutTheQuestion() throws {
        let app = try launch("answered")

        let thanks = control(app, "water", "thanks")
        XCTAssertTrue(thanks.waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertEqual(thanks.label, Self.thanks)
        XCTAssertFalse(control(app, "water", "question").exists)
        XCTAssertFalse(control(app, "water", "yes").exists)
        XCTAssertFalse(control(app, "water", "no").exists)
        for section in ["whatItIs", "placement", "ease"] {
            XCTAssertTrue(control(app, section, "question").exists, section)
            XCTAssertFalse(control(app, section, "thanks").exists, section)
        }
        XCTAssertEqual(element(app, Self.feedbackCount).label, "0")
    }

    @MainActor
    func testStory4_rowAndSheetPartsAreSeparateElementsWithIdentifiers() throws {
        let app = try launch("live")

        for part in ["question", "yes", "no"] {
            XCTAssertEqual(CareCardUI.count(app, "careCard.feedback.water.\(part)"), 1, part)
        }
        XCTAssertEqual(control(app, "water", "yes").elementType, .button)
        XCTAssertEqual(control(app, "water", "no").elementType, .button)
        XCTAssertNotEqual(control(app, "water", "question").elementType, .button)
        for part in ["yes", "no"] {
            XCTAssertGreaterThanOrEqual(control(app, "water", part).frame.height, 44, part)
        }

        tap(app, "water", "no")

        XCTAssertTrue(CareCardUI.sheet(app, "title").waitForExistence(timeout: CareCardUI.timeout))
        for part in ["title", "subtitle", "details", "send", "skip"] + Self.reasons.map({ "reason.\($0.code)" }) {
            XCTAssertEqual(CareCardUI.count(app, "careCard.feedbackSheet.\(part)"), 1, part)
        }
        for part in ["send", "skip"] + Self.reasons.map({ "reason.\($0.code)" }) {
            let target = CareCardUI.sheet(app, part)
            CareCardUI.reveal(app, target)
            XCTAssertGreaterThanOrEqual(target.frame.height, 44, part)
        }
        XCTAssertNotEqual(CareCardUI.sheet(app, "title").elementType, .button)
    }

    @MainActor
    func testStory4_theDetailsFieldKeepsAtMostTwoHundredCharacters() throws {
        let app = try launch("live")

        tap(app, "water", "no")
        XCTAssertTrue(CareCardUI.sheet(app, "title").waitForExistence(timeout: CareCardUI.timeout))
        let details = CareCardUI.sheet(app, "details")
        CareCardUI.reveal(app, details)
        details.tap()
        details.typeText(String(repeating: "a", count: 230))

        let shown = try XCTUnwrap(details.value as? String)
        XCTAssertEqual(shown.count, 200)
        tapSheet(app, "send")

        XCTAssertTrue(control(app, "water", "thanks").waitForExistence(timeout: CareCardUI.timeout))
        XCTAssertEqual(
            element(app, Self.lastFeedback).label,
            "water,false,," + String(repeating: "a", count: 200)
        )
    }

    @MainActor
    func testStory4_screenshotsShowTheRowsAndTheOpenSheetInLightAndDark() throws {
        for appearance in [CareCardAppearance.light, .dark] {
            let app = try CareCardUI.launchCard("monstera", appearance: appearance, extraFeedback: "live")

            tap(app, "whatItIs", "yes")
            XCTAssertTrue(control(app, "whatItIs", "thanks").waitForExistence(timeout: CareCardUI.timeout))
            CareCardUI.scrollIntoView(app, control(app, "water", "question"))
            attachCareCardScreenshot(app, name: "careCard.feedback.rows.\(appearance.rawValue)")

            tap(app, "water", "no")
            XCTAssertTrue(CareCardUI.sheet(app, "title").waitForExistence(timeout: CareCardUI.timeout))
            tapSheet(app, "reason.seems_wrong")
            XCTAssertTrue(CareCardUI.sheet(app, "reason.seems_wrong").isSelected)
            attachCareCardScreenshot(app, name: "careCard.feedback.sheet.\(appearance.rawValue)")
            app.terminate()
        }
    }

    @MainActor
    func testStory4_atTheLargeAccessibilityTextSizeSendAndSkipStayReachableAndNoChipIsCut() throws {
        let app = try CareCardUI.launchCard("monstera", textSize: Self.largeText, extraFeedback: "live")

        tap(app, "whatItIs", "yes")
        XCTAssertTrue(control(app, "whatItIs", "thanks").waitForExistence(timeout: CareCardUI.timeout))
        CareCardUI.scrollIntoView(app, control(app, "water", "question"))
        attachCareCardScreenshot(app, name: "careCard.feedback.rows.accessibilityL")

        tap(app, "water", "no")
        XCTAssertTrue(CareCardUI.sheet(app, "title").waitForExistence(timeout: CareCardUI.timeout))
        tapSheet(app, "reason.seems_wrong")
        attachCareCardScreenshot(app, name: "careCard.feedback.sheet.accessibilityL")
        for reason in Self.reasons {
            let chip = CareCardUI.sheet(app, "reason.\(reason.code)")
            CareCardUI.reveal(app, chip)
            XCTAssertEqual(chip.label, reason.title, reason.code)
            XCTAssertGreaterThanOrEqual(chip.frame.minX, app.frame.minX, reason.code)
            XCTAssertLessThanOrEqual(chip.frame.maxX, app.frame.maxX, reason.code)
        }
        CareCardUI.reveal(app, CareCardUI.sheet(app, "send"))
        CareCardUI.reveal(app, CareCardUI.sheet(app, "skip"))
        attachCareCardScreenshot(app, name: "careCard.feedback.sheet.accessibilityL.bottom")
        XCTAssertTrue(CareCardUI.sheet(app, "send").isHittable)
        XCTAssertTrue(CareCardUI.sheet(app, "skip").isHittable)
    }

    @MainActor
    private func launch(_ feedback: String) throws -> XCUIApplication {
        try CareCardUI.launchCard("monstera", extraFeedback: feedback)
    }

    @MainActor
    private func element(_ app: XCUIApplication, _ identifier: String) -> XCUIElement {
        let found = CareCardUI.element(app, identifier)
        XCTAssertTrue(found.waitForExistence(timeout: CareCardUI.timeout), "Missing element \(identifier)")
        return found
    }

    @MainActor
    private func control(_ app: XCUIApplication, _ section: String, _ part: String) -> XCUIElement {
        CareCardUI.element(app, "careCard.feedback.\(section).\(part)")
    }

    @MainActor
    private func tap(_ app: XCUIApplication, _ section: String, _ part: String) {
        let target = control(app, section, part)
        XCTAssertTrue(target.waitForExistence(timeout: CareCardUI.timeout), "Missing \(section) \(part)")
        CareCardUI.scrollIntoView(app, target)
        target.tap()
    }

    @MainActor
    private func tapSheet(_ app: XCUIApplication, _ part: String) {
        let target = CareCardUI.sheet(app, part)
        XCTAssertTrue(target.waitForExistence(timeout: CareCardUI.timeout), "Missing sheet \(part)")
        CareCardUI.reveal(app, target)
        target.tap()
    }
}
