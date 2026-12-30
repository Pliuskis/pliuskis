package lt.setkus.pliuskis.feature.scan.carecard

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import lt.setkus.pliuskis.core.carecard.PlantSymptom
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.carecard.CareRow
import lt.setkus.pliuskis.core.presentation.carecard.CareRowKind
import lt.setkus.pliuskis.core.presentation.carecard.CareRows
import lt.setkus.pliuskis.feature.scan.R

private val openRowsSaver =
    Saver<MutableState<Set<CareRowKind>>, List<String>>(
        save = { state -> state.value.map { it.name } },
        restore = { names -> mutableStateOf(names.map { CareRowKind.valueOf(it) }.toSet()) },
    )

@Composable
internal fun CareRowsSection(
    rows: CareRows,
    initiallyOpenRows: Set<CareRowKind> = emptySet(),
) {
    var openKinds by rememberSaveable(saver = openRowsSaver) { mutableStateOf(initiallyOpenRows) }
    val toggle: (CareRowKind) -> Unit = { kind ->
        openKinds = if (kind in openKinds) openKinds - kind else openKinds + kind
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        RowsList(R.string.care_card_more_deeper_heading, rows.deeper, openKinds, toggle)
        RowsList(R.string.care_card_more_when_needed_heading, rows.whenNeeded, openKinds, toggle)
    }
}

@Composable
private fun RowsList(
    @StringRes heading: Int,
    rows: List<CareRow>,
    openKinds: Set<CareRowKind>,
    onToggle: (CareRowKind) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(heading),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier =
                Modifier
                    .padding(top = Spacing.sm, start = Spacing.xs)
                    .semantics { heading() },
        )
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            rows.forEachIndexed { index, row ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = Spacing.md),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                CareRowItem(row = row, open = row.kind in openKinds, onToggle = { onToggle(row.kind) })
            }
        }
    }
}

@Composable
private fun CareRowItem(
    row: CareRow,
    open: Boolean,
    onToggle: () -> Unit,
) {
    val state =
        stringResource(if (open) R.string.care_card_more_state_expanded else R.string.care_card_more_state_collapsed)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics { stateDescription = state }
                .heightIn(min = Spacing.minTouchTarget)
                .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    text = stringResource(rowTitle(row.kind)),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!open) ClosedRowSummary(row)
            }
            Icon(
                imageVector = if (open) PliuskisIcons.ArrowUp else PliuskisIcons.ArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (open) OpenRowBody(row)
    }
}

@Composable
private fun ClosedRowSummary(row: CareRow) {
    val summary = row.summary
    if (summary == null) {
        GeneralGuidanceTag()
    } else {
        Text(
            text = summary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun OpenRowBody(row: CareRow) {
    val text = row.text
    val pairs = row.pairs
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (!row.sourced) GeneralGuidanceTag()
        when {
            text != null -> OpenText(text)
            pairs != null -> SymptomPairs(pairs)
            row.kind == CareRowKind.SYMPTOMS -> SymptomPairs(generalPairs())
            else -> generalTip(row.kind)?.let { OpenText(stringResource(it)) }
        }
    }
}

@Composable
private fun OpenText(
    text: String,
    fontWeight: FontWeight? = null,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = fontWeight,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun SymptomPairs(pairs: List<PlantSymptom>) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        pairs.forEach { pair ->
            Column(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                OpenText(pair.symptom, FontWeight.SemiBold)
                OpenText(pair.fix)
            }
        }
    }
}

@Composable
private fun generalPairs(): List<PlantSymptom> =
    listOf(
        PlantSymptom(
            stringResource(R.string.care_card_more_pair_1_symptom),
            stringResource(R.string.care_card_more_pair_1_fix),
        ),
        PlantSymptom(
            stringResource(R.string.care_card_more_pair_2_symptom),
            stringResource(R.string.care_card_more_pair_2_fix),
        ),
        PlantSymptom(
            stringResource(R.string.care_card_more_pair_3_symptom),
            stringResource(R.string.care_card_more_pair_3_fix),
        ),
    )

@StringRes
internal fun rowTitle(kind: CareRowKind): Int =
    when (kind) {
        CareRowKind.HUMIDITY -> R.string.care_card_more_humidity
        CareRowKind.TEMPERATURE -> R.string.care_card_more_temperature
        CareRowKind.FEEDING -> R.string.care_card_more_feeding
        CareRowKind.REPOTTING -> R.string.care_card_more_repotting
        CareRowKind.SOIL -> R.string.care_card_more_soil
        CareRowKind.SEASONS -> R.string.care_card_more_seasons
        CareRowKind.SYMPTOMS -> R.string.care_card_more_symptoms
        CareRowKind.PROPAGATION -> R.string.care_card_more_propagation
        CareRowKind.SIZE -> R.string.care_card_more_size
    }

@StringRes
internal fun generalTip(kind: CareRowKind): Int? =
    when (kind) {
        CareRowKind.HUMIDITY -> R.string.care_card_more_tip_humidity
        CareRowKind.TEMPERATURE -> R.string.care_card_more_tip_temperature
        CareRowKind.FEEDING -> R.string.care_card_more_tip_feeding
        CareRowKind.REPOTTING -> R.string.care_card_more_tip_repotting
        CareRowKind.SOIL -> R.string.care_card_more_tip_soil
        CareRowKind.SEASONS -> R.string.care_card_more_tip_seasons
        CareRowKind.SYMPTOMS -> null
        CareRowKind.PROPAGATION -> R.string.care_card_more_tip_propagation
        CareRowKind.SIZE -> R.string.care_card_more_tip_size
    }
