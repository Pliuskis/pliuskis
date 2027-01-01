@file:Suppress("TooManyFunctions")

package lt.setkus.pliuskis.shared

import kotlinx.coroutines.flow.first
import lt.setkus.pliuskis.core.carecard.CareCardAnswerSender
import lt.setkus.pliuskis.core.carecard.OpenCareCardUseCase
import lt.setkus.pliuskis.core.connect.ConnectUseCase
import lt.setkus.pliuskis.core.di.coreModule
import lt.setkus.pliuskis.core.plants.ObservePlantsUseCase
import lt.setkus.pliuskis.core.plants.ReadPlantPhotoUseCase
import lt.setkus.pliuskis.core.plants.SavePlantUseCase
import lt.setkus.pliuskis.core.plants.SetPlantPlaceUseCase
import lt.setkus.pliuskis.core.plantsearch.SearchPlantsByNameUseCase
import lt.setkus.pliuskis.core.presentation.carecard.CareCardViewModel
import lt.setkus.pliuskis.core.presentation.carecard.newCareCardViewModel
import lt.setkus.pliuskis.core.presentation.control.ControlViewModel
import lt.setkus.pliuskis.core.presentation.control.DeviceStatusMapper
import lt.setkus.pliuskis.core.presentation.control.newControlViewModel
import lt.setkus.pliuskis.core.presentation.devices.DevicesViewModel
import lt.setkus.pliuskis.core.presentation.devices.fromDomainModel
import lt.setkus.pliuskis.core.presentation.plants.MyPlantsViewModel
import lt.setkus.pliuskis.core.presentation.plants.PlantPlaceViewModel
import lt.setkus.pliuskis.core.presentation.plants.SavePlantViewModel
import lt.setkus.pliuskis.core.presentation.plants.newMyPlantsViewModel
import lt.setkus.pliuskis.core.presentation.plants.newPlantPlaceViewModel
import lt.setkus.pliuskis.core.presentation.plants.newSavePlantViewModel
import lt.setkus.pliuskis.core.presentation.plantsearch.PlantSearchViewModel
import lt.setkus.pliuskis.core.presentation.plantsearch.newPlantSearchViewModel
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.core.presentation.scan.ScanViewModel
import lt.setkus.pliuskis.core.presentation.scan.newScanViewModel
import lt.setkus.pliuskis.core.presentation.session.SessionViewModel
import lt.setkus.pliuskis.core.presentation.session.newSessionViewModel
import lt.setkus.pliuskis.core.presentation.signin.SignInViewModel
import lt.setkus.pliuskis.core.presentation.signin.newSignInViewModel
import lt.setkus.pliuskis.data.aws.AwsIotCredentialsCache
import lt.setkus.pliuskis.data.aws.AwsIotSettings
import lt.setkus.pliuskis.data.aws.SecurityTokenPlacement
import lt.setkus.pliuskis.data.aws.StaleAwsCredentialsException
import lt.setkus.pliuskis.data.di.dataModule
import lt.setkus.pliuskis.data.di.iosDataModule
import lt.setkus.pliuskis.data.mqttclient.MqttSettings
import lt.setkus.pliuskis.data.mqttclient.MqttTransport
import org.koin.core.context.startKoin
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module
import org.koin.mp.KoinPlatform
import kotlin.coroutines.cancellation.CancellationException

