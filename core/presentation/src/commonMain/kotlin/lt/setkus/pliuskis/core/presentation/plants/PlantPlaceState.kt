package lt.setkus.pliuskis.core.presentation.plants

import lt.setkus.pliuskis.core.plants.PlantPlace
import kotlin.experimental.ExperimentalObjCRefinement
import kotlin.native.HiddenFromObjC

enum class PlantPlaceQuestion { WINDOW, WARMTH, DRAINAGE, HOME }

@OptIn(ExperimentalObjCRefinement::class)
@HiddenFromObjC
data class PlantPlaceDraft(
    val question: PlantPlaceQuestion = PlantPlaceQuestion.WINDOW,
    val answers: PlantPlace = PlantPlace(),
    val confirmed: PlantPlace = PlantPlace(),
)

data class PlantPlaceState(
    val question: PlantPlaceQuestion = PlantPlaceQuestion.WINDOW,
    val answers: PlantPlace = PlantPlace(),
    val saving: Boolean = false,
    val failed: Boolean = false,
    val finished: Boolean = false,
)
