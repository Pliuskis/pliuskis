package lt.setkus.pliuskis.feature.plants

import lt.setkus.pliuskis.core.plants.ObservePlantsUseCase
import lt.setkus.pliuskis.core.plants.ReadPlantPhotoUseCase
import lt.setkus.pliuskis.core.presentation.plants.newMyPlantsViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val plantsModule =
    module {
        viewModel {
            newMyPlantsViewModel(
                observePlants = get<ObservePlantsUseCase>(),
                readPlantPhoto = get<ReadPlantPhotoUseCase>(),
            )
        }
    }
