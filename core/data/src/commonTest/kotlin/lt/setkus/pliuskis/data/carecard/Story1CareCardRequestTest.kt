package lt.setkus.pliuskis.data.carecard

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.http.HttpMethod
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.data.scan.ScanApiSettings

private fun exampleSettings() =
    ScanApiSettings(
        apiUrl = "https://api.example.com",
        region = "eu-north-1",
        identityPoolId = "eu-north-1:pool",
        userPoolId = "eu-north-1_POOL",
    )

class Story1CareCardRequestTest :
    FunSpec({
        test("testStory1_theCardIsAskedWithOneSignedGetWithoutABody") {
            runTest {
                val backend = FakeCareCardBackend()

                careCardApi(backend).ask(MONSTERA_ID)

                val request = backend.requests.single()
                request.method shouldBe HttpMethod.Get
                request.url.toString() shouldBe "https://scan.example.invalid/care-cards/monstera-deliciosa"
                backend.bodySizes.single() shouldBe 0
                request.headers["X-Amz-Date"] shouldBe "20261219T120000Z"
                request.headers["X-Amz-Security-Token"] shouldBe CARD_SESSION_TOKEN
                request.headers.contains("Authorization") shouldBe true
                request.headers.contains("If-None-Match") shouldBe false
                request.headers.names().none { it.startsWith("X-Integrity", ignoreCase = true) } shouldBe true
            }
        }

        test("testStory1_theSignatureOfAPlainIdIsTheReferenceValue") {
            runTest {
                val backend = FakeCareCardBackend()

                careCardApi(backend, settings = exampleSettings()).ask(MONSTERA_ID)

                backend.requests
                    .single()
                    .headers["Authorization"]
                    .orEmpty() shouldEndWith
                    "Signature=3a44bb259ee11a7e922e88f27af841d5a3961a09cabdb161fa12a656cda3d1c3"
            }
        }

        test("testStory1_anIdWithSpecialCharactersIsEncodedOnceInThePathAndTwiceInTheSignature") {
            runTest {
                val backend = FakeCareCardBackend { CardAnswer(200, generalBody("begonia-'rex'")) }

                careCardApi(backend, settings = exampleSettings()).ask("begonia-'rex'")

                val request = backend.requests.single()
                request.url.encodedPath shouldBe "/care-cards/begonia-%27rex%27"
                request.headers["Authorization"].orEmpty() shouldEndWith
                    "Signature=c3c4c21d85b460a4686830ce8c2bbb2416318709df88f210ab4f81c1a68bd2d0"
            }
        }

        test("testStory1_everyByteOutsideTheUnreservedSetIsEncoded") {
            runTest {
                val id = "a/b ×?#%"
                val backend = FakeCareCardBackend { CardAnswer(200, generalBody(id)) }

                careCardApi(backend).ask(id)

                backend.requests
                    .single()
                    .url.encodedPath shouldBe "/care-cards/a%2Fb%20%C3%97%3F%23%25"
            }
        }

        test("testStory1_theKnownVersionIsSentInQuotesAnd304MeansUnchanged") {
            runTest {
                val backend = FakeCareCardBackend { CardAnswer(304) }

                val answer = careCardApi(backend).ask(MONSTERA_ID, version = "1-1e3e5c808301")

                backend.requests.single().headers["If-None-Match"] shouldBe "\"1-1e3e5c808301\""
                answer.shouldBeInstanceOf<CareCardAnswer.Unchanged>()
            }
        }

        test("testStory1_twoCardsUseTheSameCredentials") {
            runTest {
                val backend = FakeCareCardBackend()
                val api = careCardApi(backend)

                api.ask(MONSTERA_ID)
                api.ask(MONSTERA_ID)

                backend.requests.size shouldBe 2
                backend.poolCalls shouldBe 2
            }
        }
    })
