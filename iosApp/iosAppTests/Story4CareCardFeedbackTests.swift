import Shared
import SwiftUI
import XCTest
@testable import iosApp

private final class Story4FakeAnswerStarter: CareCardAnswerStarting {
    private(set) var starts = 0

    func startSending() {
        starts += 1
    }
}

final class Story4CareCardAnswerLaunchTests: XCTestCase {

    func testStory4_launchStartsTheAnswerSenderOnce() {
        let starter = Story4FakeAnswerStarter()
        let launch = CareCardAnswerLaunch(starter: starter)

        launch.startAtLaunch()

        XCTAssertEqual(starter.starts, 1)
    }

    func testStory4_launchStartsTheAnswerSenderOnceEvenWhenAskedTwice() {
        let starter = Story4FakeAnswerStarter()
        let launch = CareCardAnswerLaunch(starter: starter)

        launch.startAtLaunch()
        launch.startAtLaunch()

        XCTAssertEqual(starter.starts, 1)
    }

    func testStory4_creatingTheLaunchStartsNothingUntilAsked() {
        let starter = Story4FakeAnswerStarter()

        _ = CareCardAnswerLaunch(starter: starter)

        XCTAssertEqual(starter.starts, 0)
    }

    func testStory4_aUITestScenarioLaunchStartsNothing() {
        let starter = Story4FakeAnswerStarter()
        let launch = CareCardAnswerLaunch(starter: starter, uiTestScenarioActive: true)

        launch.startAtLaunch()

        XCTAssertEqual(starter.starts, 0)
    }
}

@MainActor
final class Story4CareCardFeedbackAnnouncementTests: XCTestCase {

    private var window: UIWindow?
    private var announced: [String] = []
    private var cards: ScriptedCareCards?
    private var viewModel: CareCardViewModel?

    override func tearDown() async throws {
        window?.isHidden = true
        window = nil
        viewModel = nil
        cards = nil
    }

    func testStory4_thankYouIsAnnouncedOnceWhenYesIsAnswered() async throws {
        try await showCard()
        XCTAssertEqual(announced, [])

        let card = try XCTUnwrap(viewModel)
        card.answerYes(section: .whatItIs)
        card.answerYes(section: .whatItIs)
        try await waitForAnnouncements(1)
        try await settle()

        XCTAssertEqual(announced, ["Thanks for telling us."])
    }

    func testStory4_thankYouIsAnnouncedWhenAReasonIsSkipped() async throws {
        try await showCard()

        let card = try XCTUnwrap(viewModel)
        card.answerNo(section: .water)
        try await settle()
        XCTAssertEqual(announced, [])
        card.skipReason(section: .water)
        try await waitForAnnouncements(1)
        try await settle()

        XCTAssertEqual(announced, ["Thanks for telling us."])
    }

    func testStory4_thankYouIsAnnouncedOnceWhenAReasonIsSentWithACode() async throws {
        try await showCard()

        let card = try XCTUnwrap(viewModel)
        card.answerNo(section: .water)
        try await settle()
        card.sendReason(section: .water, reasonCode: .doesntFitMyHome, text: "My flat is cold in winter")
        card.sendReason(section: .water, reasonCode: .doesntFitMyHome, text: "My flat is cold in winter")
        try await waitForAnnouncements(1)
        try await settle()

        XCTAssertEqual(announced, ["Thanks for telling us."])
    }

    func testStory4_openingACardAnsweredBeforeAnnouncesNothing() async throws {
        let target = target()
        let scripted = ScriptedCareCards(online: true) { _ in }
        scripted.answer(cards: [CareCardFixtures.named("monstera").card])
        let first = scripted.createViewModel(target: target)
        first.answerYes(section: .ease)
        try await settle()

        viewModel = scripted.createViewModel(target: target)
        cards = scripted
        try await show(route(viewModel: try XCTUnwrap(viewModel), target: target))
        try await settle()

        XCTAssertEqual(announced, [])
    }

    private func showCard() async throws {
        let target = target()
        let scripted = ScriptedCareCards(online: true) { _ in }
        scripted.answer(cards: [CareCardFixtures.named("monstera").card])
        let created = scripted.createViewModel(target: target)
        cards = scripted
        viewModel = created
        try await show(route(viewModel: created, target: target))
        try await wait("The card did not open") { created.state.value is CareCardStateContent }
        try await settle()
    }

    private func route(viewModel: CareCardViewModel, target: CareCardTarget) -> AnyView {
        AnyView(
            CareCardRouteScreen(target: target, onPlantSaved: { _ in })
                .environment(\.careCardFactory, { _ in viewModel })
                .environment(\.careCardAnnounce, { [weak self] text in self?.announced.append(text) })
        )
    }

    private func target() -> CareCardTarget {
        CareCardFixtures.named("monstera").target
    }

    private func show(_ view: AnyView) async throws {
        let scene = try XCTUnwrap(UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first)
        let host = UIHostingController(rootView: view)
        let window = UIWindow(windowScene: scene)
        window.rootViewController = host
        window.isHidden = false
        self.window = window
        try await settle()
    }

    private func settle() async throws {
        try await Task.sleep(for: .milliseconds(500))
    }

    private func waitForAnnouncements(_ count: Int) async throws {
        try await wait("Expected \(count) announcement(s)") { self.announced.count >= count }
    }

    private func wait(_ message: String, until condition: () -> Bool) async throws {
        let deadline = Date().addingTimeInterval(5)
        while !condition(), Date() < deadline {
            try await Task.sleep(for: .milliseconds(20))
        }
        XCTAssertTrue(condition(), message)
    }
}
