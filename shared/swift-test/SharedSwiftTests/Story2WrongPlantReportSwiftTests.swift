import Shared
import XCTest

final class Story2WrongPlantReportSwiftTests: XCTestCase {
    @MainActor
    func testStory2_swiftSetsKeepPhotosSendsTheReportAndReadsSent() {
        let scan = ScriptedScan(online: true) { _ in }
        let viewModel = scan.createViewModel()
        let monstera = DomainScanCandidate(
            speciesId: "monstera-deliciosa",
            latinName: "Monstera deliciosa",
            commonName: "Monstera",
            otherCommonNames: [],
            score: 0.90,
            gardenPlant: false,
            referencePhotos: ["https://example.invalid/m1.jpg"]
        )

        viewModel.scan(photos: [Data([0xFF, 0xD8, 0xFF, 0xE0]).toKotlinByteArray()])
        scan.answerIdentified(candidates: [monstera])
        waitUntil(timeout: 30) { viewModel.state.value is ScanStateIdentified }
        XCTAssertTrue(viewModel.state.value is ScanStateIdentified, "The scripted answer opens the result")

        XCTAssertFalse(viewModel.wrongPlantReport.value.keepPhotos, "The box starts unticked")
        XCTAssertEqual(status(viewModel.wrongPlantReport.value.report), "idle")

        viewModel.setKeepPhotos(keepPhotos: true)
        XCTAssertTrue(viewModel.wrongPlantReport.value.keepPhotos, "The state shows the ticked box")

        viewModel.sendWrongPlantReport()
        waitUntil(timeout: 30) { status(viewModel.wrongPlantReport.value.report) == "sent" }

        XCTAssertEqual(status(viewModel.wrongPlantReport.value.report), "sent")
        XCTAssertTrue(viewModel.wrongPlantReport.value.keepPhotos, "The ticked box stays after the send")
    }

    private func status(_ value: Any) -> String {
        String(describing: value).lowercased()
    }

    private func waitUntil(timeout: TimeInterval, _ condition: () -> Bool) {
        let deadline = Date().addingTimeInterval(timeout)
        while !condition(), Date() < deadline {
            RunLoop.main.run(until: Date().addingTimeInterval(0.1))
        }
    }
}

private extension Data {
    func toKotlinByteArray() -> KotlinByteArray {
        let bytes = KotlinByteArray(size: Int32(count))
        for (index, byte) in enumerated() {
            bytes.set(index: Int32(index), value: Int8(bitPattern: byte))
        }
        return bytes
    }
}
