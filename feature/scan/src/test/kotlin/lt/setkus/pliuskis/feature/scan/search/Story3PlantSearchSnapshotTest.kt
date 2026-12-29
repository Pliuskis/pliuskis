package lt.setkus.pliuskis.feature.scan.search

import androidx.compose.runtime.Composable
import app.cash.paparazzi.Paparazzi
import lt.setkus.pliuskis.core.designsystem.component.PliuskisBackground
import lt.setkus.pliuskis.core.designsystem.theme.PliuskisTheme
import lt.setkus.pliuskis.core.presentation.plantsearch.PlantSearchState
import lt.setkus.pliuskis.core.presentation.plantsearch.PlantSuggestionRow
import org.junit.Rule
import org.junit.Test

class Story3PlantSearchSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi()

    private fun snapshot(
        text: String,
        state: PlantSearchState,
    ) {
        paparazzi.snapshot {
            PliuskisTheme(darkTheme = false) {
                PliuskisBackground { SearchScreen(text = text, state = state) }
            }
        }
    }

    @Composable
    private fun SearchScreen(
        text: String,
        state: PlantSearchState,
    ) {
        PlantSearchScreen(
            text = text,
            state = state,
            onTextChange = {},
            onChoose = {},
            onRetake = {},
            onBack = {},
        )
    }

    private val monstState =
        PlantSearchState.Suggestions(
            listOf(
                PlantSuggestionRow(
                    speciesId = "monstera-deliciosa",
                    commonName = "Monstera",
                    latinName = "Monstera deliciosa",
                    photoUrl = "https://upload.wikimedia.org/story3/monstera-deliciosa.jpg",
                ),
                PlantSuggestionRow(
                    speciesId = "monstera-adansonii",
                    commonName = "Swiss cheese vine",
                    latinName = "Monstera adansonii",
                    photoUrl = "https://upload.wikimedia.org/story3/monstera-adansonii.jpg",
                ),
                PlantSuggestionRow(
                    speciesId = "rhaphidophora-tetrasperma",
                    commonName = "Mini monstera",
                    latinName = "Rhaphidophora tetrasperma",
                    photoUrl = null,
                ),
                PlantSuggestionRow(
                    speciesId = "thaumatophyllum-bipinnatifidum",
                    commonName = "Split-leaf philodendron",
                    latinName = "Thaumatophyllum bipinnatifidum",
                    photoUrl = "https://upload.wikimedia.org/story3/thaumatophyllum-bipinnatifidum.jpg",
                ),
                PlantSuggestionRow(
                    speciesId = "ficus-benghalensis",
                    commonName = null,
                    latinName = "Ficus benghalensis",
                    photoUrl = null,
                ),
            ),
        )

    @Test
    fun testStory3_searchByNameEmpty() {
        snapshot(text = "", state = PlantSearchState.Empty)
    }

    @Test
    fun testStory3_searchByNameMonstSuggestions() {
        snapshot(text = "monst", state = monstState)
    }

    @Test
    fun testStory3_searchByNameNoMatch() {
        snapshot(text = "spiky tree", state = PlantSearchState.NoMatch)
    }
}
