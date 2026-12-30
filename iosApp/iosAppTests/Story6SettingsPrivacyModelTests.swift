import Shared
import XCTest
@testable import iosApp

final class Story6SettingsPrivacyModelTests: XCTestCase {

    private static let policyAddress = "https://setkus.lt/pliuskis-privacy-policy/"

    @MainActor
    func testStory6_theTrainingChoiceStartsOffOverAnUnsetChoice() {
        let model = SettingsPrivacyModel(
            photoTraining: PhotoTrainingEntryPointKt.createInMemoryPhotoTrainingChoice(initial: false),
            links: LandingLinks { _ in }
        )

        XCTAssertFalse(model.isPhotoTrainingOn)
    }

    @MainActor
    func testStory6_settingTheChoiceFlipsItAndTheSharedStoredValue() {
        let choice = PhotoTrainingEntryPointKt.createInMemoryPhotoTrainingChoice(initial: false)
        let model = SettingsPrivacyModel(photoTraining: choice, links: LandingLinks { _ in })

        model.setPhotoTraining(true)
        XCTAssertTrue(model.isPhotoTrainingOn)
        XCTAssertTrue(choice.allowed.value.boolValue)

        model.setPhotoTraining(false)
        XCTAssertFalse(model.isPhotoTrainingOn)
        XCTAssertFalse(choice.allowed.value.boolValue)
    }

    @MainActor
    func testStory6_activatingThePrivacyPolicyRowAsksTheOpenerForThePolicyPageOnce() throws {
        var opened: [URL] = []
        let model = SettingsPrivacyModel(
            photoTraining: PhotoTrainingEntryPointKt.createInMemoryPhotoTrainingChoice(initial: false),
            links: LandingLinks { opened.append($0) }
        )

        model.openPrivacyPolicy()

        XCTAssertEqual(opened, [try XCTUnwrap(URL(string: Self.policyAddress))])
    }
}
