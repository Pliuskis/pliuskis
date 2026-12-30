package lt.setkus.pliuskis.feature.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import lt.setkus.pliuskis.core.designsystem.component.privacyLineWithLink
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing

@Composable
internal fun CameraExplainerScreen(
    onAllowCamera: () -> Unit,
    onChooseFromGallery: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CameraStepLayout(
        onBack = onBack,
        modifier = modifier,
        actions = {
            PrimaryAction(text = stringResource(R.string.camera_allow), onClick = onAllowCamera)
            TextButton(
                onClick = onChooseFromGallery,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = Spacing.minTouchTarget),
            ) {
                Text(text = stringResource(R.string.choose_from_gallery), style = MaterialTheme.typography.labelLarge)
            }
        },
    ) {
        IconBadge(
            icon = PliuskisIcons.Camera,
            container = MaterialTheme.colorScheme.primaryContainer,
            onContainer = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Spacer(modifier = Modifier.height(Spacing.lg))
        StepTitle(text = stringResource(R.string.camera_explainer_title))
        Spacer(modifier = Modifier.height(Spacing.xs))
        StepMessage(text = stringResource(R.string.camera_explainer_message))
        Spacer(modifier = Modifier.height(Spacing.lg))
        HowWeUseIt()
    }
}

@Composable
private fun HowWeUseIt() {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.large)
                .padding(horizontal = Spacing.md, vertical = Spacing.xs),
    ) {
        UseRow(icon = PliuskisIcons.Camera, text = stringResource(R.string.camera_explainer_only_while_scanning))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        UseRow(
            icon = PliuskisIcons.Lock,
            text =
                privacyLineWithLink(
                    sentence = stringResource(R.string.privacy_line),
                    linkText = stringResource(R.string.privacy_policy_link),
                ),
        )
    }
}

@Composable
private fun UseRow(
    icon: ImageVector,
    text: String,
) {
    UseRow(icon = icon, text = AnnotatedString(text))
}

@Composable
private fun UseRow(
    icon: ImageVector,
    text: AnnotatedString,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(Spacing.lg),
        )
        Text(text = text, style = MaterialTheme.typography.bodyLarge)
    }
}
