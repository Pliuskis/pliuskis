package lt.setkus.pliuskis.feature.scan

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.scan.ScanOption
import lt.setkus.pliuskis.core.presentation.scan.ScanState

private const val CONFIDENT_PHOTO_RATIO = 0.78f
private const val GARDEN_PHOTO_RATIO = 1.3f
private const val NO_PLANT_PHOTO_RATIO = 1.8f
private val ThumbnailSize = 88.dp
private val OptionPhotoSize = 64.dp
private val TipIconSize = 24.dp

@Composable
internal fun IdentifiedScreen(
    state: ScanState.Identified,
    actions: ScanScreenActions,
    modifier: Modifier = Modifier,
) {
    val candidate = state.candidate
    ScanLayout(
        onBack = actions.onRetake,
        modifier = modifier,
        actions = {
            if (state.gardenPlant) {
                PrimaryAction(text = stringResource(R.string.scan_save_with_basic_care), onClick = actions.onConfirm)
            } else {
                Text(
                    text = stringResource(R.string.scan_is_this_your_plant),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                PrimaryAction(text = stringResource(R.string.scan_yes_thats_it), onClick = actions.onConfirm)
            }
            SecondaryAction(text = stringResource(R.string.scan_not_my_plant), onClick = actions.onNotMyPlant)
        },
    ) {
        PhotoPair(
            userPhoto = state.userPhoto,
            candidate = candidate,
            aspectRatio = if (state.gardenPlant) GARDEN_PHOTO_RATIO else CONFIDENT_PHOTO_RATIO,
        )
        Spacer(modifier = Modifier.height(Spacing.lg))
        BandChip(band = state.band)
        Spacer(modifier = Modifier.height(Spacing.sm))
        PlantNames(commonName = candidate.commonName, latinName = candidate.latinName)
        candidate.otherCommonNames.firstOrNull()?.let { otherName ->
            Spacer(modifier = Modifier.height(Spacing.xxs))
            Text(
                text = stringResource(R.string.scan_also_called, otherName),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (state.gardenPlant) {
            Spacer(modifier = Modifier.height(Spacing.lg))
            GardenNote()
        }
    }
}

@Composable
private fun GardenNote() {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.shapes.large)
                .padding(Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Icon(
            imageVector = PliuskisIcons.Sun,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onTertiaryContainer,
        )
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(
                text = stringResource(R.string.scan_garden_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
                text = stringResource(R.string.scan_garden_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
    }
}

@Composable
internal fun LowConfidenceScreen(
    state: ScanState.LowConfidence,
    actions: ScanScreenActions,
    modifier: Modifier = Modifier,
) {
    ScanLayout(onBack = actions.onRetake, modifier = modifier) {
        Row {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                ScanTitle(text = stringResource(R.string.scan_is_it_one_of_these))
                ScanMessage(text = stringResource(R.string.scan_not_sure_message))
            }
            Spacer(modifier = Modifier.width(Spacing.md))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                UserPhoto(photo = state.userPhoto, modifier = Modifier.size(ThumbnailSize))
                Text(
                    text = stringResource(R.string.scan_yours),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.height(Spacing.lg))
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            state.options.forEach { option ->
                OptionRow(option = option, onClick = { actions.onChoose(option.candidate.speciesId) })
            }
        }
        Spacer(modifier = Modifier.height(Spacing.md))
        TextButton(onClick = actions.onNotMyPlant, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(text = stringResource(R.string.scan_none_of_these), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun OptionRow(
    option: ScanOption,
    onClick: () -> Unit,
) {
    val candidate = option.candidate
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        ReferencePhoto(url = candidate.referencePhotos.firstOrNull(), modifier = Modifier.size(OptionPhotoSize))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(
                text = candidate.commonName ?: candidate.latinName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (candidate.commonName != null) {
                Text(
                    text = candidate.latinName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = bandText(option.band),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Icon(
            imageVector = PliuskisIcons.Forward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun NoPlantScreen(
    state: ScanState.NoPlantFound,
    actions: ScanScreenActions,
    modifier: Modifier = Modifier,
) {
    ScanLayout(
        onBack = actions.onRetake,
        modifier = modifier,
        actions = {
            PrimaryAction(
                text = stringResource(R.string.scan_retake_photo),
                onClick = actions.onRetake,
                icon = PliuskisIcons.Camera,
            )
            SecondaryAction(text = stringResource(R.string.scan_search_by_name), onClick = actions.onSearchByName)
        },
    ) {
        UserPhoto(
            photo = state.userPhoto,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(NO_PLANT_PHOTO_RATIO),
        )
        Spacer(modifier = Modifier.height(Spacing.lg))
        ScanTitle(text = stringResource(R.string.scan_no_plant_title))
        Spacer(modifier = Modifier.height(Spacing.xs))
        ScanMessage(text = stringResource(R.string.scan_no_plant_tips))
        Spacer(modifier = Modifier.height(Spacing.md))
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            TipRow(icon = PliuskisIcons.Sun, text = stringResource(R.string.scan_tip_light))
            TipRow(icon = PliuskisIcons.Expand, text = stringResource(R.string.scan_tip_step_back))
            TipRow(icon = PliuskisIcons.Plant, text = stringResource(R.string.scan_tip_one_plant))
        }
    }
}

@Composable
private fun TipRow(
    icon: ImageVector,
    text: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(TipIconSize),
        )
        Text(text = text, style = MaterialTheme.typography.bodyLarge)
    }
}
