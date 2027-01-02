package lt.setkus.pliuskis.feature.scan.place

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import lt.setkus.pliuskis.core.designsystem.theme.Spacing

@Composable
internal fun SwitchRow(
    option: PlaceOption,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier =
            modifier
                .fillMaxWidth()
                .clip(CardShape)
                .toggleable(
                    value = option.selected,
                    role = Role.Switch,
                    onValueChange = { option.onClick() },
                ),
    ) {
        Row(
            modifier = Modifier.padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Icon(imageVector = option.picture, contentDescription = null, modifier = Modifier.size(IconSize))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                OptionName(option.name)
                option.detail?.let { OptionDetail(it) }
            }
            Switch(checked = option.selected, onCheckedChange = null)
        }
    }
}
