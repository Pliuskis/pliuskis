package lt.setkus.pliuskis.feature.scan.save

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.plants.SavePlantState
import lt.setkus.pliuskis.feature.scan.PrimaryAction
import lt.setkus.pliuskis.feature.scan.R
import lt.setkus.pliuskis.feature.scan.ScanTitle

private val PhotoSize = 72.dp
private val PlaceholderIconSize = 32.dp
private val ChipIconSize = 18.dp

@Suppress("LongParameterList")
@Composable
internal fun SavePlantSheetContent(
    plantName: String,
    state: SavePlantState,
    photo: ImageBitmap?,
    modifier: Modifier = Modifier,
    hasPhoto: Boolean = photo != null,
    onNicknameChange: (String) -> Unit = {},
    onToggleRoom: (String) -> Unit = {},
    onOpenNewRoom: () -> Unit = {},
    onNewRoomChange: (String) -> Unit = {},
    onAddRoom: () -> Unit = {},
    onSave: () -> Unit = {},
) {
    val focus = LocalFocusManager.current
    val addRoomFocus = remember { FocusRequester() }
    var newRoomRequested by remember { mutableStateOf(false) }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("savePlantSheet")
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.screenMargin, end = Spacing.screenMargin, bottom = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        ScanTitle(text = stringResource(R.string.save_plant_title))
        PlantHeader(plantName, photo, hasPhoto)
        NicknameField(plantName, state.nickname, onNicknameChange)
        Rooms(
            state = state,
            addRoomFocus = addRoomFocus,
            onToggle = onToggleRoom,
            onOpenNewRoom = {
                newRoomRequested = true
                onOpenNewRoom()
            },
        )
        state.newRoom?.let { newRoom ->
            NewRoomField(
                text = newRoom,
                takesFocus = newRoomRequested,
                onChange = onNewRoomChange,
                onAdd = {
                    focus.clearFocus()
                    addRoomFocus.requestFocus()
                    onAddRoom()
                },
            )
        }
        if (state.failed) {
            Text(
                text = stringResource(R.string.save_plant_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        PrimaryAction(
            text = stringResource(if (state.saving) R.string.save_plant_saving else R.string.save_plant_save),
            onClick = onSave,
            enabled = !state.saving,
            modifier = Modifier.testTag("savePlantSave"),
        )
    }
}

@Composable
private fun PlantHeader(
    plantName: String,
    photo: ImageBitmap?,
    hasPhoto: Boolean,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PhotoFrame(photo, hasPhoto)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = plantName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = stringResource(if (hasPhoto) R.string.save_plant_with_photo else R.string.save_plant_no_photo),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PhotoFrame(
    photo: ImageBitmap?,
    hasPhoto: Boolean,
) {
    val tag =
        when {
            photo != null -> Modifier.testTag("savePlantPhoto")
            !hasPhoto -> Modifier.testTag("savePlantPlaceholder")
            else -> Modifier
        }
    Box(
        modifier =
            tag
                .size(PhotoSize)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (photo != null) {
            Image(
                bitmap = photo,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = PliuskisIcons.Plant,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(PlaceholderIconSize),
            )
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun NicknameField(
    plantName: String,
    nickname: String,
    onChange: (String) -> Unit,
) {
    val focus = LocalFocusManager.current
    val label = stringResource(R.string.save_plant_nickname)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        FieldLabel(label)
        OutlinedTextField(
            value = nickname,
            onValueChange = onChange,
            placeholder = { Text(text = plantName) },
            singleLine = true,
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("savePlantNickname")
                    .semantics { contentDescription = label },
        )
        Text(
            text = stringResource(R.string.save_plant_nickname_help, plantName),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Rooms(
    state: SavePlantState,
    addRoomFocus: FocusRequester,
    onToggle: (String) -> Unit,
    onOpenNewRoom: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        FieldLabel(stringResource(R.string.save_plant_room))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            state.rooms.forEach { room ->
                val selected = room == state.room
                FilterChip(
                    selected = selected,
                    onClick = { onToggle(room) },
                    label = { Text(text = room, style = MaterialTheme.typography.bodyLarge) },
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    leadingIcon =
                        if (selected) {
                            { ChipIcon(PliuskisIcons.Check) }
                        } else {
                            null
                        },
                )
            }
            AssistChip(
                onClick = onOpenNewRoom,
                modifier = Modifier.focusRequester(addRoomFocus),
                label = {
                    Text(
                        text = stringResource(R.string.save_plant_add_room),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                },
                leadingIcon = { ChipIcon(PliuskisIcons.Add) },
                colors = AssistChipDefaults.assistChipColors(labelColor = MaterialTheme.colorScheme.primary),
            )
        }
    }
}

@Composable
private fun ChipIcon(icon: ImageVector) {
    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(ChipIconSize))
}

@Composable
private fun NewRoomField(
    text: String,
    takesFocus: Boolean,
    onChange: (String) -> Unit,
    onAdd: () -> Unit,
) {
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (takesFocus) requester.requestFocus()
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        OutlinedTextField(
            value = text,
            onValueChange = onChange,
            label = { Text(text = stringResource(R.string.save_plant_room_name)) },
            singleLine = true,
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
            keyboardActions = KeyboardActions(onDone = { onAdd() }),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .focusRequester(requester)
                    .testTag("savePlantRoomName"),
        )
        OutlinedButton(onClick = onAdd, modifier = Modifier.heightIn(min = Spacing.minTouchTarget)) {
            Text(text = stringResource(R.string.save_plant_add))
        }
    }
}
