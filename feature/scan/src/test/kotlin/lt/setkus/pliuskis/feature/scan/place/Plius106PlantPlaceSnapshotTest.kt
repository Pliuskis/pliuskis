package lt.setkus.pliuskis.feature.scan.place

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.plants.DrainageHole
import lt.setkus.pliuskis.core.plants.PlantHome
import lt.setkus.pliuskis.core.plants.PlantPlace
import lt.setkus.pliuskis.core.plants.RoomWarmth
import lt.setkus.pliuskis.core.plants.WindowDirection
import lt.setkus.pliuskis.core.plants.WindowDistance
import lt.setkus.pliuskis.core.presentation.plants.PlantPlaceQuestion
import lt.setkus.pliuskis.core.presentation.plants.PlantPlaceState
import org.junit.Rule
import org.junit.Test

private val ANSWERED =
    PlantPlace(
        window = WindowDirection.WEST,
        distance = WindowDistance.ONE_TO_TWO_METRES,
        warmth = RoomWarmth.COMFORTABLE,
        nearHeater = true,
        drainageHole = DrainageHole.YES,
        home = PlantHome(cats = true, children = true),
    )

private fun Paparazzi.snapshotQuestion(
    state: PlantPlaceState,
    darkTheme: Boolean = false,
) {
    snapshot {
        PliuskisTheme(darkTheme = darkTheme) {
            PliuskisBackground {
                PlantPlaceScreen(commonName = "Monstera", state = state, actions = PlantPlaceActions())
            }
        }
    }
}

class Plius106PlantPlaceSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    @Test
    fun testPlius106_windowUnanswered() {
        paparazzi.snapshotQuestion(PlantPlaceState())
    }

    @Test
    fun testPlius106_windowAnswered() {
        paparazzi.snapshotQuestion(PlantPlaceState(answers = ANSWERED))
    }

    @Test
    fun testPlius106_warmthAnswered() {
        paparazzi.snapshotQuestion(PlantPlaceState(PlantPlaceQuestion.WARMTH, ANSWERED))
    }

    @Test
    fun testPlius106_drainageAnswered() {
        paparazzi.snapshotQuestion(PlantPlaceState(PlantPlaceQuestion.DRAINAGE, ANSWERED))
    }

    @Test
    fun testPlius106_homeAnswered() {
        paparazzi.snapshotQuestion(PlantPlaceState(PlantPlaceQuestion.HOME, ANSWERED))
    }

    @Test
    fun testPlius106_storingFailed() {
        paparazzi.snapshotQuestion(PlantPlaceState(PlantPlaceQuestion.HOME, ANSWERED, failed = true))
    }

    @Test
    fun testPlius106_windowAnsweredDark() {
        paparazzi.snapshotQuestion(PlantPlaceState(answers = ANSWERED), darkTheme = true)
    }
}

class Plius106PlantPlaceLargeFontSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5.copy(fontScale = 2f))

    @Test
    fun testPlius106_windowFontScale200() {
        paparazzi.snapshotQuestion(PlantPlaceState(answers = ANSWERED))
    }

    @Test
    fun testPlius106_warmthFontScale200() {
        paparazzi.snapshotQuestion(PlantPlaceState(PlantPlaceQuestion.WARMTH, ANSWERED))
    }
}
