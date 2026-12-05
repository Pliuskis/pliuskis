package lt.setkus.pliuskis.feature.scan

class ScanScreenActions(
    val onRetake: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onChoose: (speciesId: String) -> Unit = {},
    val onNotMyPlant: () -> Unit = {},
    val onSearchByName: () -> Unit = {},
)
