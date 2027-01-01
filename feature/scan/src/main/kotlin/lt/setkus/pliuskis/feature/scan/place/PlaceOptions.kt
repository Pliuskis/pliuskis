package lt.setkus.pliuskis.feature.scan.place

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.core.designsystem.theme.Spacing

private const val LARGE_TEXT = 1.3f
internal val CardShape = RoundedCornerShape(16.dp)
private val PictureShape = RoundedCornerShape(12.dp)
private val PictureHeight = 48.dp
private val RowPictureSize = 64.dp
internal val IconSize = 24.dp
private val CheckSize = 18.dp

internal class PlaceOption(
    val picture: ImageVector,
    val name: String,
    val detail: String? = null,
    val selected: Boolean,
    val onClick: () -> Unit,
)

@Composable
internal fun PictureCards(
    columns: Int,
    options: List<PlaceOption>,
    card: @Composable (PlaceOption, Modifier) -> Unit = { option, modifier -> PictureCard(option, modifier) },
) {
    val shownColumns = if (LocalDensity.current.fontScale > LARGE_TEXT) 1 else columns
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        options.chunked(shownColumns).forEach { row ->
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                row.forEach { card(it, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

@Composable
private fun PictureCard(
    option: PlaceOption,
    modifier: Modifier,
) {
    OptionSurface(option.selected, modifier.answer(option.selected, option.onClick)) {
        Column(
            modifier = Modifier.padding(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            Picture(option, Modifier.fillMaxWidth().height(PictureHeight))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                OptionName(option.name, Modifier.weight(1f, fill = false))
                if (option.selected) Check()
            }
            option.detail?.let { OptionDetail(it) }
        }
    }
}

@Composable
internal fun PictureRow(option: PlaceOption) {
    OptionSurface(option.selected, Modifier.fillMaxWidth().answer(option.selected, option.onClick)) {
        Row(
            modifier = Modifier.padding(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Picture(option, Modifier.size(RowPictureSize))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                OptionName(option.name)
                option.detail?.let { OptionDetail(it) }
            }
            if (option.selected) Check()
        }
    }
}

@Composable
internal fun AnswerRow(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    picture: ImageVector? = null,
) {
    OptionSurface(selected, Modifier.fillMaxWidth().answer(selected, onClick)) {
        Row(
            modifier = Modifier.heightIn(min = Spacing.minTouchTarget).padding(horizontal = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            picture?.let { Icon(imageVector = it, contentDescription = null, modifier = Modifier.size(IconSize)) }
            OptionName(name, Modifier.weight(1f).padding(vertical = Spacing.sm))
            if (selected) Check()
        }
    }
}

internal fun Modifier.answer(
    selected: Boolean,
    onClick: () -> Unit,
    manyCanBeSelected: Boolean = false,
): Modifier =
    clip(CardShape).then(
        if (manyCanBeSelected) {
            Modifier.toggleable(
                value = selected,
                role = Role.Checkbox,
                onValueChange = { onClick() },
            )
        } else {
            Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
        },
    )

@Composable
internal fun OptionSurface(
    selected: Boolean,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = CardShape,
        color = if (selected) colors.surfaceContainerLow else colors.surfaceContainerLowest,
        border =
            if (selected) BorderStroke(2.dp, colors.primary) else BorderStroke(1.dp, colors.outlineVariant),
        modifier = modifier,
        content = content,
    )
}

@Composable
internal fun Picture(
    option: PlaceOption,
    modifier: Modifier,
    shape: Shape = PictureShape,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
            modifier
                .clip(shape)
                .background(if (option.selected) colors.primaryContainer else colors.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = option.picture,
            contentDescription = null,
            tint = if (option.selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
        )
    }
}

@Composable
internal fun OptionName(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier,
    )
}

@Composable
internal fun OptionDetail(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun Check() {
    Icon(
        imageVector = PliuskisIcons.Check,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(CheckSize),
    )
}
