package lt.setkus.pliuskis.feature.scan.carecard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import lt.setkus.pliuskis.core.carecard.CareReasonCode
import lt.setkus.pliuskis.core.carecard.CareSection
import lt.setkus.pliuskis.core.designsystem.component.PliuskisLoading
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.carecard.CareCardError
import lt.setkus.pliuskis.core.presentation.carecard.CareCardState
import lt.setkus.pliuskis.core.presentation.carecard.CareFeedbackStep
import lt.setkus.pliuskis.core.presentation.carecard.CareRowKind
import lt.setkus.pliuskis.core.presentation.carecard.careRows
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.core.presentation.scan.ReportStatus
import lt.setkus.pliuskis.feature.scan.ContentMaxWidth
import lt.setkus.pliuskis.feature.scan.PrimaryAction
import lt.setkus.pliuskis.feature.scan.R
import lt.setkus.pliuskis.feature.scan.ScanLayout
import lt.setkus.pliuskis.feature.scan.ScanMessage
import lt.setkus.pliuskis.feature.scan.ScanTitle
import kotlin.math.roundToInt

@Composable
@Suppress("LongParameterList")
internal fun CareCardScreen(
    target: CareCardTarget,
    state: CareCardState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    correction: ReportStatus = ReportStatus.IDLE,
    checkedAtFormatter: CheckedAtFormatter = CheckedAtFormatter(),
    initiallyOpenRows: Set<CareRowKind> = emptySet(),
    feedback: Map<CareSection, CareFeedbackStep> = emptyMap(),
    onYes: (CareSection) -> Unit = {},
    onNo: (CareSection) -> Unit = {},
    onSendReason: (CareSection, CareReasonCode?, String) -> Unit = { _, _, _ -> },
    onSkipReason: (CareSection) -> Unit = {},
    onSave: () -> Unit = {},
) {
    val currentFeedback by rememberUpdatedState(feedback)
    val handled = remember(feedback) { mutableSetOf<CareSection>() }
    val once: (CareSection, CareFeedbackStep, (CareSection) -> Unit) -> Unit = { section, step, action ->
        if (currentFeedback[section] == step && handled.add(section)) action(section)
    }
    CareCardBody(
        target = target,
        state = state,
        onBack = onBack,
        onRetry = onRetry,
        modifier = modifier,
        correction = correction,
        checkedAtFormatter = checkedAtFormatter,
        initiallyOpenRows = initiallyOpenRows,
        feedback = feedback,
        onYes = { once(it, CareFeedbackStep.ASKING, onYes) },
        onNo = { once(it, CareFeedbackStep.ASKING, onNo) },
        onSave = onSave,
    )
    val reasonSection = feedback.entries.firstOrNull { it.value == CareFeedbackStep.REASON }?.key
    if (reasonSection != null && state is CareCardState.Content) {
        CareFeedbackSheet(
            section = reasonSection,
            onSend = { code, text ->
                once(reasonSection, CareFeedbackStep.REASON) { onSendReason(it, code, text) }
            },
            onSkip = { once(reasonSection, CareFeedbackStep.REASON, onSkipReason) },
        )
    }
}

@Composable
@Suppress("LongParameterList")
internal fun CareCardBody(
    target: CareCardTarget,
    state: CareCardState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    correction: ReportStatus = ReportStatus.IDLE,
    checkedAtFormatter: CheckedAtFormatter = CheckedAtFormatter(),
    initiallyOpenRows: Set<CareRowKind> = emptySet(),
    feedback: Map<CareSection, CareFeedbackStep> = emptyMap(),
    onYes: (CareSection) -> Unit = {},
    onNo: (CareSection) -> Unit = {},
    onSave: () -> Unit = {},
) {
    val sectionFeedback: (CareSection) -> SectionFeedback? = { section ->
        feedback[section]?.let {
            SectionFeedback(step = it, onYes = { onYes(section) }, onNo = { onNo(section) })
        }
    }
    val snackbarHost = remember { SnackbarHostState() }
    val sentMessage = stringResource(R.string.scan_report_sent)
    val failedMessage = stringResource(R.string.scan_report_correction_failed)
    LaunchedEffect(correction) {
        val message =
            when (correction) {
                ReportStatus.SENT -> sentMessage
                ReportStatus.FAILED -> failedMessage
                else -> null
            }
        if (message != null) snackbarHost.showSnackbar(message, duration = SnackbarDuration.Short)
    }
    val scrollState = rememberScrollState()
    var headingBottom by remember { mutableIntStateOf(Int.MAX_VALUE) }
    val topPadding = with(LocalDensity.current) { Spacing.sm.roundToPx() }
    val nameInBar by remember(state, topPadding) {
        derivedStateOf {
            state is CareCardState.Content && scrollState.value.toLong() > headingBottom.toLong() + topPadding
        }
    }
    Column(modifier = modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
        Box(modifier = Modifier.weight(1f)) {
            ScanLayout(
                onBack = onBack,
                backDescription = stringResource(R.string.scan_back),
                backModifier = Modifier.size(Spacing.minTouchTarget),
                barTitle = if (nameInBar) target.commonName ?: target.latinName else null,
                scrollState = scrollState,
            ) {
                CareCardNames(target) { headingBottom = it }
                Spacer(modifier = Modifier.height(Spacing.sm))
                when (state) {
                    is CareCardState.Content ->
                        CareCardContent(target, state, checkedAtFormatter, onRetry, initiallyOpenRows, sectionFeedback)
                    CareCardState.Loading -> CareCardLoading(target)
                    is CareCardState.Error -> CareCardError(target, state.reason, onRetry)
                }
            }
            SnackbarHost(hostState = snackbarHost, modifier = Modifier.align(Alignment.BottomCenter))
        }
        SaveBar(onSave)
    }
}

