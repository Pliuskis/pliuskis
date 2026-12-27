package lt.setkus.pliuskis.feature.scan.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.presentation.plantsearch.PlantSearchState
import lt.setkus.pliuskis.core.presentation.plantsearch.PlantSuggestionRow
import lt.setkus.pliuskis.feature.scan.PrimaryAction
import lt.setkus.pliuskis.feature.scan.R
import lt.setkus.pliuskis.feature.scan.ReferencePhoto
import lt.setkus.pliuskis.feature.scan.ScanLayout
import lt.setkus.pliuskis.feature.scan.ScanMessage
import lt.setkus.pliuskis.feature.scan.ScanTitle

private val RowPhotoSize = 48.dp
private val NoMatchIconCircle = 72.dp
private val NoMatchIconSize = 32.dp

@Suppress("LongParameterList")
@Composable
fun PlantSearchScreen(
    text: String,
    state: PlantSearchState,
    onTextChange: (String) -> Unit,
    onChoose: (String) -> Unit,
    onRetake: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ScanLayout(
        onBack = onBack,
        modifier = modifier,
        backDescription = stringResource(R.string.scan_back),
        actions = {
            if (state is PlantSearchState.NoMatch) {
                PrimaryAction(
                    text = stringResource(R.string.scan_retake_photo),
                    onClick = onRetake,
                    icon = PliuskisIcons.Camera,
                )
            }
        },
    ) {
        ScanTitle(text = stringResource(R.string.scan_search_by_name))
        Spacer(modifier = Modifier.height(Spacing.md))
        SearchField(text = text, onTextChange = onTextChange)
        Spacer(modifier = Modifier.height(Spacing.xs))
        ScanMessage(text = stringResource(R.string.scan_search_help))
        Spacer(modifier = Modifier.height(Spacing.md))
        SearchBody(state = state, onChoose = onChoose)
    }
}

@Composable
private fun SearchField(
    text: String,
    onTextChange: (String) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    OutlinedTextField(
        value = text,
        onValueChange = onTextChange,
        modifier =
            Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
        singleLine = true,
        shape = CircleShape,
        placeholder = { Text(text = stringResource(R.string.scan_search_field_hint)) },
        leadingIcon = { Icon(imageVector = PliuskisIcons.Search, contentDescription = null) },
        trailingIcon = {
            if (text.isNotEmpty()) {
                IconButton(onClick = { onTextChange("") }) {
                    Icon(
                        imageVector = PliuskisIcons.Close,
                        contentDescription = stringResource(R.string.scan_search_clear),
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    )
}

@Composable
private fun ColumnScope.SearchBody(
    state: PlantSearchState,
    onChoose: (String) -> Unit,
) {
    when (state) {
        PlantSearchState.Empty -> Unit
        PlantSearchState.NoMatch -> NoMatchMessage()
        is PlantSearchState.Suggestions -> SuggestionCard(rows = state.rows, onChoose = onChoose)
    }
}

@Composable
private fun ColumnScope.NoMatchMessage() {
    Spacer(modifier = Modifier.height(Spacing.lg))
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Row(
            modifier =
                Modifier
                    .size(NoMatchIconCircle)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = PliuskisIcons.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(NoMatchIconSize),
            )
        }
        ScanTitle(text = stringResource(R.string.scan_no_match_title), textAlign = TextAlign.Center)
        ScanMessage(text = stringResource(R.string.scan_no_match_text), textAlign = TextAlign.Center)
    }
}

@Composable
private fun SuggestionCard(
    rows: List<PlantSuggestionRow>,
    onChoose: (String) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        rows.forEachIndexed { index, row ->
            if (index > 0) HorizontalDivider()
            SuggestionRow(row = row, onClick = { onChoose(row.speciesId) })
        }
    }
}

@Composable
private fun SuggestionRow(
    row: PlantSuggestionRow,
    onClick: () -> Unit,
) {
    val heading = row.commonName ?: row.latinName
    val description = if (row.commonName != null) "$heading, ${row.latinName}" else heading
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.minTouchTarget)
                .clickable(onClick = onClick)
                .semantics(mergeDescendants = true) { contentDescription = description }
                .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        ReferencePhoto(url = row.photoUrl, modifier = Modifier.size(RowPhotoSize))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = heading,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (row.commonName != null) {
                Text(
                    text = row.latinName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Icon(
            imageVector = PliuskisIcons.Forward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
