@file:OptIn(ExperimentalForeignApi::class)

package lt.setkus.pliuskis.shared.plants

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.cinterop.BooleanVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.DeleteAccountUseCase
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.core.plants.NewPlant
import lt.setkus.pliuskis.core.plants.ObservePlantsUseCase
import lt.setkus.pliuskis.core.plants.PlantPlace
import lt.setkus.pliuskis.core.plants.ReadPlantPhotoUseCase
import lt.setkus.pliuskis.core.plants.SavePlantUseCase
import lt.setkus.pliuskis.core.plants.WindowDirection
import lt.setkus.pliuskis.core.presentation.plants.MyPlantsState
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.data.mqttclient.MqttSettings
import lt.setkus.pliuskis.data.mqttclient.MqttTransport
import lt.setkus.pliuskis.data.mqttclient.MqttTransportListener
import lt.setkus.pliuskis.data.mqttclient.TlsMode
import lt.setkus.pliuskis.data.scan.applicationSupportPath
import lt.setkus.pliuskis.shared.createMyPlantsViewModel
import lt.setkus.pliuskis.shared.createPlantPlaceViewModel
import lt.setkus.pliuskis.shared.createSavePlantViewModel
import lt.setkus.pliuskis.shared.initShared
import org.koin.core.context.loadKoinModules
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.koin.mp.KoinPlatform
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSHomeDirectory
import platform.Foundation.NSNumber
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUUID
import platform.Foundation.dataWithContentsOfFile
import platform.posix.memcpy
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

private val plantSettings = MqttSettings("story1plants", "localhost", 1883, TlsMode.NONE)

private class NoPlantBrokerTransport : MqttTransport {
    override var listener: MqttTransportListener? = null

    override fun connect(
        host: String,
        port: Int,
        clientId: String,
    ) {
        listener?.onDisconnected()
    }

    override fun disconnect() = Unit

    override fun subscribe(topicFilter: String) = Unit

    override fun unsubscribe(topicFilter: String) = Unit

    override fun publish(
        topic: String,
        payload: NSData,
    ): Int = -1
}

private class PlantSession(
    sub: String,
) : TokenStore {
    private val tokens = MutableStateFlow<AuthTokens?>(tokensFor(sub))

    override fun observe(): Flow<AuthTokens?> = tokens

    override suspend fun save(tokens: AuthTokens) {
        this.tokens.value = tokens
    }

    override suspend fun clear() {
        tokens.value = null
    }
}

@OptIn(ExperimentalEncodingApi::class)
private fun tokensFor(sub: String): AuthTokens {
    val encoder = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)
    val idToken =
        listOf("""{"alg":"none"}""", """{"sub":"$sub"}""")
            .joinToString(".") { encoder.encode(it.encodeToByteArray()) } + ".sig"
    return AuthTokens(idToken = idToken, accessToken = "test-access-token", refreshToken = "test-refresh-token")
}

private fun bytesOf(path: String): ByteArray? =
    memScoped {
        val directory = alloc<BooleanVar>()
        val isFile = NSFileManager.defaultManager.fileExistsAtPath(path, directory.ptr) && !directory.value
        val data = if (isFile) NSData.dataWithContentsOfFile(path) else null
        data?.let {
            val bytes = ByteArray(it.length.toInt())
            if (bytes.isNotEmpty()) bytes.usePinned { pinned -> memcpy(pinned.addressOf(0), it.bytes, it.length) }
            bytes
        }
    }

private fun ByteArray.containsBytes(part: ByteArray): Boolean =
    (0..size - part.size).any { start -> part.indices.all { this[start + it] == part[it] } }

private fun filesContaining(
    roots: List<String>,
    part: ByteArray,
): List<String> =
    roots.flatMap { root ->
        NSFileManager.defaultManager
            .subpathsAtPath(root)
            .orEmpty()
            .filterIsInstance<String>()
            .map { "${root.trimEnd('/')}/$it" }
            .filter { bytesOf(it)?.containsBytes(part) == true }
    }

private fun isExcludedFromBackup(path: String): Boolean =
    memScoped {
        val value = alloc<ObjCObjectVar<Any?>>()
        NSURL.fileURLWithPath(path).getResourceValue(value.ptr, forKey = NSURLIsExcludedFromBackupKey, error = null)
        (value.value as? NSNumber)?.boolValue == true
    }

