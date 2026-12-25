package lt.setkus.pliuskis.feature.signin

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import lt.setkus.pliuskis.core.analytics.AnalyticsConsent
import lt.setkus.pliuskis.core.analytics.ConsentAnswer

@Composable
fun AnalyticsConsentDialog(consent: AnalyticsConsent) {
    val answer by consent.answer.collectAsState()
    if (answer == ConsentAnswer.UNKNOWN) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(text = stringResource(id = R.string.analytics_consent_title)) },
            text = { Text(text = stringResource(id = R.string.analytics_consent_message)) },
            confirmButton = {
                TextButton(onClick = { consent.set(ConsentAnswer.GRANTED) }) {
                    Text(text = stringResource(id = R.string.analytics_consent_allow))
                }
            },
            dismissButton = {
                TextButton(onClick = { consent.set(ConsentAnswer.DENIED) }) {
                    Text(text = stringResource(id = R.string.analytics_consent_deny))
                }
            },
        )
    }
}
