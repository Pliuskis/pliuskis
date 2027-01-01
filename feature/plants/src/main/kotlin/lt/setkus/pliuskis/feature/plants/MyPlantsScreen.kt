package lt.setkus.pliuskis.feature.plants

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.designsystem.component.ErrorScreen
import lt.setkus.pliuskis.core.designsystem.component.PliuskisLoading
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.plants.MyPlantsState
import lt.setkus.pliuskis.core.presentation.plants.PlantListItem
import kotlin.math.max

private val MinColumnWidth = 136.dp
val MyPlantsScanSpace = 88.dp

@Suppress("LongParameterList")
@Composable
fun MyPlantsScreen(
    state: MyPlantsState,
    loadPhoto: suspend (String) -> ByteArray?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onScanPlant: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            IconButton(
                onClick = onBack,
                modifier =
                    Modifier
                        .padding(start = Spacing.xxs, top = Spacing.xxs)
                        .size(Spacing.minTouchTarget),
            ) {
                Icon(imageVector = PliuskisIcons.Back, contentDescription = stringResource(R.string.my_plants_back))
            }
            when (state) {
                MyPlantsState.Loading ->
                    PliuskisLoading(
                        contentDescription = stringResource(R.string.my_plants_loading),
                    )

                MyPlantsState.Error ->
                    ErrorScreen(
                        title = stringResource(R.string.my_plants_failed_title),
                        message = stringResource(R.string.my_plants_failed_message),
                        actionLabel = stringResource(R.string.my_plants_try_again),
                        onAction = onRetry,
                    )

                is MyPlantsState.Content -> PlantGrid(plants = state.plants, loadPhoto = loadPhoto)
            }
        }
        ScanButton(
            onClick = onScanPlant,
            modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.screenMargin),
        )
    }
}

@Composable
private fun ScanButton(
    onClick: () -> Unit,
    modifier: Modifier,
) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = modifier.testTag("myPlantsScan"),
        shape = CircleShape,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Icon(imageVector = PliuskisIcons.Camera, contentDescription = null)
        Text(
            text = stringResource(R.string.my_plants_scan),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = Spacing.sm),
        )
    }
}

private data class EqualColumns(
    private val minWidth: Dp,
) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(
        availableSize: Int,
        spacing: Int,
    ): List<Int> {
        val count = max((availableSize + spacing) / (minWidth.roundToPx() + spacing), 1)
        return List(count) { (availableSize - spacing * (count - 1)) / count }
    }
}

@Composable
private fun PlantGrid(
    plants: List<PlantListItem>,
    loadPhoto: suspend (String) -> ByteArray?,
) {
    val fontScale = LocalDensity.current.fontScale
    LazyVerticalGrid(
        columns = EqualColumns(minWidth = MinColumnWidth * fontScale),
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                start = Spacing.screenMargin,
                end = Spacing.screenMargin,
                bottom = MyPlantsScanSpace,
            ),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Header(count = plants.size)
        }
        items(plants, key = { it.id }) { plant ->
            PlantItem(plant = plant, loadPhoto = loadPhoto)
        }
    }
}

@Composable
private fun Header(count: Int) {
    Column(
        modifier = Modifier.padding(bottom = Spacing.xxs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
    ) {
        Text(
            text = stringResource(R.string.my_plants_title),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = pluralStringResource(R.plurals.my_plants_count, count, count),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlantItem(
    plant: PlantListItem,
    loadPhoto: suspend (String) -> ByteArray?,
) {
    BoxWithConstraints {
        val widthPx = constraints.maxWidth
        val photo by produceState<ImageBitmap?>(initialValue = null, plant.id, widthPx) {
            val heightPx = widthPx * PHOTO_HEIGHT_RATIO / PHOTO_WIDTH_RATIO
            value = loadPhoto(plant.id)?.let { decodePlantPhoto(it, widthPx, heightPx) }?.asImageBitmap()
        }
        PlantCard(plant = plant, photo = photo)
    }
}
