package lt.setkus.pliuskis.feature.scan.place

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import lt.setkus.pliuskis.core.designsystem.theme.Spacing
import lt.setkus.pliuskis.core.plants.DrainageHole
import lt.setkus.pliuskis.core.plants.PlantHome
import lt.setkus.pliuskis.core.plants.PlantPlace
import lt.setkus.pliuskis.core.plants.RoomWarmth
import lt.setkus.pliuskis.core.plants.WindowDirection
import lt.setkus.pliuskis.core.plants.WindowDistance
import lt.setkus.pliuskis.feature.scan.R
import lt.setkus.pliuskis.feature.scan.ScanMessage

private const val WINDOW_COLUMNS = 2
private const val DISTANCE_COLUMNS = 3

@Composable
internal fun WindowQuestion(
    commonName: String?,
    answers: PlantPlace,
    actions: PlantPlaceActions,
) {
    ScanMessage(
        text =
            commonName?.let { stringResource(R.string.plant_place_window_help, it) }
                ?: stringResource(R.string.plant_place_window_help_unnamed),
    )
    Text(
        text = stringResource(R.string.plant_place_window_tip),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Answers {
        PictureCards(
            columns = WINDOW_COLUMNS,
            options =
                listOf(
                    Triple(WindowDirection.NORTH, PlacePictures.North, R.string.plant_place_north),
                    Triple(WindowDirection.EAST, PlacePictures.East, R.string.plant_place_east),
                    Triple(WindowDirection.SOUTH, PlacePictures.South, R.string.plant_place_south),
                    Triple(WindowDirection.WEST, PlacePictures.West, R.string.plant_place_west),
                ).map { (window, picture, name) ->
                    PlaceOption(
                        picture = picture,
                        name = stringResource(name),
                        detail = stringResource(window.light()),
                        selected = answers.window == window,
                        onClick = { actions.onWindow(window) },
                    )
                },
        )
        IconRow(
            picture = PlacePictures.NotSure,
            name = stringResource(R.string.plant_place_not_sure),
            selected = answers.window == WindowDirection.NOT_SURE,
            onClick = { actions.onWindow(WindowDirection.NOT_SURE) },
        )
    }
    DistanceQuestion(answers, actions)
}

@Composable
private fun DistanceQuestion(
    answers: PlantPlace,
    actions: PlantPlaceActions,
) {
    Text(
        text = stringResource(R.string.plant_place_distance_title),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = Spacing.md).semantics { heading() },
    )
    Column(modifier = Modifier.selectableGroup()) {
        PictureCards(
            columns = DISTANCE_COLUMNS,
            options =
                listOf(
                    Triple(WindowDistance.ON_THE_SILL, PlacePictures.OnTheSill, R.string.plant_place_on_the_sill),
                    Triple(WindowDistance.ONE_TO_TWO_METRES, PlacePictures.NearWindow, R.string.plant_place_near),
                    Triple(WindowDistance.FURTHER, PlacePictures.FarFromWindow, R.string.plant_place_further),
                ).map { (distance, picture, name) ->
                    PlaceOption(
                        picture = picture,
                        name = stringResource(name),
                        selected = answers.distance == distance,
                        onClick = { actions.onDistance(distance) },
                    )
                },
        )
    }
}

private fun WindowDirection.light(): Int =
    when (this) {
        WindowDirection.NORTH -> R.string.plant_place_north_light
        WindowDirection.EAST -> R.string.plant_place_east_light
        WindowDirection.SOUTH -> R.string.plant_place_south_light
        WindowDirection.WEST -> R.string.plant_place_west_light
        WindowDirection.NOT_SURE -> R.string.plant_place_not_sure
    }

