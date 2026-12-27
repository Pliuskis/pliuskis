import Shared
import SwiftUI
import XCTest
@testable import iosApp

@MainActor
final class Story2CareCardAnnouncementTests: XCTestCase {

    private var window: UIWindow?
    private var announced: [String] = []
    private var host: UIHostingController<AnyView>?

    override func tearDown() async throws {
        window?.isHidden = true
        window = nil
        host = nil
    }

    func testStory2_changeFromCheckingToOfflineIsAnnouncedOnce() async throws {
        try await show(screen(.checking))
        try await settle()
        XCTAssertEqual(announced, [])

        update(screen(.offline))
        try await waitForAnnouncements(1)
        update(screen(.offline))
        try await settle()

        XCTAssertEqual(announced, ["You're offline. Last checked: 12:00"])
    }

    func testStory2_changeToNotCheckedIsAnnouncedAndCurrentIsNot() async throws {
        try await show(screen(.checking))

        update(screen(.notChecked))
        try await waitForAnnouncements(1)
        update(screen(.current))
        try await settle()

        XCTAssertEqual(announced, ["We couldn't check for changes. Last checked: 12:00"])
    }

    func testStory2_changeFromCheckingToCurrentAnnouncesNothing() async throws {
        try await show(screen(.checking))

        update(screen(.current))
        try await settle()

        XCTAssertEqual(announced, [])
    }

    func testStory2_announcedNoteUsesTheTimeAndTimeZoneOfTheEnvironment() async throws {
        let zone = try XCTUnwrap(TimeZone(secondsFromGMT: 2 * 3600))
        try await show(screen(.checking, now: "2026-12-20T08:00:00Z", zone: zone))

        update(screen(.offline, now: "2026-12-20T08:00:00Z", zone: zone))
        try await waitForAnnouncements(1)

        XCTAssertEqual(announced, ["You're offline. Last checked: Dec 19, 14:00"])
    }

    func testStory2_sentReportMessageIsAnnouncedOnce() async throws {
        try await assertReportAnnouncement(failing: false, "Thanks, report sent")
    }

    func testStory2_failedReportMessageIsAnnouncedOnce() async throws {
        try await assertReportAnnouncement(failing: true, "Couldn't send the report.")
    }

    private func assertReportAnnouncement(failing: Bool, _ message: String) async throws {
        let scripted = ScriptedResultScan(scenario: "scanConfident", failingReport: failing)
        let scan = scripted.viewModel
        scripted.start(photos: [KotlinByteArray(size: 1)])
        try await wait("The scripted scan did not identify a plant") { scan.state.value is ScanStateIdentified }
        try await show(AnyView(
            CorrectionBanner(scan: scan)
                .environment(\.careCardAnnounce, record)
        ))
        try await settle()
        XCTAssertEqual(announced, [])

        scan.reportCorrection(target: CareCardTarget(
            speciesId: "epipremnum-aureum",
            commonName: "Pothos",
            latinName: "Epipremnum aureum",
            basicCareOnly: false
        ))
        try await waitForAnnouncements(1)
        try await settle()

        XCTAssertEqual(announced, [message])
    }

    private var record: (String) -> Void {
        { [weak self] text in self?.announced.append(text) }
    }

    private func screen(
        _ freshness: CardFreshness,
        now: String = "2026-12-19T12:00:00Z",
        zone: TimeZone? = TimeZone(secondsFromGMT: 0)
    ) -> AnyView {
        let formatter = ISO8601DateFormatter()
        let checked = formatter.date(from: "2026-12-19T12:00:00Z") ?? .distantPast
        let current = formatter.date(from: now) ?? .distantPast
        return AnyView(
            CareCardScreen(
                target: CareCardTarget(
                    speciesId: "monstera-deliciosa",
                    commonName: "Monstera",
                    latinName: "Monstera deliciosa",
                    basicCareOnly: false
                ),
                state: CareCardStateContent(
                    card: card(),
                    freshness: freshness,
                    checkedAtMillis: Int64(checked.timeIntervalSince1970 * 1000)
                ),
                onRetry: {}
            )
            .environment(\.careCardAnnounce, record)
            .environment(\.careCardNow, { current })
            .environment(\.timeZone, zone ?? .current)
            .environment(\.locale, Locale(identifier: "en_US"))
        )
    }

    private func show(_ view: AnyView) async throws {
        let scene = try XCTUnwrap(UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first)
        let host = UIHostingController(rootView: view)
        let window = UIWindow(windowScene: scene)
        window.rootViewController = host
        window.isHidden = false
        self.window = window
        self.host = host
        try await settle()
    }

    private func update(_ view: AnyView) {
        host?.rootView = view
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

    private func card() -> DomainCareCard {
        DomainCareCard(
            speciesId: "monstera-deliciosa",
            version: "1",
            advice: .species,
            cardId: nil,
            latinName: "Monstera deliciosa",
            draftedByAi: true,
            commonNames: [],
            safety: DomainCareSafety(cats: .toxic, dogs: .toxic, children: .unknown, appliesTo: .species, source: nil),
            glance: DomainCareGlance(whatItIs: nil, water: nil, placement: nil, ease: nil),
            detail: DomainCareDetail(humidity: nil, temperature: nil, feeding: nil, repotting: nil, soil: nil),
            deep: DomainCareDeep(seasons: nil, symptoms: nil, propagation: nil, size: nil),
            sources: []
        )
    }
}
