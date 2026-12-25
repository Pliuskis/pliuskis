package lt.setkus.pliuskis.core.wrongplant

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.scan.IdentificationProvider

private val PHOTO_1 = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0x01)
private val PHOTO_2 = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0x02)
private val PHOTO_3 = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0x03)

private val MONSTERA = ReportedPlant(speciesId = "monstera-deliciosa", latinName = "Monstera deliciosa")

private class RecordingSender : WrongPlantReportSender {
    val reports = mutableListOf<WrongPlantReport>()

    override suspend fun send(report: WrongPlantReport) {
        reports += report
    }
}

private fun report(
    keepPhotos: Boolean,
    photos: List<ByteArray>,
) = WrongPlantReport(
    scanId = "scan-1",
    provider = IdentificationProvider.PLANT_ID,
    suggestions = listOf(MONSTERA),
    correction = null,
    keepPhotos = keepPhotos,
    photos = photos,
)

class Story1SendWrongPlantReportUseCaseTest :
    FunSpec({
        test("testStory1_reportWithoutConsentReachesTheSenderWithNoPhotos") {
            runTest {
                val sender = RecordingSender()

                val request = report(keepPhotos = false, photos = listOf(PHOTO_1, PHOTO_2))

                val outcomes = SendWrongPlantReportUseCase(sender)(request).toList()

                outcomes.size shouldBe 1
                outcomes.single().isRight() shouldBe true
                val sent = sender.reports.single()
                sent.keepPhotos shouldBe false
                sent.photos.shouldBeEmpty()
                sent.scanId shouldBe "scan-1"
                sent.suggestions shouldBe listOf(MONSTERA)
            }
        }

        test("testStory1_reportWithConsentReachesTheSenderWithAllPhotosInOrder") {
            runTest {
                val sender = RecordingSender()

                val request = report(keepPhotos = true, photos = listOf(PHOTO_1, PHOTO_2, PHOTO_3))

                SendWrongPlantReportUseCase(sender)(request).toList()

                val sent = sender.reports.single()
                sent.keepPhotos shouldBe true
                sent.photos.size shouldBe 3
                sent.photos[0].toList() shouldBe PHOTO_1.toList()
                sent.photos[1].toList() shouldBe PHOTO_2.toList()
                sent.photos[2].toList() shouldBe PHOTO_3.toList()
            }
        }
    })
