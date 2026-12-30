package lt.setkus.pliuskis.feature.scan.carecard

import android.content.res.Resources
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import lt.setkus.pliuskis.core.carecard.EaseAdvice
import lt.setkus.pliuskis.core.carecard.EaseLevel
import lt.setkus.pliuskis.core.carecard.WaterAdvice
import lt.setkus.pliuskis.core.designsystem.icon.PliuskisIcons
import lt.setkus.pliuskis.feature.scan.R

@Composable
internal fun SafetyTile(
    model: SafetyTileModel,
    resources: Resources,
) {
    val colors = MaterialTheme.colorScheme
    val container =
        when (model.look) {
            SafetyLook.WARNING -> colors.tertiaryContainer
            SafetyLook.POSITIVE -> colors.primaryContainer
            SafetyLook.NEUTRAL -> colors.surfaceContainerHigh
        }
    val content =
        when (model.look) {
            SafetyLook.WARNING -> colors.onTertiaryContainer
            SafetyLook.POSITIVE -> colors.onPrimaryContainer
            SafetyLook.NEUTRAL -> colors.onSurface
        }
    val icon =
        when (model.look) {
            SafetyLook.WARNING -> PliuskisIcons.Warning
            SafetyLook.POSITIVE -> PliuskisIcons.Check
            SafetyLook.NEUTRAL -> null
        }
    val texts = model.texts(resources)
    CareTile(container = container) {
        TileLabel(text = stringResource(R.string.care_card_label_safety), icon = icon, color = content)
        Text(
            text = texts.headline,
            style = MaterialTheme.typography.titleMedium,
            color = content,
        )
        texts.action?.let { SafetyLine(it, content) }
        texts.detail?.let { SafetyLine(it, content) }
    }
}

@Composable
internal fun AdviceNoticeBox(notice: AdviceNotice?) {
    if (notice != null) {
        val title =
            when (notice) {
                is AdviceNotice.ForGenus -> genusTitle(notice.latinName)
                AdviceNotice.General -> stringResource(R.string.care_card_general_guidance)
            }
        val text =
            stringResource(
                when (notice) {
                    is AdviceNotice.ForGenus -> R.string.care_card_notice_genus_text
                    AdviceNotice.General -> R.string.care_card_notice_general_text
                },
            )
        CareTile(container = MaterialTheme.colorScheme.surfaceContainer) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun WhatItIsTile(
    whatItIs: String?,
    feedback: SectionFeedback? = null,
) {
    AnswerTile(
        label = stringResource(R.string.care_card_label_what_it_is),
        icon = PliuskisIcons.Plant,
        feedback = feedback,
    ) {
        BodyText(whatItIs ?: stringResource(R.string.care_card_what_it_is_missing))
    }
}

@Composable
internal fun WaterTile(
    water: WaterAdvice?,
    resources: Resources,
    feedback: SectionFeedback? = null,
) {
    AnswerTile(
        label = stringResource(R.string.care_card_label_water),
        icon = PliuskisIcons.Water,
        labelColor = MaterialTheme.colorScheme.secondary,
        feedback = feedback,
    ) {
        if (water == null) {
            BodyText(stringResource(R.string.care_card_water_missing))
            GeneralGuidanceTag()
        } else {
            BodyText(water.text)
            checkDepthShown(water.checkDepthCm)?.let {
                BodyText(stringResource(R.string.care_card_water_check, it))
            }
            daysLine(water.days)?.let { BodyText(it.text(resources)) }
        }
    }
}

@Composable
internal fun PlacementTile(
    placement: String?,
    feedback: SectionFeedback? = null,
) {
    AnswerTile(
        label = stringResource(R.string.care_card_label_placement),
        icon = PliuskisIcons.Sun,
        feedback = feedback,
    ) {
        BodyText(placement ?: stringResource(R.string.care_card_placement_missing))
        if (placement == null) GeneralGuidanceTag()
    }
}

@Composable
internal fun EaseTile(
    ease: EaseAdvice?,
    feedback: SectionFeedback? = null,
) {
    AnswerTile(label = stringResource(R.string.care_card_label_ease), icon = null, feedback = feedback) {
        if (ease == null) {
            BodyText(stringResource(R.string.care_card_ease_missing))
        } else {
            Text(
                text = stringResource(ease.level.wordRes()),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            BodyText(ease.text)
        }
    }
}

private fun EaseLevel.wordRes(): Int =
    when (this) {
        EaseLevel.EASY -> R.string.care_card_ease_easy
        EaseLevel.MODERATE -> R.string.care_card_ease_medium
        EaseLevel.DEMANDING -> R.string.care_card_ease_demanding
    }

@Composable
private fun genusTitle(latinName: String?): String =
    if (latinName == null) {
        stringResource(R.string.care_card_notice_genus_title_unnamed)
    } else {
        stringResource(R.string.care_card_notice_genus_title, latinName)
    }

@Composable
private fun SafetyLine(
    text: String,
    color: Color,
) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = color)
}
