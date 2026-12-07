import UserNotifications
import XCTest
@testable import iosApp

final class Story6KeptScanAuthorizationTests: XCTestCase {

    func testStory6_firstKeptScanRequestsAlertAuthorizationOnceWhenNotDetermined() async {
        let center = Story6FakeNotificationCenter(status: .notDetermined)
        let notifications = KeptScanNotifications(center: center)

        await notifications.scanKept()

        XCTAssertEqual(center.authorizationRequests.count, 1)
        XCTAssertTrue(center.authorizationRequests.first?.contains(.alert) ?? false)
    }

    func testStory6_secondKeptScanRequestsNoAuthorization() async {
        let center = Story6FakeNotificationCenter(status: .notDetermined)
        let notifications = KeptScanNotifications(center: center)

        await notifications.scanKept()
        await notifications.scanKept()

        XCTAssertEqual(center.authorizationRequests.count, 1)
    }

    func testStory6_aNewInstanceDoesNotAskAgainAfterTheAnswerWasGiven() async {
        let center = Story6FakeNotificationCenter(status: .notDetermined, grants: false)

        await KeptScanNotifications(center: center).scanKept()
        await KeptScanNotifications(center: center).scanKept()

        XCTAssertEqual(center.authorizationRequests.count, 1)
    }

    func testStory6_alreadyAuthorizedRequestsNothing() async {
        let center = Story6FakeNotificationCenter(status: .authorized)

        await KeptScanNotifications(center: center).scanKept()

        XCTAssertTrue(center.authorizationRequests.isEmpty)
    }

    func testStory6_deniedAuthorizationStillKeepsAndSchedulesTheSend() async {
        let center = Story6FakeNotificationCenter(status: .denied)
        let scheduler = Story6FakeScheduler()
        let task = KeptScanBackgroundTask(
            scheduler: scheduler,
            sender: Story6FakeSender([.sent(readyScanIds: [])]),
            notifications: KeptScanNotifications(center: center)
        )

        await task.scanKept()

        XCTAssertTrue(center.authorizationRequests.isEmpty)
        XCTAssertEqual(scheduler.submitted.count, 1)
    }

    func testStory6_deniedAuthorizationStillSendsTheWaitingScanInTheBackgroundTask() async {
        let center = Story6FakeNotificationCenter(status: .denied)
        let sender = Story6FakeSender([.sent(readyScanIds: ["scan-1"])])
        let task = KeptScanBackgroundTask(
            scheduler: Story6FakeScheduler(),
            sender: sender,
            notifications: KeptScanNotifications(center: center)
        )
        let handle = Story6FakeBackgroundTask()

        await task.run(handle)

        XCTAssertEqual(sender.sendCount, 1)
        XCTAssertEqual(handle.completions, [true])
    }
}
