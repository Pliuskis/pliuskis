package lt.setkus.pliuskis.feature.scan

import lt.setkus.pliuskis.core.presentation.scan.newScanViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val scanModule = module {
    viewModel {
        newScanViewModel(
            identifyPlant = get(),
            scanAttempts = get(),
            keptScans = get(),
            connectivity = get(),
            clock = get(),
        )
    }
}
