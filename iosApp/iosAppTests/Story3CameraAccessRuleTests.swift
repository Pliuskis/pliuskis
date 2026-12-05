import AVFoundation
import UIKit
import XCTest
@testable import iosApp

/// STORY-3 (first_launch_scan, PLIUS-93), AC21 and AC22: where "Scan a plant" and the camera prompt lead on iOS, the
/// same as on Android: with camera access, straight to the camera; otherwise the explainer first, and a refused prompt
/// leads to the camera denied screen. "Open settings" opens the app's own page in Settings, and the built app carries
/// the text iOS shows in its camera prompt.
///
/// Production API these tests pin (iosApp target):
/// ```swift
/// enum CameraAuthorization { case authorized, notDetermined, denied }
/// enum WelcomeRoute: Hashable { case cameraExplainer, cameraDenied, scanEntry, signIn }
/// enum CameraAccessRule {
///     static func authorization(_ status: AVAuthorizationStatus) -> CameraAuthorization
///     static func routeForScan(_ authorization: CameraAuthorization) -> WelcomeRoute
///     static func routeAfterPrompt(granted: Bool) -> WelcomeRoute
/// }
/// enum AppSettings { @MainActor static var url: URL? }
/// ```
final class Story3CameraAccessRuleTests: XCTestCase {

    // AC21
    // GIVEN each AVAuthorizationStatus
    // WHEN "Scan a plant" is tapped
    // THEN authorized opens the camera entry point; notDetermined, denied and restricted open the explainer
    func testStory3_scanRouteFollowsCameraStatus() {
        let routes = [AVAuthorizationStatus.authorized, .notDetermined, .denied, .restricted]
            .map { CameraAccessRule.routeForScan(CameraAccessRule.authorization($0)) }

        XCTAssertEqual(routes, [.scanEntry, .cameraExplainer, .cameraExplainer, .cameraExplainer])
    }

    // AC21
    // GIVEN the system camera prompt
    // WHEN it is granted or refused
    // THEN granted opens the camera entry point and refused the camera denied screen
    func testStory3_promptResultPicksCameraOrDenied() {
        XCTAssertEqual(CameraAccessRule.routeAfterPrompt(granted: true), .scanEntry)
        XCTAssertEqual(CameraAccessRule.routeAfterPrompt(granted: false), .cameraDenied)
    }

    // AC22
    // GIVEN the app
    // WHEN "Open settings" builds its URL
    // THEN it is UIApplication.openSettingsURLString, the app's own page in Settings
    @MainActor
    func testStory3_openSettingsUsesTheAppSettingsUrl() {
        XCTAssertEqual(AppSettings.url, URL(string: UIApplication.openSettingsURLString))
    }

    // AC22
    // GIVEN the built app
    // WHEN iOS asks for camera access
    // THEN the app's Info.plist gives the reason (NSCameraUsageDescription), without which iOS stops the app
    func testStory3_infoPlistExplainsCameraUse() {
        let reason = Bundle.main.object(forInfoDictionaryKey: "NSCameraUsageDescription") as? String

        XCTAssertFalse((reason ?? "").isEmpty)
    }
}
