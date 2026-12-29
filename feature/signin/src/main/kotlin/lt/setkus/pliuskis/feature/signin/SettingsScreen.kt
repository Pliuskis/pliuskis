package lt.setkus.pliuskis.feature.signin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.designsystem.component.PRIVACY_POLICY_URL
import lt.setkus.pliuskis.core.designsystem.component.PliuskisTopAppBar
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.scan.PhotoTrainingChoice

private val ContentMaxWidth = 600.dp
private val RowMinHeight = 48.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    photoTraining: PhotoTrainingChoice,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        PliuskisTopAppBar(
            title = stringResource(R.string.settings_title),
            onBackClick = onBack,
            backContentDescription = stringResource(R.string.settings_back),
        )
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = Spacing.screenMargin, vertical = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                text = stringResource(R.string.settings_privacy),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            SettingsInfo(
                title = stringResource(R.string.settings_your_photos_title),
                body = stringResource(R.string.settings_your_photos_body),
            )
            SettingsInfo(
                title = stringResource(R.string.settings_ai_title),
                body = stringResource(R.string.settings_ai_body),
            )
            PhotoTrainingRow(photoTraining)
            PrivacyPolicyRow()
        }
    }
}

@Composable
private fun SettingsInfo(
    title: String,
    body: String,
) {
    Column(modifier = Modifier.widthIn(max = ContentMaxWidth), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PhotoTrainingRow(photoTraining: PhotoTrainingChoice) {
    val allowed by photoTraining.allowed.collectAsState()
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = RowMinHeight)
                .toggleable(value = allowed, role = Role.Switch, onValueChange = photoTraining::set),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                text = stringResource(R.string.settings_training_label),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.settings_training_help),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = allowed, onCheckedChange = null)
    }
}

@Composable
private fun PrivacyPolicyRow() {
    val uriHandler = LocalUriHandler.current
    Text(
        text = stringResource(R.string.settings_privacy_policy),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = RowMinHeight)
                .clickable(role = Role.Button) { uriHandler.openUri(PRIVACY_POLICY_URL) }
                .padding(vertical = Spacing.sm),
    )
}
