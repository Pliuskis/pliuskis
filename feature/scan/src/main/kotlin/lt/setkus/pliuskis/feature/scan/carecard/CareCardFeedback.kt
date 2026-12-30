package lt.setkus.pliuskis.feature.scan.carecard

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.carecard.CareReasonCode
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.carecard.CareFeedbackStep
import lt.setkus.pliuskis.feature.scan.R

internal const val MAX_REASON_LENGTH = 200

private const val CHIP_CHECK_TAG = "care_feedback_chip_check"

private val CheckIconSize = 18.dp

private val SelectedChipBorderWidth = 1.dp

internal class SectionFeedback(
    val step: CareFeedbackStep,
    val onYes: () -> Unit,
    val onNo: () -> Unit,
)

@Composable
internal fun CareFeedbackBlock(feedback: SectionFeedback?) {
    if (feedback != null) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            when (feedback.step) {
                CareFeedbackStep.ASKING, CareFeedbackStep.REASON -> QuestionRow(feedback)
                CareFeedbackStep.THANKED -> ThankedStep()
            }
        }
    }
}

@Composable
private fun QuestionRow(feedback: SectionFeedback) {
    val noSelected = feedback.step == CareFeedbackStep.REASON
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Text(
            text = stringResource(R.string.care_feedback_question),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(
            onClick = feedback.onYes,
            modifier = Modifier.heightIn(min = Spacing.minTouchTarget),
        ) {
            Text(stringResource(R.string.care_feedback_yes))
        }
        OutlinedButton(
            onClick = feedback.onNo,
            modifier = Modifier.heightIn(min = Spacing.minTouchTarget).semantics { selected = noSelected },
            colors =
                if (noSelected) {
                    ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                } else {
                    ButtonDefaults.outlinedButtonColors()
                },
        ) {
            Text(stringResource(R.string.care_feedback_no))
        }
    }
}

@Composable
private fun ThankedStep() {
    Text(
        text = stringResource(R.string.care_feedback_thanks),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CareFeedbackSheet(
    section: CareSection,
    onSend: (CareReasonCode?, String) -> Unit,
    onSkip: () -> Unit,
) {
    var selected by rememberSaveable(section) { mutableStateOf<CareReasonCode?>(null) }
    var text by rememberSaveable(section) { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onSkip,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        CareFeedbackSheetContent(
            section = section,
            selected = selected,
            text = text,
            onSelect = { selected = it },
            onTextChange = { text = it.take(MAX_REASON_LENGTH) },
            onSend = { onSend(selected, text) },
            onSkip = onSkip,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
@Suppress("LongParameterList")
internal fun CareFeedbackSheetContent(
    section: CareSection,
    selected: CareReasonCode?,
    text: String,
    onSelect: (CareReasonCode?) -> Unit,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onSkip: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.md)
                .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(
            text = stringResource(R.string.care_feedback_sheet_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.care_feedback_sheet_subtitle, stringResource(section.labelRes())),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            CareReasonCode.entries.forEach { code ->
                ReasonChip(code = code, isSelected = code == selected) {
                    onSelect(if (code == selected) null else code)
                }
            }
        }
        Text(
            text = stringResource(R.string.care_feedback_text_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            placeholder = { Text(stringResource(R.string.care_feedback_text_placeholder)) },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = onSend,
            modifier = Modifier.fillMaxWidth().heightIn(min = Spacing.minTouchTarget),
        ) {
            Text(stringResource(R.string.care_feedback_send))
        }
        TextButton(
            onClick = onSkip,
            modifier = Modifier.fillMaxWidth().heightIn(min = Spacing.minTouchTarget),
        ) {
            Text(stringResource(R.string.care_feedback_skip))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReasonChip(
    code: CareReasonCode,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = isSelected,
        onClick = onClick,
        label = { Text(stringResource(code.labelRes())) },
        modifier = Modifier.heightIn(min = Spacing.minTouchTarget),
        colors =
            FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
        border =
            FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = isSelected,
                selectedBorderColor = MaterialTheme.colorScheme.primary,
                selectedBorderWidth = SelectedChipBorderWidth,
            ),
        leadingIcon =
            if (isSelected) {
                {
                    Icon(
                        imageVector = PliuskisIcons.Check,
                        contentDescription = null,
                        modifier = Modifier.size(CheckIconSize).testTag(CHIP_CHECK_TAG),
                    )
                }
            } else {
                null
            },
    )
}

@StringRes
private fun CareSection.labelRes(): Int =
    when (this) {
        CareSection.WHAT_IT_IS -> R.string.care_card_label_what_it_is
        CareSection.WATER -> R.string.care_card_label_water
        CareSection.PLACEMENT -> R.string.care_card_label_placement
        CareSection.EASE -> R.string.care_card_label_ease
    }

@StringRes
private fun CareReasonCode.labelRes(): Int =
    when (this) {
        CareReasonCode.HARD_TO_UNDERSTAND -> R.string.care_feedback_reason_hard_to_understand
        CareReasonCode.DOESNT_FIT_MY_HOME -> R.string.care_feedback_reason_doesnt_fit_my_home
        CareReasonCode.SEEMS_WRONG -> R.string.care_feedback_reason_seems_wrong
        CareReasonCode.TOO_LONG -> R.string.care_feedback_reason_too_long
        CareReasonCode.SOMETHING_MISSING -> R.string.care_feedback_reason_something_missing
    }
