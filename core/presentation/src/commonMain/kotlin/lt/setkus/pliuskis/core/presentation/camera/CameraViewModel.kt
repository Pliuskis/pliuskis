package lt.setkus.pliuskis.core.presentation.camera

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

class CameraViewModel(
    private val scanAttempts: ScanAttempts,
    startingPhoto: ByteArray? = null,
) : ViewModel() {
    private val contents =
        MutableStateFlow(
            CameraContents(
                photos = listOfNotNull(startingPhoto),
                photoClears = scanAttempts.state.value.photoClears,
            ),
        )

    val state: StateFlow<CameraUiState> =
        combine(contents, scanAttempts.state, ::uiState)
            .stateIn(viewModelScope, SharingStarted.Eagerly, uiState(contents.value, scanAttempts.state.value))

    fun selectGuide(mode: GuideMode) {
        edit { it.copy(guide = mode) }
    }

    fun toggleFlash() {
        edit { it.copy(flash = if (it.flash == FlashMode.OFF) FlashMode.ON else FlashMode.OFF) }
    }

    fun addPhoto(photo: ByteArray) {
        edit { if (it.photos.size < PHOTO_CAPACITY) it.copy(photos = it.photos + listOf(photo)) else it }
    }

    fun removePhoto(position: Int) {
        edit { current ->
            if (position in 1..current.photos.size) {
                current.copy(photos = current.photos.filterIndexed { index, _ -> index != position - 1 })
            } else {
                current
            }
        }
    }

    fun identify(onIdentify: (List<ByteArray>) -> Unit) {
        val photos = contents.value.syncedWith(scanAttempts.state.value).photos
        if (photos.isNotEmpty()) {
            onIdentify(photos.toList())
        }
    }

    fun dismissTips() {
        scanAttempts.dismissTips()
    }

    private fun edit(transform: (CameraContents) -> CameraContents) {
        contents.update { transform(it.syncedWith(scanAttempts.state.value)) }
    }

    private fun uiState(
        contents: CameraContents,
        attempts: ScanAttemptsState,
    ): CameraUiState {
        val current = contents.syncedWith(attempts)
        return CameraUiState(
            guide = current.guide,
            photos = current.photos,
            flash = current.flash,
            tipsVisible = attempts.tipsWaiting,
        )
    }
}

private data class CameraContents(
    val guide: GuideMode = GuideMode.WHOLE_PLANT,
    val photos: List<ByteArray> = emptyList(),
    val flash: FlashMode = FlashMode.OFF,
    val photoClears: Int,
) {
    fun syncedWith(attempts: ScanAttemptsState): CameraContents =
        if (photoClears == attempts.photoClears) {
            this
        } else {
            copy(photos = emptyList(), photoClears = attempts.photoClears)
        }
}
