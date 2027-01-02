package lt.setkus.pliuskis.feature.scan.place

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.designsystem.theme.Spacing

private val HomePictureSize = 56.dp
private val PotHeight = 120.dp
private val PotSize = 72.dp

@Composable
internal fun HomeCard(
    option: PlaceOption,
    modifier: Modifier,
) {
    OptionSurface(option.selected, modifier.answer(option.selected, option.onClick, manyCanBeSelected = true)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Picture(option, Modifier.size(HomePictureSize), CircleShape)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                OptionName(option.name, Modifier.weight(1f, fill = false))
                if (option.selected) Check()
            }
        }
    }
}

@Composable
internal fun PotFromBelow(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier.fillMaxWidth().height(PotHeight).background(colors.surfaceContainerHigh, CardShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = PlacePictures.PotFromBelow,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(PotSize),
        )
    }
}

@Composable
internal fun PlaceNote(
    text: String,
    modifier: Modifier = Modifier,
    picture: ImageVector = PlacePictures.Info,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Icon(
            imageVector = picture,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(IconSize),
        )
        Column(modifier = Modifier.weight(1f)) { OptionDetail(text) }
    }
}
