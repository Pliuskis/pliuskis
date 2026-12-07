import Combine
import Foundation
import UserNotifications

protocol NotificationCenterAccess {
    func authorizationStatus() async -> UNAuthorizationStatus
    func requestAuthorization(options: UNAuthorizationOptions) async throws -> Bool
    func add(_ request: UNNotificationRequest) async throws
}

struct SystemNotificationCenter: NotificationCenterAccess {
    func authorizationStatus() async -> UNAuthorizationStatus {
        await UNUserNotificationCenter.current().notificationSettings().authorizationStatus
    }

    func requestAuthorization(options: UNAuthorizationOptions) async throws -> Bool {
        try await UNUserNotificationCenter.current().requestAuthorization(options: options)
    }

    func add(_ request: UNNotificationRequest) async throws {
        try await UNUserNotificationCenter.current().add(request)
    }
}

final class KeptScanNotifications {
    static let scanIdKey = "scanId"
    static let foregroundPresentation: UNNotificationPresentationOptions = [.banner, .list]

    private let center: NotificationCenterAccess
    private let lock = NSLock()
    private var notified: Set<String> = []

    init(center: NotificationCenterAccess = SystemNotificationCenter()) {
        self.center = center
    }

    static func scanId(from userInfo: [AnyHashable: Any]) -> String? {
        userInfo[scanIdKey] as? String
    }

    func scanKept() async {
        if await center.authorizationStatus() == .notDetermined {
            _ = try? await center.requestAuthorization(options: [.alert])
        }
    }

    func scanReady(scanId: String) async {
        if firstNotice(of: scanId) {
            let content = UNMutableNotificationContent()
            content.title = "Your plant scan is ready"
            content.body = "Tap to see the result."
            content.userInfo = [Self.scanIdKey: scanId]
            try? await center.add(UNNotificationRequest(identifier: "keptScan.\(scanId)", content: content, trigger: nil))
        }
    }

    private func firstNotice(of scanId: String) -> Bool {
        lock.withLock { notified.insert(scanId).inserted }
    }
}

final class ReadyScanTaps: ObservableObject {
    @Published var scanId: String?

    func deliver(_ scanId: String) {
        self.scanId = scanId
    }
}

final class KeptScanNotificationDelegate: NSObject, UNUserNotificationCenterDelegate {
    let taps: ReadyScanTaps

    init(taps: ReadyScanTaps) {
        self.taps = taps
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler(KeptScanNotifications.foregroundPresentation)
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse,
        withCompletionHandler completionHandler: @escaping () -> Void
    ) {
        let userInfo = response.notification.request.content.userInfo
        DispatchQueue.main.async {
            self.handleTap(userInfo: userInfo)
            completionHandler()
        }
    }

    func handleTap(userInfo: [AnyHashable: Any]) {
        if let scanId = KeptScanNotifications.scanId(from: userInfo) {
            taps.deliver(scanId)
        }
    }
}
