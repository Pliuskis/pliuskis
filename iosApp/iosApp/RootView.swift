import SwiftUI

struct RootView: View {
    var body: some View {
        #if DEBUG
        if let scenario = UITestScenario.fromLaunchArguments() {
            UITestScenarioView(scenario: scenario)
        } else if LiveScanEntry.isEnabled() {
            LiveScanEntry()
        } else {
            live
        }
        #else
        live
        #endif
    }

    private var live: some View {
        LiveSession()
    }
}
