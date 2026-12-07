package lt.setkus.pliuskis.feature.signin

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.luminance

internal const val DISABLED_ALPHA = 0.38f
private const val HALF_LUMINANCE = 0.5f

@Composable
internal fun isDarkSurface(): Boolean = MaterialTheme.colorScheme.surface.luminance() < HALF_LUMINANCE
