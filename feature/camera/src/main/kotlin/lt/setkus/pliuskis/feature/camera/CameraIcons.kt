package lt.setkus.pliuskis.feature.camera

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val VIEWPORT = 24f
private const val CENTER = 12f
private const val SUN_RADIUS = 4f
private const val SUN_DIAMETER = 2 * SUN_RADIUS
private const val RAY_START = 7f
private const val RAY_END = 9.5f
private const val RAY_COUNT = 8
private const val STROKE_WIDTH = 2f

private const val FLASH_ON_PATH = "M7,2v11h3v9l7,-12h-4l4,-8z"

private const val FLASH_OFF_PATH =
    "M3.27,3L2,4.27l5,5V13h3v9l3.58,-6.14L17.73,20 19,18.73 3.27,3zM17,10h-4l4,-8H7v2.18l8.46,8.46L17,10z"

private const val OPEN_IN_FULL_PATH = "M21,11V3h-8l3.29,3.29l-10,10L3,13v8h8l-3.29,-3.29l10,-10L21,11z"

private fun icon(
    name: String,
    build: ImageVector.Builder.() -> Unit,
): ImageVector =
    ImageVector
        .Builder(
            name = name,
            defaultWidth = VIEWPORT.dp,
            defaultHeight = VIEWPORT.dp,
            viewportWidth = VIEWPORT,
            viewportHeight = VIEWPORT,
        ).apply(build)
        .build()

private fun filledIcon(
    name: String,
    pathData: String,
): ImageVector = icon(name) { addPath(pathData = addPathNodes(pathData), fill = SolidColor(Color.Black)) }

internal object CameraIcons {
    val FlashOn: ImageVector by lazy { filledIcon("Camera.FlashOn", FLASH_ON_PATH) }

    val FlashOff: ImageVector by lazy { filledIcon("Camera.FlashOff", FLASH_OFF_PATH) }

    val StepCloser: ImageVector by lazy { filledIcon("Camera.StepCloser", OPEN_IN_FULL_PATH) }

    val Light: ImageVector by lazy {
        icon("Camera.Light") {
            path(stroke = SolidColor(Color.Black), strokeLineWidth = STROKE_WIDTH) {
                moveTo(CENTER - SUN_RADIUS, CENTER)
                arcToRelative(SUN_RADIUS, SUN_RADIUS, 0f, true, true, SUN_DIAMETER, 0f)
                arcToRelative(SUN_RADIUS, SUN_RADIUS, 0f, true, true, -SUN_DIAMETER, 0f)
                close()
            }
            path(stroke = SolidColor(Color.Black), strokeLineWidth = STROKE_WIDTH, strokeLineCap = StrokeCap.Round) {
                repeat(RAY_COUNT) { ray ->
                    val angle = 2 * PI * ray / RAY_COUNT
                    moveTo(CENTER + RAY_START * cos(angle).toFloat(), CENTER + RAY_START * sin(angle).toFloat())
                    lineTo(CENTER + RAY_END * cos(angle).toFloat(), CENTER + RAY_END * sin(angle).toFloat())
                }
            }
        }
    }
}
