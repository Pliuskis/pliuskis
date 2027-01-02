package lt.setkus.pliuskis.core.presentation.plants

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.plants.NewPlant
import lt.setkus.pliuskis.core.plants.ObservePlantsUseCase
import lt.setkus.pliuskis.core.plants.Plant
import lt.setkus.pliuskis.core.plants.PlantPlace
import lt.setkus.pliuskis.core.plants.PlantRepository
import lt.setkus.pliuskis.core.plants.ReadPlantPhotoUseCase
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

internal const val ACCOUNT_A = "account-a"
internal const val ACCOUNT_B = "account-b"

@OptIn(ExperimentalEncodingApi::class)
internal fun tokensOf(sub: String): AuthTokens {
    val encoder = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)
    val idToken =
        listOf("""{"alg":"none"}""", """{"sub":"$sub"}""")
            .joinToString(".") { encoder.encode(it.encodeToByteArray()) } + ".sig"
    return AuthTokens(idToken = idToken, accessToken = "test-access-token", refreshToken = "test-refresh-token")
}

internal fun plant(
    id: String,
    commonName: String? = "Monstera",
    latinName: String = "Monstera deliciosa",
    nickname: String? = null,
): Plant =
    Plant(
        id = id,
        speciesId = "species-$id",
        commonName = commonName,
        latinName = latinName,
        basicCareOnly = false,
        nickname = nickname,
        room = null,
        createdAtMillis = 1L,
        updatedAtMillis = 1L,
    )

internal class SessionTokens(
    sub: String,
) : TokenStore {
    private val tokens = MutableStateFlow<AuthTokens?>(tokensOf(sub))

    override fun observe(): Flow<AuthTokens?> = tokens

    override suspend fun save(tokens: AuthTokens) {
        this.tokens.value = tokens
    }

    override suspend fun clear() {
        tokens.value = null
    }
}

internal class ScriptedPlants : PlantRepository {
    private val accounts = mutableMapOf<String, MutableStateFlow<List<Plant>>>()
    private val gates = mutableMapOf<String, CompletableDeferred<Unit>>()
    val photos = mutableMapOf<String, ByteArray>()
    var failingReads = false
    var failingWrites = false

    fun put(
        account: String,
        vararg plants: Plant,
    ) {
        of(account).value = plants.toList()
    }

    fun holdReads(account: String) {
        gates[account] = CompletableDeferred()
    }

    fun release(account: String) {
        checkNotNull(gates[account]).complete(Unit)
    }

    override fun observe(accountId: String): Flow<List<Plant>> =
        flow {
            gates[accountId]?.await()
            check(!failingReads) { "disk-read-exploded" }
            of(accountId).collect { emit(it) }
        }

    override suspend fun photo(
        accountId: String,
        plantId: String,
    ): ByteArray? {
        check(!failingReads) { "disk-read-exploded" }
        return photos["$accountId/$plantId"]
    }

    override suspend fun add(
        accountId: String,
        plant: NewPlant,
        savedAtMillis: Long,
    ): Plant = error("My plants saves nothing")

    override suspend fun setPlace(
        accountId: String,
        plantId: String,
        place: PlantPlace,
        changedAtMillis: Long,
    ): Plant {
        check(!failingWrites) { "disk-full" }
        val changed =
            of(
                accountId,
            ).value.first { it.id == plantId }.copy(place = place, updatedAtMillis = changedAtMillis)
        of(accountId).update { plants -> plants.map { if (it.id == plantId) changed else it } }
        return changed
    }

    override suspend fun deleteAll(accountId: String) = error("My plants deletes nothing")

    private fun of(account: String) = accounts.getOrPut(account) { MutableStateFlow(emptyList()) }
}

internal class MyPlantsHarness(
    private val scope: TestScope,
) {
    val plants = ScriptedPlants()
    val session = SessionTokens(ACCOUNT_A)
    val states = mutableListOf<MyPlantsState>()
    private val store = ViewModelStore()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun open(): MyPlantsViewModel {
        val viewModel =
            ViewModelProvider.create(
                store,
                viewModelFactory {
                    addInitializer(MyPlantsViewModel::class) {
                        MyPlantsViewModel(
                            ObservePlantsUseCase(plants, session),
                            ReadPlantPhotoUseCase(plants, session),
                        )
                    }
                },
            )[MyPlantsViewModel::class]
        scope.backgroundScope.launch(UnconfinedTestDispatcher(scope.testScheduler)) { viewModel.state.toList(states) }
        settle()
        return viewModel
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun settle() = scope.testScheduler.runCurrent()

    suspend fun signOut() {
        session.clear()
        settle()
    }

    suspend fun signIn(sub: String) {
        session.save(tokensOf(sub))
        settle()
    }

    fun close() = store.clear()
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun runMyPlantsTest(block: suspend (MyPlantsHarness) -> Unit) =
    runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val harness = MyPlantsHarness(this)
        try {
            block(harness)
        } finally {
            harness.close()
            Dispatchers.resetMain()
        }
    }
