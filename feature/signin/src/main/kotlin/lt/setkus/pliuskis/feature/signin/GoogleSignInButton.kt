package lt.setkus.pliuskis.feature.signin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val LIGHT_FILL = 0xFFFFFFFF
private const val LIGHT_STROKE = 0xFF747775
private const val LIGHT_TEXT = 0xFF1F1F1F
private const val DARK_FILL = 0xFF131314
private const val DARK_STROKE = 0xFF8E918F
private const val DARK_TEXT = 0xFFE3E3E3
private const val DISABLED_ALPHA = 0.38f
private const val HALF_LUMINANCE = 0.5f

private val LogoSize = 26.dp
private val LogoGap = 13.dp
private val SidePadding = 16.dp
private val StrokeWidth = 1.dp
private val FontSize = 18.sp
private val LineHeight = 26.sp
private val GoogleSans = FontFamily(Font(R.font.google_sans_medium, FontWeight.Medium))

private class GoogleButtonColors(val fill: Color, val stroke: Color, val text: Color)

@Composable
internal fun GoogleSignInButton(enabled: Boolean, inProgress: Boolean, onClick: () -> Unit) {
    val colors = googleButtonColors()
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        border = BorderStroke(StrokeWidth, colors.stroke),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.fill,
            contentColor = colors.text,
            disabledContainerColor = colors.fill.copy(alpha = DISABLED_ALPHA),
            disabledContentColor = colors.text.copy(alpha = DISABLED_ALPHA)
        ),
        contentPadding = PaddingValues(horizontal = SidePadding),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ButtonHeight)
    ) {
        if (inProgress) {
            ButtonProgress(color = colors.text)
        } else {
            Image(
                painter = painterResource(R.drawable.google_g_logo),
                contentDescription = null,
                alpha = if (enabled) 1f else DISABLED_ALPHA,
                modifier = Modifier.size(LogoSize)
            )
        }
        Spacer(modifier = Modifier.width(LogoGap))
        Text(
            text = stringResource(R.string.landing_sign_in_google),
            fontFamily = GoogleSans,
            fontWeight = FontWeight.Medium,
            fontSize = FontSize,
            lineHeight = LineHeight
        )
    }
}

@Composable
private fun googleButtonColors(): GoogleButtonColors {
    val dark = MaterialTheme.colorScheme.surface.luminance() < HALF_LUMINANCE
    return if (dark) {
        GoogleButtonColors(fill = Color(DARK_FILL), stroke = Color(DARK_STROKE), text = Color(DARK_TEXT))
    } else {
        GoogleButtonColors(fill = Color(LIGHT_FILL), stroke = Color(LIGHT_STROKE), text = Color(LIGHT_TEXT))
    }
}
