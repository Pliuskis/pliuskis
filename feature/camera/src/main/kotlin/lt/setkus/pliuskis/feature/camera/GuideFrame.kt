package lt.setkus.pliuskis.feature.camera

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.presentation.camera.GuideMode

private const val WHOLE_PLANT_WIDTH = 0.64f
private const val WHOLE_PLANT_ASPECT = 1.22f
private const val LEAF_WIDTH = 0.5f
private const val MAX_HEIGHT = 0.56f
private const val CENTER_Y = 0.52f
private val CornerLength = 36.dp
private val CornerStroke = 3.dp

@Composable
internal fun GuideFrame(
    guide: GuideMode,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val frame = frameFor(guide, size)
        drawCorners(frame)
    }
}

private fun frameFor(
    guide: GuideMode,
    area: Size,
): Rect {
    val aspect = if (guide == GuideMode.LEAF) 1f else WHOLE_PLANT_ASPECT
    val preferredWidth = area.width * if (guide == GuideMode.LEAF) LEAF_WIDTH else WHOLE_PLANT_WIDTH
    val height = minOf(preferredWidth * aspect, area.height * MAX_HEIGHT)
    val width = height / aspect
    val center = Offset(area.width / 2, area.height * CENTER_Y)
    return Rect(center.x - width / 2, center.y - height / 2, center.x + width / 2, center.y + height / 2)
}

private fun DrawScope.drawCorners(frame: Rect) {
    val length = minOf(CornerLength.toPx(), frame.width / 2, frame.height / 2)
    val stroke = CornerStroke.toPx()
    val corners =
        listOf(
            Triple(frame.topLeft, 1f, 1f),
            Triple(frame.topRight, -1f, 1f),
            Triple(frame.bottomLeft, 1f, -1f),
            Triple(frame.bottomRight, -1f, -1f),
        )
    corners.forEach { (corner, horizontal, vertical) ->
        drawLine(Color.White, corner, corner + Offset(length * horizontal, 0f), stroke, StrokeCap.Square)
        drawLine(Color.White, corner, corner + Offset(0f, length * vertical), stroke, StrokeCap.Square)
    }
}
