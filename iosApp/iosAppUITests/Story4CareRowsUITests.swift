import XCTest

final class Story4CareRowsUITests: XCTestCase {

    private struct Row {
        let kind: String
        let title: String
        let summary: String
        let fullText: String
        let tip: String
    }

    private static let deeperHeading = "careCard.rows.deeper.heading"
    private static let whenNeededHeading = "careCard.rows.whenNeeded.heading"
    private static let sourcesHeading = "careCard.sources.heading"
    private static let smallestPhone = CGSize(width: 375, height: 593)
    private static let largest = "UICTContentSizeCategoryAccessibilityXXXL"

    private static let rows: [Row] = [
        Row(
            kind: "humidity",
            title: "Humidity",
            summary: "Likes humid air.",
            fullText: "Likes humid air. Mist the leaves weekly.",
            tip: "Normal room air suits most houseplants. Keep it away from heaters. If leaf tips turn brown and "
                + "crisp, the air is too dry: group it with other plants or move it to a bright bathroom."
        ),
        Row(
            kind: "temperature",
            title: "Temperature",
            summary: "Keep it between 18 and 27 degrees.",
            fullText: "Keep it between 18 and 27 degrees. Avoid cold draughts.",
            tip: "Keep it where you feel comfortable yourself, away from heaters, open windows and cold draughts. "
                + "If leaves droop or drop suddenly, look for a draught or a heater nearby."
        ),
        Row(
            kind: "feeding",
            title: "Feeding",
            summary: "Feed once a month in spring and summer.",
            fullText: "Feed once a month in spring and summer. Use half strength.",
            tip: "Feed it in spring and summer with houseplant fertiliser at half the strength on the label. Don't "
                + "feed it in winter. If new leaves come out small and pale in summer, it may need feeding."
        ),
        Row(
            kind: "repotting",
            title: "Repotting",
            summary: "Repot every two years.",
            fullText: "Repot every two years. Choose a pot one size bigger.",
            tip: "Repot in spring when roots grow out of the drainage holes or the soil dries out much faster than "
                + "before. Choose a pot only a little bigger, with a drainage hole."
        ),
        Row(
            kind: "soil",
            title: "Soil and pot",
            summary: "Use a loose, airy mix.",
            fullText: "Use a loose, airy mix. Add bark for drainage.",
            tip: "Use houseplant potting mix in a pot with a drainage hole. If water stays on top or the soil stays "
                + "wet for days, the mix is too dense."
        ),
        Row(
            kind: "seasons",
            title: "Seasons",
            summary: "Growth slows in winter.",
            fullText: "Growth slows in winter. Water less then.",
            tip: "Most houseplants grow in spring and summer and rest in winter. In winter, water less often and "
                + "don't feed it. Feel the soil before you water."
        ),
        Row(
            kind: "symptoms",
            title: "Symptoms and fixes",
            summary: "Yellow leaves, Brown tips, Drooping",
            fullText: "",
            tip: ""
        ),
        Row(
            kind: "propagation",
            title: "Propagation",
            summary: "Take a stem cutting with one node.",
            fullText: "Take a stem cutting with one node. Root it in water.",
            tip: "Many houseplants grow from a stem cutting with a few leaves, put in water or moist potting mix in "
                + "spring. When you see new roots or new leaves, it has taken."
        ),
        Row(
            kind: "size",
            title: "Pruning and size",
            summary: "Prune in spring.",
            fullText: "Prune in spring. Trim just above a leaf.",
            tip: "Indoors, most houseplants grow slower and stay smaller than in nature. When it outgrows its spot, "
                + "trim it in spring just above a leaf, or repot it."
        ),
    ]

    private static let sourcedPairs = [
        ("Yellow leaves", "Water less."),
        ("Brown tips", "Raise the humidity."),
        ("Drooping", "Check the roots."),
    ]

    private static let generalPairs = [
        ("Yellow, soft leaves", "Often too much water. Let the top of the soil dry before you water again."),
        (
            "Brown, crisp leaf edges",
            "Often dry air or too little water. Feel the soil more often and keep it away from heaters."
        ),
        ("Long, pale stems", "Too little light. Move it closer to a window."),
    ]

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testStory4_listsAndRowsFollowTheTilesAndPrecedeSources() throws {
        let app = try CareCardUI.launchCard("allSourced")

        assertTopToBottom(app, [
            "careCard.ease",
            Self.deeperHeading,
            "careCard.row.humidity",
            "careCard.row.temperature",
            "careCard.row.feeding",
            "careCard.row.repotting",
            "careCard.row.soil",
            Self.whenNeededHeading,
            "careCard.row.seasons",
            "careCard.row.symptoms",
            "careCard.row.propagation",
            "careCard.row.size",
            Self.sourcesHeading,
        ])
        XCTAssertEqual(CareCardUI.element(app, Self.deeperHeading).label, "One tap deeper")
        XCTAssertEqual(CareCardUI.element(app, Self.whenNeededHeading).label, "When needed")
    }

