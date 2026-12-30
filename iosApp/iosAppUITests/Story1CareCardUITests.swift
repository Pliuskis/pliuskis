import XCTest

final class Story1CareCardUITests: XCTestCase {

    override func setUpWithError() throws {
        continueAfterFailure = false
        #if !DEBUG
        throw XCTSkip("The -uiTestScenario launch argument exists only in the Debug build of iosApp")
        #endif
    }

    @MainActor
    func testStory1_monsteraShowsNamesThenSafetyThenTheFourAnswers() {
        let app = CareCardUI.launch("monstera")

        assertTopToBottom(app, ["careCard.name", "careCard.latinName", CareCardUI.safety] + CareCardUI.answerTiles)
        XCTAssertEqual(label(app, "careCard.name"), "Monstera")
        XCTAssertEqual(label(app, "careCard.latinName"), "Monstera deliciosa")
        assertLabel(app, CareCardUI.safety, holdsInOrder: ["Pets and children"])
        assertLabel(app, "careCard.whatItIs", holdsInOrder: ["What it is", "A climbing plant with split leaves."])
        assertLabel(app, "careCard.water", holdsInOrder: ["Water"])
        assertLabel(app, "careCard.placement", holdsInOrder: ["Where to put it", "Bright light, no midday sun."])
        assertLabel(app, "careCard.ease", holdsInOrder: ["How easy it is", "Easy", "Forgives a missed watering."])
    }

    @MainActor
    func testStory1_withoutCommonNameTheLatinNameIsTheHeadingOnce() throws {
        let app = CareCardUI.launch("noCommonName")

        XCTAssertEqual(label(app, "careCard.name"), "Monstera deliciosa")
        XCTAssertFalse(CareCardUI.element(app, "careCard.latinName").exists)
        XCTAssertEqual(
            app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", "Monstera deliciosa")).count,
            1
        )
        let name = CareCardUI.element(app, "careCard.name")
        XCTAssertTrue(try CareCardUI.traits(name).contains(.header))
    }

    @MainActor
    func testStory1_monsteraWaterTileShowsAdviceCheckAndDays() {
        let app = CareCardUI.launch("monstera")

        assertLabel(app, "careCard.water", holdsInOrder: [
            "Water",
            "Water when the top 3 cm of soil is dry.",
            "To check, feel the soil 3 cm down.",
            "About every 7 to 10 days in summer, every 14 to 21 days in winter.",
        ])
    }

    @MainActor
    func testStory1_monsteraShowsNoNoticeAndNoChip() {
        let app = CareCardUI.launch("monstera")

        XCTAssertFalse(CareCardUI.element(app, "careCard.chip").exists)
        XCTAssertFalse(CareCardUI.element(app, "careCard.notice").exists)
        XCTAssertEqual(CareCardUI.count(app, labelContaining: "Basic care only"), 0)
        let generalOutsideRows = NSPredicate(
            format: "label CONTAINS %@ AND NOT (identifier BEGINSWITH %@)",
            "General guidance",
            "careCard.row."
        )
        XCTAssertEqual(app.descendants(matching: .any).matching(generalOutsideRows).count, 0)
    }

    @MainActor
    func testStory1_hydrangeaShowsTheReplacementTextsAndTagsOnlyWaterAndPlacement() {
        let app = CareCardUI.launch("hydrangea")

        assertLabel(app, "careCard.whatItIs", holdsInOrder: [
            "What it is", "We don't have a description of this plant yet.",
        ])
        assertLabel(app, "careCard.water", holdsInOrder: [
            "Water", "Feel the soil before you water. If the top still feels wet, wait a few days.",
            "General guidance",
        ])
        assertLabel(app, "careCard.placement", holdsInOrder: [
            "Where to put it",
            "Keep it near a window, away from strong midday sun, heaters and cold draughts.",
            "General guidance",
        ])
        assertLabel(app, "careCard.ease", holdsInOrder: [
            "How easy it is", "We can't say yet how easy this plant is.",
        ])
        XCTAssertFalse(label(app, "careCard.whatItIs").contains("General guidance"))
        XCTAssertFalse(label(app, "careCard.ease").contains("General guidance"))
        XCTAssertFalse(label(app, CareCardUI.safety).contains("General guidance"))
    }

    @MainActor
    func testStory1_onlyAMissingPlacementGetsTheReplacementTextAndTag() {
        let app = CareCardUI.launch("monsteraNoPlacement")

        assertLabel(app, "careCard.placement", holdsInOrder: [
            "Where to put it",
            "Keep it near a window, away from strong midday sun, heaters and cold draughts.",
            "General guidance",
        ])
        for identifier in ["careCard.whatItIs", "careCard.water", "careCard.ease"] {
            XCTAssertFalse(label(app, identifier).contains("General guidance"), identifier)
        }
        assertLabel(app, "careCard.whatItIs", holdsInOrder: ["A climbing plant with split leaves."])
    }

