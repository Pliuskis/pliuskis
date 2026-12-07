package lt.setkus.pliuskis.feature.scan

@Suppress("LongParameterList")
class ScanScreenActions(
    val onRetake: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onChoose: (speciesId: String) -> Unit = {},
    val onNotMyPlant: () -> Unit = {},
    val onSearchByName: () -> Unit = {},
    val onCancel: () -> Unit = {},
    val onTryAgain: () -> Unit = {},
    val onBackToHome: () -> Unit = {},
)
