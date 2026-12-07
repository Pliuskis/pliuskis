import BackgroundTasks
import UserNotifications
import XCTest
@testable import iosApp

final class Story6KeptScanBackgroundTaskTests: XCTestCase {

    func testStory6_registersExactlyOneBackgroundTaskIdentifierAtLaunch() {
        let scheduler = Story6FakeScheduler()
        let task = makeTask(scheduler: scheduler, results: [.sent(readyScanIds: [])])

        task.registerAtLaunch()

        XCTAssertEqual(scheduler.registeredIdentifiers, [KeptScanBackgroundTask.identifier])
    }

    func testStory6_registeredIdentifierIsListedInTheAppsPermittedIdentifiers() {
        let permitted = Bundle.main.object(forInfoDictionaryKey: "BGTaskSchedulerPermittedIdentifiers") as? [String]

        XCTAssertEqual(permitted, [KeptScanBackgroundTask.identifier])
    }

    func testStory6_aKeptScanSubmitsAProcessingRequestThatRequiresNetworkConnectivity() async throws {
        let scheduler = Story6FakeScheduler()
        let task = makeTask(scheduler: scheduler, results: [.sent(readyScanIds: [])])

        await task.scanKept()

        XCTAssertEqual(scheduler.submitted.count, 1)
        let request = try XCTUnwrap(scheduler.submitted.first as? BGProcessingTaskRequest)
        XCTAssertEqual(request.identifier, KeptScanBackgroundTask.identifier)
        XCTAssertTrue(request.requiresNetworkConnectivity)
    }

    func testStory6_runningTheHandlerSendsTheWaitingScanOnceAndCompletesWithSuccess() async {
        let sender = Story6FakeSender([.sent(readyScanIds: ["scan-1"])])
        let scheduler = Story6FakeScheduler()
        let task = makeTask(scheduler: scheduler, sender: sender)
        let handle = Story6FakeBackgroundTask()

        await task.run(handle)

        XCTAssertEqual(sender.sendCount, 1)
        XCTAssertEqual(handle.completions, [true])
        XCTAssertTrue(scheduler.submitted.isEmpty)
    }

    func testStory6_runningTheHandlerMakesTheScanReadyAndAddsItsNotification() async {
        let center = Story6FakeNotificationCenter(status: .authorized)
        let task = makeTask(center: center, results: [.sent(readyScanIds: ["scan-1"])])

        await task.run(Story6FakeBackgroundTask())

        XCTAssertEqual(center.added.count, 1)
        XCTAssertEqual(KeptScanNotifications.scanId(from: center.added[0].content.userInfo), "scan-1")
    }

    func testStory6_anUnavailableAnswerCompletesTheTaskAndSubmitsANewRequest() async throws {
        let scheduler = Story6FakeScheduler()
        let task = makeTask(scheduler: scheduler, results: [.unavailable])
        let handle = Story6FakeBackgroundTask()

        await task.run(handle)

        XCTAssertEqual(handle.completions.count, 1)
        XCTAssertEqual(scheduler.submitted.count, 1)
        let request = try XCTUnwrap(scheduler.submitted.first as? BGProcessingTaskRequest)
        XCTAssertEqual(request.identifier, KeptScanBackgroundTask.identifier)
        XCTAssertTrue(request.requiresNetworkConnectivity)
    }

    func testStory6_launchingTheRegisteredIdentifierRunsTheHandlerOnce() async throws {
        let sender = Story6FakeSender([.sent(readyScanIds: [])])
        let scheduler = Story6FakeScheduler()
        let task = makeTask(scheduler: scheduler, sender: sender)
        let handle = Story6FakeBackgroundTask()
        task.registerAtLaunch()

        scheduler.launch(KeptScanBackgroundTask.identifier, task: handle)
        try await Task.sleep(nanoseconds: 500_000_000)

        XCTAssertEqual(sender.sendCount, 1)
        XCTAssertEqual(handle.completions, [true])
    }

    private func makeTask(
        scheduler: Story6FakeScheduler = Story6FakeScheduler(),
        center: Story6FakeNotificationCenter = Story6FakeNotificationCenter(status: .authorized),
        results: [WaitingScanSendResult]
    ) -> KeptScanBackgroundTask {
        makeTask(scheduler: scheduler, center: center, sender: Story6FakeSender(results))
    }

    private func makeTask(
        scheduler: Story6FakeScheduler = Story6FakeScheduler(),
        center: Story6FakeNotificationCenter = Story6FakeNotificationCenter(status: .authorized),
        sender: Story6FakeSender
    ) -> KeptScanBackgroundTask {
        KeptScanBackgroundTask(
            scheduler: scheduler,
            sender: sender,
            notifications: KeptScanNotifications(center: center)
        )
    }
}
