import XCTest
@testable import iosApp

final class Story1LandingLinksTests: XCTestCase {

    func testStory1_termsOpensTheTermsPage() {
        var opened: [URL] = []
        let links = LandingLinks { opened.append($0) }

        links.openTerms()

        XCTAssertEqual(opened, [URL(string: "https://setkus.lt/pliuskis-terms/")])
    }

    func testStory1_privacyPolicyOpensThePrivacyPolicyPage() {
        var opened: [URL] = []
        let links = LandingLinks { opened.append($0) }

        links.openPrivacyPolicy()

        XCTAssertEqual(opened, [URL(string: "https://setkus.lt/pliuskis-privacy-policy/")])
    }

    func testStory1_eachLinkOpensOnlyItsOwnPage() {
        var opened: [URL] = []
        let links = LandingLinks { opened.append($0) }

        links.openTerms()
        links.openPrivacyPolicy()

        XCTAssertEqual(opened.count, 2)
        XCTAssertNotEqual(opened[0], opened[1])
    }
}