    @MainActor
    func testStory1_hydrangeaShowsChipThenNoticeBetweenSafetyAndTheAnswers() {
        let app = CareCardUI.launch("hydrangea")

        assertTopToBottom(app, [CareCardUI.safety, "careCard.chip", "careCard.notice", "careCard.whatItIs"])
        XCTAssertEqual(label(app, "careCard.chip"), "Basic care only")
        assertLabel(app, "careCard.notice", holdsInOrder: [
            "General guidance",
            "We don't have sourced advice for this plant yet. These tips are for houseplants in general, "
                + "so check your plant more often at first.",
        ])
    }

    @MainActor
    func testStory1_calatheaShowsTheGenusNotice() {
        let app = CareCardUI.launch("calathea")

        assertTopToBottom(app, [CareCardUI.safety, "careCard.notice", "careCard.whatItIs"])
        assertLabel(app, "careCard.notice", holdsInOrder: [
            "Advice for Goeppertia plants",
            "We don't have advice for this exact plant yet. This is advice for its genus, "
                + "so check your plant more often at first.",
        ])
        XCTAssertFalse(CareCardUI.element(app, "careCard.chip").exists)
    }

    @MainActor
    func testStory1_safetyTilesShowTheirWordsAndAreScreenshot() {
        let expected: [(String, [String])] = [
            ("monstera", [
                "Toxic to cats and dogs", "Keep it out of their reach.", "Unknown for children, treat as toxic.",
            ]),
            ("mini", [
                "Unknown, treat as toxic",
                "Not known for cats, dogs and children. Keep it out of their reach.",
            ]),
            ("calathea", [
                "Safe for cats and dogs",
                "Not known for children, keep it out of their reach.",
                "Known for its genus, not for this exact plant.",
            ]),
            ("spider", ["Safe for cats, dogs and children"]),
        ]
        for (fixture, lines) in expected {
            let app = CareCardUI.launch(fixture)

            assertLabel(app, CareCardUI.safety, holdsInOrder: ["Pets and children"] + lines)
            attachCareCardScreenshot(app, name: "careCard.\(fixture)")
        }
    }

    @MainActor
    func testStory1_eachTileIsOneElementWithItsLinesInReadingOrder() {
        let app = CareCardUI.launch("monstera")

        assertLabel(app, CareCardUI.safety, holdsInOrder: [
            "Pets and children",
            "Toxic to cats and dogs",
            "Keep it out of their reach.",
            "Unknown for children, treat as toxic.",
        ])
        for identifier in [CareCardUI.safety] + CareCardUI.answerTiles {
            XCTAssertEqual(CareCardUI.count(app, identifier), 1, identifier)
            let tile = CareCardUI.element(app, identifier)
            XCTAssertEqual(tile.descendants(matching: .staticText).count, 0, identifier)
        }
        for text in [
            "Keep it out of their reach.",
            "A climbing plant with split leaves.",
            "To check, feel the soil 3 cm down.",
            "Bright light, no midday sun.",
            "Forgives a missed watering.",
        ] {
            XCTAssertEqual(CareCardUI.count(app, labelContaining: text), 1, text)
        }
        XCTAssertTrue(label(app, CareCardUI.safety).hasPrefix("Pets and children"), "An icon is read first")
        XCTAssertEqual(app.images.count, 0, "An icon is an accessibility element")
        XCTAssertEqual(CareCardUI.count(app, labelContaining: "%"), 0)
    }

    @MainActor
    func testStory1_hydrangeaNoticeIsOneElement() {
        let app = CareCardUI.launch("hydrangea")

        XCTAssertEqual(CareCardUI.count(app, "careCard.notice"), 1)
        XCTAssertEqual(CareCardUI.element(app, "careCard.notice").descendants(matching: .staticText).count, 0)
        XCTAssertEqual(CareCardUI.count(app, labelContaining: "These tips are for houseplants"), 1)
        XCTAssertEqual(app.images.count, 0, "An icon is an accessibility element")
        XCTAssertEqual(CareCardUI.count(app, labelContaining: "%"), 0)
    }

    @MainActor
    func testStory1_commonNameHasTheHeaderTraitAndTheLatinNameDoesNot() throws {
        let app = CareCardUI.launch("monstera")

        XCTAssertTrue(try CareCardUI.traits(CareCardUI.element(app, "careCard.name")).contains(.header))
        XCTAssertFalse(try CareCardUI.traits(CareCardUI.element(app, "careCard.latinName")).contains(.header))
    }

    @MainActor
    private func label(_ app: XCUIApplication, _ identifier: String) -> String {
        let element = CareCardUI.element(app, identifier)
        XCTAssertTrue(element.exists, "Missing element \(identifier)")
        return element.label
    }

    @MainActor
    private func assertLabel(_ app: XCUIApplication, _ identifier: String, holdsInOrder lines: [String]) {
        let shown = label(app, identifier)
        var rest = Substring(shown)
        for line in lines {
            guard let range = rest.range(of: line) else {
                return XCTFail("\(identifier) misses \"\(line)\" in order: \(shown)")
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