    @MainActor
    func testStory4_loadingAndErrorsShowNoRowsAndNoListHeadings() throws {
        for state in ["loading", "errorOffline", "errorFailed"] {
            let app = try CareCardUI.launchCard("allSourced", state: state)

            XCTAssertFalse(CareCardUI.element(app, Self.deeperHeading).exists, state)
            XCTAssertFalse(CareCardUI.element(app, Self.whenNeededHeading).exists, state)
            for row in Self.rows {
                XCTAssertFalse(CareCardUI.element(app, "careCard.row.\(row.kind)").exists, "\(state) \(row.kind)")
            }
        }
    }

    @MainActor
    func testStory4_sourcedRowsShowTheirSummaryAndOpenInPlaceToTheFullText() throws {
        let app = try CareCardUI.launchCard("allSourced")

        for row in Self.rows where row.kind != "symptoms" {
            let element = try reachableRow(app, row.kind)
            let top = element.frame.minY
            assertLabel(element, holdsInOrder: [row.title, row.summary])
            XCTAssertFalse(element.label.contains(row.fullText), "\(row.kind) closed shows the full text")
            XCTAssertFalse(element.label.contains("General guidance"), row.kind)
            XCTAssertEqual(element.value as? String, "collapsed", row.kind)

            element.tap()

            XCTAssertEqual(element.value as? String, "expanded", row.kind)
            assertLabel(element, holdsInOrder: [row.title, row.fullText])
            XCTAssertFalse(element.label.contains("General guidance"), "\(row.kind) open")
            XCTAssertEqual(element.frame.minY, top, accuracy: 1, "\(row.kind) moved when opened")

            element.tap()

            XCTAssertEqual(element.value as? String, "collapsed", row.kind)
            XCTAssertFalse(element.label.contains(row.fullText), "\(row.kind) closed again shows the full text")
        }
    }

    @MainActor
    func testStory4_sourcedSymptomsShowJoinedSymptomsAndOpenToEveryPairSymptomFirst() throws {
        let app = try CareCardUI.launchCard("allSourced")
        let symptoms = try reachableRow(app, "symptoms")

        assertLabel(symptoms, holdsInOrder: ["Symptoms and fixes", "Yellow leaves, Brown tips, Drooping"])
        XCTAssertEqual(symptoms.value as? String, "collapsed")
        XCTAssertFalse(CareCardUI.element(app, "careCard.row.symptoms.pair.0").exists)

        symptoms.tap()

        XCTAssertEqual(symptoms.value as? String, "expanded")
        XCTAssertFalse(symptoms.label.contains("General guidance"))
        assertPairs(app, Self.sourcedPairs)
        XCTAssertFalse(CareCardUI.element(app, "careCard.row.symptoms.pair.3").exists)

        symptoms.tap()

        XCTAssertEqual(symptoms.value as? String, "collapsed")
        XCTAssertFalse(CareCardUI.element(app, "careCard.row.symptoms.pair.0").exists)
    }

    @MainActor
    func testStory4_rowsOpenAndCloseEachOnTheirOwn() throws {
        let app = try CareCardUI.launchCard("allSourced")
        let humidity = try reachableRow(app, "humidity")
        let feeding = try reachableRow(app, "feeding")

        humidity.tap()
        feeding.tap()

        XCTAssertEqual(humidity.value as? String, "expanded")
        XCTAssertEqual(feeding.value as? String, "expanded")

        humidity.tap()

        XCTAssertEqual(humidity.value as? String, "collapsed")
        XCTAssertEqual(feeding.value as? String, "expanded")
        XCTAssertEqual(try reachableRow(app, "temperature").value as? String, "collapsed")
    }

    @MainActor
    func testStory4_rowsWithoutSourcedAdviceSayGeneralGuidanceAndOpenToTheGeneralTip() throws {
        let app = try CareCardUI.launchCard("allGeneral")

        for row in Self.rows where row.kind != "symptoms" {
            let element = try reachableRow(app, row.kind)
            assertLabel(element, holdsInOrder: [row.title, "General guidance"])
            XCTAssertFalse(element.label.contains(row.tip), "\(row.kind) closed shows the tip")
            XCTAssertEqual(element.value as? String, "collapsed", row.kind)

            element.tap()

            XCTAssertEqual(element.value as? String, "expanded", row.kind)
            assertLabel(element, holdsInOrder: [row.title, "General guidance", row.tip])

            element.tap()

            XCTAssertEqual(element.value as? String, "collapsed", row.kind)
            XCTAssertFalse(element.label.contains(row.tip), "\(row.kind) closed again shows the tip")
        }
    }

