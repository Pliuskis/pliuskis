package lt.setkus.pliuskis

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import lt.setkus.pliuskis.core.carecard.CareCardAnswer
import lt.setkus.pliuskis.core.carecard.CareCardAnswerApi
import lt.setkus.pliuskis.core.carecard.CareCardAnswerDelivery
import lt.setkus.pliuskis.core.carecard.CareCardAnswerSender
import lt.setkus.pliuskis.core.carecard.CareCardAnswerStore
import lt.setkus.pliuskis.core.carecard.CareReasonCode
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.core.di.coreModule
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.data.di.androidDataModule
import lt.setkus.pliuskis.data.di.dataModule
import lt.setkus.pliuskis.scan.scanSettingsModule
import lt.setkus.pliuskis.signin.signInSettingsModule
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import java.util.concurrent.CopyOnWriteArrayList

private const val WAIT_MILLIS = 20_000L

private const val SETTLE_MILLIS = 1_500L

private const val POLL_MILLIS = 50L

private class AppAnswerConnectivity : ScanConnectivity {
    val online = MutableStateFlow(false)

    override val isOnline: Flow<Boolean> = online
}

private class AppAnswerApi : CareCardAnswerApi {
    val delivered = CopyOnWriteArrayList<CareCardAnswer>()

    override suspend fun deliver(answer: CareCardAnswer): CareCardAnswerDelivery {
        delivered += answer
        return CareCardAnswerDelivery.SETTLED
    }
}

private class AppAnswerStore : CareCardAnswerStore {
    private val entries = CopyOnWriteArrayList<CareCardAnswer>()

    override suspend fun add(answer: CareCardAnswer): Boolean {
        val free = entries.none { it.speciesId == answer.speciesId && it.section == answer.section }
        if (free) entries += answer
        return free
    }

    override suspend fun answeredSections(
        speciesId: String,
        cardVersion: String,
    ): Set<CareSection> = entries.filter { it.speciesId == speciesId }.map { it.section }.toSet()

    override suspend fun pending(): List<CareCardAnswer> = entries.toList()

    override suspend fun remove(id: String) {
        entries.removeAll { it.id == id }
    }

    override suspend fun clear() {
        entries.clear()
    }
}

@RunWith(AndroidJUnit4::class)
class Story3CareCardAnswerSenderStartTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val connectivity = AppAnswerConnectivity()
    private val api = AppAnswerApi()
    private val store = AppAnswerStore()
    private val app = appGraph().also { it.close() }.let { appGraph() }

    private fun appGraph() =
        koinApplication {
            androidContext(instrumentation.targetContext)
            modules(
                signInSettingsModule,
                scanSettingsModule,
                dataModule,
                androidDataModule,
                coreModule,
                module {
                    single<ScanConnectivity> { connectivity }
                    single<CareCardAnswerApi> { api }
                    single<CareCardAnswerStore> { store }
                    single<ScanClock> { ScanClock { 1_000L } }
                },
            )
        }

    @After
    fun tearDown() = app.close()

    private fun startLikeTheApp(koin: Koin) {
        startCareCardAnswerSender(koin)
    }

    private fun waitUntil(
        what: String,
        condition: () -> Boolean,
    ) = runBlocking {
        withTimeout(WAIT_MILLIS) {
            while (!condition()) delay(POLL_MILLIS)
        }
    }.also { check(condition()) { "Expected $what" } }

    private fun recordWaterAnswer() =
        runBlocking {
            app.koin
                .get<CareCardAnswerSender>()
                .record("monstera-deliciosa", "7", CareSection.WATER, false, CareReasonCode.TOO_LONG, "Too dry")
        }

    @Test
    fun testStory3_aRecordedAnswerIsKeptWhileOfflineAndSentOnceWhenTheConnectionComes() {
        startLikeTheApp(app.koin)

        recordWaterAnswer()
        runBlocking { delay(SETTLE_MILLIS) }
        assertEquals(emptyList<CareCardAnswer>(), api.delivered.toList())
        assertEquals(1, runBlocking { store.pending() }.size)

        connectivity.online.value = true
        waitUntil("the answer to be sent") { api.delivered.size == 1 }
        runBlocking { delay(SETTLE_MILLIS) }

        assertEquals(1, api.delivered.size)
        assertEquals("Too dry", api.delivered.single().reason)
        assertEquals(CareReasonCode.TOO_LONG, api.delivered.single().reasonCode)
        assertEquals(emptyList<CareCardAnswer>(), runBlocking { store.pending() })
    }

    @Test
    fun testStory3_startingTheSenderTwiceStillSendsAnAnswerOnce() {
        startLikeTheApp(app.koin)
        startLikeTheApp(app.koin)
        connectivity.online.value = true

        recordWaterAnswer()
        waitUntil("the answer to be sent") { api.delivered.size >= 1 }
        runBlocking { delay(SETTLE_MILLIS) }

        assertEquals(1, api.delivered.size)
    }

    @Test
    fun testStory3_anAnswerKeptBeforeTheStartIsSentAfterTheStartOnceOnline() {
        recordWaterAnswer()
        connectivity.online.value = true
        runBlocking { delay(SETTLE_MILLIS) }
        assertEquals(0, api.delivered.size)

        startLikeTheApp(app.koin)

        waitUntil("the kept answer to be sent") { api.delivered.size == 1 }
    }
}
