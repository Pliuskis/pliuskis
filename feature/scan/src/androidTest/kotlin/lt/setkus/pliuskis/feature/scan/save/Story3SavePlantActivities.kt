package lt.setkus.pliuskis.feature.scan.save

import android.content.Context
import android.content.res.Configuration
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.activity.ComponentActivity

internal const val LARGE_TEXT_WIDTH_DP = 320
internal const val LARGE_TEXT_FONT_SCALE = 2f
private const val TALL_SCREEN_HEIGHT_DP = 1100

private fun realMetrics(context: Context): DisplayMetrics {
    val metrics = DisplayMetrics()
    val windows = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    @Suppress("DEPRECATION")
    windows.defaultDisplay.getRealMetrics(metrics)
    return metrics
}

private fun Context.withScreen(
    densityDpi: (DisplayMetrics) -> Int,
    fontScale: Float,
): Context {
    val metrics = realMetrics(this)
    val configuration = Configuration(resources.configuration)
    val dpi = densityDpi(metrics)
    configuration.densityDpi = dpi
    configuration.fontScale = fontScale
    configuration.screenWidthDp = metrics.widthPixels * DisplayMetrics.DENSITY_DEFAULT / dpi
    configuration.screenHeightDp = metrics.heightPixels * DisplayMetrics.DENSITY_DEFAULT / dpi
    configuration.smallestScreenWidthDp = minOf(configuration.screenWidthDp, configuration.screenHeightDp)
    return createConfigurationContext(configuration)
}

class Story3LargeTextActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(
            newBase.withScreen(
                densityDpi = { it.widthPixels * DisplayMetrics.DENSITY_DEFAULT / LARGE_TEXT_WIDTH_DP },
                fontScale = LARGE_TEXT_FONT_SCALE,
            ),
        )
    }
}

class Story3TallScreenActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(
            newBase.withScreen(
                densityDpi = { it.heightPixels * DisplayMetrics.DENSITY_DEFAULT / TALL_SCREEN_HEIGHT_DP },
                fontScale = 1f,
            ),
        )
    }
}