    @MainActor
    func testStory4_symptomsWithoutSourcedAdviceOpenToTheThreeGeneralPairs() throws {
        let app = try CareCardUI.launchCard("allGeneral")
        let symptoms = try reachableRow(app, "symptoms")

        assertLabel(symptoms, holdsInOrder: ["Symptoms and fixes", "General guidance"])
        XCTAssertFalse(CareCardUI.element(app, "careCard.row.symptoms.pair.0").exists)

        symptoms.tap()

        XCTAssertEqual(symptoms.value as? String, "expanded")
        assertLabel(symptoms, holdsInOrder: ["Symptoms and fixes", "General guidance"])
        assertPairs(app, Self.generalPairs)
        XCTAssertFalse(CareCardUI.element(app, "careCard.row.symptoms.pair.3").exists)
    }

    @MainActor
    func testStory4_navigationBarShowsThePlantNameOnlyOnceTheHeadingScrolledAway() throws {
        let app = try launchWithBar("allSourced")
        let barName = app.navigationBars.staticTexts["Monstera"]

        XCTAssertGreaterThan(app.navigationBars.buttons.count, 0, "The back button is missing")
        XCTAssertFalse(barName.exists, "The bar shows the name while the heading is in view")

        CareCardUI.scrollIntoView(app, CareCardUI.element(app, Self.sourcesHeading))

        XCTAssertTrue(barName.waitForExistence(timeout: CareCardUI.timeout), "The bar shows no name after scrolling")
        XCTAssertGreaterThan(app.navigationBars.buttons.count, 0, "The back button is gone after scrolling")

        scrollToTop(app)

        XCTAssertTrue(waitForGone(barName), "The bar keeps the name after scrolling back to the top")
        XCTAssertGreaterThan(app.navigationBars.buttons.count, 0)
    }

    @MainActor
    func testStory4_navigationBarUsesTheLatinNameWhenThereIsNoCommonName() throws {
        let app = try launchWithBar("noCommonName")

        XCTAssertFalse(app.navigationBars.staticTexts["Monstera deliciosa"].exists)

        CareCardUI.scrollIntoView(app, CareCardUI.element(app, Self.sourcesHeading))

        XCTAssertTrue(app.navigationBars.staticTexts["Monstera deliciosa"].waitForExistence(timeout: CareCardUI.timeout))
    }

    @MainActor
    func testStory4_voiceOverSeesHeadingsAndEachRowAsOneButtonWithItsState() throws {
        let app = try CareCardUI.launchCard("allSourced")

        for heading in [Self.deeperHeading, Self.whenNeededHeading] {
            let element = CareCardUI.element(app, heading)
            XCTAssertTrue(element.exists, heading)
            XCTAssertTrue(try CareCardUI.traits(element).contains(.header), heading)
        }
        for row in Self.rows {
            let element = try reachableRow(app, row.kind)
            XCTAssertTrue(try CareCardUI.traits(element).contains(.button), "\(row.kind) is no button")
            assertLabel(element, holdsInOrder: [row.title, row.summary])
            XCTAssertEqual(element.value as? String, "collapsed", row.kind)
            XCTAssertEqual(
                CareCardUI.count(app, "careCard.row.\(row.kind)"),
                1,
                "\(row.kind) is not one element"
            )
        }
    }

    @MainActor
    func testStory4_openRowKeepsItsButtonTraitAndSaysExpanded() throws {
        let app = try CareCardUI.launchCard("allGeneral")
        let row = try reachableRow(app, "soil")

        row.tap()

        XCTAssertTrue(try CareCardUI.traits(row).contains(.button))
        XCTAssertEqual(row.value as? String, "expanded")
        XCTAssertEqual(CareCardUI.count(app, "careCard.row.soil"), 1)
    }

