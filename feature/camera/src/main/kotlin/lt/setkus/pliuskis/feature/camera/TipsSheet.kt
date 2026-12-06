package lt.setkus.pliuskis.feature.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing

private val SheetCorner = 28.dp
private val SheetMaxWidth = 640.dp
private val HandleWidth = 32.dp
private val HandleHeight = 4.dp
private val TipBadgeSize = 48.dp
private val TipIconSize = 24.dp
private val TryAgainHeight = 52.dp
private const val SCRIM_ALPHA = 0.5f
private const val HANDLE_ALPHA = 0.4f

@Composable
internal fun TipsSheet(onTryAgain: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = SCRIM_ALPHA))
                .pointerInput(Unit) { detectTapGestures { } }
        )
        Surface(
            modifier = Modifier
                .widthIn(max = SheetMaxWidth)
                .fillMaxWidth(),
            shape = RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            SheetContent(onTryAgain = onTryAgain)
        }
    }
}

@Composable
private fun SheetContent(onTryAgain: () -> Unit) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(BottomEdges))
                .padding(start = Spacing.md, top = Spacing.xs, end = Spacing.md, bottom = Spacing.md)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = HandleWidth, height = HandleHeight)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = HANDLE_ALPHA), CircleShape)
            )
            Spacer(modifier = Modifier.height(Spacing.md))
            Text(
                text = stringResource(R.string.camera_tips_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(modifier = Modifier.height(Spacing.xs))
            Text(
                text = stringResource(R.string.camera_tips_message),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(Spacing.md))
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Tip(
                    icon = CameraIcons.Light,
                    title = stringResource(R.string.camera_tip_light_title),
                    text = stringResource(R.string.camera_tip_light_text)
                )
                Tip(
                    icon = CameraIcons.StepCloser,
                    title = stringResource(R.string.camera_tip_closer_title),
                    text = stringResource(R.string.camera_tip_closer_text)
                )
                Tip(
                    icon = PliuskisIcons.Plant,
                    title = stringResource(R.string.camera_tip_one_plant_title),
                    text = stringResource(R.string.camera_tip_one_plant_text)
                )
            }
            Spacer(modifier = Modifier.height(Spacing.lg))
            Button(
                onClick = onTryAgain,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = TryAgainHeight)
            ) {
                Text(text = stringResource(R.string.camera_try_again), style = MaterialTheme.typography.titleMedium)
            }
        }
}

@Composable
private fun Tip(icon: ImageVector, title: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Box(
            modifier = Modifier
                .size(TipBadgeSize)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(TipIconSize)
            )
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
