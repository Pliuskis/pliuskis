import UserNotifications
import XCTest
@testable import iosApp

final class Story6KeptScanNotificationTests: XCTestCase {

    func testStory6_aReadyScanAddsOneNotificationWithTheTitleAndBodyIdentifyingTheScan() async {
        let center = Story6FakeNotificationCenter(status: .authorized)

        await KeptScanNotifications(center: center).scanReady(scanId: "scan-1")

        XCTAssertEqual(center.added.count, 1)
        let content = center.added[0].content
        XCTAssertEqual(content.title, "Your plant scan is ready")
        XCTAssertEqual(content.body, "Tap to see the result.")
        XCTAssertEqual(KeptScanNotifications.scanId(from: content.userInfo), "scan-1")
    }

    func testStory6_twoReadyScansAddTwoDistinctNotifications() async {
        let center = Story6FakeNotificationCenter(status: .authorized)
        let notifications = KeptScanNotifications(center: center)

        await notifications.scanReady(scanId: "scan-1")
        await notifications.scanReady(scanId: "scan-2")

        XCTAssertEqual(center.added.count, 2)
        XCTAssertEqual(Set(center.added.map(\.identifier)).count, 2)
        XCTAssertEqual(
            center.added.map { KeptScanNotifications.scanId(from: $0.content.userInfo) },
            ["scan-1", "scan-2"]
        )
    }

    func testStory6_aNotificationArrivingInTheForegroundIsPresentedAsABanner() {
        XCTAssertTrue(KeptScanNotifications.foregroundPresentation.contains(.banner))
    }

    func testStory6_aUserInfoWithoutAScanIdIdentifiesNoScan() {
        XCTAssertNil(KeptScanNotifications.scanId(from: [:]))
        XCTAssertNil(KeptScanNotifications.scanId(from: ["other": "value"]))
    }
}
