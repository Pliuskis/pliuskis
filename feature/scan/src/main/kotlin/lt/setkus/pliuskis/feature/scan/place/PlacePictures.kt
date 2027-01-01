package lt.setkus.pliuskis.feature.scan.place

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private const val LINE = 1.6f
private const val THICK_LINE = 3.4f
private const val WIDE = 96f
private const val TALL = 48f
private const val SMALL = 24f

private fun picture(
    name: String,
    width: Float,
    height: Float,
    lines: String,
    thickLines: String? = null,
): ImageVector =
    ImageVector
        .Builder(name, width.dp, height.dp, width, height)
        .apply {
            listOfNotNull(lines to LINE, thickLines?.let { it to THICK_LINE }).forEach { (path, stroke) ->
                addPath(
                    pathData = addPathNodes(path),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = stroke,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

internal object PlacePictures {
    val North: ImageVector by lazy {
        picture(
            name = "Place.North",
            width = WIDE,
            height = TALL,
            lines =
                "M35,13h26v26h-26zM48,13v26M35,26h26M66,8h3M72,8h3M78,8h3M63,13h3M69,13h3M75,13h3",
        )
    }

    val East: ImageVector by lazy {
        picture(
            name = "Place.East",
            width = WIDE,
            height = TALL,
            lines =
                "M41,13h26v26h-26zM54,13v26M41,26h26M24,31a5,5 0 1 1 10,0a5,5 0 1 1 -10,0M29,23v-4M23,25l" +
                    "-3,-3M21,31h-4M23,37l-3,3",
        )
    }

    val South: ImageVector by lazy {
        picture(
            name = "Place.South",
            width = WIDE,
            height = TALL,
            lines =
                "M35,18h26v26h-26zM48,18v26M35,31h26M43,8a5,5 0 1 1 10,0a5,5 0 1 1 -10,0M40,8h-4M56,8h4",
        )
    }

    val West: ImageVector by lazy {
        picture(
            name = "Place.West",
            width = WIDE,
            height = TALL,
            lines =
                "M29,13h26v26h-26zM42,13v26M29,26h26M62,33a5,5 0 1 1 10,0a5,5 0 1 1 -10,0M67,25v-4M73,27l" +
                    "3,-3M75,33h4M73,39l3,3",
        )
    }

    val OnTheSill: ImageVector by lazy {
        picture(
            name = "Place.OnTheSill",
            width = WIDE,
            height = TALL,
            lines =
                "M8,8h8v24h-8zM4,46h88M16,32h10M15,23h12l-2,9h-8zM21,23v-10",
        )
    }

    val NearWindow: ImageVector by lazy {
        picture(
            name = "Place.NearWindow",
            width = WIDE,
            height = TALL,
            lines =
                "M8,8h8v24h-8zM4,46h88M42,37h12l-2,9h-8zM48,37v-10",
        )
    }

    val FarFromWindow: ImageVector by lazy {
        picture(
            name = "Place.FarFromWindow",
            width = WIDE,
            height = TALL,
            lines =
                "M8,8h8v24h-8zM4,46h88M74,37h12l-2,9h-8zM80,37v-10",
        )
    }

    val Cool: ImageVector by lazy {
        picture(
            name = "Place.Cool",
            width = TALL,
            height = TALL,
            lines =
                "M20,31V9a4,4 0 0 1 8,0v22a7,7 0 1 1 -8,0zM33,10h6M33,17h4M33,24h6",
            thickLines = "M24,37v-8",
        )
    }

    val Comfortable: ImageVector by lazy {
        picture(
            name = "Place.Comfortable",
            width = TALL,
            height = TALL,
            lines =
                "M20,31V9a4,4 0 0 1 8,0v22a7,7 0 1 1 -8,0zM33,10h6M33,17h4M33,24h6",
            thickLines = "M24,37v-17",
        )
    }

    val Warm: ImageVector by lazy {
        picture(
            name = "Place.Warm",
            width = TALL,
            height = TALL,
            lines =
                "M20,31V9a4,4 0 0 1 8,0v22a7,7 0 1 1 -8,0zM33,10h6M33,17h4M33,24h6",
            thickLines = "M24,37v-27",
        )
    }

    val HoleYes: ImageVector by lazy {
        picture(
            name = "Place.HoleYes",
            width = WIDE,
            height = TALL,
            lines =
                "M30,16h36l-5,20h-9M44,36h-9l-5,-20M27,10h42v6h-42zM48,38c-2,3 -3,4 -3,5.5a3,3 0 0 0 6,0c" +
                    "0,-1.5 -1,-2.5 -3,-5.5z",
        )
    }

    val HoleNo: ImageVector by lazy {
        picture(
            name = "Place.HoleNo",
            width = WIDE,
            height = TALL,
            lines =
                "M30,16h36l-5,22h-26zM27,10h42v6h-42zM36,30c3,-2 5,-2 8,0s5,2 8,0s5,-2 8,0",
        )
    }

    val Cat: ImageVector by lazy {
        picture(
            name = "Place.Cat",
            width = TALL,
            height = TALL,
            lines =
                "M12,24V9l7,6h10l7,-6v15a12,12 0 0 1 -24,0zM19,23v1M29,23v1M24,28v2M20,32c2,1.5 3,0 4,-2c" +
                    "1,2 2,3.5 4,2M8,27h6M8,32h6M34,27h6M34,32h6",
        )
    }

    val Dog: ImageVector by lazy {
        picture(
            name = "Place.Dog",
            width = TALL,
            height = TALL,
            lines =
                "M14,14c3,-4 17,-4 20,0v14c0,14 -20,14 -20,0zM14,14c-7,-1 -9,8 -7,15c4,1 6,-2 7,-5M34,14c" +
                    "7,-1 9,8 7,15c-4,1 -6,-2 -7,-5M20,22v1M28,22v1M22,29h4l-2,3zM24,32v2",
        )
    }

    val Child: ImageVector by lazy {
        picture(
            name = "Place.Child",
            width = TALL,
            height = TALL,
            lines =
                "M10,25a14,14 0 1 1 28,0a14,14 0 1 1 -28,0M24,11c-4,2 -3,7 1,6M19,24v1M29,24v1M18,30c3,4 " +
                    "9,4 12,0",
        )
    }

    val Nobody: ImageVector by lazy {
        picture(
            name = "Place.Nobody",
            width = TALL,
            height = TALL,
            lines =
                "M8,24l16,-14l16,14M12,21v18h24v-18M21,39v-10h6v10",
        )
    }

    val NotSure: ImageVector by lazy {
        picture(
            name = "Place.NotSure",
            width = SMALL,
            height = SMALL,
            lines =
                "M3,12a9,9 0 1 1 18,0a9,9 0 1 1 -18,0M9.5,9.5a2.5,2.5 0 1 1 3.5,2.3c-0.7,0.3 -1,0.8 -1,1." +
                    "7M12,16.5v0.2",
        )
    }

    val Heater: ImageVector by lazy {
        picture(
            name = "Place.Heater",
            width = SMALL,
            height = SMALL,
            lines =
                "M3,7h18v10h-18zM7.5,7v10M12,7v10M16.5,7v10M5.5,17v2M18.5,17v2",
        )
    }
}