internal val sharedViewModelModule =
    module {
        factory {
            DevicesViewModel(
                connect = get(),
                observeDevices = get(),
                mapper = ::fromDomainModel,
            )
        }
        factory { params ->
            val connectUseCase: ConnectUseCase = get()
            newControlViewModel(
                deviceId = params.get(),
                connect = { connectUseCase(Unit).first() },
                systemStatusUseCase = get(),
                getSystemStatusUseUseCase = get(),
                executeCommandUseCase = get(),
                observeReconnects = get(),
                mapper = DeviceStatusMapper(),
            )
        }
        factory { NetworkStatusViewModel(connectivity = get()) }
        factory { newSignInViewModel(signIn = get()) }
        factory {
            newSessionViewModel(
                restoreSession = get(),
                observeSession = get(),
                signOut = get(),
                deleteAccount = get(),
            )
        }
        factory {
            newScanViewModel(
                identifyPlant = get(),
                scanAttempts = get(),
                keptScans = get(),
                connectivity = get(),
                clock = get(),
                sendWrongPlantReport = get(),
                analytics = get(),
            )
        }
        factory { newPlantSearchViewModel(search = get<SearchPlantsByNameUseCase>()) }
        factory { params ->
            newCareCardViewModel(
                target = params.get(),
                openCareCard = get<OpenCareCardUseCase>(),
                connectivity = get(),
                answers = get(),
                sender = get(),
            )
        }
        factory { params ->
            newSavePlantViewModel(
                target = params.get(),
                photo = params.getOrNull<ByteArray>(),
                savePlant = get<SavePlantUseCase>(),
                observePlants = get<ObservePlantsUseCase>(),
            )
        }
        factory { params ->
            newPlantPlaceViewModel(
                plantId = params.get(),
                setPlantPlace = get<SetPlantPlaceUseCase>(),
                observePlants = get<ObservePlantsUseCase>(),
            )
        }
        factory {
            newMyPlantsViewModel(
                observePlants = get<ObservePlantsUseCase>(),
                readPlantPhoto = get<ReadPlantPhotoUseCase>(),
            )
        }
    }

fun initShared(
    settings: MqttSettings,
    transport: MqttTransport,
) {
    startShared(settings, transport, awsIot = null)
}

fun initSharedOverAwsIot(
    settings: MqttSettings,
    transport: MqttTransport,
    tokenPlacement: SecurityTokenPlacement,
) {
    startShared(settings, transport, awsIotSettingsFromInfoPlist(tokenPlacement))
}

@Throws(StaleAwsCredentialsException::class, CancellationException::class)
fun signedAwsIotWebSocketUrl(): String {
    val credentials = KoinPlatform.getKoinOrNull()?.getOrNull<AwsIotCredentialsCache>()
    return credentials?.signedUrlNow() ?: throw StaleAwsCredentialsException()
}

private fun startShared(
    settings: MqttSettings,
    transport: MqttTransport,
    awsIot: AwsIotSettings?,
) {
    if (KoinPlatform.getKoinOrNull() == null) {
        startKoin {
            modules(
                module {
                    single { settings }
                    single { signInSettingsFromInfoPlist() }
                    single { appleRevokeSettingsFromInfoPlist() }
                    single { scanApiSettingsFromInfoPlist() }
                },
                dataModule,
                iosDataModule(transport, awsIot = awsIot, analyticsTransport = registeredAnalyticsTransport),
                coreModule,
                sharedViewModelModule,
                networkStatusLogModule,
                sharedCameraModule,
                sharedKeptScanModule,
            )
        }
    }
}

fun createDevicesViewModel(): DevicesViewModel = KoinPlatform.getKoin().get()

fun createControlViewModel(deviceId: String): ControlViewModel = KoinPlatform.getKoin().get { parametersOf(deviceId) }

fun createNetworkStatusViewModel(): NetworkStatusViewModel = KoinPlatform.getKoin().get()

fun createSignInViewModel(): SignInViewModel = KoinPlatform.getKoin().get()

fun createSessionViewModel(): SessionViewModel = KoinPlatform.getKoin().get()

fun createScanViewModel(): ScanViewModel = KoinPlatform.getKoin().get()

fun createPlantSearchViewModel(): PlantSearchViewModel = KoinPlatform.getKoin().get()

fun createCareCardViewModel(target: CareCardTarget): CareCardViewModel =
    KoinPlatform.getKoin().get {
        parametersOf(target)
    }

fun createSavePlantViewModel(
    target: CareCardTarget,
    photo: ByteArray?,
): SavePlantViewModel = KoinPlatform.getKoin().get { parametersOf(target, photo) }

fun createPlantPlaceViewModel(plantId: String): PlantPlaceViewModel =
    KoinPlatform.getKoin().get { parametersOf(plantId) }

fun createMyPlantsViewModel(): MyPlantsViewModel = KoinPlatform.getKoin().get()

fun startCareCardAnswerSending() {
    KoinPlatform.getKoin().get<CareCardAnswerSender>().start()
}
