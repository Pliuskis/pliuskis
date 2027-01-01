package lt.setkus.pliuskis.feature.scan.place

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.plants.DrainageHole
import lt.setkus.pliuskis.core.plants.RoomWarmth
import lt.setkus.pliuskis.core.plants.WindowDirection
import lt.setkus.pliuskis.core.plants.WindowDistance
import lt.setkus.pliuskis.core.presentation.plants.PlantPlaceQuestion
import lt.setkus.pliuskis.core.presentation.plants.PlantPlaceState
import lt.setkus.pliuskis.feature.scan.ContentMaxWidth
import lt.setkus.pliuskis.feature.scan.PrimaryAction
import lt.setkus.pliuskis.feature.scan.R
import lt.setkus.pliuskis.feature.scan.ScanTitle

private val ProgressHeight = 4.dp
private val BarButtonInset = 12.dp

internal data class PlantPlaceActions(
    val onWindow: (WindowDirection) -> Unit = {},
    val onDistance: (WindowDistance) -> Unit = {},
    val onWarmth: (RoomWarmth) -> Unit = {},
    val onNearHeater: (Boolean) -> Unit = {},
    val onDrainageHole: (DrainageHole) -> Unit = {},
    val onCats: () -> Unit = {},
    val onDogs: () -> Unit = {},
    val onChildren: () -> Unit = {},
    val onNobody: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onSkip: () -> Unit = {},
    val onBack: () -> Unit = {},
)

@StringRes
private fun PlantPlaceQuestion.title(): Int =
    when (this) {
        PlantPlaceQuestion.WINDOW -> R.string.plant_place_window_title
        PlantPlaceQuestion.WARMTH -> R.string.plant_place_warmth_title
        PlantPlaceQuestion.DRAINAGE -> R.string.plant_place_drainage_title
        PlantPlaceQuestion.HOME -> R.string.plant_place_home_title
    }

@Composable
internal fun PlantPlaceScreen(
    commonName: String?,
    state: PlantPlaceState,
    actions: PlantPlaceActions,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(state.question.title())
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .semantics { paneTitle = title }
                .testTag("plantPlace"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = ContentMaxWidth)
                    .fillMaxSize()
                    .padding(horizontal = Spacing.screenMargin),
        ) {
            TopBar(state, actions)
            key(state.question) {
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("plantPlaceQuestion")
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    Progress(state.question)
                    ScanTitle(text = title, modifier = Modifier.padding(top = Spacing.xs))
                    Question(commonName, state, actions)
                }
            }
            Footer(state, actions)
        }
    }
}

@Composable
private fun Question(
    commonName: String?,
    state: PlantPlaceState,
    actions: PlantPlaceActions,
) {
    when (state.question) {
        PlantPlaceQuestion.WINDOW -> WindowQuestion(commonName, state.answers, actions)
        PlantPlaceQuestion.WARMTH -> WarmthQuestion(state.answers, actions)
        PlantPlaceQuestion.DRAINAGE -> DrainageQuestion(state.answers, actions)
        PlantPlaceQuestion.HOME -> HomeQuestion(state.answers, actions)
    }
}

@Composable
private fun TopBar(
    state: PlantPlaceState,
    actions: PlantPlaceActions,
) {
    val first = state.question == PlantPlaceQuestion.entries.first()
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = actions.onBack,
            enabled = !state.saving,
            modifier = Modifier.offset(x = -BarButtonInset).testTag("plantPlaceBack"),
        ) {
            Icon(
                imageVector = if (first) PliuskisIcons.Close else PliuskisIcons.Back,
                contentDescription =
                    stringResource(if (first) R.string.plant_place_close else R.string.plant_place_back),
            )
        }
        TextButton(
            onClick = actions.onSkip,
            enabled = !state.saving,
            modifier = Modifier.offset(x = BarButtonInset).testTag("plantPlaceSkip"),
        ) {
            Text(text = stringResource(R.string.plant_place_skip), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun Progress(question: PlantPlaceQuestion) {
    val number = question.ordinal + 1
    val count = PlantPlaceQuestion.entries.size
    Text(
        text = stringResource(R.string.plant_place_progress, number, count),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
    ) {
        repeat(count) { step ->
            val color =
                if (step < number) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            Box(modifier = Modifier.weight(1f).height(ProgressHeight).background(color, CircleShape))
        }
    }
}

@Composable
private fun Footer(
    state: PlantPlaceState,
    actions: PlantPlaceActions,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs, bottom = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        if (state.failed) {
            Text(
                text = stringResource(R.string.plant_place_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        val label =
            when {
                state.saving -> R.string.save_plant_saving
                state.question == PlantPlaceQuestion.entries.last() -> R.string.plant_place_done
                else -> R.string.plant_place_next
            }
        PrimaryAction(
            text = stringResource(label),
            onClick = actions.onNext,
            enabled = !state.saving,
            modifier = Modifier.testTag("plantPlaceNext"),
        )
    }
}
