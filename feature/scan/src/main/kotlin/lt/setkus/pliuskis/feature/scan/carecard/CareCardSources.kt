package lt.setkus.pliuskis.feature.scan.carecard

import android.content.ActivityNotFoundException
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.feature.scan.R

@Composable
internal fun SourcesSection(model: SourcesModel) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
    ) {
        Text(
            text = stringResource(R.string.care_card_sources_heading),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        model.careLine?.let { SourcesLine(stringResource(it)) }
        model.careRows.forEach { SourceRow(it) }
        model.safetyRow?.let { row ->
            SourcesLine(stringResource(R.string.care_card_sources_safety))
            SourceRow(row)
        }
    }
}

@Composable
private fun SourcesLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SourceRow(row: SourceRowModel) {
    val uriHandler = LocalUriHandler.current
    val openLabel = stringResource(R.string.care_card_open_source)
    val link = row.url
    val tap =
        if (link == null) {
            Modifier
        } else {
            Modifier.clickable(onClickLabel = openLabel) { openSource(uriHandler, link) }
        }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.minTouchTarget)
                .then(tap)
                .semantics(mergeDescendants = true) {}
                .padding(vertical = Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xxs, Alignment.CenterVertically),
    ) {
        row.texts.forEachIndexed { index, text ->
            val first = index == 0
            Text(
                text = text,
                style = if (first) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.labelMedium,
                color = if (first) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                textDecoration = if (first && link != null) TextDecoration.Underline else null,
            )
        }
    }
}

internal fun openSource(
    uriHandler: UriHandler,
    url: String,
): Boolean =
    try {
        uriHandler.openUri(url)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    } catch (_: SecurityException) {
        false
    }
