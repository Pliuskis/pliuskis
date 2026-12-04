package lt.setkus.pliuskis.scan

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import lt.setkus.pliuskis.R
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing

/** Where "Scan a plant" leads once the camera may be used, and where a photo from the gallery goes. */
const val SCAN_ENTRY_ROUTE = "scan_entry_route"

/**
 * PLIUS-94 seam: the scan entry screen. The camera screen (PLIUS-94) and identification (PLIUS-98) replace it; until
 * then it says that scanning comes next, and Back returns to welcome.
 */
fun NavGraphBuilder.scanEntryScreen(onBack: () -> Unit) {
    composable(route = SCAN_ENTRY_ROUTE) {
        ScanEntryScreen(onBack = onBack)
    }
}

@Composable
private fun ScanEntryScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = Spacing.screenMargin, vertical = Spacing.xs)
    ) {
        IconButton(onClick = onBack) {
            Icon(imageVector = PliuskisIcons.Back, contentDescription = stringResource(R.string.scan_entry_back))
        }
        Spacer(modifier = Modifier.height(Spacing.lg))
        Text(
            text = stringResource(R.string.scan_entry_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(modifier = Modifier.height(Spacing.xs))
        Text(
            text = stringResource(R.string.scan_entry_message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
