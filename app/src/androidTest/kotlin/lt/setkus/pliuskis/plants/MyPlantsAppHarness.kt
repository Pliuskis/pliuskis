package lt.setkus.pliuskis.plants

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.rules.ActivityScenarioRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import lt.setkus.pliuskis.AppInMemoryTokenStore
import lt.setkus.pliuskis.CameraPermissionContext
import lt.setkus.pliuskis.ScriptedAuthenticator
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.Authenticator
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.plants.NewPlant
import lt.setkus.pliuskis.core.plants.Plant
import lt.setkus.pliuskis.core.plants.PlantRepository
import lt.setkus.pliuskis.core.plants.SavePlantUseCase
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.data.scan.SystemScanClock
import lt.setkus.pliuskis.data.util.NetworkConnectivity
import lt.setkus.pliuskis.ui.PliuskisApp
import lt.setkus.pliuskis.ui.rememberPliuskisAppState
import org.koin.core.context.GlobalContext
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

internal const val SCAN = "Scan a plant"
internal const val MY_PLANTS = "My plants"
internal const val LOADING = "Opening your plants…"
internal const val GOOGLE = "Sign in with Google"
internal const val BACK = "Back"
internal const val PHOTO_TAG = "myPlantsPhoto"
internal const val ITEM_TAG = "myPlantsItem"
internal const val TIMEOUT_MILLIS = 20_000L

@OptIn(ExperimentalEncodingApi::class)
internal fun tokensFor(sub: String): AuthTokens {
    val encoder = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)
    val idToken =
        listOf("""{"alg":"none"}""", """{"sub":"$sub"}""")
            .joinToString(".") { encoder.encode(it.encodeToByteArray()) } + ".sig"
    return AuthTokens(idToken = idToken, accessToken = "test-access-token", refreshToken = "test-refresh-token")
}

internal fun jpegPhoto(): ByteArray {
    val bitmap = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888)
    bitmap.eraseColor(android.graphics.Color.GREEN)
    val output = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)
    bitmap.recycle()
    return output.toByteArray()
}

internal class ProbedPlants(
    private val real: PlantRepository,
) : PlantRepository by real {
    val listsRead = AtomicInteger()
    var failing = false
    private val held = mutableMapOf<String, CompletableDeferred<Unit>>()

    fun hold(accountId: String) {
        held[accountId] = CompletableDeferred()
    }

    fun release(accountId: String) {
        checkNotNull(held[accountId]).complete(Unit)
    }

    override fun observe(accountId: String): Flow<List<Plant>> =
        flow {
            held[accountId]?.await()
            check(!failing) { "disk-read-exploded" }
            real.observe(accountId).onEach { listsRead.incrementAndGet() }.collect { emit(it) }
        }
}

internal class FixedConnectivity(
    online: Boolean,
) : NetworkConnectivity {
    override val isOnline: Flow<Boolean> = MutableStateFlow(online)
}

private class TestViewModelOwner : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
}

internal class MyPlantsAppHarness(
    private val composeTestRule: AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>,
) {
    val accountA = "a-${System.nanoTime()}"
    val accountB = "b-${System.nanoTime()}"
    val authenticator = ScriptedAuthenticator()
    lateinit var tokenStore: TokenStore
    lateinit var navController: NavHostController
    private val koin = GlobalContext.get()
    private val realRepository: PlantRepository = koin.get()
    val plants = ProbedPlants(realRepository)
    private val restoration = StateRestorationTester(composeTestRule)
    private var owner = TestViewModelOwner()

    init {
        val session = AppInMemoryTokenStore(tokensFor(accountA))
        tokenStore = session
        loadKoinModules(
            module {
                single<Authenticator> {
                    object : Authenticator by authenticator {
                        override suspend fun refresh(refreshToken: String): AuthTokens = tokensFor(accountA)
                    }
                }
                single<TokenStore> { session }
                single<PlantRepository> { plants }
                single<ScanClock> { SystemScanClock }
            },
        )
    }

    fun restoreRealStorage() {
        loadKoinModules(module { single<PlantRepository> { realRepository } })
    }

    fun savePlant(
        nickname: String,
        photo: ByteArray? = null,
    ) = runBlocking {
        val started = System.currentTimeMillis()
        while (System.currentTimeMillis() == started) Thread.sleep(1)
        val plant =
            NewPlant(
                speciesId = "monstera-deliciosa",
                commonName = "Monstera",
                latinName = "Monstera deliciosa",
                basicCareOnly = false,
                nickname = nickname,
                photo = photo,
            )
        val result = withTimeout(TIMEOUT_MILLIS) { koin.get<SavePlantUseCase>()(plant).first() }
        check(result.isRight()) { "Save failed: $result" }
    }

    fun launch(
        online: Boolean = true,
        widthDp: Int? = null,
        heightDp: Int = 640,
        fontScale: Float = 1f,
    ) {
        val connectivity = FixedConnectivity(online)
        restoration.setContent {
            val context = LocalContext.current
            val deniedCamera = remember(context) { CameraPermissionContext(context, cameraGranted = false) }
            navController = rememberNavController()
            val appState = rememberPliuskisAppState(connectivity, navHostController = navController)
            val density = LocalDensity.current
            val shownDensity =
                if (widthDp == null) {
                    density
                } else {
                    val metrics = context.resources.displayMetrics
                    val fitting =
                        minOf(
                            density.density,
                            metrics.widthPixels / widthDp.toFloat(),
                            metrics.heightPixels / heightDp.toFloat(),
                        )
                    Density(fitting, fontScale)
                }
            CompositionLocalProvider(
                LocalContext provides deniedCamera,
                LocalDensity provides shownDensity,
                LocalViewModelStoreOwner provides owner,
            ) {
                PliuskisTheme(darkTheme = false) {
                    Box(
                        modifier =
                            if (widthDp == null) {
                                Modifier
                            } else {
                                Modifier.requiredSize(widthDp.dp, heightDp.dp)
                            },
                    ) {
                        PliuskisApp(connectivityMonitor = connectivity, appState = appState)
                    }
                }
            }
        }
    }

    fun recreateProcess(whileGone: () -> Unit = {}) {
        composeTestRule.runOnIdle {
            owner.viewModelStore.clear()
            owner = TestViewModelOwner()
        }
        whileGone()
        restoration.emulateSavedInstanceStateRestore()
    }

    fun waitForText(text: String) =
        composeTestRule.waitUntil(TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }

    fun waitForDescription(description: String) =
        composeTestRule.waitUntil(TIMEOUT_MILLIS) {
            composeTestRule.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty()
        }

    fun waitForListsRead(atLeast: Int = 1) =
        composeTestRule.waitUntil(TIMEOUT_MILLIS) { plants.listsRead.get() >= atLeast }

    fun routes(): List<String> =
        composeTestRule.runOnUiThread {
            navController.currentBackStack.value.mapNotNull { it.destination.route }
        }
}
