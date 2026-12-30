package lt.setkus.pliuskis.feature.scan.carecard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.feature.scan.R

private val LabelIconSize = 16.dp

@Composable
internal fun AnswerTile(
    label: String,
    icon: ImageVector?,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    feedback: SectionFeedback? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    CareTile(
        container = MaterialTheme.colorScheme.surfaceContainerHigh,
        footer = { CareFeedbackBlock(feedback) },
    ) {
        TileLabel(text = label, icon = icon, color = labelColor)
        content()
    }
}

@Composable
internal fun BodyText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
internal fun GeneralGuidanceTag() {
    Text(
        text = stringResource(R.string.care_card_general_guidance),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun TileLabel(
    text: String,
    icon: ImageVector?,
    color: Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(LabelIconSize),
            )
            Spacer(modifier = Modifier.width(Spacing.xs))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = color,
        )
    }
}

@Composable
internal fun CareTile(
    container: Color,
    footer: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(container)
                .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            content = content,
        )
        footer()
    }
}
