package lt.setkus.pliuskis.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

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

private const val SUN_PATH =
    "M6.76,4.84l-1.8,-1.79 -1.41,1.41 1.79,1.79 1.42,-1.41zM4,10.5H1v2h3v-2zM13,0.55h-2V3.5h2V0.55zM20.45,4.46" +
        "l-1.41,-1.41 -1.79,1.79 1.41,1.41 1.79,-1.79zM17.24,18.16l1.79,1.8 1.41,-1.41 -1.8,-1.79 -1.4,1.4z" +
        "M20,10.5v2h3v-2h-3zM12,5.5c-3.31,0 -6,2.69 -6,6s2.69,6 6,6 6,-2.69 6,-6 -2.69,-6 -6,-6z" +
        "M12,15.5c-2.21,0 -4,-1.79 -4,-4" +
        "s1.79,-4 4,-4 4,1.79 4,4 -1.79,4 -4,4zM11,19.5h2v2.95h-2V19.5zM3.55,18.54l1.41,1.41 1.79,-1.8 -1.41,-1.41" +
        " -1.79,1.8z"

private const val OPEN_IN_FULL_PATH = "M21,11V3h-8l3.29,3.29 -10,10L3,13v8h8l-3.29,-3.29 10,-10z"

private const val SCHEDULE_PATH =
    "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 " +
        "-8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8zM12.5,7H11v6l5.25,3.15 0.75,-1.23 -4.5,-2.67z"

private const val FLAG_PATH =
    "M14.4,6L14,4H5v17h2v-7h5.6l0.4,2h7V6H14.4zM18,14h-4.6l-0.4,-2H7V6h5.6l0.4,2H18V14z"

private fun outlinedIcon(
    name: String,
    pathData: String,
    slashed: Boolean = false,
): ImageVector =
    ImageVector
        .Builder(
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

internal val OutlinedNoPhotography: ImageVector by lazy {
    outlinedIcon("Outlined.NoPhotography", CAMERA_PATH, slashed = true)
}

internal val OutlinedImage: ImageVector by lazy { outlinedIcon("Outlined.Image", IMAGE_PATH) }

internal val OutlinedLock: ImageVector by lazy { outlinedIcon("Outlined.Lock", LOCK_PATH) }

internal val OutlinedWbSunny: ImageVector by lazy { outlinedIcon("Outlined.WbSunny", SUN_PATH) }

internal val OutlinedOpenInFull: ImageVector by lazy { outlinedIcon("Outlined.OpenInFull", OPEN_IN_FULL_PATH) }

internal val OutlinedSchedule: ImageVector by lazy { outlinedIcon("Outlined.Schedule", SCHEDULE_PATH) }

internal val OutlinedFlag: ImageVector by lazy { outlinedIcon("Outlined.Flag", FLAG_PATH) }
