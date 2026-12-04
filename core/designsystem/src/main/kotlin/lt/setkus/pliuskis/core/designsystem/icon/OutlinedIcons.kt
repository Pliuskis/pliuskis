package lt.setkus.pliuskis.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

// Icons from the Material Outlined set (Material icons, Apache License 2.0), as their 24x24 SVG path data, for the
// first-launch screens: the outline style matches the Figma design of those screens.

private const val VIEWPORT = 24f
private const val SLASH_WIDTH = 2f
private const val SLASH_START = 3f
private const val SLASH_END = 21f

private const val CAMERA_PATH =
    "M14.12,4l1.83,2H20v12H4V6h4.05l1.83,-2h4.24M15,2H9L7.17,4H4c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h16" +
        "c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2h-3.17L15,2zM12,9c1.65,0 3,1.35 3,3s-1.35,3 -3,3 -3,-1.35 -3,-3 " +
        "1.35,-3 3,-3m0,-2c-2.76,0 -5,2.24 -5,5s2.24,5 5,5 5,-2.24 5,-5 -2.24,-5 -5,-5z"

private const val IMAGE_PATH =
    "M19,5v14H5V5h14m0,-2H5c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5c0,-1.1 -0.9,-2 -2,-2z" +
        "m-4.86,8.86l-3,3.87L9,13.14 6,17h12l-3.86,-5.14z"

private const val LOCK_PATH =
    "M18,8h-1V6c0,-2.76 -2.24,-5 -5,-5S7,3.24 7,6v2H6c-1.1,0 -2,0.9 -2,2v10c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V10" +
        "c0,-1.1 -0.9,-2 -2,-2zM9,6c0,-1.66 1.34,-3 3,-3s3,1.34 3,3v2H9V6zM18,20H6V10h12v10zM12,17c1.1,0 2,-0.9 2,-2" +
        "s-0.9,-2 -2,-2 -2,0.9 -2,2 0.9,2 2,2z"

private fun outlinedIcon(name: String, pathData: String, slashed: Boolean = false): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = VIEWPORT.dp,
        defaultHeight = VIEWPORT.dp,
        viewportWidth = VIEWPORT,
        viewportHeight = VIEWPORT,
    ).apply {
        addPath(pathData = addPathNodes(pathData), fill = SolidColor(Color.Black))
        if (slashed) {
            path(stroke = SolidColor(Color.Black), strokeLineWidth = SLASH_WIDTH, strokeLineCap = StrokeCap.Round) {
                moveTo(SLASH_START, SLASH_START)
                lineTo(SLASH_END, SLASH_END)
            }
        }
    }.build()

internal val OutlinedPhotoCamera: ImageVector by lazy { outlinedIcon("Outlined.PhotoCamera", CAMERA_PATH) }

/** The outlined camera with a slash across it: camera access is off. */
internal val OutlinedNoPhotography: ImageVector by lazy {
    outlinedIcon("Outlined.NoPhotography", CAMERA_PATH, slashed = true)
}

internal val OutlinedImage: ImageVector by lazy { outlinedIcon("Outlined.Image", IMAGE_PATH) }

internal val OutlinedLock: ImageVector by lazy { outlinedIcon("Outlined.Lock", LOCK_PATH) }
