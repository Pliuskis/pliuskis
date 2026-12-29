package lt.setkus.pliuskis.core.presentation.carecard

import lt.setkus.pliuskis.core.carecard.CareCard

enum class CardFreshness {
    CHECKING,

    CURRENT,

    OFFLINE,

    NOT_CHECKED,
}

enum class CareCardError {
    OFFLINE,

    FAILED,
}

sealed interface CareCardState {
    data object Loading : CareCardState

    data class Content(
        val card: CareCard,
        val freshness: CardFreshness,
        val checkedAtMillis: Long,
    ) : CareCardState

    data class Error(
        val reason: CareCardError,
    ) : CareCardState
}
