import Observation
import Shared

@Observable
final class SettingsPrivacyModel {
    private(set) var isPhotoTrainingOn: Bool
    private let photoTraining: PhotoTrainingSetting
    private let links: LandingLinks

    init(photoTraining: PhotoTrainingSetting, links: LandingLinks) {
        self.photoTraining = photoTraining
        self.links = links
        isPhotoTrainingOn = photoTraining.allowed.value.boolValue
    }

    func setPhotoTraining(_ on: Bool) {
        photoTraining.set(allowed: on)
        isPhotoTrainingOn = on
    }

    func openPrivacyPolicy() {
        links.openPrivacyPolicy()
    }

    func observe() async {
        for await latest in photoTraining.allowed {
            isPhotoTrainingOn = latest.boolValue
        }
    }
}
