package lt.setkus.pliuskis.plants

import android.Manifest
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import lt.setkus.pliuskis.AppFakeScanConnectivity
import lt.setkus.pliuskis.AppFakeScanRepository
import lt.setkus.pliuskis.AppInMemoryKeptScans
import lt.setkus.pliuskis.AppInMemoryTokenStore
import lt.setkus.pliuskis.AppScanAnswers
import lt.setkus.pliuskis.AppSequencedCameraCapture
import lt.setkus.pliuskis.ScriptedAuthenticator
import lt.setkus.pliuskis.appScanFakesModule
import lt.setkus.pliuskis.appSolidJpeg
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.carecard.CareCardRepository
import lt.setkus.pliuskis.core.carecard.CheckedCareCard
import lt.setkus.pliuskis.core.plants.NewPlant
import lt.setkus.pliuskis.core.plants.ObservePlantsUseCase
import lt.setkus.pliuskis.core.plants.Plant
import lt.setkus.pliuskis.core.plants.PlantHome
import lt.setkus.pliuskis.core.plants.PlantPlace
import lt.setkus.pliuskis.core.plants.PlantRepository
import lt.setkus.pliuskis.core.plants.ReadPlantPhotoUseCase
import lt.setkus.pliuskis.core.plants.WindowDirection
import lt.setkus.pliuskis.core.scan.KeptScanOutcome
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.data.scan.SystemScanClock
import lt.setkus.pliuskis.feature.camera.CameraCapture
import lt.setkus.pliuskis.main.MainActivity
import lt.setkus.pliuskis.notification.readyScanIntent
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import java.io.IOException
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList

private const val SAVE_TAG = "saveToMyPlants"
private const val SHEET_TAG = "savePlantSheet"
private const val CONFIRM_TAG = "savePlantSave"
private const val NICKNAME_TAG = "savePlantNickname"
private const val SHEET_PHOTO_TAG = "savePlantPhoto"
private const val YES = "Yes, that's it"
private const val TAKE_PHOTO = "Take photo"
private const val DELETE_TEXT =
    "This deletes your Pliuškis account and the plants saved in it, and signs you out. " +
        "You can't undo it. Your devices keep working."

private class SwitchableScanConnectivity : ScanConnectivity {
    override val isOnline = MutableStateFlow(true)
}

private class CountingCareCards : CareCardRepository {
    @Volatile
    var requests = 0

    override suspend fun kept(speciesId: String): CheckedCareCard? = null

    override suspend fun check(speciesId: String): CheckedCareCard {
        requests += 1
        throw IOException("no care card in this test")
    }
}

private class HeldPlants(
    private val real: PlantRepository,
) : PlantRepository by real {
    var gate: CompletableDeferred<Unit>? = null

    @Volatile
    var attempts = 0

    override suspend fun add(
        accountId: String,
        plant: NewPlant,
        savedAtMillis: Long,
    ): Plant {
        attempts += 1
        gate?.await()
        return real.add(accountId, plant, savedAtMillis)
    }
}

private class RecordingProxySelector(
    private val real: ProxySelector?,
) : ProxySelector() {
    val requests = CopyOnWriteArrayList<URI>()

    override fun select(uri: URI): List<Proxy> {
        requests += uri
        return real?.select(uri) ?: listOf(Proxy.NO_PROXY)
    }

    override fun connectFailed(
        uri: URI,
        address: SocketAddress,
        failure: IOException,
    ) {
        real?.connectFailed(uri, address, failure)
    }
}

@RunWith(AndroidJUnit4::class)
class Story3SavePlantFlowTest {
    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val koin = GlobalContext.get()
    private val account = "story3-${System.nanoTime()}"
    private val realRepository: PlantRepository = koin.get()
    private val plants = HeldPlants(realRepository)
    private val scans = AppFakeScanRepository()
    private val keptScans = AppInMemoryKeptScans()
    private val connectivity = SwitchableScanConnectivity()
    private val careCards = CountingCareCards()
    private val authenticator = ScriptedAuthenticator()
    private var scenario: ActivityScenario<MainActivity>? = null
    private val originalProxySelector = ProxySelector.getDefault()

    @After
    fun tearDown() {
        plants.gate?.complete(Unit)
        scenario?.close()
        ProxySelector.setDefault(originalProxySelector)
        loadKoinModules(module { single<PlantRepository> { realRepository } })
    }

