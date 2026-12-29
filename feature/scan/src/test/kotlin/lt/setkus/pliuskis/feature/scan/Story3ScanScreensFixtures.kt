package lt.setkus.pliuskis.feature.scan

import lt.setkus.pliuskis.core.presentation.scan.KeptVariant
import lt.setkus.pliuskis.core.presentation.scan.ScanState
import lt.setkus.pliuskis.core.presentation.scan.ScanSteps
import lt.setkus.pliuskis.core.presentation.scan.StepStatus

internal object Story3ScanScreensFixtures {
    private val photo = Story7ScanFixtures.userPhoto

    private val twoPhotos = listOf(photo, photo)

    private fun analysing(
        steps: ScanSteps,
        slow: Boolean,
    ): ScanState = ScanState.Analysing(photos = twoPhotos, steps = steps, slow = slow)

    fun uploading(): ScanState =
        analysing(ScanSteps(StepStatus.ACTIVE, StepStatus.WAITING, StepStatus.WAITING), slow = false)

    fun findingMatches(): ScanState =
        analysing(ScanSteps(StepStatus.DONE, StepStatus.ACTIVE, StepStatus.WAITING), slow = false)

    fun checkingCare(): ScanState =
        analysing(ScanSteps(StepStatus.DONE, StepStatus.DONE, StepStatus.ACTIVE), slow = false)

    fun slow(): ScanState = analysing(ScanSteps(StepStatus.DONE, StepStatus.ACTIVE, StepStatus.WAITING), slow = true)

    fun keptOffline(): ScanState = ScanState.Kept(KeptVariant.OFFLINE, photoCount = 2, firstPhoto = photo)

    fun keptUnavailable(): ScanState = ScanState.Kept(KeptVariant.UNAVAILABLE, photoCount = 1, firstPhoto = photo)
}