    @MainActor
    func testStory4_everythingIsWholeAtTheLargestTextSizeWithAllRowsOpen() throws {
        let app = try CareCardUI.launchCard(
            "allGeneral",
            area: Self.smallestPhone,
            textSize: Self.largest
        )
        for row in Self.rows {
            let element = try reachableRow(app, row.kind)
            element.tap()
            XCTAssertEqual(element.value as? String, "expanded", row.kind)
        }
        scrollToTop(app)

        let shown = try readWholePage(app, name: "careCard.allGeneral.rowsOpen.largest")

        var texts = [CareCardTextSample.deeperHeading, CareCardTextSample.whenNeededHeading, "General guidance"]
        texts += Self.rows.map(\.title)
        texts += Self.rows.map(\.tip).filter { !$0.isEmpty }
        texts += Self.generalPairs.flatMap { [$0.0, $0.1] }
        for text in texts {
            XCTAssertTrue(
                shown.contains(normalizedPageText(text)),
                "\"\(text)\" is cut, clipped or cannot be reached. Read: \(shown)"
            )
        }
        let sources = CareCardUI.element(app, Self.sourcesHeading)
        XCTAssertTrue(sources.exists)
        CareCardUI.scrollIntoView(app, sources)
        let area = CareCardUI.element(app, CareCardUI.areaIdentifier).frame
        XCTAssertGreaterThanOrEqual(sources.frame.minY, area.minY)
        XCTAssertLessThanOrEqual(sources.frame.maxY, area.maxY)
        for row in Self.rows {
            let element = CareCardUI.element(app, "careCard.row.\(row.kind)")
            XCTAssertGreaterThanOrEqual(element.frame.minX, area.minX, row.kind)
            XCTAssertLessThanOrEqual(element.frame.maxX, area.maxX + 0.5, row.kind)
        }
    }

    @MainActor
    private func launchWithBar(_ fixture: String) throws -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments += ["-uiTestScenario", "careCard", "-careCardFixture", fixture]
        app.launchArguments += ["-careCardBar", "YES"]
        app.launchArguments += ["-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryL"]
        app.launchArguments += ["-AppleLanguages", "(en)", "-AppleLocale", "en_US"]
        app.launch()
        XCTAssertTrue(
            CareCardUI.element(app, "careCard.name").waitForExistence(timeout: CareCardUI.timeout),
            "Scenario careCard \(fixture) with a navigation bar did not show the name"
        )
        return app
    }

    @MainActor
    private func reachableRow(_ app: XCUIApplication, _ kind: String) throws -> XCUIElement {
        let element = CareCardUI.element(app, "careCard.row.\(kind)")
        XCTAssertTrue(element.waitForExistence(timeout: CareCardUI.timeout), "Missing row \(kind)")
        CareCardUI.scrollIntoView(app, element)
        return element
    }

    @MainActor
    private func scrollToTop(_ app: XCUIApplication) {
        let name = CareCardUI.element(app, "careCard.name")
        let visible = CareCardUI.viewport(app)
        for _ in 0..<120 {
            if name.frame.minY >= visible.minY {
                return
            }
            CareCardUI.scroll(app, by: -visible.height / 2)
        }
        XCTFail("The care card cannot be scrolled back to the top")
    }

    @MainActor
    private func waitForGone(_ element: XCUIElement) -> Bool {
        let gone = expectation(for: NSPredicate(format: "exists == false"), evaluatedWith: element)
        return XCTWaiter().wait(for: [gone], timeout: CareCardUI.timeout) == .completed
    }

    @MainActor
    private func assertPairs(_ app: XCUIApplication, _ pairs: [(String, String)]) {
        for (index, pair) in pairs.enumerated() {
            let element = CareCardUI.element(app, "careCard.row.symptoms.pair.\(index)")
            XCTAssertTrue(element.waitForExistence(timeout: CareCardUI.timeout), "Missing pair \(index)")
            assertLabel(element, holdsInOrder: [pair.0, pair.1])
        }
    }

    @MainActor
    private func assertLabel(_ element: XCUIElement, holdsInOrder lines: [String]) {
        let shown = element.label
        var rest = Substring(shown)
        for line in lines {
            guard let range = rest.range(of: line) else {
                return XCTFail("\(element.identifier) misses \"\(line)\" in order: \(shown)")
            }
            rest = rest[range.upperBound...]
        }
    }

    @MainActor
    private func assertTopToBottom(_ app: XCUIApplication, _ identifiers: [String]) {
        let frames = identifiers.map { identifier -> CGRect in
            let element = CareCardUI.element(app, identifier)
            XCTAssertTrue(element.exists, "Missing element \(identifier)")
            return element.frame
        }
        for index in 1..<frames.count {
            XCTAssertLessThanOrEqual(
                frames[index - 1].maxY,
                frames[index].minY + 0.5,
                "\(identifiers[index - 1]) is not above \(identifiers[index])"
            )
        }
    }
}

private enum CareCardTextSample {
    static let deeperHeading = "One tap deeper"
    static let whenNeededHeading = "When needed"
}
