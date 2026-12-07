package lt.setkus.pliuskis.feature.signin

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val LOGO_FILE_ASPECT_RATIO = 31f / 44f

private val LogoFileWidth = ButtonHeight * LOGO_FILE_ASPECT_RATIO
private val SidePadding = 16.dp
private val TitleSize = 22.sp

private class AppleButtonColors(val fill: Color, val content: Color)

@Composable
internal fun AppleSignInButton(enabled: Boolean, inProgress: Boolean, onClick: () -> Unit) {
    val colors = appleButtonColors()
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.fill,
            contentColor = colors.content,
            disabledContainerColor = colors.fill.copy(alpha = DISABLED_ALPHA),
            disabledContentColor = colors.content.copy(alpha = DISABLED_ALPHA)
        ),
        contentPadding = PaddingValues(horizontal = SidePadding),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ButtonHeight)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(LogoFileWidth)
                .height(ButtonHeight)
        ) {
            if (inProgress) {
                ButtonProgress(color = colors.content)
            } else {
                Icon(
                    painter = painterResource(R.drawable.apple_logo_left_aligned_medium),
                    contentDescription = null,
                    modifier = Modifier
                        .width(LogoFileWidth)
                        .height(ButtonHeight)
                )
            }
        }
        Text(
            text = stringResource(R.string.landing_sign_in_apple),
            fontWeight = FontWeight.Medium,
            fontSize = TitleSize
        )
    }
}

@Composable
private fun appleButtonColors(): AppleButtonColors {
    return if (isDarkSurface()) {
        AppleButtonColors(fill = Color.White, content = Color.Black)
    } else {
        AppleButtonColors(fill = Color.Black, content = Color.White)
    }
}
