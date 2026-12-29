import FirebaseAnalytics
import FirebaseCore
import Shared

final class FirebaseAnalyticsTransport: AnalyticsTransport {
    private static let dummy = "dummy"

    static func configured(infoDictionary: [String: Any]?) -> FirebaseAnalyticsTransport? {
        let apiKey = value("FirebaseApiKey", in: infoDictionary)
        let appId = value("FirebaseAppId", in: infoDictionary)
        let projectId = value("FirebaseProjectId", in: infoDictionary)
        let senderId = appId.split(separator: ":").dropFirst().first.map(String.init)
        var transport: FirebaseAnalyticsTransport?
        if let senderId, [apiKey, appId, projectId].allSatisfy({ !$0.isEmpty && $0 != dummy }) {
            let options = FirebaseOptions(googleAppID: appId, gcmSenderID: senderId)
            options.apiKey = apiKey
            options.projectID = projectId
            FirebaseApp.configure(options: options)
            transport = FirebaseAnalyticsTransport()
        }
        return transport
    }

    private static func value(_ key: String, in infoDictionary: [String: Any]?) -> String {
        (infoDictionary?[key] as? String) ?? ""
    }

    func logEvent(name: String, parameters: [String: Any]) {
        Analytics.logEvent(name, parameters: parameters)
    }

    func applyConsent(analyticsStorageGranted: Bool) {
        Analytics.setConsent([
            .adStorage: .denied,
            .adUserData: .denied,
            .adPersonalization: .denied,
            .analyticsStorage: analyticsStorageGranted ? .granted : .denied,
        ])
        Analytics.setAnalyticsCollectionEnabled(analyticsStorageGranted)
    }

    func resetAnalyticsData() {
        Analytics.resetAnalyticsData()
    }
}
