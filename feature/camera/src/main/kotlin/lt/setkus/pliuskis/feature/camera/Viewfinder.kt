package lt.setkus.pliuskis.feature.camera

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.camera.CameraUiState
import lt.setkus.pliuskis.core.presentation.camera.FlashMode
import lt.setkus.pliuskis.core.presentation.camera.GuideMode

private val GuideOptionHeight = 40.dp
private val CameraOffIconSize = 40.dp
private val CameraOffMargin = 72.dp

@Suppress("LongParameterList")
@Composable
internal fun Viewfinder(
    state: CameraUiState,
    cameraAvailable: Boolean,
    showFlash: Boolean,
    preview: @Composable () -> Unit,
    onSelectGuide: (GuideMode) -> Unit,
    onToggleFlash: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        if (cameraAvailable) {
            preview()
        } else {
            CameraOff(
                modifier =
                    Modifier
                        .matchParentSize()
                        .background(MaterialTheme.colorScheme.surfaceContainer),
            )
        }
        GuideFrame(guide = state.guide, modifier = Modifier.matchParentSize())
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(TopEdges))
                    .padding(Spacing.xs),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                OverlayIconButton(
                    icon = Icons.Rounded.Close,
                    label = stringResource(R.string.camera_close),
                    onClick = onClose,
                )
                if (showFlash) {
                    FlashButton(flash = state.flash, onToggleFlash = onToggleFlash)
                }
            }
            HintPill(guide = state.guide)
            Spacer(modifier = Modifier.weight(1f))
            GuideSwitch(guide = state.guide, onSelectGuide = onSelectGuide)
            Spacer(modifier = Modifier.height(Spacing.xs))
        }
    }
}

@Composable
private fun CameraOff(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(horizontal = CameraOffMargin),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Icon(
                imageVector = PliuskisIcons.CameraOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(CameraOffIconSize),
            )
            Text(
                text = stringResource(R.string.camera_off_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.camera_off_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun FlashButton(
    flash: FlashMode,
    onToggleFlash: () -> Unit,
) {
    val on = flash == FlashMode.ON
    OverlayIconButton(
        icon = if (on) CameraIcons.FlashOn else CameraIcons.FlashOff,
        label = stringResource(if (on) R.string.camera_flash_on else R.string.camera_flash_off),
        onClick = onToggleFlash,
    )
}

@Composable
internal fun OverlayIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(Spacing.minTouchTarget),
        colors =
            IconButtonDefaults.filledIconButtonColors(
                containerColor = OverlayColor,
                contentColor = Color.White,
                disabledContainerColor = OverlayColor,
                disabledContentColor = Color.White.copy(alpha = DISABLED_ALPHA),
            ),
    ) {
        Icon(imageVector = icon, contentDescription = label)
    }
}

@Composable
private fun HintPill(guide: GuideMode) {
    Text(
        text =
            stringResource(
                if (guide == GuideMode.LEAF) R.string.camera_hint_leaf else R.string.camera_hint_whole_plant,
            ),
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White,
        textAlign = TextAlign.Center,
        modifier =
            Modifier
                .padding(top = Spacing.xs)
                .background(OverlayColor, CircleShape)
                .padding(horizontal = Spacing.sm, vertical = Spacing.xxs + 2.dp),
    )
}

@Composable
private fun GuideSwitch(
    guide: GuideMode,
    onSelectGuide: (GuideMode) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .background(OverlayColor, CircleShape)
                .padding(Spacing.xxs)
                .selectableGroup(),
    ) {
        GuideOption(
            label = stringResource(R.string.camera_guide_whole_plant),
            selected = guide == GuideMode.WHOLE_PLANT,
            onClick = { onSelectGuide(GuideMode.WHOLE_PLANT) },
        )
        GuideOption(
            label = stringResource(R.string.camera_guide_leaf),
            selected = guide == GuideMode.LEAF,
            onClick = { onSelectGuide(GuideMode.LEAF) },
        )
    }
}

@Composable
private fun GuideOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .heightIn(min = GuideOptionHeight)
                .clip(CircleShape)
                .background(if (selected) Color.White else Color.Transparent)
                .selectable(selected = selected, role = Role.Tab, onClick = onClick)
                .padding(horizontal = Spacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.Black else Color.White,
        )
    }
}
