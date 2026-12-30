package lt.setkus.pliuskis.feature.scan.carecard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lt.setkus.pliuskis.core.presentation.carecard.CareCardViewModel
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.core.presentation.scan.ReportStatus
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
@Suppress("LongParameterList")
internal fun CareCardRoute(
    target: CareCardTarget,
    session: Int,
    careCardViewModel: @Composable (CareCardTarget, Int) -> CareCardViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    correction: ReportStatus = ReportStatus.IDLE,
    onSave: () -> Unit = {},
) {
    val viewModel = careCardViewModel(target, session)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    CareCardScreen(
        target = target,
        state = state,
        onBack = onBack,
        onRetry = viewModel::retry,
        modifier = modifier,
        correction = correction,
        feedback = feedback,
        onYes = viewModel::answerYes,
        onNo = viewModel::answerNo,
        onSendReason = viewModel::sendReason,
        onSkipReason = viewModel::skipReason,
        onSave = onSave,
    )
}

@Composable
internal fun koinCareCardViewModel(
    target: CareCardTarget,
    session: Int,
): CareCardViewModel = koinViewModel(key = "care-card-$session", parameters = { parametersOf(target) })
