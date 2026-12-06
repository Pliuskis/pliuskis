package lt.setkus.pliuskis.core.presentation.camera

internal const val PHOTO_CAPACITY = 3

enum class GuideMode {
    WHOLE_PLANT,
    LEAF,
}

enum class FlashMode {
    OFF,
    ON,
}

data class CameraUiState(
    val guide: GuideMode = GuideMode.WHOLE_PLANT,
    val photos: List<ByteArray> = emptyList(),
    val flash: FlashMode = FlashMode.OFF,
    val tipsVisible: Boolean = false,
) {
    val capacity: Int
        get() = PHOTO_CAPACITY

    val canAddPhoto: Boolean
        get() = photos.size < capacity

    val canIdentify: Boolean
        get() = photos.isNotEmpty()
}
