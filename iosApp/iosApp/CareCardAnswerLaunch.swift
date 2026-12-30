import Shared

protocol CareCardAnswerStarting {
    func startSending()
}

struct SharedCareCardAnswerStarter: CareCardAnswerStarting {
    func startSending() {
        SharedEntryPointKt.startCareCardAnswerSending()
    }
}

final class CareCardAnswerLaunch {
    private let starter: CareCardAnswerStarting
    private let uiTestScenarioActive: Bool
    private var started = false

    init(starter: CareCardAnswerStarting, uiTestScenarioActive: Bool = false) {
        self.starter = starter
        self.uiTestScenarioActive = uiTestScenarioActive
    }

    func startAtLaunch() {
        if !started && !uiTestScenarioActive {
            started = true
            starter.startSending()
        }
    }
}
