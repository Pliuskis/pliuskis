package lt.setkus.pliuskis.feature.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.camera.CameraUiState
import lt.setkus.pliuskis.core.presentation.camera.GuideMode

internal val OverlayColor = Color.Black.copy(alpha = 0.6f)
internal val TopEdges = WindowInsetsSides.Top + WindowInsetsSides.Horizontal
internal val BottomEdges = WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
private val ShutterSize = 76.dp
private val ShutterRing = 4.dp
private val ShutterGap = 6.dp
private val ShutterRowHeight = 84.dp
private val IdentifyHeight = 52.dp
internal const val DISABLED_ALPHA = 0.38f

@Suppress("LongParameterList")
@Composable
fun CameraScreen(
    state: CameraUiState,
    cameraAvailable: Boolean,
    preview: @Composable () -> Unit,
    onSelectGuide: (GuideMode) -> Unit,
    onToggleFlash: () -> Unit,
    onTakePhoto: () -> Unit,
    onChooseFromGallery: () -> Unit,
    onRemovePhoto: (Int) -> Unit,
    onIdentify: () -> Unit,
    onTryAgain: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    flashAvailable: Boolean = true,
) {
    Box(modifier = modifier.fillMaxSize()) {
        PliuskisTheme(darkTheme = true) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest),
            ) {
                Viewfinder(
                    state = state,
                    cameraAvailable = cameraAvailable,
                    showFlash = cameraAvailable && flashAvailable,
                    preview = preview,
                    onSelectGuide = onSelectGuide,
                    onToggleFlash = onToggleFlash,
                    onClose = onClose,
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                )
                ControlPanel(
                    state = state,
                    cameraAvailable = cameraAvailable,
                    onTakePhoto = onTakePhoto,
                    onChooseFromGallery = onChooseFromGallery,
                    onRemovePhoto = onRemovePhoto,
                    onIdentify = onIdentify,
                )
            }
        }
        if (state.tipsVisible) {
            TipsSheet(onTryAgain = onTryAgain)
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun ControlPanel(
    state: CameraUiState,
    cameraAvailable: Boolean,
    onTakePhoto: () -> Unit,
    onChooseFromGallery: () -> Unit,
    onRemovePhoto: (Int) -> Unit,
    onIdentify: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(BottomEdges))
                .padding(horizontal = Spacing.md, vertical = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        PhotoStrip(photos = state.photos, capacity = state.capacity, onRemovePhoto = onRemovePhoto)
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(ShutterRowHeight),
        ) {
            OverlayIconButton(
                icon = PliuskisIcons.Gallery,
                label = stringResource(R.string.camera_choose_from_gallery),
                onClick = onChooseFromGallery,
                enabled = state.canAddPhoto,
                modifier = Modifier.align(Alignment.CenterStart),
            )
            if (cameraAvailable) {
                Shutter(
                    enabled = state.canAddPhoto,
                    onClick = onTakePhoto,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
        Button(
            onClick = onIdentify,
            enabled = state.canIdentify,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = IdentifyHeight),
        ) {
            Text(text = identifyLabel(state.photos.size), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun identifyLabel(count: Int): String =
    if (count == 0) {
        stringResource(R.string.camera_identify)
    } else {
        pluralStringResource(R.plurals.camera_identify_count, count, count)
    }

@Composable
private fun Shutter(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.camera_take_photo)
    val color = if (enabled) Color.White else Color.White.copy(alpha = DISABLED_ALPHA)
    Box(
        modifier =
            modifier
                .size(ShutterSize)
                .clip(CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label }
                .border(ShutterRing, color, CircleShape)
                .padding(ShutterRing + ShutterGap)
                .background(color, CircleShape),
    )
}
