package lt.setkus.pliuskis.feature.scan.carecard

import android.content.res.Resources
import lt.setkus.pliuskis.core.carecard.DayRange
import lt.setkus.pliuskis.core.carecard.SafetySummary
import lt.setkus.pliuskis.feature.scan.R

internal data class SafetyTexts(
    val headline: String,
    val action: String?,
    val detail: String?,
)

private const val PAIR = 2

internal fun SafetyTileModel.texts(resources: Resources): SafetyTexts {
    val headline =
        when (summary) {
            SafetySummary.TOXIC -> resources.getString(R.string.care_card_safety_toxic, resources.groupList(toxic))
            SafetySummary.UNKNOWN -> resources.getString(R.string.care_card_safety_unknown)
            SafetySummary.SAFE_FOR_PETS -> resources.getString(R.string.care_card_safety_safe_for_pets)
            SafetySummary.SAFE -> resources.getString(R.string.care_card_safety_safe)
        }
    val action =
        when (summary) {
            SafetySummary.TOXIC -> resources.getString(R.string.care_card_safety_action_toxic)
            SafetySummary.UNKNOWN ->
                resources.getString(R.string.care_card_safety_action_unknown, resources.groupList(unknown))
            SafetySummary.SAFE_FOR_PETS -> resources.getString(R.string.care_card_safety_action_safe_for_pets)
            SafetySummary.SAFE -> null
        }
    val sentences =
        buildList {
            if (showSafeDetail) {
                add(
                    resources.getString(R.string.care_card_safety_detail_safe, resources.groupList(safe)),
                )
            }
            if (showUnknownDetail) {
                add(resources.getString(R.string.care_card_safety_detail_unknown, resources.groupList(unknown)))
            }
            if (showGenusDetail) add(resources.getString(R.string.care_card_safety_detail_genus))
        }
    return SafetyTexts(headline, action, sentences.joinToString(" ").ifEmpty { null })
}

private fun Resources.groupList(groups: List<SafetyGroup>): String {
    val names = groups.map { getString(it.nameRes()) }
    return when (names.size) {
        1 -> names[0]
        PAIR -> getString(R.string.care_card_list_two, names[0], names[1])
        else -> getString(R.string.care_card_list_three, names[0], names[1], names[2])
    }
}

private fun SafetyGroup.nameRes(): Int =
    when (this) {
        SafetyGroup.CATS -> R.string.care_card_group_cats
        SafetyGroup.DOGS -> R.string.care_card_group_dogs
        SafetyGroup.CHILDREN -> R.string.care_card_group_children
    }

internal fun DaysLine.text(resources: Resources): String =
    when (this) {
        is DaysLine.Seasonal ->
            resources.getString(
                R.string.care_card_water_every_seasonal,
                summer.text(resources),
                winter.text(resources),
            )
        is DaysLine.AllYear -> resources.getString(R.string.care_card_water_every_all_year, range.text(resources))
    }

private fun DayRange.text(resources: Resources): String =
    when {
        min == max && max == 1 -> resources.getString(R.string.care_card_range_day)
        min == max -> resources.getString(R.string.care_card_range_days, min)
        else -> resources.getString(R.string.care_card_range_to, min, max)
    }
