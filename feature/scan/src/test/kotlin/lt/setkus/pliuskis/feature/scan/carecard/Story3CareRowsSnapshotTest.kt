package lt.setkus.pliuskis.feature.scan.carecard

import androidx.compose.runtime.Composable
import app.cash.paparazzi.Paparazzi
import com.android.ide.common.rendering.api.SessionParams.RenderingMode
import lt.setkus.pliuskis.core.carecard.CareDeep
import lt.setkus.pliuskis.core.carecard.CareDetail
import lt.setkus.pliuskis.core.carecard.PlantSymptom
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.carecard.CareRowKind
import org.junit.Rule
import org.junit.Test

internal object Story3CareRowsFixtures {
    val allGeneral: Story1TestCard get() = Story1CareCardFixtures.monstera

    val fullySourced: Story1TestCard
        get() =
            allGeneral.withCard {
                it.copy(
                    detail =
                        CareDetail(
                            humidity = "Likes humid air. Mist it twice a week.",
                            temperature = "Keep it between 18 and 27 degrees. Avoid cold draughts.",
                            feeding = "Feed once a month in spring and summer. Use half strength.\nSkip it in winter.",
                            repotting = "Repot every two years in spring. Use a pot one size bigger.",
                            soil = "Use a loose, airy mix. Add bark for drainage.",
                        ),
                    deep =
                        CareDeep(
                            seasons = "Grows in summer. Rests in winter.",
                            symptoms =
                                listOf(
                                    PlantSymptom("Yellow leaves", "Water less often."),
                                    PlantSymptom("Brown tips", "Raise the humidity."),
                                    PlantSymptom("Drooping", "Check the soil and water when dry."),
                                ),
                            propagation = "Take a stem cutting with a node. Root it in water.",
                            size = "Trim it in spring. Stake it when it climbs.",
                        ),
                )
            }
}

@Composable
private fun CareRowsSnapshotContent(
    card: Story1TestCard,
    darkTheme: Boolean,
    open: Set<CareRowKind>,
) {
    PliuskisTheme(darkTheme = darkTheme) {
        PliuskisBackground {
            CareCardScreen(
                target = card.target,
                state = card.state,
                onBack = {},
                onRetry = {},
                initiallyOpenRows = open,
            )
        }
    }
}

internal fun Paparazzi.snapshotCareRows(
    card: Story1TestCard,
    parts: Int,
    darkTheme: Boolean = false,
    open: Set<CareRowKind> = emptySet(),
) {
    repeat(parts) { part ->
        snapshot(name = "part${part + 1}") {
            PagePart(part = part, parts = parts) {
                CareRowsSnapshotContent(card, darkTheme, open)
            }
        }
    }
}

class Story3CareRowsSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = Phone, renderingMode = RenderingMode.SHRINK)

    @Test
    fun testStory3_sourcedCardFeedingOpenLight() {
        paparazzi.snapshotCareRows(Story3CareRowsFixtures.fullySourced, parts = 3, open = setOf(CareRowKind.FEEDING))
    }

    @Test
    fun testStory3_sourcedCardFeedingOpenDark() {
        paparazzi.snapshotCareRows(
            Story3CareRowsFixtures.fullySourced,
            parts = 3,
            darkTheme = true,
            open = setOf(CareRowKind.FEEDING),
        )
    }

    @Test
    fun testStory3_allGeneralCardLight() {
        paparazzi.snapshotCareRows(Story3CareRowsFixtures.allGeneral, parts = 2)
    }

    @Test
    fun testStory3_allGeneralCardDark() {
        paparazzi.snapshotCareRows(Story3CareRowsFixtures.allGeneral, parts = 2, darkTheme = true)
    }
}

class Story3CareRowsLargeFontSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = Phone.copy(fontScale = 2f), renderingMode = RenderingMode.SHRINK)

    @Test
    fun testStory3_sourcedCardFeedingOpenFontScale200Light() {
        paparazzi.snapshotCareRows(Story3CareRowsFixtures.fullySourced, parts = 6, open = setOf(CareRowKind.FEEDING))
    }

    @Test
    fun testStory3_sourcedCardFeedingOpenFontScale200Dark() {
        paparazzi.snapshotCareRows(
            Story3CareRowsFixtures.fullySourced,
            parts = 6,
            darkTheme = true,
            open = setOf(CareRowKind.FEEDING),
        )
    }

    @Test
    fun testStory3_allGeneralCardFontScale200Light() {
        paparazzi.snapshotCareRows(Story3CareRowsFixtures.allGeneral, parts = 5)
    }

    @Test
    fun testStory3_allGeneralCardFontScale200Dark() {
        paparazzi.snapshotCareRows(Story3CareRowsFixtures.allGeneral, parts = 5, darkTheme = true)
    }
}
