import Shared
import XCTest
@testable import iosApp

final class Story2UnavailableOnDeviceTextTests: XCTestCase {
    func testStory2_unavailableOnDeviceErrorTitleIsTheNotAvailableMessage() {
        XCTAssertEqual(
            ScanText.errorTitle(.unavailableOnDevice),
            "Scanning isn't available on this device."
        )
    }

    func testStory2_everyScanErrorHasANonEmptyTitle() {
        for reason in ScanError.allCases {
            XCTAssertFalse(ScanText.errorTitle(reason).isEmpty, "\(reason)")
        }
    }
}
