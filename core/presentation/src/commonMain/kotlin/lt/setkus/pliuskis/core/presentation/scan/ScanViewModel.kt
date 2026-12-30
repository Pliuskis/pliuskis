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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import lt.setkus.pliuskis.core.analytics.AnalyticsEvent
import lt.setkus.pliuskis.core.analytics.AnalyticsTracker
import lt.setkus.pliuskis.core.analytics.NoOpAnalyticsTracker
import lt.setkus.pliuskis.core.presentation.camera.ScanAttemptOutcome
import lt.setkus.pliuskis.core.presentation.camera.ScanAttempts
import lt.setkus.pliuskis.core.scan.AppNotGenuineException
import lt.setkus.pliuskis.core.scan.IdentifyPlantUseCase
import lt.setkus.pliuskis.core.scan.KeptScanStore
import lt.setkus.pliuskis.core.scan.PhotoTooLargeException
import lt.setkus.pliuskis.core.scan.ScanCandidate
import lt.setkus.pliuskis.core.scan.ScanClock
import lt.setkus.pliuskis.core.scan.ScanConnectivity
import lt.setkus.pliuskis.core.scan.ScanRequest
import lt.setkus.pliuskis.core.scan.ScanResult
import lt.setkus.pliuskis.core.scan.UnsupportedPhotoException
import lt.setkus.pliuskis.core.wrongplant.ReportedPlant
import lt.setkus.pliuskis.core.wrongplant.SendWrongPlantReportUseCase
import lt.setkus.pliuskis.core.wrongplant.WrongPlantReport
import kotlin.experimental.ExperimentalObjCRefinement
import kotlin.native.HiddenFromObjC

private const val MAX_PHOTOS = 3
private const val MAX_OPTIONS = 3
private const val SLOW_AFTER_MILLIS = 10_000L
private const val CHECKING_CARE_MILLIS = 1_000L
private val RETRYABLE_ERRORS = setOf(ScanError.FAILED, ScanError.UNAVAILABLE_ON_DEVICE)

