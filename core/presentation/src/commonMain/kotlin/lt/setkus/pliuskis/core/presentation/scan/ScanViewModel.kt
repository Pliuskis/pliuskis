package lt.setkus.pliuskis.core.presentation.scan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lt.setkus.pliuskis.core.presentation.camera.ScanAttemptOutcome
import lt.setkus.pliuskis.core.presentation.camera.ScanAttempts
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.PhotoTooLargeException
import lt.setkus.pliuskis.core.scan.ScanCandidate
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.core.scan.ScanRequest
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.scan.UnsupportedPhotoException
import kotlin.experimental.ExperimentalObjCRefinement
import kotlin.native.HiddenFromObjC

private const val MAX_PHOTOS = 3
private const val MAX_OPTIONS = 3
private const val SLOW_AFTER_MILLIS = 10_000L
private const val CHECKING_CARE_MILLIS = 1_000L

class ScanViewModel internal constructor(
    identifyPlant: IdentifyPlantUseCase,
    private val scanAttempts: ScanAttempts,
    private val keptScans: KeptScanStore,
    private val connectivity: ScanConnectivity,
    private val clock: ScanClock,
    private val checkingCareMillis: Long = CHECKING_CARE_MILLIS,
) : ViewModel() {
    private val identifyPlantUseCase = identifyPlant

    private val _state = MutableStateFlow<ScanState>(ScanState.Capturing)

    val state: StateFlow<ScanState> = _state.asStateFlow()

    private var scanJob: Job? = null

    private var attempt: Any? = null

    fun scan(photos: List<ByteArray>) {
        val idle = _state.value !is ScanState.Analysing && scanJob?.isActive != true
        if (photos.size in 1..MAX_PHOTOS && idle) start(photos.toList())
    }

    fun tryAgain() {
        (_state.value as? ScanState.Analysing)?.takeIf { it.slow }?.let { start(it.photos) }
    }

    fun cancel() {
        scanJob?.cancel()
        scanJob = null
        attempt = null
        _state.value = ScanState.Capturing
    }

    fun retry() {
        (_state.value as? ScanState.Error)?.takeIf { it.reason == ScanError.FAILED }?.let { start(it.photos) }
    }

    fun retake() {
        cancel()
    }

    fun openReady(scanId: String) {
        viewModelScope.launch { keptScans.takeReady { it.id == scanId }?.let { _state.value = it } }
    }

    fun openOldestReady() {
        viewModelScope.launch { keptScans.takeReady { true }?.let { _state.value = it } }
    }

    fun confirm(): CareCardTarget? = (_state.value as? ScanState.Identified)?.let { identified ->
        identified.candidate.toCareCardTarget(basicCareOnly = identified.gardenPlant)
    }

    fun choose(speciesId: String): CareCardTarget? = (_state.value as? ScanState.LowConfidence)
        ?.options
        ?.firstOrNull { it.candidate.speciesId == speciesId }
        ?.candidate
        ?.toCareCardTarget(basicCareOnly = false)

    private fun start(photos: List<ByteArray>) {
        scanJob?.cancel()
        val token = Any()
        attempt = token
        val request = ScanRequest(
            photos = photos,
            onPhotosSent = { viewModelScope.launch { if (attempt === token) _state.update { it.afterPhotosSent() } } },
        )
        scanJob = viewModelScope.launch {
            val ended = if (connectivity.isOnline.first()) {
                _state.value = ScanState.Analysing(photos, ScanSteps.UPLOADING, slow = false)
                val slowTimer = launch {
                    delay(SLOW_AFTER_MILLIS)
                    _state.update { it.markedSlow() }
                }
                val result = identifyPlantUseCase(request).first()
                slowTimer.cancel()
                result.fold(
                    ifLeft = { failure ->
                        val variant = failure.keptVariant()
                        variant?.let { keptScans.keep(photos, it, clock) } ?: failureState(photos, failure)
                    },
                    ifRight = { answer -> resultState(photos, answer) },
                )
            } else {
                keptScans.keep(photos, KeptVariant.OFFLINE, clock)
            }
            if (ended is ScanState.Identified || ended is ScanState.LowConfidence) {
                _state.value = ScanState.Analysing(photos, ScanSteps.CHECKING_CARE, slow = false)
                delay(checkingCareMillis)
            }
            _state.value = ended
            scanAttempts.record(ended.outcome())
        }
    }
}

@OptIn(ExperimentalObjCRefinement::class)
@HiddenFromObjC
@Suppress("LongParameterList")
fun newScanViewModel(
    identifyPlant: IdentifyPlantUseCase,
    scanAttempts: ScanAttempts,
    keptScans: KeptScanStore,
    connectivity: ScanConnectivity,
    clock: ScanClock,
    checkingCareMillis: Long = CHECKING_CARE_MILLIS,
): ScanViewModel = ScanViewModel(identifyPlant, scanAttempts, keptScans, connectivity, clock, checkingCareMillis)

private fun ScanState.afterPhotosSent(): ScanState = (this as? ScanState.Analysing)
    ?.takeIf { it.steps == ScanSteps.UPLOADING }
    ?.let { ScanState.Analysing(it.photos, ScanSteps.FINDING_MATCHES, it.slow) }
    ?: this

private fun ScanState.markedSlow(): ScanState =
    (this as? ScanState.Analysing)?.let { ScanState.Analysing(it.photos, it.steps, slow = true) } ?: this

private fun ScanState.outcome(): ScanAttemptOutcome = when (this) {
    is ScanState.NoPlantFound -> ScanAttemptOutcome.NO_PLANT_FOUND
    is ScanState.Error -> ScanAttemptOutcome.FAILED
    is ScanState.Kept -> ScanAttemptOutcome.OFFLINE
    else -> ScanAttemptOutcome.IDENTIFIED
}

internal fun resultState(photos: List<ByteArray>, result: ScanResult): ScanState {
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
