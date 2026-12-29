package lt.setkus.pliuskis.feature.plants

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.plants.PlantListItem

internal const val PHOTO_WIDTH_RATIO = 3
internal const val PHOTO_HEIGHT_RATIO = 2
private const val DARK_LUMINANCE = 0.5f
private val PlaceholderIconSize = 40.dp

@Composable
fun PlantCard(
    plant: PlantListItem,
    photo: ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < DARK_LUMINANCE
    Card(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("myPlantsItem")
                .semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.large,
        colors =
            CardDefaults.cardColors(
                containerColor = if (dark) colors.surfaceContainerHigh else colors.surfaceContainerLowest,
                contentColor = colors.onSurface,
            ),
    ) {
        PhotoFrame(photo)
        Column(
            modifier = Modifier.padding(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            Text(text = plant.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            plant.secondLine?.let {
                Text(text = it, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PhotoFrame(photo: ImageBitmap?) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .aspectRatio(PHOTO_WIDTH_RATIO.toFloat() / PHOTO_HEIGHT_RATIO)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .testTag(if (photo == null) "myPlantsPlaceholder" else "myPlantsPhoto"),
        contentAlignment = Alignment.Center,
    ) {
        if (photo == null) {
            Icon(
                imageVector = PliuskisIcons.Plant,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(PlaceholderIconSize),
            )
        } else {
            Image(
                bitmap = photo,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
