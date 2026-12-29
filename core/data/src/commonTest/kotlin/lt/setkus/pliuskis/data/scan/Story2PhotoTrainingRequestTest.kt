package lt.setkus.pliuskis.data.scan

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.PhotoTrainingChoice
import lt.setkus.pliuskis.core.scan.ScanRequest
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf

private const val HEADER = "X-Photo-Training"

private suspend fun sendScan(choice: PhotoTrainingChoice): RecordedScanRequest {
    val backend = FakeScanBackend(fixedCredentials = FakeCredentials("AKIDEXAMPLE", TEST_SCAN_SECRET_KEY, "TOKEN"))
    val repository =
        ScanApiRepository(
            settings = testScanApiSettings(),
            http = HttpClient(backend.engine),
            tokenStore = InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)),
            now = backend.clock::now,
            photoTraining = choice,
        )
    IdentifyPlantUseCase(repository)(ScanRequest(photos = listOf(JPEG_PHOTO))).first()
    backend.scanRequests.size shouldBe 1
    return backend.scanRequests.single()
}

class Story2PhotoTrainingRequestTest :
    FunSpec({
        test("testStory2_withTheChoiceOffTheRequestHasNoPhotoTrainingHeaderAndTheSameBodyAndSignedHeaders") {
            runTest {
                val off = sendScan(InMemoryPhotoTrainingChoice(false))
                val on = sendScan(InMemoryPhotoTrainingChoice(true))

                off.header(HEADER).shouldBeNull()
                off.body.toList() shouldBe on.body.toList()
                val offSigned = parseSigV4Authorization(off.header("Authorization")).shouldNotBeNull().signedHeaders
                val onSigned = parseSigV4Authorization(on.header("Authorization")).shouldNotBeNull().signedHeaders
                offSigned shouldBe onSigned
                offSigned.map { it.lowercase() } shouldNotContain HEADER.lowercase()
            }
        }

        test("testStory2_withTheChoiceOnTheRequestCarriesTheHeaderWhichIsNotSigned") {
            runTest {
                val on = sendScan(InMemoryPhotoTrainingChoice(true))

                on.header(HEADER) shouldBe "allowed"
                val authorization = parseSigV4Authorization(on.header("Authorization")).shouldNotBeNull()
                authorization.signedHeaders.map { it.lowercase() } shouldNotContain HEADER.lowercase()
                authorization.signature shouldBe
                    referenceSigV4Signature(
                        request = on,
                        signedHeaders = authorization.signedHeaders,
                        secretKey = TEST_SCAN_SECRET_KEY,
                        region = SCAN_REGION,
                        service = "execute-api",
                        amzDate = "20261205T100000Z",
                    )
            }
        }

        test("testStory2_theChoiceChangedBetweenScansIsReadAtEachScan") {
            runTest {
                val choice = InMemoryPhotoTrainingChoice(false)
                val backend = FakeScanBackend()
                val repository =
                    ScanApiRepository(
                        settings = testScanApiSettings(),
                        http = HttpClient(backend.engine),
                        tokenStore = InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)),
                        now = backend.clock::now,
                        photoTraining = choice,
                    )
                val identify = IdentifyPlantUseCase(repository)
                val request = ScanRequest(photos = listOf(JPEG_PHOTO))

                identify(request).first()
                choice.set(true)
                identify(request).first()
                choice.set(false)
                identify(request).first()

                backend.scanRequests.map { it.header(HEADER) } shouldBe listOf(null, "allowed", null)
            }
        }
    })
