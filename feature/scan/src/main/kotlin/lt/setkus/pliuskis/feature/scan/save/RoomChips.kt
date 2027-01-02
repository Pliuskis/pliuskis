package lt.setkus.pliuskis.feature.scan.save

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.plants.SavePlantState
import lt.setkus.pliuskis.feature.scan.R

private val ChipIconSize = 18.dp
private val ChipHeight = 44.dp
private val ChipCorner = 12.dp
private val ChipShape = RoundedCornerShape(ChipCorner)
private val ChipBorder = 1.dp
private val DashLength = 4.dp
private val DashGap = 3.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RoomChips(
    state: SavePlantState,
    addRoomFocus: FocusRequester,
    onToggle: (String) -> Unit,
    onOpenNewRoom: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        FieldLabel(stringResource(R.string.save_plant_room))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            state.rooms.forEach { room ->
                RoomChip(room = room, selected = room == state.room, onClick = { onToggle(room) })
            }
            AddRoomChip(onClick = onOpenNewRoom, modifier = Modifier.focusRequester(addRoomFocus))
        }
    }
}

@Composable
private fun RoomChip(
    room: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.heightIn(min = ChipHeight),
        shape = ChipShape,
        label = {
            Text(
                text = room,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else null,
            )
        },
        colors =
            FilterChipDefaults.filterChipColors(
                labelColor = colors.onSurface,
                selectedContainerColor = colors.primaryContainer,
                selectedLabelColor = colors.onPrimaryContainer,
                selectedLeadingIconColor = colors.onPrimaryContainer,
            ),
        border =
            FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = selected,
                borderColor = colors.outline,
                selectedBorderColor = colors.primary,
                selectedBorderWidth = ChipBorder,
            ),
        leadingIcon =
            if (selected) {
                { ChipIcon(PliuskisIcons.Check) }
            } else {
                null
            },
    )
}

@Composable
private fun AddRoomChip(
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            modifier
                .minimumInteractiveComponentSize()
                .dashedBorder(colors.outline)
                .clip(ChipShape)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = ChipHeight)
                .padding(horizontal = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        ChipIcon(PliuskisIcons.Add, colors.primary)
        Text(
            text = stringResource(R.string.save_plant_add_room),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.primary,
        )
    }
}

private fun Modifier.dashedBorder(color: Color): Modifier =
    drawBehind {
        val width = ChipBorder.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(width / 2, width / 2),
            size = Size(size.width - width, size.height - width),
            cornerRadius = CornerRadius(ChipCorner.toPx() - width / 2),
            style =
                Stroke(
                    width = width,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(DashLength.toPx(), DashGap.toPx())),
                ),
        )
    }

@Composable
private fun ChipIcon(
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(ChipIconSize))
}
