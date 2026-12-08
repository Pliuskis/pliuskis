package lt.setkus.pliuskis.feature.scan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.scan.CareCardTarget
import lt.setkus.pliuskis.core.presentation.scan.ReportStatus

@Composable
fun CareCardPlaceholderScreen(
    target: CareCardTarget,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    correction: ReportStatus = ReportStatus.IDLE,
) {
    val snackbarHost = remember { SnackbarHostState() }
    val sentMessage = stringResource(R.string.scan_report_sent)
    val failedMessage = stringResource(R.string.scan_report_correction_failed)
    LaunchedEffect(correction) {
        val message = when (correction) {
            ReportStatus.SENT -> sentMessage
            ReportStatus.FAILED -> failedMessage
            else -> null
        }
        if (message != null) snackbarHost.showSnackbar(message, duration = SnackbarDuration.Short)
    }
    Box(modifier = modifier) {
        CareCardContent(target = target, onBack = onBack)
        SnackbarHost(
            hostState = snackbarHost,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        )
    }
}

@Composable
private fun CareCardContent(target: CareCardTarget, onBack: () -> Unit) {
    ScanLayout(onBack = onBack, backDescription = stringResource(R.string.scan_back)) {
        PlantNames(commonName = target.commonName, latinName = target.latinName)
        Spacer(modifier = Modifier.height(Spacing.lg))
        if (target.basicCareOnly) {
            Text(
                text = stringResource(R.string.scan_basic_care_only),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape)
                    .padding(horizontal = Spacing.sm, vertical = Spacing.xxs)
            )
            Spacer(modifier = Modifier.height(Spacing.md))
        }
        ScanMessage(text = stringResource(R.string.scan_care_card_coming_soon))
    }
}
