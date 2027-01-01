package lt.setkus.pliuskis.feature.plants

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.plants.MyPlantsState
import lt.setkus.pliuskis.core.presentation.plants.PlantListItem
import java.io.ByteArrayOutputStream

internal const val AREA_TAG = "my-plants-area"
internal const val ITEM_TAG = "myPlantsItem"
internal const val PHOTO_TAG = "myPlantsPhoto"
internal const val PLACEHOLDER_TAG = "myPlantsPlaceholder"

internal val MONTY = PlantListItem(id = "monty", name = "Monty", secondLine = "Monstera")
internal val SNAKE = PlantListItem(id = "snake", name = "Snake plant", secondLine = "Dracaena trifasciata")
internal val ZAMIA = PlantListItem(id = "zamia", name = "Zamioculcas zamiifolia", secondLine = null)

internal fun content(vararg plants: PlantListItem) = MyPlantsState.Content(plants.toList())

internal fun imageBytes(
    width: Int,
    height: Int,
    color: Int,
): ByteArray {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    bitmap.eraseColor(color)
    val output = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
    bitmap.recycle()
    return output.toByteArray()
}

@Suppress("LongParameterList")
internal fun ComposeContentTestRule.showMyPlants(
    state: () -> MyPlantsState,
    loadPhoto: suspend (String) -> ByteArray? = { null },
    widthDp: Int = 390,
    heightDp: Int = 800,
    fontScale: Float = 1f,
    onBack: () -> Unit = {},
    onRetry: () -> Unit = {},
    onScanPlant: () -> Unit = {},
) {
    setContent {
        FittingArea(widthDp, heightDp, fontScale) {
            PliuskisTheme(darkTheme = false) {
                PliuskisBackground {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        Box(modifier = Modifier.requiredSize(widthDp.dp, heightDp.dp).testTag(AREA_TAG)) {
                            MyPlantsScreen(
                                state = state(),
                                loadPhoto = loadPhoto,
                                onBack = onBack,
                                onRetry = onRetry,
                                onScanPlant = onScanPlant,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FittingArea(
    widthDp: Int,
    heightDp: Int,
    fontScale: Float,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val fittingDensity =
            minOf(
                LocalDensity.current.density,
                constraints.maxWidth / widthDp.toFloat(),
                constraints.maxHeight / heightDp.toFloat(),
            )
        CompositionLocalProvider(LocalDensity provides Density(fittingDensity, fontScale), content = content)
    }
}

internal fun SemanticsNode.unclippedBounds(): Rect = Rect(positionInRoot, size.toSize())

internal fun ComposeContentTestRule.areaBounds(): Rect = onNodeWithTag(AREA_TAG).fetchSemanticsNode().unclippedBounds()

private fun hasItemNamed(name: String): SemanticsMatcher =
    hasTestTag(ITEM_TAG) and
        SemanticsMatcher("is named '$name'") { node ->
            node.config
                .getOrNull(SemanticsProperties.Text)
                ?.firstOrNull()
                ?.text == name
        }

internal fun ComposeContentTestRule.itemBounds(name: String): Rect =
    onNode(hasItemNamed(name)).fetchSemanticsNode().unclippedBounds()

internal fun ComposeContentTestRule.scrollToItem(name: String) {
    val item = hasItemNamed(name)
    onNode(hasScrollToNodeAction()).performScrollToNode(item)
    onNode(item).performScrollTo()
    waitForIdle()
}

internal fun SemanticsNode.isWhollyVisibleIn(
    area: Rect,
    tolerancePx: Float = 1f,
): Boolean {
    val whole = unclippedBounds()
    return listOf(area, boundsInRoot).all {
        whole.left >= it.left - tolerancePx &&
            whole.top >= it.top - tolerancePx &&
            whole.right <= it.right + tolerancePx &&
            whole.bottom <= it.bottom + tolerancePx
    }
}

internal fun SemanticsNode.textLayout(): TextLayoutResult? {
    val results = mutableListOf<TextLayoutResult>()
    config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
    return results.firstOrNull()
}

internal fun TextLayoutResult.isCutOff(tolerancePx: Float = 1f): Boolean =
    multiParagraph.didExceedMaxLines ||
        multiParagraph.height > size.height + tolerancePx ||
        (0 until lineCount).any {
            isLineEllipsized(it) || getLineLeft(it) < -tolerancePx || getLineRight(it) > size.width + tolerancePx
        }
