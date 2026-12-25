package lt.setkus.pliuskis.main

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.data.util.NetworkConnectivity
import lt.setkus.pliuskis.notification.readyScanOpening
import lt.setkus.pliuskis.ui.PliuskisApp
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
    private val networkConnectivity by inject<NetworkConnectivity>()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        val readyScanOpening = if (savedInstanceState == null) intent.readyScanOpening() else null

        setContent {
            val darkTheme = isSystemInDarkTheme()

            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle =
                        SystemBarStyle.auto(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                        ) { darkTheme },
                    navigationBarStyle =
                        SystemBarStyle.auto(
                            lightScrim,
                            darkScrim,
                        ) { darkTheme },
                )
                onDispose {}
            }

            PliuskisTheme(darkTheme = darkTheme) {
                PliuskisApp(connectivityMonitor = networkConnectivity, readyScanOpening = readyScanOpening)
            }
        }
    }
}

private const val LIGHT_ALPHA = 0xe6
private const val LIGHT_RGB = 0xFF

private val lightScrim = android.graphics.Color.argb(LIGHT_ALPHA, LIGHT_RGB, LIGHT_RGB, LIGHT_RGB)

private const val DARK_ALPHA = 0x80
private const val DARK_RGB = 0x1b

private val darkScrim = android.graphics.Color.argb(DARK_ALPHA, DARK_RGB, DARK_RGB, DARK_RGB)
