package lt.setkus.pliuskis.data.integrity

import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.TaskCompletionSource
import com.google.android.gms.tasks.Tasks
import com.google.android.play.core.integrity.StandardIntegrityException
import com.google.android.play.core.integrity.StandardIntegrityManager
import com.google.android.play.core.integrity.StandardIntegrityManager.PrepareIntegrityTokenRequest
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityToken
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityTokenProvider
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityTokenRequest
import com.google.android.play.core.integrity.model.StandardIntegrityErrorCode
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import lt.setkus.pliuskis.core.scan.ScanNetworkException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

private const val PROJECT_NUMBER = 123456789012L
private const val WORKER_THREAD = "integrity-test-worker"

private fun integrityException(code: Int): StandardIntegrityException =
    mockk<StandardIntegrityException>(relaxed = true) { every { errorCode } returns code }

private fun tokenOf(value: String): StandardIntegrityToken =
    mockk<StandardIntegrityToken> {
        every { token() } returns
            value
    }

private class Harness(
    val prepares: MutableList<Task<StandardIntegrityTokenProvider>> = mutableListOf(),
    val requests: MutableList<Task<StandardIntegrityToken>> = mutableListOf(),
) {
    val prepareRequests = mutableListOf<PrepareIntegrityTokenRequest>()
    val prepareThreads = mutableListOf<String>()
    val prepareStarted = CountDownLatch(1)
    val tokenRequests = mutableListOf<StandardIntegrityTokenRequest>()

    val provider: StandardIntegrityTokenProvider =
        mockk {
            every { request(any()) } answers {
                tokenRequests += firstArg<StandardIntegrityTokenRequest>()
                requests.removeAt(0)
            }
        }

    val manager: StandardIntegrityManager =
        mockk {
            every { prepareIntegrityToken(any()) } answers {
                prepareRequests += firstArg<PrepareIntegrityTokenRequest>()
                prepareThreads += Thread.currentThread().name
                prepareStarted.countDown()
                prepares.removeAt(0)
            }
        }

    val executor = Executors.newSingleThreadExecutor { Thread(it, WORKER_THREAD) }

    fun proof(): PlayIntegrityProof = PlayIntegrityProof(manager, PROJECT_NUMBER, executor.asCoroutineDispatcher())
}

