package lt.setkus.pliuskis.feature.welcome

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing

/**
 * The screen after camera access was refused (Figma "Camera permission · denied"): the gallery still works, and
 * "Open settings" leads to where the camera can be turned on. Stateless.
 */
@Composable
internal fun CameraDeniedScreen(
    onChooseFromGallery: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CameraStepLayout(
        onBack = onBack,
        modifier = modifier,
        actions = {
            PrimaryAction(
                text = stringResource(R.string.choose_from_gallery),
                onClick = onChooseFromGallery,
                icon = PliuskisIcons.Gallery
            )
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = PrimaryButtonHeight)
            ) {
                Text(text = stringResource(R.string.open_settings), style = MaterialTheme.typography.titleMedium)
            }
        }
    ) {
        IconBadge(
            icon = PliuskisIcons.CameraOff,
            container = MaterialTheme.colorScheme.surfaceContainerHighest,
            onContainer = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(Spacing.lg))
        StepTitle(text = stringResource(R.string.camera_denied_title))
        Spacer(modifier = Modifier.height(Spacing.xs))
        StepMessage(text = stringResource(R.string.camera_denied_message))
    }
}
