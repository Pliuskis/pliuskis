package lt.setkus.pliuskis.data.appattest

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.data.integrity.CHALLENGE_URL
import lt.setkus.pliuskis.data.integrity.ChallengeBackend
import lt.setkus.pliuskis.data.integrity.FakeIntegrityProof
import lt.setkus.pliuskis.data.integrity.SCAN_URL
import lt.setkus.pliuskis.data.integrity.identifyOnce
import lt.setkus.pliuskis.data.integrity.repositoryOver

class AppAttestStory1AndroidUnchangedTest :
    FunSpec({
        test("testStory1_androidProofStillSendsAndroidPlatformWithoutKeyIdAndWithoutAttestCall") {
            runTest {
                val backend = ChallengeBackend()

                val result = identifyOnce(repositoryOver(backend, FakeIntegrityProof { "tok-1" }))

                result.getOrNull().shouldBeInstanceOf<ScanResult.Identified>()
                backend.calls.map { it.url } shouldBe listOf(CHALLENGE_URL, SCAN_URL)
                val scan = backend.scanCalls.single()
                scan.header("X-Integrity-Platform") shouldBe "android"
                scan.header("X-Integrity-Challenge") shouldBe "ch-1"
                scan.header("X-Integrity-Token") shouldBe "tok-1"
                scan.header("X-Integrity-Key-Id").shouldBeNull()
                backend.calls.none { it.url.endsWith("/scan/attest") } shouldBe true
            }
        }
    })