    private fun prepare() {
        val session = AppInMemoryTokenStore(tokensFor(account))
        val camera = AppSequencedCameraCapture()
        val signedIn =
            object : Authenticator by authenticator {
                override suspend fun refresh(refreshToken: String): AuthTokens = tokensFor(account)
            }
        loadKoinModules(
            listOf(
                appScanFakesModule(scans, AppFakeScanConnectivity(online = true), keptScans),
                module {
                    single<Authenticator> { signedIn }
                    single<TokenStore> { session }
                    single<CameraCapture> { camera }
                    single<ScanConnectivity> { connectivity }
                    single<CareCardRepository> { careCards }
                    single<PlantRepository> { plants }
                    single<ScanClock> { SystemScanClock }
                },
            ),
        )
        instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName,
            Manifest.permission.CAMERA,
        )
    }

    private fun launch(intent: Intent = Intent(instrumentation.targetContext, MainActivity::class.java)) {
        scenario = ActivityScenario.launch(intent)
    }

    private fun waitUntil(condition: () -> Boolean) = composeTestRule.waitUntil(TIMEOUT_MILLIS, condition)

    private fun shown(text: String) = composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun tagged(tag: String) =
        composeTestRule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun described(label: String) =
        composeTestRule.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty()

    private fun tap(text: String) {
        val matcher = hasText(text) and hasClickAction()
        waitUntil { composeTestRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        val scrolls =
            composeTestRule
                .onAllNodes(matcher and hasAnyAncestor(hasScrollAction()))
                .fetchSemanticsNodes()
                .isNotEmpty()
        val node = composeTestRule.onNode(matcher)
        if (scrolls) node.performScrollTo()
        node.performClick()
        composeTestRule.waitForIdle()
    }

    private fun openSheetFromResult() {
        tap(YES)
        waitUntil { tagged(SAVE_TAG) }
        composeTestRule.onNodeWithTag(SAVE_TAG).performClick()
        waitUntil { tagged(SHEET_TAG) }
        composeTestRule.waitForIdle()
    }

    private fun scanToTheSheet() {
        launch()
        tap(SCAN)
        waitUntil { described(TAKE_PHOTO) }
        composeTestRule.onNodeWithContentDescription(TAKE_PHOTO).performClick()
        waitUntil { shown("1 of 3 photos") }
        tap("Identify (1 photo)")
        waitUntil { scans.requestCount == 1 }
        scans.answer(AppScanAnswers.identified)
        openSheetFromResult()
    }

    private fun nameAndRoom() {
        composeTestRule.onNodeWithTag(NICKNAME_TAG).performScrollTo().performTextInput("Monty")
        Espresso.closeSoftKeyboard()
        composeTestRule.waitForIdle()
        tap("Kitchen")
    }

    private fun tapSave() {
        composeTestRule.onNodeWithTag(CONFIRM_TAG).performScrollTo().performClick()
        composeTestRule.waitForIdle()
    }

    private fun skipQuestions() {
        for (number in 1..4) {
            waitUntil { shown("Where it lives · $number of 4") }
            composeTestRule.onNodeWithTag("plantPlaceSkip").performClick()
        }
    }

    private fun stored(): List<Plant> =
        runBlocking {
            withTimeout(TIMEOUT_MILLIS) {
                koin.get<ObservePlantsUseCase>()(Unit).first().fold({ throw it }, { it })
            }
        }

    private fun photoOf(plant: Plant): ByteArray? =
        runBlocking {
            withTimeout(TIMEOUT_MILLIS) {
                koin.get<ReadPlantPhotoUseCase>()(plant.id).first().fold({ throw it }, { it })
            }
        }

    private fun pressSystemBack() {
        checkNotNull(scenario).onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()
    }

    private fun assertMyPlantsShows(
        name: String,
        count: Int,
    ) {
        waitUntil { shown(if (count == 1) "1 plant" else "$count plants") }
        waitUntil { tagged(ITEM_TAG) }
        composeTestRule.onAllNodes(hasTestTag(ITEM_TAG))[0].assert(hasText(name))
    }

    private fun assertBackShowsTheHome() {
        pressSystemBack()
        waitUntil { shown(SCAN) }
        assertTrue(shown(MY_PLANTS))
        assertTrue(!shown(YES))
        assertTrue(!tagged(SAVE_TAG))
        assertTrue(!tagged(SHEET_TAG))
        assertTrue(!described(TAKE_PHOTO))
    }

    @Test
    fun testStory3_aSavedPlantOpensMyPlantsFirstWithAMessageAndBackShowsTheHome() {
        prepare()
        runBlocking {
            realRepository.add(
                account,
                NewPlant("older", "Older", "Olderus", false, room = "Hallway"),
                System.currentTimeMillis() - 60_000L,
            )
        }
        scanToTheSheet()
        waitUntil { shown("Hallway") }
        nameAndRoom()

        tapSave()
        skipQuestions()

        waitUntil { shown("Monty saved to My plants") }
        assertMyPlantsShows("Monty", 2)
        val plant = stored().first()
        assertEquals("monstera-deliciosa", plant.speciesId)
        assertEquals("Monstera", plant.commonName)
        assertEquals("Monstera deliciosa", plant.latinName)
        assertEquals(false, plant.basicCareOnly)
        assertEquals("Monty", plant.nickname)
        assertEquals("Kitchen", plant.room)
        assertArrayEquals(scans.requests.single().first(), photoOf(plant))
        assertBackShowsTheHome()
    }

    @Test
    fun testPlius106_whereThePlantLivesIsAskedAfterSavingAndStoredWithThePlant() {
        prepare()
        scanToTheSheet()
        tapSave()
        waitUntil { shown("Where it lives · 1 of 4") }
        tap("West")
        checkNotNull(scenario).recreate()
        waitUntil { shown("Where it lives · 1 of 4") }
        composeTestRule.onNode(hasText("West") and hasClickAction()).assertIsSelected()
        tap("Next")
        waitUntil { shown("Where it lives · 2 of 4") }
        tap("Skip")
        waitUntil { shown("Where it lives · 3 of 4") }
        tap("Skip")
        waitUntil { shown("Where it lives · 4 of 4") }
        tap("Cats")
        tap("Make my plan")

        waitUntil { shown("Monstera saved to My plants") }
        assertMyPlantsShows("Monstera", 1)
        assertEquals(
            PlantPlace(window = WindowDirection.WEST, home = PlantHome(cats = true)),
            stored().single().place,
        )
        assertBackShowsTheHome()
    }

    @Test
    fun testStory3_withNoConnectionSavingSucceedsAndMakesNoNetworkRequest() {
        prepare()
        scanToTheSheet()
        waitUntil { shown("Try again") }
        connectivity.isOnline.value = false
        val scanRequests = scans.requestCount
        val careCardRequests = careCards.requests
        val network = RecordingProxySelector(originalProxySelector)
        ProxySelector.setDefault(network)

        tapSave()
        skipQuestions()

        waitUntil { shown("Monstera saved to My plants") }
        assertMyPlantsShows("Monstera", 1)
        assertNull(stored().single().nickname)
        assertEquals(scanRequests, scans.requestCount)
        assertEquals(careCardRequests, careCards.requests)
        assertEquals(emptyList<URI>(), network.requests.toList())
    }

    @Test
    fun testStory3_aPlantSavedFromANotificationScanOpensMyPlantsAndBackShowsTheHome() {
        prepare()
        val scan =
            runBlocking {
                keptScans.add(listOf(appSolidJpeg(android.graphics.Color.RED)), System.currentTimeMillis()).also {
                    keptScans.markReady(it.id, KeptScanOutcome.Answer(AppScanAnswers.identified))
                }
            }
        launch(readyScanIntent(instrumentation.targetContext, scan.id))
        openSheetFromResult()

        tapSave()
        skipQuestions()

        waitUntil { shown("Monstera saved to My plants") }
        assertMyPlantsShows("Monstera", 1)
        assertBackShowsTheHome()
    }

    @Test
    fun testStory3_twoQuickTapsStoreOnePlant() {
        prepare()
        plants.gate = CompletableDeferred()
        scanToTheSheet()
        composeTestRule.onNodeWithTag(CONFIRM_TAG).performScrollTo()
        val click =
            checkNotNull(
                composeTestRule
                    .onNodeWithTag(CONFIRM_TAG)
                    .fetchSemanticsNode()
                    .config[SemanticsActions.OnClick]
                    .action,
            )

        instrumentation.runOnMainSync {
            click()
            click()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(CONFIRM_TAG).assert(hasText("Saving…")).assertIsNotEnabled()
        plants.gate?.complete(Unit)
        skipQuestions()

        waitUntil { shown("Monstera saved to My plants") }
        assertEquals(1, plants.attempts)
        assertEquals(1, stored().size)
    }

    @Test
    fun testStory3_anActivityRecreatedDuringASaveStoresOnePlantAndOpensMyPlants() {
        prepare()
        plants.gate = CompletableDeferred()
        scanToTheSheet()
        nameAndRoom()
        tapSave()
        waitUntil { plants.attempts == 1 }

        checkNotNull(scenario).recreate()
        waitUntil { shown("Saving…") }
        plants.gate?.complete(Unit)
        skipQuestions()

        assertMyPlantsShows("Monty", 1)
        assertEquals(1, plants.attempts)
        assertEquals(1, stored().size)
        assertBackShowsTheHome()
    }

    @Test
    fun testStory3_anActivityRecreationKeepsTheNicknameTheRoomAndThePhoto() {
        prepare()
        scanToTheSheet()
        nameAndRoom()
        waitUntil { tagged(SHEET_PHOTO_TAG) }

        checkNotNull(scenario).recreate()
        waitUntil { tagged(SHEET_TAG) }
        waitUntil { tagged(SHEET_PHOTO_TAG) }

        composeTestRule.onNodeWithTag(NICKNAME_TAG).assert(hasText("Monty"))
        composeTestRule.onNode(hasText("Kitchen") and hasClickAction()).assertIsSelected()
        assertTrue(shown("Uses the photo from your scan"))
        assertEquals(0, plants.attempts)
    }

    @Test
    fun testStory3_theDeleteAccountDialogSaysThePlantsAreDeletedToo() {
        prepare()
        launch()
        waitUntil { shown(SCAN) }

        composeTestRule.onNodeWithContentDescription("Account").performClick()
        composeTestRule.onNodeWithText("Delete account").performClick()

        composeTestRule.onNodeWithText(DELETE_TEXT).assertExists()
    }
}
