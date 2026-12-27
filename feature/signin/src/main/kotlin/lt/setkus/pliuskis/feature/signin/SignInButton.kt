package lt.setkus.pliuskis.feature.signin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal const val DISABLED_ALPHA = 0.38f
private const val APPLE_LOGO_FILE_ASPECT_RATIO = 31f / 44f

private const val FILL = 0xFF131314
private const val STROKE = 0xFF8E918F
private const val CONTENT = 0xFFE3E3E3

internal val LogoSlotWidth = ButtonHeight * APPLE_LOGO_FILE_ASPECT_RATIO
private val SidePadding = 16.dp
private val StrokeWidth = 1.dp
private val TitleSize = 22.sp
private val GoogleSans = FontFamily(Font(R.font.google_sans_medium, FontWeight.Medium))

@Composable
internal fun SignInButton(
    title: String,
    enabled: Boolean,
    inProgress: Boolean,
    onClick: () -> Unit,
    logo: @Composable (contentColor: Color) -> Unit,
) {
    val fill = Color(FILL)
    val content = Color(CONTENT)
    val contentColor = if (enabled) content else content.copy(alpha = DISABLED_ALPHA)
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        border = BorderStroke(StrokeWidth, Color(STROKE)),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = fill,
                contentColor = content,
                disabledContainerColor = fill.copy(alpha = DISABLED_ALPHA),
                disabledContentColor = contentColor,
            ),
        contentPadding = PaddingValues(horizontal = SidePadding),
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = ButtonHeight),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .width(LogoSlotWidth)
                    .height(ButtonHeight),
        ) {
            if (inProgress) {
                ButtonProgress(color = content)
            } else {
                logo(contentColor)
            }
        }
        Text(
            text = title,
            fontFamily = GoogleSans,
            fontWeight = FontWeight.Medium,
            fontSize = TitleSize,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(LogoSlotWidth))
    }
}
