package lt.setkus.pliuskis.shared

import app.cash.turbine.test
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import lt.setkus.pliuskis.core.auth.AuthTokens
import lt.setkus.pliuskis.core.auth.TokenStore
import lt.setkus.pliuskis.data.mqttclient.MqttSettings
import lt.setkus.pliuskis.data.mqttclient.MqttTransport
import lt.setkus.pliuskis.data.mqttclient.MqttTransportListener
import lt.setkus.pliuskis.data.mqttclient.TlsMode
import org.koin.core.context.stopKoin
import org.koin.mp.KoinPlatform
import platform.Foundation.NSData
import platform.Foundation.NSUserDefaults

private val photoTrainingSettings = MqttSettings("story2phototraining", "localhost", 1883, TlsMode.NONE)

private class PhotoTrainingNoBrokerTransport : MqttTransport {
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

class Story2PhotoTrainingSharedApiTest :
    FunSpec({
        test("testStory2_swiftSetsReadsAndObservesTheChoiceAndItIsOffAfterTheSessionIsRemoved") {
            runTest {
                try {
                    initShared(photoTrainingSettings, PhotoTrainingNoBrokerTransport())
                    val tokenStore = KoinPlatform.getKoin().get<TokenStore>()
                    runCatching {
                        tokenStore.save(AuthTokens(idToken = "id", accessToken = "access", refreshToken = "refresh"))
                    }
                    val setting = createPhotoTrainingChoice()
                    setting.set(false)

                    setting.allowed.test {
                        awaitItem() shouldBe false
                        setting.set(true)
                        awaitItem() shouldBe true
                        setting.allowed.value shouldBe true

                        runCatching { tokenStore.clear() }

                        awaitItem() shouldBe false
                        cancelAndIgnoreRemainingEvents()
                    }
                    setting.allowed.value shouldBe false
                } finally {
                    stopKoin()
                }
            }
        }

        test("testStory2_aFreshInstallReadsFalseThroughTheSwiftApi") {
            runTest {
                try {
                    initShared(photoTrainingSettings, PhotoTrainingNoBrokerTransport())
                    val setting = createPhotoTrainingChoice()
                    setting.set(false)

                    NSUserDefaults.standardUserDefaults.synchronize()

                    createPhotoTrainingChoice().allowed.value shouldBe false
                } finally {
                    stopKoin()
                }
            }
        }
    })
