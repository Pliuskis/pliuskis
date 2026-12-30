package lt.setkus.pliuskis.data.wrongplant

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf
import lt.setkus.pliuskis.data.scan.FakeScanBackend
import lt.setkus.pliuskis.data.scan.InMemoryPhotoTrainingChoice
import lt.setkus.pliuskis.data.scan.SCAN_ID_TOKEN
import lt.setkus.pliuskis.data.scan.ScanAnswer

class Story2PhotoTrainingWrongPlantReportTest :
    FunSpec({
        test("testStory2_aReportWithKeepPhotosFalseStaysFalseWhileTheTrainingChoiceIsOn") {
            runTest {
                val choice = InMemoryPhotoTrainingChoice(true)
                val backend = FakeScanBackend(scanAnswer = ScanAnswer(200, """{"status":"received"}"""))
                val useCase = testSendUseCase(backend, InMemoryTokenStore(tokensOf(SCAN_ID_TOKEN)))

                val outcomes = useCase(plainReport(IdentificationProvider.PLANT_ID)).toList()

                choice.allowed.value shouldBe true
                outcomes.single().isRight() shouldBe true
                val sentBody =
                    backend.scanRequests
                        .single()
                        .body
                        .decodeToString()
                val body = Json.parseToJsonElement(sentBody).jsonObject
                body["keepPhotos"]?.jsonPrimitive?.boolean shouldBe false
            }
        }
    })
