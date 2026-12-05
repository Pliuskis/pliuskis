package lt.setkus.pliuskis.feature.scan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget

@Composable
fun CareCardPlaceholderScreen(target: CareCardTarget, onBack: () -> Unit, modifier: Modifier = Modifier) {
    ScanLayout(onBack = onBack, modifier = modifier, backDescription = stringResource(R.string.scan_back)) {
        PlantNames(commonName = target.commonName, latinName = target.latinName)
        Spacer(modifier = Modifier.height(Spacing.lg))
        if (target.basicCareOnly) {
            Text(
                text = stringResource(R.string.scan_basic_care_only),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape)
                    .padding(horizontal = Spacing.sm, vertical = Spacing.xxs)
            )
            Spacer(modifier = Modifier.height(Spacing.md))
        }
        ScanMessage(text = stringResource(R.string.scan_care_card_coming_soon))
    }
}

@Composable
fun SearchByNamePlaceholderScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    ScanLayout(onBack = onBack, modifier = modifier, backDescription = stringResource(R.string.scan_back)) {
        ScanTitle(text = stringResource(R.string.scan_search_by_name))
        Spacer(modifier = Modifier.height(Spacing.xs))
        ScanMessage(text = stringResource(R.string.scan_coming_soon))
    }
}
