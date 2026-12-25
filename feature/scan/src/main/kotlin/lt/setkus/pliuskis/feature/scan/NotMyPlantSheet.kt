package lt.setkus.pliuskis.feature.scan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.scan.ReportStatus
import lt.setkus.pliuskis.core.presentation.scan.WrongPlantReportState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("LongParameterList")
internal fun NotMyPlantSheet(
    reportState: WrongPlantReportState,
    onDismiss: () -> Unit,
    onRetake: () -> Unit,
    onSearchByName: () -> Unit,
    onKeepPhotosChange: (Boolean) -> Unit,
    onSendReport: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        NotMyPlantSheetContent(
            onRetake = onRetake,
            onSearchByName = onSearchByName,
            reportState = reportState,
            onKeepPhotosChange = onKeepPhotosChange,
            onSendReport = onSendReport,
        )
    }
}

@Suppress("LongParameterList")
@Composable
fun NotMyPlantSheetContent(
    onRetake: () -> Unit,
    onSearchByName: () -> Unit,
    modifier: Modifier = Modifier,
    reportState: WrongPlantReportState = WrongPlantReportState(),
    onKeepPhotosChange: (Boolean) -> Unit = {},
    onSendReport: () -> Unit = {},
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.screenMargin, end = Spacing.screenMargin, bottom = Spacing.lg),
    ) {
        ScanTitle(text = stringResource(R.string.scan_sheet_title))
        Spacer(modifier = Modifier.height(Spacing.xs))
        ScanMessage(text = stringResource(R.string.scan_sheet_message))
        Spacer(modifier = Modifier.height(Spacing.sm))
        SheetRow(
            icon = PliuskisIcons.Camera,
            title = stringResource(R.string.scan_retake_photo),
            hint = stringResource(R.string.scan_sheet_retake_hint),
            onClick = onRetake,
        )
        HorizontalDivider()
        SheetRow(
            icon = PliuskisIcons.Search,
            title = stringResource(R.string.scan_search_by_name),
            hint = stringResource(R.string.scan_sheet_search_hint),
            onClick = onSearchByName,
        )
        HorizontalDivider()
        ReportSection(state = reportState, onKeepPhotosChange = onKeepPhotosChange, onSendReport = onSendReport)
    }
}

@Composable
private fun ReportSection(
    state: WrongPlantReportState,
    onKeepPhotosChange: (Boolean) -> Unit,
    onSendReport: () -> Unit,
) {
    Column(modifier = Modifier.padding(top = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Icon(imageVector = PliuskisIcons.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column {
                Text(
                    text = stringResource(R.string.scan_report_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.scan_report_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (state.report == ReportStatus.SENT) {
            ReportSent()
        } else {
            if (state.report == ReportStatus.FAILED) {
                Text(
                    text = stringResource(R.string.scan_report_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            KeepPhotoRow(
                checked = state.keepPhotos,
                enabled = state.report != ReportStatus.SENDING,
                onCheckedChange = onKeepPhotosChange,
            )
            SendReportButton(sending = state.report == ReportStatus.SENDING, onClick = onSendReport)
        }
    }
}

@Composable
private fun ReportSent() {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.minTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Icon(imageVector = PliuskisIcons.Done, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(
            text = stringResource(R.string.scan_report_sent),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun KeepPhotoRow(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.minTouchTarget)
                .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stringResource(R.string.scan_report_keep_photo), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(R.string.scan_report_keep_photo_help),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SendReportButton(
    sending: Boolean,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = !sending,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.minTouchTarget),
    ) {
        Text(
            text = stringResource(if (sending) R.string.scan_report_sending else R.string.scan_report_send),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun SheetRow(
    icon: ImageVector,
    title: String,
    hint: String,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.minTouchTarget)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = PliuskisIcons.Forward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
