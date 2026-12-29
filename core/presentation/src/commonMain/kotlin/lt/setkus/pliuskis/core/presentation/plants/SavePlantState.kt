package lt.setkus.pliuskis.core.presentation.plants

import kotlin.experimental.ExperimentalObjCRefinement
import kotlin.native.HiddenFromObjC

@OptIn(ExperimentalObjCRefinement::class)
@HiddenFromObjC
data class SavePlantDraft(
    val nickname: String = "",
    val room: String? = null,
    val newRoom: String? = null,
)

@OptIn(ExperimentalObjCRefinement::class)
@HiddenFromObjC
data class SavePlantState(
    val rooms: List<String>,
    val nickname: String = "",
    val room: String? = null,
    val newRoom: String? = null,
    val saving: Boolean = false,
    val failed: Boolean = false,
    val savedName: String? = null,
)
