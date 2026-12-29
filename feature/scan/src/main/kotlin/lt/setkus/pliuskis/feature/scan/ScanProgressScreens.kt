package lt.setkus.pliuskis.feature.scan

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.scan.KeptVariant
import lt.setkus.pliuskis.core.presentation.scan.ScanState
import lt.setkus.pliuskis.core.presentation.scan.StepStatus

private const val ANALYSING_PHOTO_RATIO = 2f
private val ExtraPhotoSize = 64.dp
private val ExtraPhotoBorder = 3.dp
private val StepIndicatorSize = 24.dp
private val StepSpinnerSize = 20.dp
private val StepSpinnerStroke = 3.dp
private val StepWaitingBorder = 2.dp
private val KeptIconBackground = 96.dp
private val KeptIconSize = 44.dp
private val KeptPhotoSize = 64.dp

private class StepWords(
    @StringRes val waiting: Int,
    @StringRes val active: Int,
    @StringRes val done: Int,
)

private val UploadWords =
    StepWords(
        waiting = R.string.scan_step_uploading,
        active = R.string.scan_step_uploading,
        done = R.string.scan_step_uploaded,
    )

private val MatchesWords =
    StepWords(
        waiting = R.string.scan_step_matches_waiting,
        active = R.string.scan_step_matches_active,
        done = R.string.scan_step_matches_done,
    )

private val CareWords =
    StepWords(
        waiting = R.string.scan_step_care_waiting,
        active = R.string.scan_step_care_active,
        done = R.string.scan_step_care_waiting,
    )

@Composable
internal fun AnalysingScreen(
    state: ScanState.Analysing,
    actions: ScanScreenActions,
    modifier: Modifier = Modifier,
) {
    ScanPlainLayout(
        modifier = modifier,
        actions = {
            if (state.slow) {
                PrimaryAction(
                    text = stringResource(R.string.scan_try_again),
                    onClick = actions.onTryAgain,
                    icon = PliuskisIcons.Refresh,
                )
            }
            SecondaryAction(text = stringResource(R.string.scan_cancel), onClick = actions.onCancel)
        },
    ) {
        AnalysingPhotos(photos = state.photos)
        Spacer(modifier = Modifier.height(Spacing.md))
        ScanTitle(text = stringResource(R.string.scan_identifying))
        Spacer(modifier = Modifier.height(Spacing.sm))
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.shapes.large)
                    .padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            StepRow(status = state.steps.upload, words = UploadWords)
            StepRow(status = state.steps.matches, words = MatchesWords)
            StepRow(status = state.steps.care, words = CareWords)
        }
        if (state.slow) {
            Spacer(modifier = Modifier.height(Spacing.sm))
            SlowNote()
        }
    }
}

@Composable
private fun AnalysingPhotos(photos: List<ByteArray>) {
    val borderColor = MaterialTheme.colorScheme.surfaceContainerLowest
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .aspectRatio(ANALYSING_PHOTO_RATIO),
    ) {
        photos.firstOrNull()?.let { first -> UserPhoto(photo = first, modifier = Modifier.fillMaxSize()) }
        Row(
            modifier =
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            photos.drop(1).forEach { photo ->
                UserPhoto(
                    photo = photo,
                    modifier =
                        Modifier
                            .size(ExtraPhotoSize)
                            .border(ExtraPhotoBorder, borderColor, MaterialTheme.shapes.large),
                )
            }
        }
    }
}

@Composable
private fun StepRow(
    status: StepStatus,
    words: StepWords,
) {
    val text =
        stringResource(
            when (status) {
                StepStatus.WAITING -> words.waiting
                StepStatus.ACTIVE -> words.active
                StepStatus.DONE -> words.done
            },
        )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Box(modifier = Modifier.size(StepIndicatorSize), contentAlignment = Alignment.Center) {
            StepIndicator(status = status)
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (status == StepStatus.ACTIVE) FontWeight.SemiBold else FontWeight.Normal,
            color =
                if (status == StepStatus.WAITING) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
        )
    }
}

@Composable
private fun StepIndicator(status: StepStatus) {
    when (status) {
        StepStatus.WAITING ->
            Box(
                modifier =
                    Modifier
                        .size(StepSpinnerSize)
                        .border(StepWaitingBorder, MaterialTheme.colorScheme.outline, CircleShape),
            )
        StepStatus.ACTIVE ->
            CircularProgressIndicator(
                modifier = Modifier.size(StepSpinnerSize),
                strokeWidth = StepSpinnerStroke,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
        StepStatus.DONE ->
            Icon(
                imageVector = PliuskisIcons.Done,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(StepIndicatorSize),
            )
    }
}

@Composable
private fun SlowNote() {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.large)
                .padding(Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Icon(imageVector = PliuskisIcons.Clock, contentDescription = null)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(
                text = stringResource(R.string.scan_slow_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.scan_slow_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun KeptScanScreen(
    state: ScanState.Kept,
    actions: ScanScreenActions,
    modifier: Modifier = Modifier,
) {
    val offline = state.variant == KeptVariant.OFFLINE
    ScanPlainLayout(
        modifier = modifier,
        centered = true,
        actions = {
            PrimaryAction(text = stringResource(R.string.scan_back_to_home), onClick = actions.onBackToHome)
        },
    ) {
        KeptIcon(icon = if (offline) PliuskisIcons.Offline else PliuskisIcons.Warning)
        Spacer(modifier = Modifier.height(Spacing.md))
        ScanTitle(
            text = stringResource(if (offline) R.string.scan_offline_title else R.string.scan_unavailable_title),
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(Spacing.xs))
        ScanMessage(
            text =
                stringResource(
                    if (offline) R.string.scan_kept_offline_message else R.string.scan_kept_unavailable_message,
                ),
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(Spacing.lg))
        WaitingCard(firstPhoto = state.firstPhoto, photoCount = state.photoCount)
    }
}

@Composable
private fun KeptIcon(icon: ImageVector) {
    Box(
        modifier =
            Modifier
                .size(KeptIconBackground)
                .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.size(KeptIconSize),
        )
    }
}

@Composable
private fun WaitingCard(
    firstPhoto: ByteArray,
    photoCount: Int,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.shapes.large)
                .padding(Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        UserPhoto(photo = firstPhoto, modifier = Modifier.size(KeptPhotoSize))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(
                text = stringResource(R.string.scan_kept_waiting),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = pluralStringResource(R.plurals.scan_kept_photos, photoCount, photoCount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(imageVector = PliuskisIcons.Clock, contentDescription = null)
    }
}
