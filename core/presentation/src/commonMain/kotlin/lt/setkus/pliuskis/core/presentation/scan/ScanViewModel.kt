package lt.setkus.pliuskis.core.presentation.scan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import lt.setkus.pliuskis.core.scan.IdentificationUnavailableException
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.PhotoTooLargeException
import lt.setkus.pliuskis.core.scan.ScanCandidate
import lt.setkus.pliuskis.core.scan.ScanNetworkException
import lt.setkus.pliuskis.core.scan.ScanRequest
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.scan.UnsupportedPhotoException
import kotlin.experimental.ExperimentalObjCRefinement
import kotlin.native.HiddenFromObjC

private const val MAX_PHOTOS = 3
private const val MAX_OPTIONS = 3

class ScanViewModel internal constructor(
    identifyPlant: IdentifyPlantUseCase,
) : ViewModel() {
    private val identifyPlantUseCase = identifyPlant

    private val _state = MutableStateFlow<ScanState>(ScanState.Capturing)

    val state: StateFlow<ScanState> = _state.asStateFlow()

    private var scanJob: Job? = null

    fun scan(photos: List<ByteArray>) {
        if (photos.size in 1..MAX_PHOTOS && !isScanning()) start(photos.toList())
    }

    fun retry() {
        val photos = when (val current = _state.value) {
            is ScanState.QueuedOffline -> current.photos
            is ScanState.Error -> current.photos.takeIf { current.reason == ScanError.FAILED }
            else -> null
        }
        photos?.let(::start)
    }

    fun retake() {
        scanJob?.cancel()
        scanJob = null
        _state.value = ScanState.Capturing
    }

    fun confirm(): CareCardTarget? = (_state.value as? ScanState.Identified)?.let { identified ->
        identified.candidate.toCareCardTarget(basicCareOnly = identified.gardenPlant)
    }

    fun choose(speciesId: String): CareCardTarget? = (_state.value as? ScanState.LowConfidence)
        ?.options
        ?.firstOrNull { it.candidate.speciesId == speciesId }
        ?.candidate
        ?.toCareCardTarget(basicCareOnly = false)

    private fun isScanning(): Boolean = _state.value.let { it is ScanState.Uploading || it is ScanState.Analysing }

    private fun start(photos: List<ByteArray>) {
        val uploading = ScanState.Uploading(photos)
        _state.value = uploading
        val request = ScanRequest(
            photos = photos,
            onPhotosSent = { _state.compareAndSet(uploading, ScanState.Analysing(photos)) },
        )
        scanJob = viewModelScope.launch {
            val result = identifyPlantUseCase(request).first()
            _state.value = result.fold(
                ifLeft = { failure -> failureState(photos, failure) },
                ifRight = { answer -> resultState(photos, answer) },
            )
        }
    }
}

@OptIn(ExperimentalObjCRefinement::class)
@HiddenFromObjC
fun newScanViewModel(identifyPlant: IdentifyPlantUseCase): ScanViewModel = ScanViewModel(identifyPlant)

private fun resultState(photos: List<ByteArray>, result: ScanResult): ScanState {
    val first = (result as? ScanResult.Identified)?.candidates?.firstOrNull()
    val candidates = (result as? ScanResult.Identified)?.candidates.orEmpty()
    return when {
        first == null -> ScanState.NoPlantFound(photos, photos.first())
        ConfidenceBand.of(first.score) == ConfidenceBand.VERY_LIKELY -> ScanState.Identified(
            photos = photos,
            userPhoto = photos.first(),
            candidate = first,
            band = ConfidenceBand.VERY_LIKELY,
            gardenPlant = first.gardenPlant,
        )
        else -> ScanState.LowConfidence(
            photos = photos,
            userPhoto = photos.first(),
            options = candidates.take(MAX_OPTIONS).map { ScanOption(it, ConfidenceBand.of(it.score)) },
        )
    }
}

private fun failureState(photos: List<ByteArray>, failure: Throwable): ScanState = when (failure) {
    is ScanNetworkException, is IdentificationUnavailableException -> ScanState.QueuedOffline(photos)
    is PhotoTooLargeException -> ScanState.Error(photos, ScanError.PHOTO_TOO_LARGE)
    is UnsupportedPhotoException -> ScanState.Error(photos, ScanError.UNSUPPORTED_PHOTO)
    else -> ScanState.Error(photos, ScanError.FAILED)
}

private fun ScanCandidate.toCareCardTarget(basicCareOnly: Boolean): CareCardTarget = CareCardTarget(
    speciesId = speciesId,
    commonName = commonName,
    latinName = latinName,
    basicCareOnly = basicCareOnly,
)
