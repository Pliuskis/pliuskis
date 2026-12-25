package lt.setkus.pliuskis.data.wrongplant

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import lt.setkus.pliuskis.core.scan.IdentificationProvider
import lt.setkus.pliuskis.core.scan.ScanSignInRequiredException
import lt.setkus.pliuskis.data.aws.FakeAuthenticator
import lt.setkus.pliuskis.data.aws.InMemoryTokenStore
import lt.setkus.pliuskis.data.aws.tokensOf
import lt.setkus.pliuskis.data.scan.FakeScanBackend
import lt.setkus.pliuskis.data.scan.ScanAnswer

private const val STALE_TOKEN = "STALEIDTOKEN"
private const val REFRESHED_TOKEN = "REFRESHEDIDTOKEN"
private const val IDENTITY = "eu-north-1:5b5b5b5b-0000-4000-8000-00000000usr1"

class Story1WrongPlantCredentialsTest :
    FunSpec({
        test("testStory1_noStoredSessionSendsNothingAndEmitsScanSignInRequired") {
            runTest {
                val backend = FakeScanBackend(scanAnswer = ScanAnswer(200, """{"status":"received"}"""))
                val useCase = testSendUseCase(backend, InMemoryTokenStore(initial = null))

                val outcomes = useCase(plainReport(IdentificationProvider.PLANT_ID)).toList()

                outcomes.size shouldBe 1
                outcomes.single().leftOrNull().shouldBeInstanceOf<ScanSignInRequiredException>()
                backend.poolCalls.shouldBeEmpty()
                backend.scanRequests.shouldBeEmpty()
            }
        }

        test("testStory1_rejectedIdTokenIsRefreshedOnceAndTheReportIsSentOnce") {
            runTest {
                val backend = FakeScanBackend(scanAnswer = ScanAnswer(200, """{"status":"received"}"""))
                var rejections = 0
                val identityPoolLogins = mutableListOf<String>()
                val engine =
                    MockEngine { request ->
                        if (request.url.host.startsWith("cognito-identity.")) {
                            val body = Json.parseToJsonElement(request.body.toByteArray().decodeToString()).jsonObject
                            val token =
                                body["Logins"]
                                    ?.jsonObject
                                    ?.values
                                    ?.single()
                                    ?.jsonPrimitive
                                    ?.content
                                    .orEmpty()
                            identityPoolLogins += token
                            val target = request.headers["X-Amz-Target"].orEmpty()
                            val amzJson = headersOf(HttpHeaders.ContentType, "application/x-amz-json-1.1")
                            when {
                                token == STALE_TOKEN -> {
                                    rejections++
                                    respond(
                                        """{"__type":"NotAuthorizedException","message":"Invalid login token."}""",
                                        HttpStatusCode.BadRequest,
                                        amzJson,
                                    )
                                }
                                target.endsWith("GetId") ->
                                    respond("""{"IdentityId":"$IDENTITY"}""", HttpStatusCode.OK, amzJson)
                                else ->
                                    respond(
                                        """{"IdentityId":"$IDENTITY","Credentials":{"AccessKeyId":"AKIDSIGNEDIN",""" +
                                            """"SecretKey":"wJalrXUtnFEMI/K7MDENG+bPxRfiCYEXAMPLEKEY",""" +
                                            """"SessionToken":"SESSION",""" +
                                            """"Expiration":${backend.clock.now() + 3_600}}}""",
                                        HttpStatusCode.OK,
                                        amzJson,
                                    )
                            }
                        } else {
                            respond(
                                """{"status":"received"}""",
                                HttpStatusCode.OK,
                                headersOf(HttpHeaders.ContentType, "application/json"),
                            )
                        }
                    }
                val authenticator = FakeAuthenticator(tokensOf(REFRESHED_TOKEN))
                val tokenStore = InMemoryTokenStore(tokensOf(STALE_TOKEN))
                val useCase =
                    testSendUseCase(
                        backend = backend,
                        tokenStore = tokenStore,
                        authenticator = authenticator,
                        http = HttpClient(engine),
                    )

                val outcomes = useCase(plainReport(IdentificationProvider.PLANT_ID)).toList()

                outcomes.size shouldBe 1
                outcomes.single().isRight() shouldBe true
                rejections shouldBe 1
                authenticator.refreshCalls shouldBe 1
                identityPoolLogins.last() shouldBe REFRESHED_TOKEN
            }
        }
    })
