package lt.setkus.pliuskis.feature.signin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.analytics.AnalyticsConsent
import lt.setkus.pliuskis.core.analytics.ConsentAnswer
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons

@Suppress("LongParameterList")
@Composable
fun AccountMenu(
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    modifier: Modifier = Modifier,
    onMyDevices: (() -> Unit)? = null,
    onSettings: (() -> Unit)? = null,
    consent: AnalyticsConsent? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(imageVector = PliuskisIcons.Account, contentDescription = stringResource(id = R.string.account_menu))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (onMyDevices != null) {
                DropdownMenuItem(
                    text = { Text(text = stringResource(id = R.string.account_my_devices)) },
                    onClick = {
                        expanded = false
                        onMyDevices()
                    },
                )
            }
            if (onSettings != null) {
                DropdownMenuItem(
                    text = { Text(text = stringResource(id = R.string.account_settings)) },
                    onClick = {
                        expanded = false
                        onSettings()
                    },
                )
            }
            if (consent != null) {
                ShareUsageDataToggle(consent)
            }
            DropdownMenuItem(
                text = { Text(text = stringResource(id = R.string.account_sign_out)) },
                onClick = {
                    expanded = false
                    onSignOut()
                },
            )
            DropdownMenuItem(
                text = {
                    Text(text = stringResource(id = R.string.account_delete), color = MaterialTheme.colorScheme.error)
                },
                onClick = {
                    expanded = false
                    onDeleteAccount()
                },
            )
        }
    }
}

@Composable
private fun ShareUsageDataToggle(consent: AnalyticsConsent) {
    val answer by consent.answer.collectAsState()
    val shared = answer == ConsentAnswer.GRANTED
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(
                    value = shared,
                    role = Role.Switch,
                    onValueChange = { consent.set(if (it) ConsentAnswer.GRANTED else ConsentAnswer.DENIED) },
                ).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(text = stringResource(id = R.string.account_share_usage_data), modifier = Modifier.weight(1f))
        Switch(checked = shared, onCheckedChange = null)
    }
}