private fun isInExcludedFolderOfApplicationSupport(path: String): Boolean {
    val support = applicationSupportPath()
    val folders =
        generateSequence(path.substringBeforeLast('/')) { it.substringBeforeLast('/') }
            .takeWhile { it.length > support.length }
    return path.startsWith("$support/") && folders.any(::isExcludedFromBackup)
}

private fun writableRoots(): List<String> =
    listOf(applicationSupportPath(), "${NSHomeDirectory()}/Documents", NSTemporaryDirectory())

@OptIn(ExperimentalCoroutinesApi::class)
class Story1PlantSharedGraphTest :
    FunSpec({
        test("testStory1_theSharedGraphStoresPlantsInABackupExcludedApplicationSupportFolder") {
            val marker = "Probe-${NSUUID().UUIDString}".take(40)
            val photo = byteArrayOf(0xFF.toByte(), 0xD8.toByte()) + marker.reversed().encodeToByteArray()
            try {
                initShared(plantSettings, NoPlantBrokerTransport())
                val session = PlantSession(marker)
                loadKoinModules(module { single<TokenStore> { session } })
                val koin = KoinPlatform.getKoin()
                runTest {
                    val plant =
                        NewPlant(
                            speciesId = "monstera-deliciosa",
                            commonName = "Monstera",
                            latinName = "Monstera deliciosa",
                            basicCareOnly = false,
                            nickname = marker,
                            room = null,
                            photo = photo,
                        )

                    koin.get<SavePlantUseCase>()(plant).first().isRight() shouldBe true

                    val observed =
                        koin
                            .get<ObservePlantsUseCase>()(Unit)
                            .first()
                            .getOrNull()
                            .shouldNotBeNull()
                    observed.map { it.nickname } shouldBe listOf(marker)
                    val read = koin.get<ReadPlantPhotoUseCase>()(observed.single().id).first()
                    read.getOrNull()?.toList() shouldBe photo.toList()
                    koin.get<DeleteAccountUseCase>().shouldNotBeNull()
                    val photoFiles = filesContaining(writableRoots(), photo)
                    val textFiles = filesContaining(writableRoots(), marker.encodeToByteArray())
                    photoFiles.shouldNotBeEmpty()
                    textFiles.shouldNotBeEmpty()
                    (photoFiles + textFiles).filterNot(::isInExcludedFolderOfApplicationSupport).shouldBeEmpty()
                }
            } finally {
                stopKoin()
            }
        }

        test("testPlius106_aPlantSavedThroughTheSwiftFactoriesIsListedWithItsPhoto") {
            val marker = "Probe-${NSUUID().UUIDString}".take(40)
            val photo = marker.encodeToByteArray()
            val target = CareCardTarget("monstera-deliciosa", "Monstera", "Monstera deliciosa", basicCareOnly = false)
            Dispatchers.setMain(Dispatchers.Default)
            try {
                initShared(plantSettings, NoPlantBrokerTransport())
                val session = PlantSession(marker)
                loadKoinModules(module { single<TokenStore> { session } })
                runTest {
                    val myPlants = createMyPlantsViewModel()
                    val save = createSavePlantViewModel(target, photo)
                    save.setNickname(marker)

                    save.save()

                    save.state.first { it.savedName != null }.savedName shouldBe marker
                    val listed =
                        myPlants.state.first { it is MyPlantsState.Content && it.plants.isNotEmpty() }
                    val plant = (listed as MyPlantsState.Content).plants.single()
                    plant.name shouldBe marker
                    plant.secondLine shouldBe "Monstera"
                    myPlants.photo(plant.id)?.toList() shouldBe photo.toList()

                    val place = createPlantPlaceViewModel(checkNotNull(save.state.value.savedPlantId))
                    place.chooseWindow(WindowDirection.EAST)
                    place.next()
                    repeat(3) { place.skip() }
                    place.state.first { it.finished }
                    val observe = KoinPlatform.getKoin().get<ObservePlantsUseCase>()
                    val placed = observe(Unit).first().getOrNull().orEmpty()
                    placed.single().place shouldBe PlantPlace(window = WindowDirection.EAST)
                    createSavePlantViewModel(target, null).photo shouldBe null

                    session.clear()
                    myPlants.state.first { it is MyPlantsState.Content && it.plants.isEmpty() }
                }
            } finally {
                stopKoin()
                Dispatchers.resetMain()
            }
        }
    })
