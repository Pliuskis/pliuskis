package lt.setkus.pliuskis.feature.signin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lt.setkus.pliuskis.core.auth.AuthProvider
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.signin.SignInState
import lt.setkus.pliuskis.core.presentation.signin.SignInViewModel
import org.koin.androidx.compose.koinViewModel

private const val TERMS_URL = "https://setkus.lt/pliuskis-terms/"
private const val PRIVACY_POLICY_URL = "https://setkus.lt/pliuskis-privacy-policy/"

private val ContentMaxWidth = 480.dp
private val IllustrationMinHeight = 200.dp
private val IllustrationIconSize = 96.dp
private val BrandIconSize = 22.dp
private val ButtonHeight = 52.dp
private val ButtonProgressSize = 18.dp
private val ButtonProgressStroke = 2.dp

@Composable
internal fun LandingRoute(
    modifier: Modifier = Modifier,
    viewModel: SignInViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LandingScreen(
        state = state,
        onGoogleClick = { viewModel.signIn(AuthProvider.GOOGLE) },
        onAppleClick = { viewModel.signIn(AuthProvider.APPLE) },
        modifier = modifier
    )
}

@Composable
internal fun LandingScreen(
    state: SignInState,
    onGoogleClick: () -> Unit,
    onAppleClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val busy = state is SignInState.SigningIn || state == SignInState.SignedIn
    val signingInWith = (state as? SignInState.SigningIn)?.provider
    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = ContentMaxWidth)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin, vertical = Spacing.lg)
        ) {
            Brand()
            Spacer(modifier = Modifier.height(Spacing.lg))
            Illustration(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.height(Spacing.lg))
            Text(
                text = stringResource(R.string.landing_title),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(modifier = Modifier.height(Spacing.xs))
            Text(
                text = stringResource(R.string.landing_message),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(Spacing.xs))
            if (state is SignInState.Error) {
                SignInFailedBanner()
            } else {
                Text(
                    text = stringResource(R.string.landing_free_to_start),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(Spacing.lg))
            AppleButton(enabled = !busy, inProgress = signingInWith == AuthProvider.APPLE, onClick = onAppleClick)
            Spacer(modifier = Modifier.height(Spacing.sm))
            GoogleButton(enabled = !busy, inProgress = signingInWith == AuthProvider.GOOGLE, onClick = onGoogleClick)
            Spacer(modifier = Modifier.height(Spacing.md))
            LegalLine()
        }
    }
}

@Composable
private fun Brand() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Icon(
            imageVector = PliuskisIcons.Plant,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(BrandIconSize)
        )
        Text(
            text = stringResource(R.string.landing_brand),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun Illustration(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.landing_illustration)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = IllustrationMinHeight)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.extraLarge)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = PliuskisIcons.Plant,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(IllustrationIconSize)
        )
    }
}

@Composable
private fun SignInFailedBanner() {
    Text(
        text = stringResource(R.string.landing_sign_in_failed),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm)
            .semantics { liveRegion = LiveRegionMode.Polite }
    )
}

@Composable
private fun AppleButton(enabled: Boolean, inProgress: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.onSurface,
            contentColor = MaterialTheme.colorScheme.surface
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ButtonHeight)
    ) {
        ButtonContent(label = stringResource(R.string.landing_sign_in_apple), inProgress = inProgress)
    }
}

@Composable
private fun GoogleButton(enabled: Boolean, inProgress: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ButtonHeight)
    ) {
        ButtonContent(label = stringResource(R.string.landing_sign_in_google), inProgress = inProgress)
    }
}

@Composable
private fun ButtonContent(label: String, inProgress: Boolean) {
    if (inProgress) {
        val progressDescription = stringResource(R.string.sign_in_progress)
        CircularProgressIndicator(
            strokeWidth = ButtonProgressStroke,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(ButtonProgressSize)
                .semantics { contentDescription = progressDescription }
        )
        Spacer(modifier = Modifier.size(Spacing.xs))
    }
    Text(text = label, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun LegalLine() {
    val terms = stringResource(R.string.landing_terms)
    val privacyPolicy = stringResource(R.string.landing_privacy_policy)
    val sentence = stringResource(R.string.landing_legal, terms, privacyPolicy)
    val linkStyles = TextLinkStyles(style = SpanStyle(textDecoration = TextDecoration.Underline))
    val text = AnnotatedString.Builder(sentence).apply {
        val termsStart = sentence.indexOf(terms)
        val privacyStart = sentence.indexOf(privacyPolicy)
        addLink(LinkAnnotation.Url(TERMS_URL, linkStyles), termsStart, termsStart + terms.length)
        addLink(LinkAnnotation.Url(PRIVACY_POLICY_URL, linkStyles), privacyStart, privacyStart + privacyPolicy.length)
    }.toAnnotatedString()
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}
