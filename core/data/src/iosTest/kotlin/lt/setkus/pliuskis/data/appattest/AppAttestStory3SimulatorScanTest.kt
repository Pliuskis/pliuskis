package lt.setkus.pliuskis.data.appattest

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.flow.first
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.ScanRepository
import lt.setkus.pliuskis.core.scan.ScanRequest
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.data.aws.tokensOf
import lt.setkus.pliuskis.data.integrity.CHALLENGE_URL
import lt.setkus.pliuskis.data.integrity.SCAN_URL
import lt.setkus.pliuskis.data.scan.JPEG_PHOTO
import lt.setkus.pliuskis.data.scan.SCAN_ID_TOKEN

class AppAttestStory3SimulatorScanTest :
    FunSpec({
        test("testStory3_identifyThroughTheIosGraphOnTheSimulatorSendsPlatformAndChallengeOnly") {
            val backend = AppAttestBackend()

            withAppAttestGraph(backend, tokensOf(SCAN_ID_TOKEN)) { graph ->
                val repository = graph.koin.get<ScanRepository>()

                val result = IdentifyPlantUseCase(repository)(ScanRequest(photos = listOf(JPEG_PHOTO))).first()

                result.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                backend.calls.map { it.url } shouldBe listOf(CHALLENGE_URL, SCAN_URL)
                backend.attestCalls.size shouldBe 0
                val scanCall = backend.scanCalls.single()
                scanCall.header("X-Integrity-Platform") shouldBe "ios"
                scanCall.header("X-Integrity-Challenge") shouldBe "ch-1"
                scanCall.header("X-Integrity-Key-Id").shouldBeNull()
                scanCall.header("X-Integrity-Token").shouldBeNull()
            }
        }
    })
