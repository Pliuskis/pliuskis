import XCTest
@testable import iosApp

final class Story5PrivacyLineLinkTests: XCTestCase {

    func testStory5_activatingThePrivacyPolicyLinkOpensThePolicyPageOnce() throws {
        var opened: [URL] = []
        let links = LandingLinks { opened.append($0) }
        let address = try XCTUnwrap(URL(string: "https://setkus.lt/pliuskis-privacy-policy/"))

        links.handle(address)

        XCTAssertEqual(opened, [address])
    }

    func testStory5_thePrivacyPolicyAddressIsExactlyThePolicyPage() {
        XCTAssertEqual(LandingLinks.privacyPolicyAddress, "https://setkus.lt/pliuskis-privacy-policy/")
    }
}
