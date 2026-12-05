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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NotMyPlantSheet(onDismiss: () -> Unit, onRetake: () -> Unit, onSearchByName: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        NotMyPlantSheetContent(onRetake = onRetake, onSearchByName = onSearchByName)
    }
}

@Composable
fun NotMyPlantSheetContent(onRetake: () -> Unit, onSearchByName: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = Spacing.screenMargin, end = Spacing.screenMargin, bottom = Spacing.lg)
    ) {
        ScanTitle(text = stringResource(R.string.scan_sheet_title))
        Spacer(modifier = Modifier.height(Spacing.xs))
        ScanMessage(text = stringResource(R.string.scan_sheet_message))
        Spacer(modifier = Modifier.height(Spacing.sm))
        SheetRow(
            icon = PliuskisIcons.Camera,
            title = stringResource(R.string.scan_retake_photo),
            hint = stringResource(R.string.scan_sheet_retake_hint),
            onClick = onRetake
        )
        HorizontalDivider()
        SheetRow(
            icon = PliuskisIcons.Search,
            title = stringResource(R.string.scan_search_by_name),
            hint = stringResource(R.string.scan_sheet_search_hint),
            onClick = onSearchByName
        )
    }
}

@Composable
private fun SheetRow(icon: ImageVector, title: String, hint: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Spacing.minTouchTarget)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = PliuskisIcons.Forward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
