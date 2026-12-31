import Shared
import UIKit
import XCTest
@testable import iosApp

final class Plius106PlantPhotoTests: XCTestCase {

    func testPlius106_aPhotoIsDecodedNoLargerThanAsked() async throws {
        let photo = CameraEntryPointKt.toByteArray(data: jpeg(width: 1200, height: 800))

        let image = await PlantPhoto.image(photo, maxPixels: 300)

        XCTAssertEqual(try XCTUnwrap(image).cgImage?.width, 300)
        XCTAssertEqual(image?.cgImage?.height, 200)
    }

    func testPlius106_aBrokenOrMissingPhotoGivesNoImage() async {
        let broken = await PlantPhoto.image(CameraEntryPointKt.toByteArray(data: Data("broken".utf8)), maxPixels: 300)
        let missing = await PlantPhoto.image(nil, maxPixels: 300)

        XCTAssertNil(broken)
        XCTAssertNil(missing)
    }

    func testPlius106_theHomeOffersMyPlantsWithAPlantOrAFailure() {
        let plant = PlantListItem(id: "1", name: "Monty", secondLine: "Monstera")

        XCTAssertTrue(MyPlantsHome.showsButton(MyPlantsStateContent(plants: [plant])))
        XCTAssertTrue(MyPlantsHome.showsButton(MyPlantsStateError.shared))
        XCTAssertFalse(MyPlantsHome.showsButton(MyPlantsStateContent(plants: [])))
        XCTAssertFalse(MyPlantsHome.showsButton(MyPlantsStateLoading.shared))
    }

    func testPlius106_theScanGivesItsFirstPhotoOnlyWithAResult() {
        XCTAssertTrue(ScanFixtures.confident.firstPhoto === ScanFixtures.photo)
        XCTAssertTrue(ScanFixtures.lowConfidence.firstPhoto === ScanFixtures.photo)
        XCTAssertTrue(ScanFixtures.noPlant.firstPhoto === ScanFixtures.photo)
        XCTAssertNil(ScanStateCapturing.shared.firstPhoto)
    }

    private func jpeg(width: Int, height: Int) -> Data {
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let size = CGSize(width: width, height: height)
        return UIGraphicsImageRenderer(size: size, format: format).image { context in
            UIColor.green.setFill()
            context.fill(CGRect(origin: .zero, size: size))
        }.jpegData(compressionQuality: 0.8) ?? Data()
    }
}
