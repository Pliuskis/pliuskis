package lt.setkus.pliuskis.feature.signin

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource

private const val LOGO_FILE_HEIGHT = 44f
private const val GLYPH_CENTRE_Y = 20f

private val GlyphCentringOffset = ButtonHeight * ((LOGO_FILE_HEIGHT / 2 - GLYPH_CENTRE_Y) / LOGO_FILE_HEIGHT)

@Composable
internal fun AppleSignInButton(
    enabled: Boolean,
    inProgress: Boolean,
    onClick: () -> Unit,
) {
    SignInButton(
        title = stringResource(R.string.landing_sign_in_apple),
        enabled = enabled,
        inProgress = inProgress,
        onClick = onClick,
    ) { contentColor ->
        Icon(
            painter = painterResource(R.drawable.apple_logo_left_aligned_medium),
            contentDescription = null,
            tint = contentColor,
            modifier =
                Modifier
                    .width(LogoSlotWidth)
                    .height(ButtonHeight)
                    .offset(y = GlyphCentringOffset),
        )
    }
}
