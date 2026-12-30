package lt.setkus.pliuskis.feature.scan

import lt.setkus.pliuskis.core.carecard.OpenCareCardUseCase
import lt.setkus.pliuskis.core.plantsearch.SearchPlantsByNameUseCase
import lt.setkus.pliuskis.core.presentation.carecard.newCareCardViewModel
import lt.setkus.pliuskis.core.presentation.plantsearch.newPlantSearchViewModel
import lt.setkus.pliuskis.core.presentation.scan.newScanViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val scanModule =
    module {
        viewModel {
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
        viewModel { newPlantSearchViewModel(search = get<SearchPlantsByNameUseCase>()) }
        viewModel { params ->
            newCareCardViewModel(
                target = params.get(),
                openCareCard = get<OpenCareCardUseCase>(),
                connectivity = get(),
                answers = get(),
                sender = get(),
            )
        }
    }
