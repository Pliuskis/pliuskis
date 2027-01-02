package lt.setkus.pliuskis.core.di

import lt.setkus.pliuskis.core.auth.DeleteAccountUseCase
import lt.setkus.pliuskis.core.auth.ObserveSessionUseCase
import lt.setkus.pliuskis.core.auth.RestoreSessionUseCase
import lt.setkus.pliuskis.core.auth.SignInUseCase
import lt.setkus.pliuskis.core.auth.SignOutUseCase
import lt.setkus.pliuskis.core.carecard.OpenCareCardUseCase
import lt.setkus.pliuskis.core.command.water.ExecuteWaterCommandUseCase
import lt.setkus.pliuskis.core.connect.ConnectUseCase
import lt.setkus.pliuskis.core.connect.ObserveReconnectsUseCase
import lt.setkus.pliuskis.core.devicelist.ObserveDevicesUseCase
import lt.setkus.pliuskis.core.plants.ObservePlantsUseCase
import lt.setkus.pliuskis.core.plants.PlantRepository
import lt.setkus.pliuskis.core.plants.ReadPlantPhotoUseCase
import lt.setkus.pliuskis.core.plants.SavePlantUseCase
import lt.setkus.pliuskis.core.plants.SetPlantPlaceUseCase
import lt.setkus.pliuskis.core.plantsearch.SearchPlantsByNameUseCase
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.systemstate.GetSystemStatusUseUseCase
import lt.setkus.pliuskis.core.systemstate.RequestSystemStateUseCase
import lt.setkus.pliuskis.core.wrongplant.SendWrongPlantReportUseCase
import org.koin.dsl.module

val coreModule =
    module {
        factory { RequestSystemStateUseCase(get()) }
        factory { ConnectUseCase(get()) }
        factory { ObserveReconnectsUseCase(get()) }
        factory { ObserveDevicesUseCase(get()) }
        factory { GetSystemStatusUseUseCase(get()) }
        factory { ExecuteWaterCommandUseCase(get()) }

        factory { RestoreSessionUseCase(get(), get()) }
        factory { ObserveSessionUseCase(get()) }
        factory { SignInUseCase(get(), get()) }
        factory { SignOutUseCase(get(), get(), get()) }
        factory {
            DeleteAccountUseCase(get(), get(), get(), get(), get<PlantRepository>(), get(), keptScans = get())
        }

        factory { SavePlantUseCase(get(), get(), get()) }
        factory { SetPlantPlaceUseCase(get(), get(), get()) }
        factory { ObservePlantsUseCase(get(), get()) }
        factory { ReadPlantPhotoUseCase(get(), get()) }

        factory { IdentifyPlantUseCase(get()) }
        factory { SearchPlantsByNameUseCase(get()) }
        factory { SendWrongPlantReportUseCase(get()) }
        factory { OpenCareCardUseCase(get(), get()) }
    }
