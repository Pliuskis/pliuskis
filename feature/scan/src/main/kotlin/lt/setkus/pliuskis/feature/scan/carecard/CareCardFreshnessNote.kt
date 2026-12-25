package lt.setkus.pliuskis.feature.scan.carecard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.carecard.CardFreshness
import lt.setkus.pliuskis.feature.scan.R
import lt.setkus.pliuskis.feature.scan.SecondaryAction

@Composable
internal fun FreshnessNote(
    freshness: CardFreshness,
    checkedAtMillis: Long,
    formatter: CheckedAtFormatter,
    onRetry: () -> Unit,
) {
    val noteRes =
        when (freshness) {
            CardFreshness.OFFLINE -> R.string.care_card_note_offline
            CardFreshness.NOT_CHECKED -> R.string.care_card_note_not_checked
            CardFreshness.CHECKING, CardFreshness.CURRENT -> null
        }
    if (noteRes != null) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                text = stringResource(noteRes, formatter.format(checkedAtMillis)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(Spacing.md)
                        .semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (freshness == CardFreshness.NOT_CHECKED) {
                SecondaryAction(text = stringResource(R.string.scan_try_again), onClick = onRetry)
            }
        }
    }
}
