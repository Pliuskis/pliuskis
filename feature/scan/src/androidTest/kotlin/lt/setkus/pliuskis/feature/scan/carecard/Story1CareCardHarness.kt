package lt.setkus.pliuskis.feature.scan.carecard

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.core.presentation.scan.ReportStatus

internal const val STORY1_AREA_TAG = "story1-care-card-area"

internal fun ComposeContentTestRule.showCareCard(
    card: Story1TestCard,
    state: CareCardState = card.state,
    widthDp: Int = 360,
    heightDp: Int = 800,
    fontScale: Float = 1f,
    darkTheme: Boolean = false,
    onBack: () -> Unit = {},
    onRetry: () -> Unit = {},
    correction: ReportStatus = ReportStatus.IDLE,
    checkedAtFormatter: CheckedAtFormatter = CheckedAtFormatter(),
    uriHandler: UriHandler? = null,
) {
    showCareCardLive(
        target = card.target,
        state = { state },
        correction = { correction },
        widthDp = widthDp,
        heightDp = heightDp,
        fontScale = fontScale,
        darkTheme = darkTheme,
        onBack = onBack,
        onRetry = onRetry,
        checkedAtFormatter = checkedAtFormatter,
        uriHandler = uriHandler,
    )
}

@Suppress("LongParameterList")
internal fun ComposeContentTestRule.showCareCardLive(
    target: CareCardTarget,
    state: () -> CareCardState,
    correction: () -> ReportStatus = { ReportStatus.IDLE },
    widthDp: Int = 360,
    heightDp: Int = 800,
    fontScale: Float = 1f,
    darkTheme: Boolean = false,
    onBack: () -> Unit = {},
    onRetry: () -> Unit = {},
    checkedAtFormatter: CheckedAtFormatter = CheckedAtFormatter(),
    uriHandler: UriHandler? = null,
) {
    setContent {
        FittingArea(widthDp, heightDp, fontScale) {
            CompositionLocalProvider(LocalUriHandler provides (uriHandler ?: LocalUriHandler.current)) {
                PliuskisTheme(darkTheme = darkTheme) {
                    PliuskisBackground {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            Box(modifier = Modifier.requiredSize(widthDp.dp, heightDp.dp).testTag(STORY1_AREA_TAG)) {
                                CareCardScreen(
                                    target = target,
                                    state = state(),
                                    onBack = onBack,
                                    onRetry = onRetry,
                                    modifier = Modifier.fillMaxSize(),
                                    correction = correction(),
                                    checkedAtFormatter = checkedAtFormatter,
                                )
                            }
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

internal val AnyText: SemanticsMatcher = SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)

internal val IsHeading: SemanticsMatcher = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

internal fun ComposeContentTestRule.tile(label: String): SemanticsNodeInteraction = onNode(hasText(label))

internal fun ComposeContentTestRule.heading(text: String): SemanticsNodeInteraction =
    onNode(hasText(text) and IsHeading)

internal fun ComposeContentTestRule.firstText(text: String): SemanticsNodeInteraction =
    onAllNodes(hasText(text), useUnmergedTree = true)[0]

internal fun ComposeContentTestRule.unmergedTexts(): SemanticsNodeInteractionCollection =
    onAllNodes(AnyText, useUnmergedTree = true)

internal fun SemanticsNodeInteraction.texts(): List<String> =
    fetchSemanticsNode()
        .config
        .getOrNull(SemanticsProperties.Text)
        .orEmpty()
        .map { it.text }

internal fun SemanticsNodeInteraction.scrollToUnlessPinned() {
    val pinned =
        generateSequence(fetchSemanticsNode()) { it.parent }
            .any { it.config.getOrNull(SemanticsProperties.TestTag) == "saveToMyPlants" }
    if (!pinned) performScrollTo()
}

internal fun SemanticsNode.unclippedBounds(): Rect = Rect(positionInRoot, size.toSize())

internal fun SemanticsNodeInteraction.bounds(): Rect = fetchSemanticsNode().unclippedBounds()

internal fun SemanticsNode.isWhollyVisibleIn(area: Rect): Boolean {
    val whole = unclippedBounds()
    return whole.isInside(area) && whole.isInside(boundsInRoot)
}

internal fun ComposeContentTestRule.areaBounds(): Rect = onNodeWithTag(STORY1_AREA_TAG).bounds()

internal fun Rect.isInside(
    area: Rect,
    tolerancePx: Float = 1f,
): Boolean =
    left >= area.left - tolerancePx &&
        top >= area.top - tolerancePx &&
        right <= area.right + tolerancePx &&
        bottom <= area.bottom + tolerancePx

internal fun SemanticsNode.textLayout(): TextLayoutResult? {
    val results = mutableListOf<TextLayoutResult>()
    config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
    return results.firstOrNull()
}

internal fun TextLayoutResult.isCutOff(tolerancePx: Float = 1f): Boolean {
    val lines = 0 until lineCount
    return multiParagraph.didExceedMaxLines ||
        multiParagraph.height > size.height + tolerancePx ||
        lines.any { isLineEllipsized(it) } ||
        lines.any { getLineLeft(it) < -tolerancePx || getLineRight(it) > size.width + tolerancePx }
}

internal fun Color.contrastAgainst(background: Color): Double {
    val foreground = compositeOver(background)
    val lighter = maxOf(foreground.luminance(), background.luminance()).toDouble()
    val darker = minOf(foreground.luminance(), background.luminance()).toDouble()
    return (lighter + 0.05) / (darker + 0.05)
}

internal fun Bitmap.dominantColor(): Color {
    val pixels = IntArray(width * height)
    getPixels(pixels, 0, width, 0, 0, width, height)
    val counts = HashMap<Int, Int>()
    pixels.forEach { counts[it] = (counts[it] ?: 0) + 1 }
    val argb = checkNotNull(counts.maxByOrNull { it.value }) { "empty bitmap" }.key
    return Color(argb)
}

internal fun Color.isCloseTo(
    other: Color,
    channelTolerance: Int = 3,
): Boolean {
    val a = toArgb()
    val b = other.toArgb()
    return listOf(16, 8, 0).all { shift ->
        kotlin.math.abs(((a shr shift) and 0xFF) - ((b shr shift) and 0xFF)) <= channelTolerance
    }
}

internal fun SemanticsNodeInteraction.dominantColor(): Color = captureToImage().asAndroidBitmap().dominantColor()