@Suppress("LongParameterList", "TooManyFunctions")
class ScanViewModel internal constructor(
    identifyPlant: IdentifyPlantUseCase,
    private val scanAttempts: ScanAttempts,
    private val keptScans: KeptScanStore,
    private val connectivity: ScanConnectivity,
    private val clock: ScanClock,
    sendWrongPlantReport: SendWrongPlantReportUseCase,
    private val checkingCareMillis: Long = CHECKING_CARE_MILLIS,
    private val analytics: AnalyticsTracker = NoOpAnalyticsTracker,
) : ViewModel() {
    private val identifyPlantUseCase = identifyPlant

    private val sendReportUseCase = sendWrongPlantReport

    private val _wrongPlantReport = MutableStateFlow(WrongPlantReportState())

    val wrongPlantReport: StateFlow<WrongPlantReportState> = _wrongPlantReport.asStateFlow()

    private val reportQueue = Mutex()

    private var reportEpoch = 0

    private var correctionSequence = 0

    private val _state = MutableStateFlow<ScanState>(ScanState.Capturing)

    val state: StateFlow<ScanState> = _state.asStateFlow()

    private var scanJob: Job? = null

    private var attempt: Any? = null

    fun scan(photos: List<ByteArray>) {
        val idle = _state.value !is ScanState.Analysing && scanJob?.isActive != true
        if (photos.size in 1..MAX_PHOTOS && idle) {
            analytics.track(AnalyticsEvent.ScanStarted(photos.size))
            start(photos.toList())
        }
    }

    fun tryAgain() {
        (_state.value as? ScanState.Analysing)?.takeIf { it.slow }?.let { start(it.photos) }
    }

    fun setKeepPhotos(keepPhotos: Boolean) {
        _wrongPlantReport.update { if (it.report == ReportStatus.SENDING) it else it.copy(keepPhotos = keepPhotos) }
    }

    fun sendWrongPlantReport() {
        val report = buildReport(correction = null).takeIf { _wrongPlantReport.value.report != ReportStatus.SENDING }
        if (report != null) {
            val epoch = reportEpoch
            _wrongPlantReport.update { it.copy(report = ReportStatus.SENDING) }
            viewModelScope.launch {
                val sent = deliver(report)
                if (epoch == reportEpoch) {
                    _wrongPlantReport.update { it.copy(report = if (sent) ReportStatus.SENT else ReportStatus.FAILED) }
                }
            }
        }
    }

    fun reportCorrection(target: CareCardTarget) {
        val correction = ReportedPlant(target.speciesId, target.latinName)
        val built = buildReport(correction)
        val report = built?.takeIf { it.suggestions.none { suggestion -> suggestion == correction } }
        if (built != null && report == null) {
            correctionSequence += 1
            _wrongPlantReport.update { it.copy(correction = ReportStatus.IDLE) }
        }
        if (report != null) {
            val epoch = reportEpoch
            correctionSequence += 1
            val sequence = correctionSequence
            _wrongPlantReport.update { it.copy(correction = ReportStatus.SENDING) }
            viewModelScope.launch {
                val sent = deliver(report)
                if (epoch == reportEpoch && sequence == correctionSequence) {
                    _wrongPlantReport.update {
                        it.copy(correction = if (sent) ReportStatus.SENT else ReportStatus.FAILED)
                    }
                }
            }
        }
    }

    fun cancel() {
        resetReport()
        scanJob?.cancel()
        scanJob = null
        attempt = null
        _state.value = ScanState.Capturing
    }

    fun retry() {
        (_state.value as? ScanState.Error)?.takeIf { it.reason in RETRYABLE_ERRORS }?.let { start(it.photos) }
    }

    fun retake() {
        cancel()
    }

    fun openReady(scanId: String) {
        viewModelScope.launch { keptScans.takeReady(clock) { it.id == scanId }?.let { show(it) } }
    }

    fun openOldestReady() {
        viewModelScope.launch { keptScans.takeReady(clock) { true }?.let { show(it) } }
    }

    fun confirm(): CareCardTarget? =
        (_state.value as? ScanState.Identified)?.let { identified ->
            analytics.track(AnalyticsEvent.ScanResultConfirmed(identified.band.analyticsName()))
            identified.candidate.toCareCardTarget(basicCareOnly = identified.gardenPlant)
        }

    fun choose(speciesId: String): CareCardTarget? =
        (_state.value as? ScanState.LowConfidence)
            ?.options
            ?.firstOrNull { it.candidate.speciesId == speciesId }
            ?.let { option ->
                analytics.track(AnalyticsEvent.ScanResultConfirmed(option.band.analyticsName()))
                option.candidate.toCareCardTarget(basicCareOnly = false)
            }

    private fun show(state: ScanState) {
        resetReport()
        _state.value = state
        state.shownConfidence()?.let { analytics.track(AnalyticsEvent.ScanResultShown(it)) }
    }

    private fun resetReport() {
        reportEpoch += 1
        _wrongPlantReport.value = WrongPlantReportState()
    }

    private fun buildReport(correction: ReportedPlant?): WrongPlantReport? {
        val keepPhotos = _wrongPlantReport.value.keepPhotos
        return when (val current = _state.value) {
            is ScanState.Identified ->
                WrongPlantReport(
                    scanId = current.scanId,
                    provider = current.provider,
                    suggestions = listOf(current.candidate.toReportedPlant()),
                    correction = correction,
                    keepPhotos = keepPhotos,
                    photos = current.photos,
                )
            is ScanState.LowConfidence ->
                WrongPlantReport(
                    scanId = current.scanId,
                    provider = current.provider,
                    suggestions = current.options.map { it.candidate.toReportedPlant() },
                    correction = correction,
                    keepPhotos = keepPhotos,
                    photos = current.photos,
                )
            else -> null
        }
    }

    private suspend fun deliver(report: WrongPlantReport): Boolean =
        reportQueue.withLock {
            sendReportUseCase(report).first().isRight()
        }

    private fun start(photos: List<ByteArray>) {
        resetReport()
        scanJob?.cancel()
        val token = Any()
        attempt = token
        val request =
            ScanRequest(
                photos = photos,
                onPhotosSent = {
                    viewModelScope.launch {
                        if (attempt ===
                            token
                        ) {
                            _state.update { it.afterPhotosSent() }
                        }
                    }
                },
            )
        scanJob =
            viewModelScope.launch {
                val ended =
                    if (connectivity.isOnline.first()) {
                        _state.value = ScanState.Analysing(photos, ScanSteps.UPLOADING, slow = false)
                        val slowTimer =
                            launch {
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
                show(ended)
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
    sendWrongPlantReport: SendWrongPlantReportUseCase,
    checkingCareMillis: Long = CHECKING_CARE_MILLIS,
    analytics: AnalyticsTracker = NoOpAnalyticsTracker,
): ScanViewModel =
    ScanViewModel(
        identifyPlant,
        scanAttempts,
        keptScans,
        connectivity,
        clock,
        sendWrongPlantReport,
        checkingCareMillis,
        analytics,
    )

private fun ConfidenceBand.analyticsName(): String =
    when (this) {
        ConfidenceBand.VERY_LIKELY -> "very_likely"
        ConfidenceBand.PROBABLY -> "probably"
        ConfidenceBand.NOT_SURE -> "not_sure"
    }

private fun ScanState.shownConfidence(): String? =
    when (this) {
        is ScanState.Identified -> band.analyticsName()
        is ScanState.LowConfidence -> options.firstOrNull()?.band?.analyticsName()
        is ScanState.NoPlantFound -> "no_plant"
        else -> null
    }

private fun ScanState.afterPhotosSent(): ScanState =
    (this as? ScanState.Analysing)
        ?.takeIf { it.steps == ScanSteps.UPLOADING }
        ?.let { ScanState.Analysing(it.photos, ScanSteps.FINDING_MATCHES, it.slow) }
        ?: this

private fun ScanState.markedSlow(): ScanState =
    (this as? ScanState.Analysing)?.let { ScanState.Analysing(it.photos, it.steps, slow = true) } ?: this

private fun ScanState.outcome(): ScanAttemptOutcome =
    when (this) {
        is ScanState.NoPlantFound -> ScanAttemptOutcome.NO_PLANT_FOUND
        is ScanState.Error -> ScanAttemptOutcome.FAILED
        is ScanState.Kept -> ScanAttemptOutcome.OFFLINE
        else -> ScanAttemptOutcome.IDENTIFIED
    }

internal fun resultState(
    photos: List<ByteArray>,
    result: ScanResult,
): ScanState {
    val first = (result as? ScanResult.Identified)?.candidates?.firstOrNull()
    val candidates = (result as? ScanResult.Identified)?.candidates.orEmpty()
    return when {
        first == null -> ScanState.NoPlantFound(photos, photos.first())
        ConfidenceBand.of(first.score) == ConfidenceBand.VERY_LIKELY ->
            ScanState.Identified(
                photos = photos,
                userPhoto = photos.first(),
                candidate = first,
                band = ConfidenceBand.VERY_LIKELY,
                gardenPlant = first.gardenPlant,
                scanId = result.scanId,
                provider = result.provider,
            )
        else ->
            ScanState.LowConfidence(
                photos = photos,
                userPhoto = photos.first(),
                options = candidates.take(MAX_OPTIONS).map { ScanOption(it, ConfidenceBand.of(it.score)) },
                scanId = result.scanId,
                provider = result.provider,
            )
    }
}

private fun failureState(
    photos: List<ByteArray>,
    failure: Throwable,
): ScanState =
    when (failure) {
        is PhotoTooLargeException -> ScanState.Error(photos, ScanError.PHOTO_TOO_LARGE)
        is UnsupportedPhotoException -> ScanState.Error(photos, ScanError.UNSUPPORTED_PHOTO)
        is AppNotGenuineException -> ScanState.Error(photos, ScanError.UNAVAILABLE_ON_DEVICE)
        else -> ScanState.Error(photos, ScanError.FAILED)
    }

private fun ScanCandidate.toCareCardTarget(basicCareOnly: Boolean): CareCardTarget =
    CareCardTarget(
        speciesId = speciesId,
        commonName = commonName,
        latinName = latinName,
        basicCareOnly = basicCareOnly,
    )

private fun ScanCandidate.toReportedPlant(): ReportedPlant = ReportedPlant(speciesId, latinName)
