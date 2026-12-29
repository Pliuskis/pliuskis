package lt.setkus.pliuskis

import android.content.Context
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestDriver
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.runBlocking
import lt.setkus.pliuskis.core.scan.IdentificationUnavailableException
import lt.setkus.pliuskis.core.scan.KeptScan
import lt.setkus.pliuskis.core.scan.KeptScanState
import lt.setkus.pliuskis.work.KeptScanWork
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val OFFLINE_TITLE = "You're offline"
private const val WAIT_MILLIS = 15_000L
private const val POLL_MILLIS = 50L

private val PENDING_STATES = setOf(WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED)

private fun waitFor(
    description: String,
    condition: () -> Boolean,
) {
    val deadline = System.currentTimeMillis() + WAIT_MILLIS
    while (!condition() && System.currentTimeMillis() < deadline) Thread.sleep(POLL_MILLIS)
    assertTrue("Timed out waiting for $description", condition())
}

@RunWith(AndroidJUnit4::class)
class Story5KeptScanWorkTest {
    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private val harness = AppScanHarness(composeTestRule)
    private lateinit var workManager: WorkManager
    private lateinit var testDriver: TestDriver

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        WorkManagerTestInitHelper.initializeTestWorkManager(context, workConfiguration(context))
        workManager = WorkManager.getInstance(context)
        testDriver = checkNotNull(WorkManagerTestInitHelper.getTestDriver(context)) { "No work test driver" }
    }

    @After
    fun tearDown() {
        harness.close()
        workManager.cancelAllWork().result.get()
    }

    private fun workConfiguration(context: Context): Configuration =
        (context.applicationContext as? Configuration.Provider)?.workManagerConfiguration
            ?: Configuration.Builder().setExecutor(SynchronousExecutor()).build()

    private fun keepOneScanOffline() {
        harness.launch(online = false)
        harness.openCamera()
        harness.takePhotos(1)
        harness.identifyWithPhotos(1)
        harness.waitForText(OFFLINE_TITLE)
    }

    private fun keptWork(): List<WorkInfo> = workManager.getWorkInfosForUniqueWork(KeptScanWork.UNIQUE_NAME).get()

    private fun storedScans(): List<KeptScan> = runBlocking { harness.keptScans.all() }

    private fun closeAppAndMeetTheNetworkConstraint() {
        val work = keptWork().single { it.state == WorkInfo.State.ENQUEUED }
        harness.close()
        testDriver.setAllConstraintsMet(work.id)
    }

    @Test
    fun testStory5_aKeptScanLeavesOneUniqueWorkThatNeedsAConnectedNetwork() {
        keepOneScanOffline()

        val work = keptWork().single()

        assertEquals(WorkInfo.State.ENQUEUED, work.state)
        assertEquals(NetworkType.CONNECTED, work.constraints.requiredNetworkType)
        assertEquals(1, storedScans().size)
    }

    @Test
    fun testStory5_meetingTheNetworkConstraintSendsTheScanOnceWithoutAnyActivityAndLeavesNoPendingWork() {
        keepOneScanOffline()

        closeAppAndMeetTheNetworkConstraint()
        waitFor("the work to send the kept scan") { harness.repository.requestCount >= 1 }
        harness.repository.answer(AppScanAnswers.noPlant)
        waitFor("the kept scan to become ready") { storedScans().singleOrNull()?.state is KeptScanState.Ready }

        waitFor("the work to finish") { keptWork().none { it.state in PENDING_STATES } }
        assertEquals(1, harness.repository.requestCount)
        assertEquals(1, storedScans().size)
    }

    @Test
    fun testStory5_anUnavailableAnswerLeavesTheScanWaitingAndTheWorkScheduledAgain() {
        keepOneScanOffline()

        closeAppAndMeetTheNetworkConstraint()
        waitFor("the work to send the kept scan") { harness.repository.requestCount >= 1 }
        harness.repository.fail(IdentificationUnavailableException())

        waitFor("the work to be scheduled again") { keptWork().any { it.state == WorkInfo.State.ENQUEUED } }
        assertTrue(keptWork().none { it.state == WorkInfo.State.FAILED })
        assertEquals(KeptScanState.Waiting, storedScans().single().state)
    }
}