@Composable
internal fun WarmthQuestion(
    answers: PlantPlace,
    actions: PlantPlaceActions,
) {
    ScanMessage(text = stringResource(R.string.plant_place_warmth_help))
    Answers {
        PictureRow(
            PlaceOption(
                picture = PlacePictures.Cool,
                name = stringResource(R.string.plant_place_cool),
                detail = stringResource(R.string.plant_place_cool_detail),
                selected = answers.warmth == RoomWarmth.COOL,
                onClick = { actions.onWarmth(RoomWarmth.COOL) },
            ),
        )
        PictureRow(
            PlaceOption(
                picture = PlacePictures.Comfortable,
                name = stringResource(R.string.plant_place_comfortable),
                detail = stringResource(R.string.plant_place_comfortable_detail),
                selected = answers.warmth == RoomWarmth.COMFORTABLE,
                onClick = { actions.onWarmth(RoomWarmth.COMFORTABLE) },
            ),
        )
        PictureRow(
            PlaceOption(
                picture = PlacePictures.Warm,
                name = stringResource(R.string.plant_place_warm),
                detail = stringResource(R.string.plant_place_warm_detail),
                selected = answers.warmth == RoomWarmth.WARM,
                onClick = { actions.onWarmth(RoomWarmth.WARM) },
            ),
        )
    }
    SwitchRow(
        PlaceOption(
            picture = PlacePictures.Heater,
            name = stringResource(R.string.plant_place_heater),
            detail = stringResource(R.string.plant_place_heater_detail),
            selected = answers.nearHeater == true,
            onClick = { actions.onNearHeater(answers.nearHeater != true) },
        ),
        modifier = Modifier.padding(top = Spacing.md),
    )
}

@Composable
internal fun DrainageQuestion(
    answers: PlantPlace,
    actions: PlantPlaceActions,
) {
    ScanMessage(text = stringResource(R.string.plant_place_drainage_help))
    Answers {
        PictureCards(
            columns = WINDOW_COLUMNS,
            options =
                listOf(
                    PlaceOption(
                        picture = PlacePictures.HoleYes,
                        name = stringResource(R.string.plant_place_hole_yes),
                        detail = stringResource(R.string.plant_place_hole_yes_detail),
                        selected = answers.drainageHole == DrainageHole.YES,
                        onClick = { actions.onDrainageHole(DrainageHole.YES) },
                    ),
                    PlaceOption(
                        picture = PlacePictures.HoleNo,
                        name = stringResource(R.string.plant_place_hole_no),
                        detail = stringResource(R.string.plant_place_hole_no_detail),
                        selected = answers.drainageHole == DrainageHole.NO,
                        onClick = { actions.onDrainageHole(DrainageHole.NO) },
                    ),
                ),
        )
        IconRow(
            picture = PlacePictures.NotSure,
            name = stringResource(R.string.plant_place_not_sure),
            selected = answers.drainageHole == DrainageHole.NOT_SURE,
            onClick = { actions.onDrainageHole(DrainageHole.NOT_SURE) },
        )
    }
}

@Composable
internal fun HomeQuestion(
    answers: PlantPlace,
    actions: PlantPlaceActions,
) {
    val home = answers.home
    ScanMessage(text = stringResource(R.string.plant_place_home_help))
    Column(
        modifier = Modifier.padding(top = Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        PictureRow(
            PlaceOption(
                picture = PlacePictures.Cat,
                name = stringResource(R.string.plant_place_cats),
                selected = home?.cats == true,
                onClick = actions.onCats,
            ),
            manyCanBeSelected = true,
        )
        PictureRow(
            PlaceOption(
                picture = PlacePictures.Dog,
                name = stringResource(R.string.plant_place_dogs),
                selected = home?.dogs == true,
                onClick = actions.onDogs,
            ),
            manyCanBeSelected = true,
        )
        PictureRow(
            PlaceOption(
                picture = PlacePictures.Child,
                name = stringResource(R.string.plant_place_children),
                selected = home?.children == true,
                onClick = actions.onChildren,
            ),
            manyCanBeSelected = true,
        )
        PictureRow(
            PlaceOption(
                picture = PlacePictures.Nobody,
                name = stringResource(R.string.plant_place_nobody),
                selected = home == PlantHome(),
                onClick = actions.onNobody,
            ),
            manyCanBeSelected = true,
        )
    }
}

@Composable
private fun Answers(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.padding(top = Spacing.xs).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) { content() }
}
