package lt.setkus.pliuskis.feature.scan

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.scan.ScanError

@Composable
internal fun IdentifyingScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    ScanMessageLayout(onBack = onBack, modifier = modifier) {
        CircularProgressIndicator()
        Spacer(modifier = Modifier.height(Spacing.sm))
        ScanTitle(text = stringResource(R.string.scan_identifying), textAlign = TextAlign.Center)
    }
}

@Composable
internal fun OfflineScreen(actions: ScanScreenActions, modifier: Modifier = Modifier) {
    ScanMessageLayout(
        onBack = actions.onRetake,
        modifier = modifier,
        actions = {
            PrimaryAction(text = stringResource(R.string.scan_try_again), onClick = actions.onRetry)
            SecondaryAction(text = stringResource(R.string.scan_retake_photo), onClick = actions.onRetake)
        }
    ) {
        ScanTitle(text = stringResource(R.string.scan_offline_title), textAlign = TextAlign.Center)
        ScanMessage(text = stringResource(R.string.scan_offline_message), textAlign = TextAlign.Center)
    }
}

@Composable
internal fun ScanErrorScreen(reason: ScanError, actions: ScanScreenActions, modifier: Modifier = Modifier) {
    val copy = errorCopy(reason)
    ScanMessageLayout(
        onBack = actions.onRetake,
        modifier = modifier,
        actions = {
            if (reason == ScanError.FAILED) {
                PrimaryAction(text = stringResource(R.string.scan_try_again), onClick = actions.onRetry)
                SecondaryAction(text = stringResource(R.string.scan_retake_photo), onClick = actions.onRetake)
            } else {
                PrimaryAction(text = stringResource(R.string.scan_retake_photo), onClick = actions.onRetake)
            }
        }
    ) {
        ScanTitle(text = stringResource(copy.first), textAlign = TextAlign.Center)
        ScanMessage(text = stringResource(copy.second), textAlign = TextAlign.Center)
    }
}

private fun errorCopy(reason: ScanError): Pair<Int, Int> = when (reason) {
    ScanError.PHOTO_TOO_LARGE -> R.string.scan_too_large_title to R.string.scan_too_large_message
    ScanError.UNSUPPORTED_PHOTO -> R.string.scan_unsupported_title to R.string.scan_unsupported_message
    ScanError.FAILED -> R.string.scan_failed_title to R.string.scan_failed_message
}
