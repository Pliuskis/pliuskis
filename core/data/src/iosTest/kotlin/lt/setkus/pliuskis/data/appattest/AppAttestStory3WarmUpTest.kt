package lt.setkus.pliuskis.data.appattest

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import lt.setkus.pliuskis.core.auth.AuthProvider
import lt.setkus.pliuskis.core.auth.ObserveSessionUseCase
import lt.setkus.pliuskis.core.auth.RestoreSessionUseCase
import lt.setkus.pliuskis.core.auth.SignInUseCase
import lt.setkus.pliuskis.data.aws.tokensOf
import lt.setkus.pliuskis.data.integrity.CHALLENGE_URL
import lt.setkus.pliuskis.data.scan.SCAN_ID_TOKEN

class AppAttestStory3WarmUpTest :
    FunSpec({
        test("testStory3_startWithStoredSessionPreparesOnceInTheBackgroundAndSessionIsSignedInAtOnce") {
            val backend = AppAttestBackend()
            backend.attestGate = CompletableDeferred()
            val service = FakeAppAttestService()
            val keyStore = InMemoryAppAttestKeyStore()

            withAppAttestGraph(backend, tokensOf(SCAN_ID_TOKEN), service, keyStore) { graph ->
                withTimeout(REAL_TIME_LIMIT_MILLIS) { backend.attestReceived.await() }

                val restored = RestoreSessionUseCase(graph.authenticator, graph.tokenStore)(Unit).first()
                val observed = ObserveSessionUseCase(graph.tokenStore)(Unit).first()

                restored.getOrNull() shouldBe true
                observed.getOrNull() shouldBe true
                keyStore.stored shouldBe AppAttestKey("key-1", attested = false)
                backend.scanCalls.size shouldBe 0

                backend.attestGate?.complete(Unit)
                awaitAttested(keyStore)
                delay(QUIET_PERIOD_MILLIS)

                backend.calls.map { it.url } shouldBe listOf(CHALLENGE_URL, ATTEST_URL)
                service.generatedKeyIds shouldBe listOf("key-1")
                service.attestations.size shouldBe 1
                keyStore.stored shouldBe AppAttestKey("key-1", attested = true)
            }
        }

        test("testStory3_startSignedOutPreparesNothingUntilSignInThenPreparesOnce") {
            val backend = AppAttestBackend()
            backend.attestGate = CompletableDeferred()
            val service = FakeAppAttestService()
            val keyStore = InMemoryAppAttestKeyStore()

            withAppAttestGraph(backend, initialTokens = null, service = service, keyStore = keyStore) { graph ->
                val restored = RestoreSessionUseCase(graph.authenticator, graph.tokenStore)(Unit).first()
                delay(QUIET_PERIOD_MILLIS)

                restored.getOrNull() shouldBe false
                backend.calls.size shouldBe 0
                service.generatedKeyIds shouldBe emptyList()
                keyStore.stored shouldBe null

                val signedIn = SignInUseCase(graph.authenticator, graph.tokenStore)(AuthProvider.GOOGLE).first()
                withTimeout(REAL_TIME_LIMIT_MILLIS) { backend.attestReceived.await() }

                signedIn.isRight() shouldBe true
                ObserveSessionUseCase(graph.tokenStore)(Unit).first().getOrNull() shouldBe true

                backend.attestGate?.complete(Unit)
                awaitAttested(keyStore)
                delay(QUIET_PERIOD_MILLIS)

                backend.calls.map { it.url } shouldBe listOf(CHALLENGE_URL, ATTEST_URL)
                service.generatedKeyIds shouldBe listOf("key-1")
                service.attestations.size shouldBe 1
                keyStore.stored shouldBe AppAttestKey("key-1", attested = true)
            }
        }
    })
