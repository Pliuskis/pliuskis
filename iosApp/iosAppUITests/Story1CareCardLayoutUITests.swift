import XCTest

final class Story1CareCardLayoutUITests: XCTestCase {

    private static let large = "UICTContentSizeCategoryL"
    private static let extraExtraExtraLarge = "UICTContentSizeCategoryXXXL"
    private static let accessibilityTwo = "UICTContentSizeCategoryAccessibilityL"
    private static let largest = "UICTContentSizeCategoryAccessibilityXXXL"
    private static let smallestPhone = CGSize(width: 375, height: 593)
    private static let zoomedPhone = CGSize(width: 320, height: 494)
    private static let cards = ["monstera", "mini", "calathea", "long"]

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testStory1_safetyTileFitsTheSmallestPhoneAtTheDefaultTextSize() {
        assertSafetyFits(Self.smallestPhone, textSize: Self.large)
    }

    @MainActor
    func testStory1_safetyTileFitsTheSmallestPhoneAtAccessibilityTwo() {
        assertSafetyFits(Self.smallestPhone, textSize: Self.accessibilityTwo)
    }

    @MainActor
    func testStory1_safetyTileFitsTheZoomedPhoneAtTheDefaultTextSize() {
        assertSafetyFits(Self.zoomedPhone, textSize: Self.large)
    }

    @MainActor
    func testStory1_safetyTileFitsTheZoomedPhoneAtTheLargestNormalSize() {
        assertSafetyFits(Self.zoomedPhone, textSize: Self.extraExtraExtraLarge)
    }

    @MainActor
    func testStory1_theFitMeasurementFailsForTheLongCardAtTheLargestSize() {
        let app = CareCardUI.launch("long", area: Self.smallestPhone, textSize: Self.largest)

        XCTAssertFalse(safetyFits(app), "The measurement cannot tell that a tile does not fit")
    }

    @MainActor
    func testStory1_monsteraTextsAreWholeAtTheLargestSize() throws {
        try assertWholeTexts("monstera", [
            "Monstera",
            "Monstera deliciosa",
            "Pets and children",
            "Toxic to cats and dogs",
            "Keep it out of their reach.",
            "Unknown for children, treat as toxic.",
            "What it is",
            "A climbing plant with split leaves.",
            "Water when the top 3 cm of soil is dry.",
            "To check, feel the soil 3 cm down.",
            "About every 7 to 10 days in summer, every 14 to 21 days in winter.",
            "Where to put it",
            "Bright light, no midday sun.",
            "How easy it is",
            "Forgives a missed watering.",
        ])
    }

    @MainActor
    func testStory1_hydrangeaTextsAreWholeAtTheLargestSize() throws {
        try assertWholeTexts("hydrangea", [
            "Hydrangea macrophylla",
            "Pets and children",
            "Unknown, treat as toxic",
            "Not known for cats, dogs and children. Keep it out of their reach.",
            "Basic care only",
            "General guidance",
            "We don't have sourced advice for this plant yet. These tips are for houseplants in general, "
                + "so check your plant more often at first.",
            "What it is",
            "We don't have a description of this plant yet.",
            "Feel the soil before you water. If the top still feels wet, wait a few days.",
            "Where to put it",
            "Keep it near a window, away from strong midday sun, heaters and cold draughts.",
            "How easy it is",
            "We can't say yet how easy this plant is.",
        ])
    }

    @MainActor
    func testStory1_longTextsAreWholeAtTheLargestSize() throws {
        try assertWholeTexts("long", [
            "Split-leaf philodendron",
            "Thaumatophyllum bipinnatifidum",
            "Pets and children",
            "Toxic to cats, dogs and children",
            "Keep it out of their reach.",
            "A climbing plant with split leaves.",
            "About every 7 to 10 days in summer, every 14 to 21 days in winter.",
            "Forgives a missed watering.",
        ])
    }

