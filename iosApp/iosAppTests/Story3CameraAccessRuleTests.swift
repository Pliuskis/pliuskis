import AVFoundation
import UIKit
import XCTest
@testable import iosApp

final class Story3CameraAccessRuleTests: XCTestCase {

    func testStory3_scanRouteFollowsCameraStatus() {
        let routes = [AVAuthorizationStatus.authorized, .notDetermined, .denied, .restricted]
            .map { CameraAccessRule.routeForScan(CameraAccessRule.authorization($0)) }

        XCTAssertEqual(routes, [.scanEntry, .cameraExplainer, .cameraExplainer, .cameraExplainer])
    }

    func testStory3_promptResultPicksCameraOrDenied() {
        XCTAssertEqual(CameraAccessRule.routeAfterPrompt(granted: true), .scanEntry)
        XCTAssertEqual(CameraAccessRule.routeAfterPrompt(granted: false), .cameraDenied)
    }

    @MainActor
    func testStory3_openSettingsUsesTheAppSettingsUrl() {
        XCTAssertEqual(AppSettings.url, URL(string: UIApplication.openSettingsURLString))
    }

    func testStory3_infoPlistExplainsCameraUse() {
        let reason = Bundle.main.object(forInfoDictionaryKey: "NSCameraUsageDescription") as? String

        XCTAssertFalse((reason ?? "").isEmpty)
    }
}
