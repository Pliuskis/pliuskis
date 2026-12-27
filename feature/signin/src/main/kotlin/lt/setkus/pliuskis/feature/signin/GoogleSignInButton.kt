package lt.setkus.pliuskis.feature.signin

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

private val LogoSize = 26.dp

@Composable
internal fun GoogleSignInButton(
    enabled: Boolean,
    inProgress: Boolean,
    onClick: () -> Unit,
) {
    SignInButton(
        title = stringResource(R.string.landing_sign_in_google),
        enabled = enabled,
        inProgress = inProgress,
        onClick = onClick,
    ) {
        Image(
            painter = painterResource(R.drawable.google_g_logo),
            contentDescription = null,
            alpha = if (enabled) 1f else DISABLED_ALPHA,
            modifier = Modifier.size(LogoSize),
        )
    }
}