@Composable
private fun SaveBar(onSave: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalDivider()
        PrimaryAction(
            text = stringResource(R.string.save_plant_title),
            onClick = onSave,
            icon = PliuskisIcons.Add,
            modifier =
                Modifier
                    .widthIn(max = ContentMaxWidth)
                    .padding(horizontal = Spacing.screenMargin, vertical = Spacing.sm)
                    .testTag("saveToMyPlants"),
        )
    }
}

@Composable
private fun CareCardNames(
    target: CareCardTarget,
    onHeadingBottom: (Int) -> Unit,
) {
    Text(
        text = target.commonName ?: target.latinName,
        style = MaterialTheme.typography.titleLarge,
        modifier =
            Modifier
                .onGloballyPositioned { onHeadingBottom(it.positionInParent().y.roundToInt() + it.size.height) }
                .semantics { heading() },
    )
    if (target.commonName != null) {
        Text(
            text = target.latinName,
            style = MaterialTheme.typography.bodyMedium,
            fontStyle = FontStyle.Italic,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CareCardLoading(target: CareCardTarget) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        BasicCareChip(target)
        PliuskisLoading(contentDescription = stringResource(R.string.care_card_opening))
    }
}

@Composable
private fun CareCardError(
    target: CareCardTarget,
    reason: CareCardError,
    onRetry: () -> Unit,
) {
    val offline = reason == CareCardError.OFFLINE
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        BasicCareChip(target)
        ScanTitle(
            text = stringResource(if (offline) R.string.scan_offline_title else R.string.care_card_error_failed_title),
        )
        ScanMessage(
            text =
                stringResource(
                    if (offline) R.string.care_card_error_offline_message else R.string.scan_failed_message,
                ),
        )
        PrimaryAction(text = stringResource(R.string.scan_try_again), onClick = onRetry)
    }
}

@Composable
private fun BasicCareChip(target: CareCardTarget) {
    if (target.basicCareOnly) {
        Text(
            text = stringResource(R.string.scan_basic_care_only),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier =
                Modifier
                    .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape)
                    .padding(horizontal = Spacing.sm, vertical = Spacing.xxs),
        )
    }
}

@Composable
@Suppress("LongParameterList")
private fun CareCardContent(
    target: CareCardTarget,
    state: CareCardState.Content,
    checkedAtFormatter: CheckedAtFormatter,
    onRetry: () -> Unit,
    initiallyOpenRows: Set<CareRowKind>,
    sectionFeedback: (CareSection) -> SectionFeedback?,
) {
    val resources = LocalContext.current.resources
    val card = state.card
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SafetyTile(safetyTileModel(card.safety), resources)
        FreshnessNote(state.freshness, state.checkedAtMillis, checkedAtFormatter, onRetry)
        BasicCareChip(target)
        AdviceNoticeBox(adviceNotice(card.advice, card.latinName))
        WhatItIsTile(card.glance.whatItIs, sectionFeedback(CareSection.WHAT_IT_IS))
        WaterTile(card.glance.water, resources, sectionFeedback(CareSection.WATER))
        PlacementTile(card.glance.placement, sectionFeedback(CareSection.PLACEMENT))
        EaseTile(card.glance.ease, sectionFeedback(CareSection.EASE))
        CareRowsSection(remember(card) { careRows(card) }, initiallyOpenRows)
        sourcesModel(card)?.let { SourcesSection(it) }
        Text(
            text = stringResource(R.string.care_card_ai_line),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
