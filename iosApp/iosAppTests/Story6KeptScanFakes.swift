import BackgroundTasks
import UserNotifications
@testable import iosApp

final class Story6FakeNotificationCenter: NotificationCenterAccess {
    var status: UNAuthorizationStatus
    let grants: Bool
    private(set) var authorizationRequests: [UNAuthorizationOptions] = []
    private(set) var added: [UNNotificationRequest] = []

    init(status: UNAuthorizationStatus, grants: Bool = true) {
        self.status = status
        self.grants = grants
    }

    func authorizationStatus() async -> UNAuthorizationStatus {
        status
    }

    func requestAuthorization(options: UNAuthorizationOptions) async throws -> Bool {
        authorizationRequests.append(options)
        status = grants ? .authorized : .denied
        return grants
    }

    func add(_ request: UNNotificationRequest) async throws {
        added.append(request)
    }
}

final class Story6FakeScheduler: BackgroundTaskScheduling {
    private(set) var registeredIdentifiers: [String] = []
    private(set) var submitted: [BGTaskRequest] = []
    private var launchHandlers: [String: (BackgroundTaskHandle) -> Void] = [:]

    func register(identifier: String, launchHandler: @escaping (BackgroundTaskHandle) -> Void) -> Bool {
        registeredIdentifiers.append(identifier)
        launchHandlers[identifier] = launchHandler
        return true
    }

    func submit(_ request: BGTaskRequest) throws {
        submitted.append(request)
    }

    func launch(_ identifier: String, task: BackgroundTaskHandle) {
        launchHandlers[identifier]?(task)
    }
}

final class Story6FakeBackgroundTask: BackgroundTaskHandle {
    var expirationHandler: (() -> Void)?
    private(set) var completions: [Bool] = []

    func setTaskCompleted(success: Bool) {
        completions.append(success)
    }
}

final class Story6FakeSender: WaitingScanSending {
    private let results: [WaitingScanSendResult]
    private(set) var sendCount = 0

    init(_ results: [WaitingScanSendResult]) {
        self.results = results
    }

    func sendWaitingScans() async -> WaitingScanSendResult {
        let index = min(sendCount, results.count - 1)
        sendCount += 1
        return results[index]
    }
}