@OptIn(ExperimentalCoroutinesApi::class)
class Story4PlayIntegrityProofTest :
    FunSpec({
        test("testStory4_warmUpPreparesOnceWithCloudProjectNumberOffTheCallingThread") {
            runTest {
                val harness = Harness(prepares = mutableListOf(Tasks.forResult(mockk())))
                val projectNumbers = mutableListOf<Long>()
                val builder = mockk<PrepareIntegrityTokenRequest.Builder>()
                every { builder.setCloudProjectNumber(capture(projectNumbers)) } returns builder
                every { builder.build() } returns mockk()
                mockkStatic(PrepareIntegrityTokenRequest::class)
                every { PrepareIntegrityTokenRequest.builder() } returns builder
                val proof = harness.proof()

                try {
                    proof.warmUp()
                    proof.warmUp()
                } finally {
                    unmockkStatic(PrepareIntegrityTokenRequest::class)
                }

                verify(exactly = 1) { harness.manager.prepareIntegrityToken(any()) }
                projectNumbers.single() shouldBe PROJECT_NUMBER
                harness.prepareThreads.single().startsWith(WORKER_THREAD) shouldBe true
                harness.executor.shutdown()
            }
        }

        test("testStory4_tokenForRequestsTokenWithTheRequestHashAndReturnsIt") {
            runTest {
                val harness = Harness(prepares = mutableListOf(Tasks.forResult(mockk())))
                val provider = harness.provider
                harness.prepares[0] = Tasks.forResult(provider)
                harness.requests += Tasks.forResult(tokenOf("play-tok"))
                val proof = harness.proof()
                proof.warmUp()

                val token = proof.tokenFor("H-hash")

                token shouldBe "play-tok"
                harness.tokenRequests.single().requestHash() shouldBe "H-hash"
                harness.executor.shutdown()
            }
        }

        test("testStory4_networkErrorFromPlayBecomesScanNetworkException") {
            runTest {
                val harness = Harness(prepares = mutableListOf(Tasks.forResult(mockk())))
                harness.prepares[0] = Tasks.forResult(harness.provider)
                harness.requests += Tasks.forException(integrityException(StandardIntegrityErrorCode.NETWORK_ERROR))
                val proof = harness.proof()
                proof.warmUp()

                shouldThrow<ScanNetworkException> { proof.tokenFor("H") }
                harness.executor.shutdown()
            }
        }

        test("testStory4_unavailableAndTransientPlayErrorsGiveNoTokenWithoutThrowing") {
            val codes =
                listOf(
                    StandardIntegrityErrorCode.API_NOT_AVAILABLE,
                    StandardIntegrityErrorCode.PLAY_STORE_NOT_FOUND,
                    StandardIntegrityErrorCode.PLAY_SERVICES_NOT_FOUND,
                    StandardIntegrityErrorCode.CANNOT_BIND_TO_SERVICE,
                    StandardIntegrityErrorCode.TOO_MANY_REQUESTS,
                    StandardIntegrityErrorCode.GOOGLE_SERVER_UNAVAILABLE,
                    StandardIntegrityErrorCode.CLIENT_TRANSIENT_ERROR,
                    StandardIntegrityErrorCode.INTERNAL_ERROR,
                )
            codes.forEach { code ->
                runTest {
                    val harness = Harness(prepares = mutableListOf(Tasks.forResult(mockk())))
                    harness.prepares[0] = Tasks.forResult(harness.provider)
                    harness.requests += Tasks.forException(integrityException(code))
                    val proof = harness.proof()
                    proof.warmUp()

                    proof.tokenFor("H").shouldBeNull()
                    harness.executor.shutdown()
                }
            }
        }

        test("testStory4_anyOtherExceptionGivesNoTokenWithoutThrowing") {
            runTest {
                val harness = Harness(prepares = mutableListOf(Tasks.forResult(mockk())))
                harness.prepares[0] = Tasks.forResult(harness.provider)
                harness.requests += Tasks.forException(IllegalStateException("boom"))
                val proof = harness.proof()
                proof.warmUp()

                proof.tokenFor("H").shouldBeNull()
                harness.executor.shutdown()
            }
        }

        test("testStory4_failedPreparationDuringTokenRequestGivesNoTokenWithoutThrowing") {
            runTest {
                val harness =
                    Harness(
                        prepares =
                            mutableListOf(
                                Tasks.forException(integrityException(StandardIntegrityErrorCode.API_NOT_AVAILABLE)),
                            ),
                    )
                val proof = harness.proof()

                proof.tokenFor("H").shouldBeNull()
                harness.executor.shutdown()
            }
        }

        test("testStory4_networkErrorWhilePreparingBecomesScanNetworkException") {
            runTest {
                val harness =
                    Harness(
                        prepares =
                            mutableListOf(
                                Tasks.forException(integrityException(StandardIntegrityErrorCode.NETWORK_ERROR)),
                            ),
                    )
                val proof = harness.proof()

                shouldThrow<ScanNetworkException> { proof.tokenFor("H") }
                harness.executor.shutdown()
            }
        }

        test("testStory4_invalidProviderIsPreparedAgainOnceAndTheSecondTokenIsReturned") {
            runTest {
                val harness = Harness()
                harness.prepares += Tasks.forResult(harness.provider)
                harness.prepares += Tasks.forResult(harness.provider)
                harness.requests +=
                    Tasks.forException(
                        integrityException(StandardIntegrityErrorCode.INTEGRITY_TOKEN_PROVIDER_INVALID),
                    )
                harness.requests += Tasks.forResult(tokenOf("second-tok"))
                val proof = harness.proof()
                proof.warmUp()

                val token = proof.tokenFor("H")

                token shouldBe "second-tok"
                verify(exactly = 2) { harness.manager.prepareIntegrityToken(any()) }
                harness.tokenRequests.map { it.requestHash() } shouldContainExactly listOf("H", "H")
                harness.executor.shutdown()
            }
        }

        test("testStory4_invalidProviderTwiceGivesNoTokenAndPreparesNoMoreThanOnceAgain") {
            runTest {
                val harness = Harness()
                harness.prepares += Tasks.forResult(harness.provider)
                harness.prepares += Tasks.forResult(harness.provider)
                harness.requests +=
                    Tasks.forException(
                        integrityException(StandardIntegrityErrorCode.INTEGRITY_TOKEN_PROVIDER_INVALID),
                    )
                harness.requests +=
                    Tasks.forException(
                        integrityException(StandardIntegrityErrorCode.INTEGRITY_TOKEN_PROVIDER_INVALID),
                    )
                val proof = harness.proof()
                proof.warmUp()

                proof.tokenFor("H").shouldBeNull()

                verify(exactly = 2) { harness.manager.prepareIntegrityToken(any()) }
                harness.executor.shutdown()
            }
        }

        test("testStory4_tokenForPreparesWhenWarmUpFailedAndStillReturnsTheToken") {
            runTest {
                val harness = Harness()
                harness.prepares += Tasks.forException(integrityException(StandardIntegrityErrorCode.INTERNAL_ERROR))
                harness.prepares += Tasks.forResult(harness.provider)
                harness.requests += Tasks.forResult(tokenOf("late-tok"))
                val proof = harness.proof()

                proof.warmUp()
                val token = proof.tokenFor("H")

                token shouldBe "late-tok"
                verify(exactly = 2) { harness.manager.prepareIntegrityToken(any()) }
                harness.executor.shutdown()
            }
        }

        test("testStory4_twoConcurrentRequestsBeforeWarmUpFinishesShareOnePreparation") {
            runTest {
                val pending = TaskCompletionSource<StandardIntegrityTokenProvider>()
                val harness = Harness()
                harness.prepares += pending.task
                harness.requests += Tasks.forResult(tokenOf("tok-a"))
                harness.requests += Tasks.forResult(tokenOf("tok-b"))
                val proof = harness.proof()

                val first = async { proof.tokenFor("H1") }
                val second = async { proof.tokenFor("H2") }
                runCurrent()
                withContext(Dispatchers.Default) { harness.prepareStarted.await() }
                pending.setResult(harness.provider)
                val tokens = listOf(first, second).awaitAll()

                tokens.filterNotNull().sorted() shouldContainExactly listOf("tok-a", "tok-b")
                verify(exactly = 1) { harness.manager.prepareIntegrityToken(any()) }
                harness.executor.shutdown()
            }
        }
    })