    @MainActor
    func testStory1_safetyTileColorsFollowTheLookAndCoverTheWholeTile() throws {
        let canvas = CareCardRGB(0xEFF3EA)
        let expected: [(String, CareCardRGB)] = [
            ("monstera", CareCardRGB(0xFFDBC9)),
            ("mini", CareCardRGB(0xFFDBC9)),
            ("calathea", CareCardRGB(0xFFFFFF)),
            ("spider", CareCardRGB(0xB1F1BF)),
        ]
        for (fixture, container) in expected {
            let app = try CareCardUI.launch(fixture, appearance: .light)
            let frame = CareCardUI.element(app, CareCardUI.safety).frame
            let pixels = try CareCardPixels(app)

            for y in [frame.minY + 3, frame.maxY - 3] {
                let inside = pixels.color(atX: frame.midX, y: y)
                XCTAssertTrue(inside.isNear(container), "\(fixture) tile is \(inside) at \(y)")
            }
            XCTAssertTrue(pixels.color(atX: frame.maxX - 6, y: frame.midY).isNear(container), fixture)
            for y in [frame.minY - 3, frame.maxY + 3] {
                let outside = pixels.color(atX: frame.midX, y: y)
                XCTAssertTrue(outside.isNear(canvas, tolerance: 3), "\(fixture) page is \(outside) at \(y)")
            }
        }
    }

    @MainActor
    func testStory1_textContrastIsAtLeastFourAndAHalfInLightMode() throws {
        try assertContrast(.light)
    }

    @MainActor
    func testStory1_textContrastIsAtLeastFourAndAHalfInDarkMode() throws {
        try assertContrast(.dark)
    }

    @MainActor
    private func assertContrast(_ appearance: CareCardAppearance) throws {
        let mode = appearance.rawValue
        for fixture in ["monstera", "spider", "calathea", "hydrangea"] {
            let app = try CareCardUI.launch(fixture, appearance: appearance)
            var identifiers = ["careCard.name", "careCard.latinName", CareCardUI.safety] + CareCardUI.answerTiles
            identifiers += ["careCard.chip", "careCard.notice"].filter { CareCardUI.element(app, $0).exists }
            for identifier in identifiers {
                let element = CareCardUI.element(app, identifier)
                CareCardUI.scrollIntoView(app, element)
                let frame: CGRect
                switch identifier {
                case "careCard.name", "careCard.latinName": frame = element.frame
                case "careCard.chip": frame = element.frame.insetBy(dx: element.frame.height / 2, dy: 1)
                default: frame = element.frame.insetBy(dx: 8, dy: 8)
                }
                let lines = try CareCardPixels(app).lineContrasts(in: frame)
                let minimumLines = identifier.hasPrefix("careCard.name") || identifier == "careCard.latinName"
                    || identifier == "careCard.chip" ? 1 : 2
                XCTAssertGreaterThanOrEqual(lines.count, minimumLines, "\(fixture) \(identifier) \(mode): no text")
                for contrast in lines {
                    XCTAssertGreaterThanOrEqual(contrast, 4.5, "\(fixture) \(identifier) \(mode): \(lines)")
                }
            }
            attachCareCardScreenshot(app, name: "careCard.\(fixture).\(mode)")
        }
    }

    @MainActor
    private func assertSafetyFits(_ area: CGSize, textSize: String) {
        for fixture in Self.cards {
            let app = CareCardUI.launch(fixture, area: area, textSize: textSize)
            let frame = CareCardUI.element(app, CareCardUI.safety).frame

            XCTAssertTrue(
                safetyFits(app),
                "\(fixture) at \(textSize): tile \(frame) is not inside \(CareCardUI.viewport(app))"
            )
            attachCareCardScreenshot(app, name: "careCard.\(fixture).\(Int(area.width)).\(textSize)")
        }
    }

    @MainActor
    private func safetyFits(_ app: XCUIApplication) -> Bool {
        let area = CareCardUI.element(app, CareCardUI.areaIdentifier)
        XCTAssertTrue(area.exists, "The scenario shows no fixed area")
        let requested = app.launchArguments.last ?? ""
        XCTAssertEqual("\(Int(area.frame.width.rounded()))x\(Int(area.frame.height.rounded()))", requested)
        let tile = CareCardUI.element(app, CareCardUI.safety).frame
        XCTAssertGreaterThanOrEqual(tile.width, area.frame.width - 48, "The frame is not the whole tile")
        return tile.minY >= area.frame.minY && tile.maxY <= area.frame.maxY - 1
    }

    @MainActor
    private func assertWholeTexts(_ fixture: String, _ texts: [String]) throws {
        let app = CareCardUI.launch(fixture, area: Self.smallestPhone, textSize: Self.largest)
        let shown = try readWholePage(app, name: "careCard.\(fixture).largest")
        for text in texts {
            XCTAssertTrue(
                shown.contains(normalizedPageText(text)),
                "\(fixture): \"\(text)\" is cut, clipped or cannot be reached. Read: \(shown)"
            )
        }
    }
}
