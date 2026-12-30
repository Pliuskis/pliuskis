import Shared
import SwiftUI

@main
struct PliuskisApp: App {

    init() {
        KeptScanApp.registerAtLaunch()
        let clientId = InstallClientIdKt.installClientId()
        let info = Bundle.main.infoDictionary
        if let analytics = FirebaseAnalyticsTransport.configured(infoDictionary: info) {
            AnalyticsEntryPointKt.registerAnalyticsTransport(transport: analytics)
        }
        let settings = AwsIotCheck.isEnabled()
            ? BrokerConfiguration.awsIotSettings(infoDictionary: info, clientId: clientId)
            : BrokerConfiguration.settings(infoDictionary: info, clientId: clientId)
        if settings.tlsMode == TlsMode.websocketSigv4 {
            Self.startSharedOverAwsIot(settings: settings)
        } else {
            SharedEntryPointKt.doInitShared(settings: settings, transport: CocoaMqttTransport())
        }
        #if DEBUG
        if UserDefaults.standard.bool(forKey: "scanOffline") {
            KeptScanEntryPointKt.useOfflineScanConnectivity()
        }
        #endif
        KeptScanApp.startSending()
        CareCardAnswerLaunch(
            starter: SharedCareCardAnswerStarter(),
            uiTestScenarioActive: Self.uiTestScenarioActive()
        ).startAtLaunch()
    }

    private static func uiTestScenarioActive() -> Bool {
        #if DEBUG
        let active = UITestScenario.fromLaunchArguments() != nil
        #else
        let active = false
        #endif
        return active
    }

    private static func startSharedOverAwsIot(settings: MqttSettings) {
        SharedEntryPointKt.doInitSharedOverAwsIot(
            settings: settings,
            transport: CocoaMqttTransport(webSocketUrlProvider: AwsIotWebSocketUrlProvider()),
            tokenPlacement: AwsIotCheck.tokenPlacement()
        )
    }

    var body: some Scene {
        WindowGroup {
            RootView()
        }
    }
}
