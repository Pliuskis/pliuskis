import BackgroundTasks
import Foundation
import Shared
import UserNotifications

protocol BackgroundTaskHandle: AnyObject {
    var expirationHandler: (() -> Void)? { get set }
    func setTaskCompleted(success: Bool)
}

extension BGTask: BackgroundTaskHandle {}

protocol BackgroundTaskScheduling {
    func register(identifier: String, launchHandler: @escaping (BackgroundTaskHandle) -> Void) -> Bool
    func submit(_ request: BGTaskRequest) throws
}

struct SystemBackgroundTaskScheduler: BackgroundTaskScheduling {
    func register(identifier: String, launchHandler: @escaping (BackgroundTaskHandle) -> Void) -> Bool {
        BGTaskScheduler.shared.register(forTaskWithIdentifier: identifier, using: nil) { task in
            launchHandler(task)
        }
    }

    func submit(_ request: BGTaskRequest) throws {
        try BGTaskScheduler.shared.submit(request)
    }
}

enum WaitingScanSendResult {
    case sent(readyScanIds: [String])
    case unavailable
    case offline
}

protocol WaitingScanSending {
    func sendWaitingScans() async -> WaitingScanSendResult
}

struct SharedWaitingScanSender: WaitingScanSending {
    func sendWaitingScans() async -> WaitingScanSendResult {
        guard let round = try? await KeptScanEntryPointKt.sendWaitingKeptScans() else {
            return .offline
        }
        return switch round.outcome {
        case .sent: .sent(readyScanIds: round.readyScanIds)
        case .unavailable: .unavailable
        case .offline: .offline
        }
    }
}

final class KeptScanBackgroundTask {
    static let identifier = "lt.setkus.pliuskis.keptScans"

    private let scheduler: BackgroundTaskScheduling
    private let sender: WaitingScanSending
    private let notifications: KeptScanNotifications

    init(scheduler: BackgroundTaskScheduling, sender: WaitingScanSending, notifications: KeptScanNotifications) {
        self.scheduler = scheduler
        self.sender = sender
        self.notifications = notifications
    }

    func registerAtLaunch() {
        _ = scheduler.register(identifier: Self.identifier) { [self] task in
            let work = Task { await run(task) }
            task.expirationHandler = { work.cancel() }
        }
    }

    func scanKept() async {
        await notifications.scanKept()
        submit()
    }

    func run(_ task: BackgroundTaskHandle) async {
        let result = await sender.sendWaitingScans()
        if case .sent(let readyScanIds) = result {
            for scanId in readyScanIds {
                await notifications.scanReady(scanId: scanId)
            }
            task.setTaskCompleted(success: true)
        } else {
            submit()
            task.setTaskCompleted(success: false)
        }
    }

    private func submit() {
        let request = BGProcessingTaskRequest(identifier: Self.identifier)
        request.requiresNetworkConnectivity = true
        try? scheduler.submit(request)
    }
}

enum KeptScanApp {
    static let taps = ReadyScanTaps()
    static let notifications = KeptScanNotifications()
    static let backgroundTask = KeptScanBackgroundTask(
        scheduler: SystemBackgroundTaskScheduler(),
        sender: SharedWaitingScanSender(),
        notifications: notifications
    )
    private static let delegate = KeptScanNotificationDelegate(taps: taps)

    static func registerAtLaunch() {
        UNUserNotificationCenter.current().delegate = delegate
        backgroundTask.registerAtLaunch()
    }

    static func startSending() {
        KeptScanEntryPointKt.startKeptScanSending()
        Task {
            for await scanId in KeptScanEntryPointKt.readyKeptScanIds() {
                await notifications.scanReady(scanId: scanId)
            }
        }
    }

    static func scanKept() {
        Task {
            await backgroundTask.scanKept()
        }
    }
}
