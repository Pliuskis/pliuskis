package lt.setkus.pliuskis.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.style.TextDecoration

const val PRIVACY_POLICY_URL = "https://setkus.lt/pliuskis-privacy-policy/"

@Composable
fun privacyLineWithLink(
    sentence: String,
    linkText: String,
): AnnotatedString =
    remember(sentence, linkText) {
        val linkStyles = TextLinkStyles(style = SpanStyle(textDecoration = TextDecoration.Underline))
        val prefix = "$sentence "
        AnnotatedString
            .Builder(prefix + linkText)
            .apply {
                val link = LinkAnnotation.Url(PRIVACY_POLICY_URL, linkStyles)
                addLink(link, prefix.length, prefix.length + linkText.length)
            }.toAnnotatedString()
    }
